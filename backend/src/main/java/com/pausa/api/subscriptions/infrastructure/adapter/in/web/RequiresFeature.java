package com.pausa.api.subscriptions.infrastructure.adapter.in.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declara que un controlador o endpoint requiere un feature flag activo en la suscripción de la sucursal.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresFeature {

    String value();

    String requiredPlan() default "";
}
