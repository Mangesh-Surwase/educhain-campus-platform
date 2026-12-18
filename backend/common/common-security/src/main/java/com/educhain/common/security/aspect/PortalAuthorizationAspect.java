package com.educhain.common.security.aspect;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;

/**
 * Enforces {@link RequirePortal} annotations on controllers and services, returning {@code WRONG_PORTAL} on mismatch.
 */
@Aspect
public class PortalAuthorizationAspect {

    @Before("@within(com.educhain.common.security.annotation.RequirePortal) || "
            + "@annotation(com.educhain.common.security.annotation.RequirePortal)")
    public void enforcePortal(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        RequirePortal annotation = AnnotationUtils.findAnnotation(signature.getMethod(), RequirePortal.class);
        if (annotation == null) {
            annotation = AnnotationUtils.findAnnotation(joinPoint.getTarget().getClass(), RequirePortal.class);
        }
        if (annotation == null) {
            return;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CurrentUser user)) {
            throw BusinessException.unauthorized("Authentication required");
        }

        PortalType[] allowed = annotation.value();
        boolean matches = Arrays.stream(allowed).anyMatch(user::isPortal);
        if (!matches) {
            throw BusinessException.wrongPortal(
                    "Token portal '" + user.portal() + "' is not permitted for this endpoint");
        }
    }
}
