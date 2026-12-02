package com.tramigo.documentos.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Cliente de usuarios-service (descubierto via Eureka) con Retry y Circuit Breaker.
 */
@Component
public class UsuariosClient {

    private final RestClient restClient;
    private final boolean validar;
    private final String internalKey;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public UsuariosClient(@LoadBalanced RestClient.Builder builder,
                          @Value("${tramigo.usuarios.base-url:http://usuarios-service}") String baseUrl,
                          @Value("${tramigo.usuarios.validar:true}") boolean validar,
                          @Value("${tramigo.internal.key:tramigo-internal-secret-2026}") String internalKey,
                          @Value("${tramigo.resilience.cb.failure-rate-threshold:50}") float failureRateThreshold,
                          @Value("${tramigo.resilience.cb.sliding-window-size:10}") int slidingWindowSize,
                          @Value("${tramigo.resilience.cb.minimum-number-of-calls:5}") int minimumNumberOfCalls,
                          @Value("${tramigo.resilience.cb.wait-duration-seconds:15}") long waitDurationSeconds,
                          @Value("${tramigo.resilience.retry.max-attempts:3}") int maxAttempts,
                          @Value("${tramigo.resilience.retry.wait-duration-ms:400}") long retryWaitMs) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.validar = validar;
        this.internalKey = internalKey;

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRateThreshold)
                .slidingWindowSize(slidingWindowSize)
                .minimumNumberOfCalls(minimumNumberOfCalls)
                .waitDurationInOpenState(Duration.ofSeconds(waitDurationSeconds))
                .build();
        this.circuitBreaker = CircuitBreakerRegistry.of(cbConfig).circuitBreaker("usuariosServiceDocs");

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .waitDuration(Duration.ofMillis(retryWaitMs))
                .retryExceptions(UsuariosNoDisponibleException.class)
                .build();
        this.retry = RetryRegistry.of(retryConfig).retry("usuariosServiceDocs");
    }

    /**
     * @return true si el usuario existe; false si usuarios-service responde 404.
     * @throws UsuariosNoDisponibleException si usuarios-service no responde o el circuito está abierto.
     */
    public boolean existeUsuario(String usuarioId) {
        if (!validar) {
            return true;
        }
        Supplier<Boolean> call = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> consultarUsuario(usuarioId)));
        try {
            return call.get();
        } catch (CallNotPermittedException e) {
            throw new UsuariosNoDisponibleException("usuarios-service temporalmente no disponible (Circuit Breaker abierto)");
        } catch (UsuariosNoDisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new UsuariosNoDisponibleException("No se pudo contactar a usuarios-service: " + e.getMessage());
        }
    }

    private boolean consultarUsuario(String usuarioId) {
        try {
            HttpStatusCode status = restClient.get()
                    .uri("/api/usuarios/{id}", usuarioId)
                    .header("X-Internal-Key", internalKey)
                    .exchange((request, response) -> response.getStatusCode());
            if (status.value() == 404) {
                return false;
            }
            if (status.is2xxSuccessful()) {
                return true;
            }
            throw new UsuariosNoDisponibleException("usuarios-service respondió con estado " + status.value());
        } catch (UsuariosNoDisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new UsuariosNoDisponibleException("No se pudo contactar a usuarios-service: " + e.getMessage());
        }
    }

    public static class UsuariosNoDisponibleException extends RuntimeException {
        public UsuariosNoDisponibleException(String message) {
            super(message);
        }
    }
}
