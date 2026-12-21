package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal HTTP boundary for Microsoft authentication (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 */
public interface PhiAuthTransport {

    /**
     * @param request bounded request.
     * @return status and body.
     * @throws IOException on connection, TLS, timeout, cancellation or invalid response.
     */
    Response execute(Request request) throws IOException;

    /** Disconnects the currently active request, if any. */
    void cancel();

    /** Immutable HTTP request description. */
    final class Request {

        private final String method;
        private final String url;
        private final String body;
        private final String contentType;
        private final int maxResponseBytes;
        private final Map<String, String> headers;

        /**
         * @param method           GET or POST.
         * @param url              HTTPS endpoint.
         * @param body             body text, or {@code null}.
         * @param contentType      content type, or {@code null}.
         * @param maxResponseBytes response limit.
         * @param headers          additional headers.
         */
        public Request(String method, String url, String body, String contentType,
                       int maxResponseBytes, Map<String, String> headers) {
            this.method = method;
            this.url = url;
            this.body = body;
            this.contentType = contentType;
            this.maxResponseBytes = maxResponseBytes;
            this.headers = Collections.unmodifiableMap(
                    headers != null
                            ? new LinkedHashMap<String, String>(headers)
                            : new LinkedHashMap<String, String>());
        }

        public String getMethod() {
            return this.method;
        }

        public String getUrl() {
            return this.url;
        }

        public String getBody() {
            return this.body;
        }

        public String getContentType() {
            return this.contentType;
        }

        public int getMaxResponseBytes() {
            return this.maxResponseBytes;
        }

        public Map<String, String> getHeaders() {
            return this.headers;
        }
    }

    /** Immutable HTTP response. */
    final class Response {

        private final int status;
        private final String body;

        public Response(int status, String body) {
            this.status = status;
            this.body = body != null ? body : "";
        }

        public int getStatus() {
            return this.status;
        }

        public String getBody() {
            return this.body;
        }
    }

    /** Signal that a response exceeded its configured byte limit. */
    final class OversizedResponseException extends IOException {

        public OversizedResponseException() {
            super("invalid_response");
        }
    }
}
