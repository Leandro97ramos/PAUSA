package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import com.pausa.api.shared.infrastructure.security.AuthenticatedUser;
import com.pausa.api.subscriptions.application.service.SubscriptionAccessService;
import com.pausa.api.subscriptions.domain.model.EstadoSuscripcion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * Interceptor transversal que valida vigencia de suscripción, modo solo lectura (RN-SUS-03),
 * headers de período de gracia y anotación @RequiresFeature (RN-SUS-01).
 */
public class SubscriptionGuardInterceptor implements HandlerInterceptor {

    public static final String HEADER_STATUS = "X-Subscription-Status";
    public static final String HEADER_GRACE_DAYS_LEFT = "X-Subscription-Grace-Days-Left";

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final SubscriptionAccessService subscriptionAccessService;

    public SubscriptionGuardInterceptor(SubscriptionAccessService subscriptionAccessService) {
        this.subscriptionAccessService = subscriptionAccessService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String uri = request.getRequestURI();
        if (isExcludedPath(uri)) {
            return true;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticatedUser user)) {
            return true;
        }

        if ("SUPER_ADMIN".equalsIgnoreCase(user.role())) {
            return true;
        }

        boolean isWriteMethod = WRITE_METHODS.contains(request.getMethod().toUpperCase());
        boolean isSubscriptionSelfServicePath = isSubscriptionSelfServicePath(uri);
        boolean enforceReadOnlyWriteBlock = isWriteMethod && !isSubscriptionSelfServicePath;

        RequiresFeature annotation = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), RequiresFeature.class);
        if (annotation == null) {
            annotation = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), RequiresFeature.class);
        }

        String requiredFeature = annotation != null ? annotation.value() : null;
        String explicitRequiredPlan = annotation != null ? annotation.requiredPlan() : null;

        subscriptionAccessService
                .evaluateGuardForCompany(
                        user.companyId(),
                        enforceReadOnlyWriteBlock,
                        requiredFeature,
                        explicitRequiredPlan
                )
                .ifPresent(evaluation -> {
                    if (evaluation.estadoEfectivo() == EstadoSuscripcion.GRACIA) {
                        response.setHeader(HEADER_STATUS, EstadoSuscripcion.GRACIA.name());
                        response.setHeader(HEADER_GRACE_DAYS_LEFT, String.valueOf(evaluation.diasGraciaRestantes()));
                    }
                });

        return true;
    }

    private boolean isSubscriptionSelfServicePath(String uri) {
        if (uri == null) {
            return false;
        }
        return uri.equals("/api/v1/suscripcion") || uri.startsWith("/api/v1/suscripcion/");
    }

    private boolean isExcludedPath(String uri) {
        if (uri == null) {
            return false;
        }
        return uri.startsWith("/api/v1/auth/")
                || uri.equals("/api/v1/auth")
                || uri.startsWith("/api/v1/super-admin/")
                || uri.equals("/api/v1/super-admin")
                || uri.equals("/api/v1/health")
                || uri.equals("/actuator/health")
                || uri.equals("/error");
    }
}
