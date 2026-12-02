package com.tramigo.seguimiento.controller;

import com.tramigo.seguimiento.client.ServicioDependienteNoDisponibleException;
import com.tramigo.seguimiento.config.JwtAuthFilter;
import com.tramigo.seguimiento.dto.ActualizarEstadoRequest;
import com.tramigo.seguimiento.dto.CrearSolicitudRequest;
import com.tramigo.seguimiento.model.Solicitud;
import com.tramigo.seguimiento.service.SeguimientoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seguimiento")
public class SeguimientoRestController {
    private final SeguimientoService service;

    public SeguimientoRestController(SeguimientoService service) {
        this.service = service;
    }

    @PostMapping("/solicitudes")
    public ResponseEntity<?> crear(@RequestBody CrearSolicitudRequest request, HttpServletRequest httpRequest) {
        String authUserId = (String) httpRequest.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        String authRole = (String) httpRequest.getAttribute(JwtAuthFilter.ATTR_USER_ROLE);
        if (authUserId != null && !"ADMIN".equalsIgnoreCase(authRole)) {
            if (request.usuarioId() != null && !request.usuarioId().isBlank()
                    && !request.usuarioId().trim().equals(authUserId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("success", false, "message", "No puedes crear solicitudes para otro usuario"));
            }
            if (request.usuarioId() == null || request.usuarioId().isBlank()) {
                request = new CrearSolicitudRequest(authUserId, request.tramiteId(), request.titulo(), request.descripcion());
            }
        }

        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(request));
        } catch (ServicioDependienteNoDisponibleException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/solicitudes")
    public List<Solicitud> listar(@RequestParam(required = false) String usuarioId) {
        return service.listar(usuarioId);
    }

    @GetMapping("/solicitudes/{id}")
    public ResponseEntity<?> obtener(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            Solicitud s = service.obtener(id);
            if (!puedeAcceder(s, httpRequest)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("success", false, "message", "No tienes permiso para ver esta solicitud"));
            }
            return ResponseEntity.ok(s);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PutMapping("/solicitudes/{id}/estado")
    public ResponseEntity<?> actualizarEstado(@PathVariable Long id, @RequestBody ActualizarEstadoRequest request) {
        try {
            return ResponseEntity.ok(service.actualizarEstado(id, request));
        } catch (IllegalArgumentException e) {
            HttpStatus status = e.getMessage().startsWith("Solicitud no encontrada")
                    ? HttpStatus.NOT_FOUND
                    : HttpStatus.BAD_REQUEST;
            return ResponseEntity.status(status).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/solicitudes/{id}/historial")
    public ResponseEntity<?> historial(@PathVariable Long id, HttpServletRequest httpRequest) {
        try {
            Solicitud s = service.obtener(id);
            if (!puedeAcceder(s, httpRequest)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("success", false, "message", "No tienes permiso para ver este historial"));
            }
            return ResponseEntity.ok(s.getHistorial());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private boolean puedeAcceder(Solicitud s, HttpServletRequest request) {
        String authUserId = (String) request.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        String authRole = (String) request.getAttribute(JwtAuthFilter.ATTR_USER_ROLE);
        if (authUserId == null || "ADMIN".equalsIgnoreCase(authRole)) {
            return true;
        }
        return authUserId.equals(s.getUsuarioId());
    }
}
