package com.lol.beapi.lolbeapi.common.util;

import java.util.UUID;

public class RequestContextHolder {

    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    private RequestContextHolder() {
    }

    public static void setRequestId(String requestId) {
        REQUEST_ID.set(requestId);
    }

    public static String getRequestId() {
        String requestId = REQUEST_ID.get();

        if (requestId == null) {
            requestId = generateRequestId();
            REQUEST_ID.set(requestId);
        }

        return requestId;
    }

    public static void clear() {
        REQUEST_ID.remove();
    }

    private static String generateRequestId() {
        return UUID.randomUUID().toString();
    }
}
