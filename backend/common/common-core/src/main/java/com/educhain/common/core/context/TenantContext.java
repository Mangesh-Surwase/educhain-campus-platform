package com.educhain.common.core.context;

/**
 * Thread-local holder for the active university tenant ID (defaults to {@code 1L} for single-college v1.0).
 */
public final class TenantContext {

    public static final long DEFAULT_TENANT_ID = 1L;
    private static final ThreadLocal<Long> CURRENT = ThreadLocal.withInitial(() -> DEFAULT_TENANT_ID);

    private TenantContext() {
    }

    public static void setTenantId(Long tenantId) {
        CURRENT.set(tenantId != null ? tenantId : DEFAULT_TENANT_ID);
    }

    public static Long getTenantId() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
