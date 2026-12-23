package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Deterministic race checks for the Microsoft authentication worker
 * (package {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public final class MicrosoftAuthServiceRaceCheck {

    private MicrosoftAuthServiceRaceCheck() {
    }

    /**
     * Verifies that a queued old success cannot be delivered after a new attempt starts and that a
     * cancelled blocking attempt cannot publish a late result.
     *
     * @throws Exception when a fixture cannot be created.
     */
    public static void run() throws Exception {
        verifyQueuedOldResultIsDiscarded();
        verifyCancelledLateResultIsDiscarded();
        verifyRestoreSkipsVerification();
        verifyDeviceCodeTimeoutRetries();
    }

    private static void verifyQueuedOldResultIsDiscarded() throws Exception {
        SequencedTransport transport = new SequencedTransport();
        appendInteractiveSuccess(transport);
        appendInteractiveSuccess(transport);
        QueueDispatcher dispatcher = new QueueDispatcher();
        PhiMicrosoftAuthService service = new PhiMicrosoftAuthService(transport, dispatcher);
        service.init();

        final List<PhiMicrosoftAuthResult> delivered =
                new ArrayList<PhiMicrosoftAuthResult>();
        service.setResultListener(new PhiMicrosoftAuthService.ResultListener() {
            @Override
            public void onMicrosoftAuthResult(PhiMicrosoftAuthResult result) {
                delivered.add(result);
            }
        });

        long firstAttempt = service.beginInteractiveLogin(null, null);
        Runnable firstDelivery = dispatcher.take();
        long secondAttempt = service.beginInteractiveLogin(null, null);
        Runnable secondDelivery = dispatcher.take();

        firstDelivery.run();
        assertEquals("stale queued result is discarded", 0, delivered.size());
        secondDelivery.run();
        assertEquals("current result is delivered", 1, delivered.size());
        assertEquals("delivered result uses current attempt", secondAttempt,
                delivered.get(0).getAttemptId());
        if (!delivered.get(0).isSuccess()) {
            throw new AssertionError("interactive fixture must complete successfully");
        }
        assertEquals("interactive fixture captures the active skin URL",
                "https://textures.minecraft.net/texture/"
                        + "0123456789abcdef0123456789abcdef"
                        + "0123456789abcdef0123456789abcdef",
                delivered.get(0).getIdentity().skinUrl());
        if (firstAttempt == secondAttempt) {
            throw new AssertionError("attempt ids must differ");
        }
        assertEquals("snapshot tracks current completion", secondAttempt,
                service.snapshot().getAttemptId());
        service.shutdown();
    }

    private static void verifyCancelledLateResultIsDiscarded() throws Exception {
        BlockingTransport transport = new BlockingTransport();
        QueueDispatcher dispatcher = new QueueDispatcher();
        PhiMicrosoftAuthService service = new PhiMicrosoftAuthService(transport, dispatcher);
        service.init();
        final int[] delivered = new int[1];
        service.setResultListener(new PhiMicrosoftAuthService.ResultListener() {
            @Override
            public void onMicrosoftAuthResult(PhiMicrosoftAuthResult result) {
                delivered[0]++;
            }
        });

        long attempt = service.beginInteractiveLogin(null, null);
        if (!transport.started.await(2L, TimeUnit.SECONDS)) {
            throw new AssertionError("blocking transport did not start");
        }
        service.cancelActive();
        assertEquals("cancel state is visible", PhiMicrosoftAuthState.Phase.CANCELLED,
                service.snapshot().getPhase());
        Thread.sleep(250L);
        assertEquals("late cancelled result is not delivered", 0, delivered[0]);
        assertEquals("cancel keeps the cancelled attempt id", attempt,
                service.snapshot().getAttemptId());
        service.shutdown();
    }

    private static void verifyRestoreSkipsVerification() throws Exception {
        SequencedTransport transport = new SequencedTransport();
        appendRestoreSuccess(transport);
        QueueDispatcher dispatcher = new QueueDispatcher();
        PhiMicrosoftAuthService service = new PhiMicrosoftAuthService(transport, dispatcher);
        service.init();

        final List<PhiMicrosoftAuthResult> delivered =
                new ArrayList<PhiMicrosoftAuthResult>();
        service.setResultListener(new PhiMicrosoftAuthService.ResultListener() {
            @Override
            public void onMicrosoftAuthResult(PhiMicrosoftAuthResult result) {
                delivered.add(result);
            }
        });

        service.beginRestore("account-id", "PhiPlayer",
                "01234567-89ab-cdef-0123-456789abcdef", "refresh-token");
        dispatcher.take().run();

        assertEquals("restore result is delivered", 1, delivered.size());
        PhiMicrosoftAuthResult result = delivered.get(0);
        if (!result.isSuccess()) {
            throw new AssertionError("restore must succeed using only session refresh");
        }
        assertEquals("restore keeps the verified name", "PhiPlayer",
                result.getIdentity().name());
        assertEquals("restore keeps the verified UUID",
                "01234567-89ab-cdef-0123-456789abcdef", result.getIdentity().uuid());
        assertEquals("restore performs no entitlement or profile request", 0,
                transport.remaining());
        assertEquals("restore uses the current PC launcher login endpoint", true,
                transport.requests.get(3).getUrl().endsWith("/launcher/login"));
        assertEquals("restore sends the PC launcher login shape", true,
                transport.requests.get(3).getBody().contains(
                        "\"xtoken\":\"XBL3.0 x=user-hash;xsts-token\"")
                        && transport.requests.get(3).getBody().contains(
                        "\"platform\":\"PC_LAUNCHER\""));
        service.shutdown();
    }

    private static void verifyDeviceCodeTimeoutRetries() throws Exception {
        TimeoutThenDeviceCodeTransport transport = new TimeoutThenDeviceCodeTransport();
        PhiMicrosoftAuthFlow flow = new PhiMicrosoftAuthFlow(transport);
        PhiMicrosoftAuthFlow.DeviceCode code = flow.requestDeviceCode();

        assertEquals("retry returns the device user code", "ABCD-EFGH", code.userCode);
        assertEquals("device-code timeout is retried once automatically", 2,
                transport.calls);
    }

    private static void appendInteractiveSuccess(SequencedTransport transport) {
        transport.reply(200, "{\"device_code\":\"device-secret\","
                + "\"user_code\":\"ABCD-EFGH\",\"verification_uri\":"
                + "\"https://www.microsoft.com/link\",\"expires_in\":900,"
                + "\"interval\":1}");
        transport.reply(200, "{\"access_token\":\"ms-access\","
                + "\"refresh_token\":\"refresh-token\",\"token_type\":\"Bearer\","
                + "\"expires_in\":3600}");
        transport.reply(200, "{\"Token\":\"xbl-token\","
                + "\"DisplayClaims\":{\"xui\":[{\"uhs\":\"user-hash\"}]}}");
        transport.reply(200, "{\"Token\":\"xsts-token\","
                + "\"DisplayClaims\":{\"xui\":[{\"uhs\":\"user-hash\"}]}}");
        transport.reply(200, "{\"access_token\":\"mc-access\","
                + "\"token_type\":\"Bearer\",\"expires_in\":86400}");
        transport.reply(200, "{\"items\":[{"
                + "\"name\":\"game_minecraft\",\"signature\":\"java-license\"},"
                + "{\"name\":\"product_minecraft\",\"signature\":\"product-license\"}]}");
        transport.reply(200, "{\"id\":\"0123456789abcdef0123456789abcdef\","
                + "\"name\":\"PhiPlayer\",\"skins\":[{\"state\":\"ACTIVE\","
                + "\"url\":\"http://textures.minecraft.net/texture/"
                + "0123456789abcdef0123456789abcdef"
                + "0123456789abcdef0123456789abcdef\"}]}");
    }

    private static void appendRestoreSuccess(SequencedTransport transport) {
        transport.reply(200, "{\"access_token\":\"ms-access\","
                + "\"refresh_token\":\"refresh-token\",\"token_type\":\"Bearer\","
                + "\"expires_in\":3600}");
        transport.reply(200, "{\"Token\":\"xbl-token\","
                + "\"DisplayClaims\":{\"xui\":[{\"uhs\":\"user-hash\"}]}}");
        transport.reply(200, "{\"Token\":\"xsts-token\","
                + "\"DisplayClaims\":{\"xui\":[{\"uhs\":\"user-hash\"}]}}");
        transport.reply(200, "{\"access_token\":\"mc-access\","
                + "\"token_type\":\"Bearer\",\"expires_in\":86400}");
    }

    private static void assertEquals(String message, long expected, long actual) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }

    private static void assertEquals(String message, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }

    private static final class QueueDispatcher
            implements PhiMicrosoftAuthService.ClientDispatcher {
        private final BlockingQueue<Runnable> queue = new LinkedBlockingQueue<Runnable>();

        @Override
        public void dispatch(Runnable runnable) {
            this.queue.add(runnable);
        }

        private Runnable take() throws InterruptedException {
            Runnable runnable = this.queue.poll(5L, TimeUnit.SECONDS);
            if (runnable == null) {
                throw new AssertionError("authentication result was not dispatched");
            }
            return runnable;
        }
    }

    private static final class SequencedTransport implements PhiAuthTransport {
        private final Deque<Response> responses = new ArrayDeque<Response>();
        private final List<Request> requests = new ArrayList<Request>();

        private void reply(int status, String body) {
            this.responses.addLast(new Response(status, body));
        }

        private int remaining() {
            return this.responses.size();
        }

        @Override
        public Response execute(Request request) throws IOException {
            this.requests.add(request);
            Response response = this.responses.pollFirst();
            if (response == null) {
                throw new IOException("unexpected authentication request");
            }
            return response;
        }

        @Override
        public void cancel() {
            // Responses are immediate; cancellation is covered by the blocking fixture.
        }
    }

    private static final class TimeoutThenDeviceCodeTransport implements PhiAuthTransport {

        private int calls;

        @Override
        public Response execute(Request request) throws IOException {
            this.calls++;
            if (this.calls == 1) {
                throw new SocketTimeoutException("fixture cold connection");
            }
            return new Response(200, "{\"device_code\":\"device-secret\","
                    + "\"user_code\":\"ABCD-EFGH\",\"verification_uri\":"
                    + "\"https://www.microsoft.com/link\",\"expires_in\":900,"
                    + "\"interval\":5}");
        }

        @Override
        public void cancel() {
            // Immediate fixture; cancellation is not part of this check.
        }
    }

    private static final class BlockingTransport implements PhiAuthTransport {
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch cancelled = new CountDownLatch(1);

        @Override
        public Response execute(Request request) throws IOException {
            this.started.countDown();
            try {
                this.cancelled.await(2L, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            throw new IOException("cancelled");
        }

        @Override
        public void cancel() {
            this.cancelled.countDown();
        }
    }
}
