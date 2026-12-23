package org.dpdns.syscrashed.phiclient.utils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * Runs a bounded external process while draining both output pipes
 * (package {@code org.dpdns.syscrashed.phiclient.utils}).
 *
 * <p>Child processes must never be allowed to block forever on an unread pipe or keep the client
 * waiting indefinitely. This helper drains stdout and stderr concurrently, caps retained stdout,
 * enforces a hard timeout and forcibly terminates the child when the timeout expires.</p>
 */
public final class PhiProcessRunner {

    /** How long the pipe readers may take to finish after the process itself exited. */
    private static final long STREAM_JOIN_TIMEOUT_MS = 1000L;

    private PhiProcessRunner() {
    }

    /**
     * The bounded result of one process invocation.
     */
    public static final class Result {

        private final int exitCode;
        private final boolean timedOut;
        private final byte[] output;

        private Result(int exitCode, boolean timedOut, byte[] output) {
            this.exitCode = exitCode;
            this.timedOut = timedOut;
            this.output = output;
        }

        /**
         * @return the process exit code, or {@code -1} when it timed out or was interrupted.
         */
        public int getExitCode() {
            return this.exitCode;
        }

        /**
         * @return true when the configured timeout expired before the process exited.
         */
        public boolean isTimedOut() {
            return this.timedOut;
        }

        /**
         * @return the retained stdout bytes, truncated to the configured limit.
         */
        public byte[] getOutput() {
            return this.output.clone();
        }

        /**
         * @return true when the process exited normally with status zero.
         */
        public boolean isSuccessful() {
            return !this.timedOut && this.exitCode == 0;
        }
    }

    /**
     * Waits for a started process and always drains its output pipes.
     *
     * @param process       the process to supervise.
     * @param timeoutMillis the hard timeout in milliseconds.
     * @param outputLimit   the maximum number of stdout bytes to retain.
     * @return the exit code, timeout state and retained stdout.
     */
    public static Result run(Process process, long timeoutMillis, int outputLimit) {
        if (process == null) {
            throw new IllegalArgumentException("process");
        }

        // Commands in this project never read from stdin. Closing it also prevents a child from
        // waiting indefinitely for input.
        IoUtils.closeQuietly(process.getOutputStream());

        StreamConsumer stdout = new StreamConsumer(process.getInputStream(),
                Math.max(0, outputLimit));
        StreamConsumer stderr = new StreamConsumer(process.getErrorStream(), 0);
        Thread stdoutThread = start("PhiProcessOutput", stdout);
        Thread stderrThread = start("PhiProcessError", stderr);

        boolean timedOut = false;
        boolean exited = false;
        boolean interrupted = false;
        try {
            exited = process.waitFor(Math.max(1L, timeoutMillis), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            interrupted = true;
        }

        if (!exited) {
            timedOut = true;
            process.destroyForcibly();
            try {
                exited = process.waitFor(500L, TimeUnit.MILLISECONDS);
            } catch (InterruptedException exception) {
                interrupted = true;
            }
        }

        join(stdoutThread);
        join(stderrThread);

        int exitCode = !timedOut && exited && !interrupted ? process.exitValue() : -1;
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
        return new Result(exitCode, timedOut, stdout.bytes());
    }

    private static Thread start(String name, Runnable runnable) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void join(Thread thread) {
        try {
            thread.join(STREAM_JOIN_TIMEOUT_MS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Drains one pipe completely while retaining at most the requested prefix.
     */
    private static final class StreamConsumer implements Runnable {
        private final InputStream stream;
        private final int limit;
        private final ByteArrayOutputStream retained = new ByteArrayOutputStream();

        private StreamConsumer(InputStream stream, int limit) {
            this.stream = stream;
            this.limit = limit;
        }

        @Override
        public void run() {
            byte[] buffer = new byte[4096];
            int total = 0;
            try {
                int read;
                while ((read = this.stream.read(buffer)) >= 0) {
                    int remaining = this.limit - total;
                    if (remaining > 0) {
                        int accepted = Math.min(read, remaining);
                        this.retained.write(buffer, 0, accepted);
                        total += accepted;
                    }
                }
            } catch (IOException ignored) {
                // Closing the child closes its pipes as well.
            } finally {
                IoUtils.closeQuietly(this.stream);
            }
        }

        private byte[] bytes() {
            return this.retained.toByteArray();
        }
    }
}
