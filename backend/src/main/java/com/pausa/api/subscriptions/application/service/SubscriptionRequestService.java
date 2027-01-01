package com.pausa.api.subscriptions.application.service;

import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.subscriptions.domain.exception.SubscriptionValidationException;
import com.pausa.api.subscriptions.domain.model.EstadoSolicitudSuscripcion;
import com.pausa.api.subscriptions.domain.model.Plan;
import com.pausa.api.subscriptions.domain.model.Suscripcion;
import com.pausa.api.subscriptions.domain.model.SuscripcionSolicitud;
import com.pausa.api.subscriptions.domain.model.TipoSolicitudSuscripcion;
import com.pausa.api.subscriptions.domain.port.in.ManageSubscriptionRequestsUseCase;
import com.pausa.api.subscriptions.domain.port.out.PlanRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRepositoryPort;
import com.pausa.api.subscriptions.domain.port.out.SubscriptionRequestRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class SubscriptionRequestService implements ManageSubscriptionRequestsUseCase {

    private static final int DEFAULT_RENEW_DAYS = 30;
    private static final int MIN_RENEW_DAYS = 1;
    private static final int MAX_RENEW_DAYS = 730;
    private static final String PLAN_TRIAL = "TRIAL";

    private final SubscriptionRequestRepositoryPort requestRepositoryPort;
    private final SubscriptionRepositoryPort subscriptionRepositoryPort;
    private final PlanRepositoryPort planRepositoryPort;
    private final CurrentUserPort currentUserPort;

    public SubscriptionRequestService(
            SubscriptionRequestRepositoryPort requestRepositoryPort,
            SubscriptionRepositoryPort subscriptionRepositoryPort,
            PlanRepositoryPort planRepositoryPort,
            CurrentUserPort currentUserPort
    ) {
        this.requestRepositoryPort = requestRepositoryPort;
        this.subscriptionRepositoryPort = subscriptionRepositoryPort;
        this.planRepositoryPort = planRepositoryPort;
        this.currentUserPort = currentUserPort;
    }

    @Override
    public List<ContractablePlanView> listContractablePlans() {
        return planRepositoryPort.findAllActivePlans().stream()
                .filter(plan -> !PLAN_TRIAL.equalsIgnoreCase(plan.codigo()))
                .map(plan -> new ContractablePlanView(
                        plan.codigo(),
                        plan.nombre(),
                        plan.descripcion(),
                        plan.precioMensual(),
                        plan.features()
                ))
                .toList();
    }

    @Override
    public List<SuscripcionSolicitud> listCurrentCompanyRequests() {
        Long companyId = currentUserPort.getCurrentCompanyId();
        return requestRepositoryPort.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    @Override
    @Transactional
    public SuscripcionSolicitud createRequest(CreateSubscriptionRequestCommand command) {
        if (command == null) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_REQUEST",
                    "Los datos de la solicitud son obligatorios"
            );
        }

        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        TipoSolicitudSuscripcion tipo = parseTipo(command.tipo());

        Suscripcion suscripcion = subscriptionRepositoryPort.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SUBSCRIPTION_NOT_FOUND",
                        "No existe una suscripción registrada para esta sucursal"
                ));

        String planSolicitadoCodigo = null;
        Integer diasSolicitados = null;
        String referenciaPago = trimToNull(command.referenciaPago());
        String motivo = trimToNull(command.motivo());

        switch (tipo) {
            case COMPRA_CAMBIO_PLAN -> {
                String requestedPlan = trimToNull(command.planSolicitadoCodigo());
                if (requestedPlan == null) {
                    throw new SubscriptionValidationException(
                            "SUB_PLAN_REQUIRED",
                            "El código del plan solicitado es obligatorio"
                    );
                }
                if (PLAN_TRIAL.equalsIgnoreCase(requestedPlan)) {
                    throw new SubscriptionValidationException(
                            "SUB_INVALID_PLAN",
                            "No se puede contratar o cambiar al plan TRIAL"
                    );
                }
                Plan targetPlan = planRepositoryPort.findPlanByCodigo(requestedPlan)
                        .filter(Plan::activo)
                        .orElseThrow(() -> new SubscriptionValidationException(
                                "SUB_INVALID_PLAN",
                                "El plan '" + requestedPlan + "' no existe o no está activo"
                        ));
                planSolicitadoCodigo = targetPlan.codigo();
                if (command.diasSolicitados() != null) {
                    validateDays(command.diasSolicitados());
                    diasSolicitados = command.diasSolicitados();
                }
            }
            case RENOVACION -> {
                if (referenciaPago == null) {
                    throw new SubscriptionValidationException(
                            "SUB_PAYMENT_REF_REQUIRED",
                            "La referencia de pago es obligatoria para solicitar una renovación"
                    );
                }
                int dias = command.diasSolicitados() != null ? command.diasSolicitados() : DEFAULT_RENEW_DAYS;
                validateDays(dias);
                diasSolicitados = dias;
            }
            case BAJA -> {
                if (motivo == null) {
                    throw new SubscriptionValidationException(
                            "SUB_MOTIVO_REQUIRED",
                            "El motivo es obligatorio para solicitar la baja"
                    );
                }
            }
            case REEMBOLSO -> {
                if (motivo == null) {
                    throw new SubscriptionValidationException(
                            "SUB_MOTIVO_REQUIRED",
                            "El motivo es obligatorio para solicitar un reembolso"
                    );
                }
                if (referenciaPago == null) {
                    throw new SubscriptionValidationException(
                            "SUB_PAYMENT_REF_REQUIRED",
                            "La referencia de pago es obligatoria para solicitar un reembolso"
                    );
                }
            }
        }

        if (requestRepositoryPort.existsPendingByCompanyIdAndTipo(companyId, tipo)) {
            throw new ConflictException(
                    "REQUEST_ALREADY_PENDING",
                    "Ya existe una solicitud pendiente de tipo " + tipo.name() + " para esta sucursal"
            );
        }

        Instant now = Instant.now();
        return requestRepositoryPort.save(new SuscripcionSolicitud(
                null,
                companyId,
                suscripcion.id(),
                tipo,
                EstadoSolicitudSuscripcion.PENDIENTE,
                planSolicitadoCodigo,
                diasSolicitados,
                referenciaPago,
                motivo,
                null,
                userId,
                null,
                null,
                now,
                now
        ));
    }

    @Override
    @Transactional
    public SuscripcionSolicitud cancelRequest(Long requestId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        SuscripcionSolicitud existing = requestRepositoryPort.findByIdAndCompanyId(requestId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SUB_REQUEST_NOT_FOUND",
                        "Solicitud no encontrada en esta sucursal"
                ));

        if (existing.estado() != EstadoSolicitudSuscripcion.PENDIENTE) {
            throw new ConflictException(
                    "REQUEST_ALREADY_RESOLVED",
                    "Solo se pueden cancelar solicitudes en estado PENDIENTE"
            );
        }

        Instant now = Instant.now();
        return requestRepositoryPort.save(new SuscripcionSolicitud(
                existing.id(),
                existing.companyId(),
                existing.suscripcionId(),
                existing.tipo(),
                EstadoSolicitudSuscripcion.CANCELADA,
                existing.planSolicitadoCodigo(),
                existing.diasSolicitados(),
                existing.referenciaPago(),
                existing.motivo(),
                existing.respuestaAdmin(),
                existing.solicitadoPorUserId(),
                existing.resueltoPorUserId(),
                existing.resueltoAt(),
                existing.createdAt(),
                now
        ));
    }

    private static TipoSolicitudSuscripcion parseTipo(String raw) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_REQUEST_TYPE",
                    "El tipo de solicitud es obligatorio"
            );
        }
        try {
            return TipoSolicitudSuscripcion.valueOf(trimmed.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_REQUEST_TYPE",
                    "Tipo de solicitud inválido '" + trimmed
                            + "'. Valores permitidos: COMPRA_CAMBIO_PLAN, RENOVACION, BAJA, REEMBOLSO"
            );
        }
    }

    private static void validateDays(int dias) {
        if (dias < MIN_RENEW_DAYS || dias > MAX_RENEW_DAYS) {
            throw new SubscriptionValidationException(
                    "SUB_INVALID_RENEW_DAYS",
                    "La cantidad de días solicitados debe estar entre 1 y 730"
            );
        }
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
