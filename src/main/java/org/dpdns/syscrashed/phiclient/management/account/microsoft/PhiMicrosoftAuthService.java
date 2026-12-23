package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;

import org.dpdns.syscrashed.phiclient.PhiLifecycle;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.dpdns.syscrashed.phiclient.management.account.PhiAccountSkinCache;

import net.minecraft.client.Minecraft;

/**
 * Background authentication coordinator and UI-safe state authority (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>One daemon worker owns polling and network exchanges. Attempt ids invalidate cancelled or
 * superseded work, while completed results are dispatched to the Minecraft client thread before
 * they can mutate accounts or the game session.</p>
 */
public final class PhiMicrosoftAuthService implements PhiLifecycle {

    /** Delivers a completed operation on the client thread. */
    public interface ResultListener {
        void onMicrosoftAuthResult(PhiMicrosoftAuthResult result);
    }

    /** Dispatches a callback to the client thread. */
    interface ClientDispatcher {
        void dispatch(Runnable runnable);
    }

    /** Downloads and renders the account head on the authentication worker. */
    interface SkinHeadLoader {
        byte[] load(String skinUrl);
    }

    private final PhiMicrosoftAuthFlow flow;
    private final PhiAuthTransport transport;
    private final ClientDispatcher dispatcher;
    private final SkinHeadLoader skinHeadLoader;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "PhiMicrosoftAuth");
                    thread.setDaemon(true);
                    return thread;
                }
            });

    private volatile PhiMicrosoftAuthState state = PhiMicrosoftAuthState.idle();
    private volatile long generation;
    private volatile boolean running;
    private volatile boolean shuttingDown;
    private long attemptCounter;
    private long completedAttemptId;
    private boolean initialized;
    private ResultListener listener;

    /**
     * Creates the production service with the bounded HTTPS transport and Minecraft task queue.
     */
    public PhiMicrosoftAuthService() {
        this(new PhiHttpAuthTransport(), null, new SkinHeadLoader() {
            @Override
            public byte[] load(String skinUrl) {
                return PhiAccountSkinCache.downloadHeadImage(skinUrl);
            }
        });
    }

    /**
     * Creates a service with an explicit transport and dispatcher, primarily for isolated checks.
     *
     * @param transport  authentication transport.
     * @param dispatcher client-thread dispatcher, or {@code null} for Minecraft's task queue.
     */
    PhiMicrosoftAuthService(PhiAuthTransport transport, ClientDispatcher dispatcher) {
        this(transport, dispatcher, null);
    }

    private PhiMicrosoftAuthService(PhiAuthTransport transport, ClientDispatcher dispatcher,
                                    SkinHeadLoader skinHeadLoader) {
        if (transport == null) {
            throw new IllegalArgumentException("Authentication transport must not be null.");
        }
        this.transport = transport;
        this.flow = new PhiMicrosoftAuthFlow(transport);
        this.skinHeadLoader = skinHeadLoader;
        this.dispatcher = dispatcher != null ? dispatcher : new ClientDispatcher() {
            @Override
            public void dispatch(Runnable runnable) {
                Minecraft.getMinecraft().addScheduledTask(runnable);
            }
        };
    }

    @Override
    public void init() {
        if (this.initialized) {
            return;
        }
        this.initialized = true;
        this.shuttingDown = false;
    }

    @Override
    public void shutdown() {
        synchronized (this) {
            if (!this.initialized) {
                return;
            }
            this.initialized = false;
            this.shuttingDown = true;
            this.generation++;
            this.running = false;
            this.transport.cancel();
        }
        this.executor.shutdownNow();
    }

    /**
     * @param listener client-thread result listener.
     */
    public void setResultListener(ResultListener listener) {
        this.listener = listener;
    }

    /** @return immutable UI-safe snapshot. */
    public PhiMicrosoftAuthState snapshot() {
        return this.state;
    }

    /** @return true while an interactive or restore operation is active. */
    public boolean isBusy() {
        return this.running;
    }

    /**
     * Starts an interactive device-code login.
     *
     * @param targetAccountId existing Microsoft account id for reauthentication, or {@code null}
     *                        when adding/updating by the returned profile UUID.
     * @param expectedUuid    existing account UUID for reauthentication, or {@code null}.
     * @return new attempt id.
     */
    public long beginInteractiveLogin(String targetAccountId, String expectedUuid) {
        long attemptId = begin(PhiMicrosoftAuthState.Phase.REQUESTING_CODE);
        submit(new Runnable() {
            @Override
            public void run() {
                runInteractive(attemptId, targetAccountId, expectedUuid);
            }
        }, PhiMicrosoftAuthResult.Operation.INTERACTIVE_LOGIN, targetAccountId);
        return attemptId;
    }

    /**
     * Starts a non-interactive startup/switch restore using a stored refresh token.
     *
     * @param accountId    existing Microsoft account id.
     * @param knownName    already verified Minecraft profile name.
     * @param expectedUuid expected Minecraft UUID.
     * @param refreshToken stored refresh token.
     * @return new attempt id.
     */
    public long beginRestore(String accountId, String knownName, String expectedUuid,
                             String refreshToken) {
        long attemptId = begin(PhiMicrosoftAuthState.Phase.RESTORING);
        submit(new Runnable() {
            @Override
            public void run() {
                runRestore(attemptId, accountId, knownName, expectedUuid, refreshToken);
            }
        }, PhiMicrosoftAuthResult.Operation.RESTORE, accountId);
        return attemptId;
    }

    /** Cancels the active attempt and invalidates every late result. */
    public void cancelActive() {
        synchronized (this) {
            if (!this.running) {
                return;
            }
            long cancelled = this.state.getAttemptId();
            this.generation++;
            this.running = false;
            this.transport.cancel();
            this.state = PhiMicrosoftAuthState.phase(cancelled,
                    PhiMicrosoftAuthState.Phase.CANCELLED);
        }
    }

    private long begin(PhiMicrosoftAuthState.Phase phase) {
        synchronized (this) {
            if (this.running) {
                this.transport.cancel();
            }
            this.attemptCounter = Math.max(this.attemptCounter, this.generation);
            long attemptId = ++this.attemptCounter;
            this.generation = attemptId;
            this.completedAttemptId = 0L;
            this.running = true;
            this.state = PhiMicrosoftAuthState.phase(attemptId, phase);
            return attemptId;
        }
    }

    private void submit(Runnable runnable, PhiMicrosoftAuthResult.Operation operation,
                        String targetAccountId) {
        try {
            this.executor.execute(runnable);
        } catch (RejectedExecutionException exception) {
            finishFailure(this.state.getAttemptId(), operation, targetAccountId,
                    PhiMicrosoftAuthError.CANCELLED, 0L);
        }
    }

    private void runInteractive(long attemptId, String targetAccountId,
                                String expectedUuid) {
        try {
            PhiMicrosoftAuthFlow.DeviceCode code = this.flow.requestDeviceCode();
            if (!isCurrent(attemptId)) {
                return;
            }
            updateWaiting(attemptId, code);

            int interval = code.intervalSeconds;
            long deadline = System.nanoTime() + code.expiresInSeconds * 1000000000L;
            PhiMicrosoftAuthFlow.MicrosoftTokens tokens = null;
            while (tokens == null) {
                if (System.nanoTime() >= deadline) {
                    throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.EXPIRED);
                }
                if (!waitInterval(attemptId, interval)) {
                    return;
                }
                if (System.nanoTime() >= deadline) {
                    throw new PhiMicrosoftAuthException(PhiMicrosoftAuthError.EXPIRED);
                }
                try {
                    PhiMicrosoftAuthFlow.TokenPoll poll =
                            this.flow.pollDeviceToken(code.deviceCode);
                    if (poll.status == PhiMicrosoftAuthFlow.TokenPoll.Status.SLOW_DOWN) {
                        interval = Math.min(60, interval + 5);
                    } else if (poll.status
                            == PhiMicrosoftAuthFlow.TokenPoll.Status.SUCCESS) {
                        tokens = poll.tokens;
                    }
                } catch (PhiMicrosoftAuthException exception) {
                    if (exception.getError().isRetryable()
                            && System.nanoTime() < deadline) {
                        interval = Math.min(60, interval + 5);
                        continue;
                    }
                    throw exception;
                }
            }
            if (!isCurrent(attemptId)) {
                return;
            }

            PhiMicrosoftIdentity identity = this.flow.completeTokens(tokens, expectedUuid,
                    phaseListener(attemptId));
            if (identity.skinUrl() != null && this.skinHeadLoader != null) {
                try {
                    identity = identity.withSkinHead(
                            this.skinHeadLoader.load(identity.skinUrl()));
                } catch (RuntimeException ignored) {
                    // Login stays successful; the skin cache retries from the saved URL later.
                }
            }
            if (!isCurrent(attemptId)) {
                return;
            }
            finishSuccess(attemptId, PhiMicrosoftAuthResult.Operation.INTERACTIVE_LOGIN,
                    targetAccountId, identity);
        } catch (PhiMicrosoftAuthException exception) {
            if (isCurrent(attemptId)) {
                finishFailure(attemptId, PhiMicrosoftAuthResult.Operation.INTERACTIVE_LOGIN,
                        targetAccountId, exception.getError(), exception.getXerrCode());
            }
        } catch (RuntimeException exception) {
            if (isCurrent(attemptId)) {
                finishFailure(attemptId, PhiMicrosoftAuthResult.Operation.INTERACTIVE_LOGIN,
                        targetAccountId, PhiMicrosoftAuthError.INVALID_RESPONSE, 0L);
            }
        }
    }

    private void runRestore(long attemptId, String accountId, String knownName,
                            String expectedUuid, String refreshToken) {
        try {
            PhiMicrosoftIdentity identity = this.flow.refresh(refreshToken, knownName,
                    expectedUuid, phaseListener(attemptId));
            if (!isCurrent(attemptId)) {
                return;
            }
            finishSuccess(attemptId, PhiMicrosoftAuthResult.Operation.RESTORE,
                    accountId, identity);
        } catch (PhiMicrosoftAuthException exception) {
            if (isCurrent(attemptId)) {
                finishFailure(attemptId, PhiMicrosoftAuthResult.Operation.RESTORE,
                        accountId, exception.getError(), exception.getXerrCode());
            }
        } catch (RuntimeException exception) {
            if (isCurrent(attemptId)) {
                finishFailure(attemptId, PhiMicrosoftAuthResult.Operation.RESTORE,
                        accountId, PhiMicrosoftAuthError.INVALID_RESPONSE, 0L);
            }
        }
    }

    private PhiMicrosoftAuthFlow.PhaseListener phaseListener(final long attemptId) {
        return new PhiMicrosoftAuthFlow.PhaseListener() {
            @Override
            public void onPhase(PhiMicrosoftAuthState.Phase phase) {
                updatePhase(attemptId, phase);
            }
        };
    }

    private synchronized void updatePhase(long attemptId, PhiMicrosoftAuthState.Phase phase) {
        if (isCurrent(attemptId)) {
            this.state = PhiMicrosoftAuthState.phase(attemptId, phase);
        }
    }

    private synchronized void updateWaiting(long attemptId,
                                            PhiMicrosoftAuthFlow.DeviceCode code) {
        if (isCurrent(attemptId)) {
            this.state = PhiMicrosoftAuthState.waiting(attemptId, code.userCode,
                    code.verificationUri);
        }
    }

    private boolean waitInterval(long attemptId, int seconds) {
        long remaining = seconds * 1000000000L;
        while (remaining > 0L) {
            if (!isCurrent(attemptId)) {
                return false;
            }
            long slice = Math.min(remaining, 100000000L);
            try {
                Thread.sleep(Math.max(1L, slice / 1000000L));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return false;
            }
            remaining -= slice;
        }
        return isCurrent(attemptId);
    }

    private boolean isCurrent(long attemptId) {
        return !this.shuttingDown && this.generation == attemptId;
    }

    private void finishSuccess(long attemptId, PhiMicrosoftAuthResult.Operation operation,
                               String targetAccountId, PhiMicrosoftIdentity identity) {
        PhiMicrosoftAuthResult result;
        synchronized (this) {
            if (!isCurrent(attemptId) || this.completedAttemptId == attemptId) {
                return;
            }
            this.completedAttemptId = attemptId;
            this.running = false;
            this.state = PhiMicrosoftAuthState.phase(attemptId,
                    PhiMicrosoftAuthState.Phase.SUCCEEDED);
            result = PhiMicrosoftAuthResult.success(operation, attemptId, targetAccountId,
                    identity);
        }
        deliver(result);
    }

    private void finishFailure(long attemptId, PhiMicrosoftAuthResult.Operation operation,
                               String targetAccountId, PhiMicrosoftAuthError error,
                               long xerrCode) {
        PhiMicrosoftAuthResult result;
        synchronized (this) {
            if (!isCurrent(attemptId) || this.completedAttemptId == attemptId) {
                return;
            }
            this.completedAttemptId = attemptId;
            this.running = false;
            this.state = PhiMicrosoftAuthState.failed(attemptId, error, xerrCode,
                    error != null && error.isRetryable());
            result = PhiMicrosoftAuthResult.failure(operation, attemptId, targetAccountId,
                    error, xerrCode);
        }
        deliver(result);
    }

    private void deliver(final PhiMicrosoftAuthResult result) {
        if (this.shuttingDown) {
            return;
        }
        try {
            this.dispatcher.dispatch(new Runnable() {
                @Override
                public void run() {
                    if (!isCurrent(result.getAttemptId())) {
                        return;
                    }
                    ResultListener currentListener = PhiMicrosoftAuthService.this.listener;
                    if (currentListener != null) {
                        currentListener.onMicrosoftAuthResult(result);
                    }
                }
            });
        } catch (RuntimeException exception) {
            PhiLogger.error("PhiMicrosoftAuthService - cannot dispatch authentication result");
        }
    }
}
