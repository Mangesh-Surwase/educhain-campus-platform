package com.educhain.common.security.annotation;

import com.educhain.common.security.model.PortalType;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enforces that the authenticated JWT carries one of the allowed {@code aud} portal claims.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePortal {
    PortalType[] value();
}
