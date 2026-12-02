package com.tramigo.seguimiento.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Cliente hacia tramites-service con Retry y Circuit Breaker para validar que el trámite exista.
 */
@Component
public class TramitesClient {

    private final RestClient restClient;
    private final boolean validar;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public TramitesClient(@LoadBalanced RestClient.Builder builder,
                          @Value("${tramigo.tramites.base-url:http://tramites-service}") String baseUrl,
                          @Value("${tramigo.validacion.habilitada:true}") boolean validar,
                          @Value("${tramigo.resilience.cb.failure-rate-threshold:50}") float failureRateThreshold,
                          @Value("${tramigo.resilience.cb.sliding-window-size:10}") int slidingWindowSize,
                          @Value("${tramigo.resilience.cb.minimum-number-of-calls:5}") int minimumNumberOfCalls,
                          @Value("${tramigo.resilience.cb.wait-duration-seconds:15}") long waitDurationSeconds,
                          @Value("${tramigo.resilience.retry.max-attempts:3}") int maxAttempts,
                          @Value("${tramigo.resilience.retry.wait-duration-ms:400}") long retryWaitMs) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.validar = validar;

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRateThreshold)
                .slidingWindowSize(slidingWindowSize)
                .minimumNumberOfCalls(minimumNumberOfCalls)
                .waitDurationInOpenState(Duration.ofSeconds(waitDurationSeconds))
                .build();
        this.circuitBreaker = CircuitBreakerRegistry.of(cbConfig).circuitBreaker("tramitesServiceSeguimiento");

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .waitDuration(Duration.ofMillis(retryWaitMs))
                .retryExceptions(ServicioDependienteNoDisponibleException.class)
                .build();
        this.retry = RetryRegistry.of(retryConfig).retry("tramitesServiceSeguimiento");
    }

    public Optional<TramiteResumen> obtenerTramite(Integer tramiteId) {
        if (!validar) {
            return Optional.of(new TramiteResumen(tramiteId, null, null));
        }
        Supplier<Optional<TramiteResumen>> call = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> consultar(tramiteId)));
        try {
            return call.get();
        } catch (CallNotPermittedException e) {
            throw new ServicioDependienteNoDisponibleException(
                    "tramites-service temporalmente no disponible (Circuit Breaker abierto)");
        } catch (ServicioDependienteNoDisponibleException e) {
            throw e;
        } catch (Exception e) {
            throw new ServicioDependienteNoDisponibleException(
                    "No se pudo contactar a tramites-service: " + e.getMessage());
        }
    }

    private Optional<TramiteResumen> consultar(Integer tramiteId) {
        try {
            TramiteResumen resumen = restClient.get()
                    .uri("/api/tramites/id/{id}", tramiteId)
                    .retrieve()
                    .body(TramiteResumen.class);
            return Optional.ofNullable(resumen);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (Exception e) {
            throw new ServicioDependienteNoDisponibleException(
                    "No se pudo contactar a tramites-service: " + e.getMessage());
        }
    }

    public record TramiteResumen(Integer tramiteId, String slug, String nombre) {}
}
