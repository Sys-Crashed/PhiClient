package org.dpdns.syscrashed.phiclient.management.account.microsoft;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.utils.IoUtils;

/**
 * Bounded {@link HttpURLConnection} implementation for authentication (package
 * {@code org.dpdns.syscrashed.phiclient.management.account.microsoft}).
 *
 * <p>It follows the current JVM proxy settings, disables redirects and caches, rejects every
 * non-HTTPS/allowlisted host, and bounds response reads without relying on Content-Length.</p>
 */
public final class PhiHttpAuthTransport implements PhiAuthTransport {

    private volatile HttpURLConnection active;

    @Override
    public Response execute(Request request) throws IOException {
        URL url = validate(request);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        this.active = connection;
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(PhiMicrosoftAuthConfig.CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(PhiMicrosoftAuthConfig.READ_TIMEOUT_MS);
            connection.setRequestMethod(request.getMethod());
            connection.setRequestProperty("User-Agent",
                    PhiMicrosoftAuthConfig.USER_AGENT);
            connection.setRequestProperty("Accept", "application/json");
            if (request.getContentType() != null) {
                connection.setRequestProperty("Content-Type", request.getContentType());
            }
            for (Map.Entry<String, String> header : request.getHeaders().entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }

            if (request.getBody() != null) {
                byte[] body = request.getBody().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(body.length);
                OutputStream output = connection.getOutputStream();
                try {
                    output.write(body);
                } finally {
                    output.close();
                }
            }

            int status = connection.getResponseCode();
            InputStream input = status >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            String responseBody = readBounded(input, request.getMaxResponseBytes());
            return new Response(status, responseBody);
        } finally {
            this.active = null;
            connection.disconnect();
        }
    }

    @Override
    public void cancel() {
        HttpURLConnection connection = this.active;
        if (connection != null) {
            connection.disconnect();
        }
    }

    private static URL validate(Request request) throws IOException {
        if (request == null || request.getMethod() == null || request.getUrl() == null) {
            throw new PhiAuthTransport.OversizedResponseException();
        }
        URL url = new URL(request.getUrl());
        String host = url.getHost() != null
                ? url.getHost().toLowerCase(Locale.ROOT) : "";
        if (!"https".equalsIgnoreCase(url.getProtocol())
                || (url.getPort() != -1 && url.getPort() != 443)
                || !PhiMicrosoftAuthConfig.ALLOWED_HOSTS.contains(host)
                || url.getUserInfo() != null) {
            throw new IOException("invalid_endpoint");
        }
        return url;
    }

    private static String readBounded(InputStream input, int limit) throws IOException {
        if (input == null) {
            return "";
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream(1024);
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read == 0) {
                    continue;
                }
                total += read;
                if (total > limit) {
                    throw new PhiAuthTransport.OversizedResponseException();
                }
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            IoUtils.closeQuietly(input);
        }
    }
}
