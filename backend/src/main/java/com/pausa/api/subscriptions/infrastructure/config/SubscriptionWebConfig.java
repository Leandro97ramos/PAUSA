package com.pausa.api.subscriptions.infrastructure.config;

import com.pausa.api.subscriptions.application.service.SubscriptionAccessService;
import com.pausa.api.subscriptions.domain.service.SubscriptionPolicyService;
import com.pausa.api.subscriptions.infrastructure.adapter.in.web.SubscriptionGuardInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SubscriptionWebConfig implements WebMvcConfigurer {

    private final ObjectProvider<SubscriptionAccessService> accessServiceProvider;

    public SubscriptionWebConfig(ObjectProvider<SubscriptionAccessService> accessServiceProvider) {
        this.accessServiceProvider = accessServiceProvider;
    }

    @Bean
    public SubscriptionPolicyService subscriptionPolicyService() {
        return new SubscriptionPolicyService();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        SubscriptionAccessService accessService = accessServiceProvider.getIfAvailable();
        if (accessService != null) {
            registry.addInterceptor(new SubscriptionGuardInterceptor(accessService))
                    .addPathPatterns("/api/v1/**")
                    .excludePathPatterns(
                            "/api/v1/auth/**",
                            "/api/v1/super-admin/**",
                            "/api/v1/health",
                            "/actuator/health"
                    );
        }
    }
}
