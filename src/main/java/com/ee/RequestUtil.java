package com.ee;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Reads a raw HTTP/1.1 request off a socket and checks whether it's one of
 * the "failure" requests injected by {@code scripts/failure.lua}. Shared by
 * {@link ThreadTest}, {@link VirtualTest} and {@link ConnectionActor} so all
 * three concurrency models agree on what counts as a failure.
 */
public final class RequestUtil {
    private RequestUtil() {
    }

    /** Reads the request line, headers, and (if present) the body. */
    public static String readRequest(Socket socket) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder request = new StringBuilder();
        int contentLength = 0;

        String line;
        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            request.append(line).append('\n');
            if (line.toLowerCase().startsWith("content-length:")) {
                contentLength = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim());
            }
        }

        if (contentLength > 0) {
            char[] body = new char[contentLength];
            int read = reader.read(body, 0, contentLength);
            if (read > 0) {
                request.append(body, 0, read);
            }
        }

        return request.toString();
    }

    /**
     * A request is a "failure" request if the wrk2 script tagged it with an
     * {@code X-Fault: failure} header, or its body is literally "failure".
     */
    public static boolean isFailureRequest(String rawRequest) {
        if (rawRequest == null) {
            return false;
        }
        for (String line : rawRequest.split("\n")) {
            String trimmed = line.trim().toLowerCase();
            if (trimmed.startsWith("x-fault:") && trimmed.contains("failure")) {
                return true;
            }
        }
        return rawRequest.trim().equalsIgnoreCase("failure");
    }
}
