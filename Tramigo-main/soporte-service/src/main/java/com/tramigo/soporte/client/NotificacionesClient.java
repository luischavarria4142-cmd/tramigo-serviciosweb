package com.tramigo.soporte.client;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Cliente de notificaciones-service (descubierto via Eureka) protegido con Retry y Circuit Breaker.
 * El aviso por correo es "mejor esfuerzo": si falla o el circuito abre, el ticket ya quedó guardado.
 */
@Component
public class NotificacionesClient {

    private final RestClient restClient;
    private final boolean habilitado;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public NotificacionesClient(@LoadBalanced RestClient.Builder builder,
                                @Value("${tramigo.notificaciones.base-url:http://notificaciones-service}") String baseUrl,
                                @Value("${tramigo.notificaciones.habilitado:true}") boolean habilitado,
                                @Value("${tramigo.resilience.cb.failure-rate-threshold:50}") float failureRateThreshold,
                                @Value("${tramigo.resilience.cb.sliding-window-size:10}") int slidingWindowSize,
                                @Value("${tramigo.resilience.cb.minimum-number-of-calls:5}") int minimumNumberOfCalls,
                                @Value("${tramigo.resilience.cb.wait-duration-seconds:15}") long waitDurationSeconds,
                                @Value("${tramigo.resilience.retry.max-attempts:3}") int maxAttempts,
                                @Value("${tramigo.resilience.retry.wait-duration-ms:400}") long retryWaitMs) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.habilitado = habilitado;

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRateThreshold)
                .slidingWindowSize(slidingWindowSize)
                .minimumNumberOfCalls(minimumNumberOfCalls)
                .waitDurationInOpenState(Duration.ofSeconds(waitDurationSeconds))
                .build();
        this.circuitBreaker = CircuitBreakerRegistry.of(cbConfig).circuitBreaker("notificacionesService");

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .waitDuration(Duration.ofMillis(retryWaitMs))
                .build();
        this.retry = RetryRegistry.of(retryConfig).retry("notificacionesService");
    }

    /** @return true si notificaciones-service aceptó la solicitud. */
    public boolean notificarContacto(String nombre, String correo, String asunto, String mensaje) {
        if (!habilitado) {
            return false;
        }
        Supplier<Boolean> call = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
                    restClient.post()
                            .uri("/api/notificaciones/contacto")
                            .body(Map.of(
                                    "nombre", nombre,
                                    "correo", correo,
                                    "asunto", asunto,
                                    "mensaje", mensaje))
                            .retrieve()
                            .toBodilessEntity();
                    return true;
                }));
        try {
            return call.get();
        } catch (Exception e) {
            System.err.println("Fallback notificaciones-service (" + circuitBreaker.getState() + "): " + e.getMessage());
            return false;
        }
    }
}
