package com.pausa.api.subscriptions.domain.port.out;

import com.pausa.api.subscriptions.domain.model.Plan;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para acceso y persistencia del catálogo de planes.
 */
public interface PlanRepositoryPort {

    Optional<Plan> findPlanById(Long id);

    Optional<Plan> findPlanByCodigo(String codigo);

    List<Plan> findAllActivePlans();

    List<Plan> findAllPlans();

    Plan savePlan(Plan plan);
}
