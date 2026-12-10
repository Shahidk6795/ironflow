package com.ironflow.api.security;

public final class TenantContext {

    private static final ThreadLocal<Long> CURRENT_GYM_ID = new ThreadLocal<>();

    private TenantContext() {}

    public static void setGymId(Long gymId) {
        CURRENT_GYM_ID.set(gymId);
    }

    public static Long getGymId() {
        return CURRENT_GYM_ID.get();
    }

    public static void clear() {
        CURRENT_GYM_ID.remove();
    }
}
