package org.dpdns.syscrashed.phiclient.logger;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Unified logging facade for PhiClient (package {@code org.dpdns.syscrashed.phiclient.logger}).
 *
 * <p>Before {@link #bindToGameLog()} is called the facade writes directly to the standard
 * output/error streams, so standalone checks do not initialize Minecraft's log configuration.
 * Inside the game {@link #bindToGameLog()} switches the facade to Minecraft's Log4j logger so
 * messages and stack traces are recorded in {@code logs/latest.log} as well as the console.</p>
 *
 * <p>Provided methods:</p>
 * <ul>
 *   <li>{@link #bindToGameLog()} - routes subsequent messages through Minecraft's Log4j logger.</li>
 *   <li>{@link #info(String)} - logs an informational message.</li>
 *   <li>{@link #warn(String)} - logs a warning.</li>
 *   <li>{@link #error(String)} - logs an error.</li>
 *   <li>{@link #error(String, Throwable)} - logs an error together with a stack trace.</li>
 * </ul>
 */
public final class PhiLogger {

    private static final String PREFIX = "[PhiClient] ";
    private static volatile Logger gameLogger;

    private PhiLogger() {
    }

    /**
     * Binds this facade to Minecraft's configured Log4j logger so later messages also reach
     * {@code logs/latest.log}. Safe to call multiple times; if Log4j is unavailable the standard
     * streams remain in use.
     */
    public static void bindToGameLog() {
        if (gameLogger != null) {
            return;
        }
        try {
            gameLogger = LogManager.getLogger("PhiClient");
        } catch (Throwable ignored) {
            // Keep the standard stream fallback when Log4j is unavailable.
        }
    }

    /**
     * Logs an informational message.
     *
     * @param message the message to log; prefixed with {@code [PhiClient]}.
     */
    public static void info(String message) {
        Logger logger = gameLogger;
        if (logger != null) {
            logger.info(PREFIX + message);
        } else {
            System.out.println(PREFIX + message);
        }
    }

    /**
     * Logs a warning message.
     *
     * @param message the message to log; prefixed with {@code [PhiClient]}.
     */
    public static void warn(String message) {
        Logger logger = gameLogger;
        if (logger != null) {
            logger.warn(PREFIX + message);
        } else {
            System.out.println(PREFIX + "[WARN] " + message);
        }
    }

    /**
     * Logs an error message.
     *
     * @param message the message to log; prefixed with {@code [PhiClient]}.
     */
    public static void error(String message) {
        Logger logger = gameLogger;
        if (logger != null) {
            logger.error(PREFIX + message);
        } else {
            System.err.println(PREFIX + "[ERROR] " + message);
        }
    }

    /**
     * Logs an error message together with an exception stack trace.
     *
     * @param message   the message describing the error; prefixed with {@code [PhiClient]}.
     * @param throwable the exception/error whose stack trace should be logged; may be {@code null}.
     */
    public static void error(String message, Throwable throwable) {
        Logger logger = gameLogger;
        if (logger != null) {
            logger.error(PREFIX + message, throwable);
        } else {
            System.err.println(PREFIX + "[ERROR] " + message);
            if (throwable != null) {
                throwable.printStackTrace(System.err);
            }
        }
    }
}
