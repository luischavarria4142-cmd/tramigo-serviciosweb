package com.tramigo.seguimiento.service;

import com.tramigo.seguimiento.client.TramitesClient;
import com.tramigo.seguimiento.client.UsuariosClient;
import com.tramigo.seguimiento.dto.ActualizarEstadoRequest;
import com.tramigo.seguimiento.dto.CrearSolicitudRequest;
import com.tramigo.seguimiento.model.Solicitud;
import com.tramigo.seguimiento.repository.SolicitudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class SeguimientoService {
    private static final Set<String> ESTADOS = Set.of(
            "RECIBIDA", "EN_REVISION", "EN_PROCESO", "PENDIENTE_DOCUMENTOS",
            "APROBADA", "RECHAZADA", "FINALIZADA", "CANCELADA"
    );

    private final SolicitudRepository repository;
    private final UsuariosClient usuariosClient;
    private final TramitesClient tramitesClient;

    public SeguimientoService(SolicitudRepository repository,
                              UsuariosClient usuariosClient,
                              TramitesClient tramitesClient) {
        this.repository = repository;
        this.usuariosClient = usuariosClient;
        this.tramitesClient = tramitesClient;
    }

    @Transactional
    public Solicitud crear(CrearSolicitudRequest request) {
        if (request.usuarioId() == null || request.usuarioId().isBlank()) {
            throw new IllegalArgumentException("usuarioId (UUID) es obligatorio");
        }
        String usuarioId = request.usuarioId().trim();

        if (request.tramiteId() == null || request.tramiteId() <= 0) {
            throw new IllegalArgumentException("tramiteId debe ser un identificador válido");
        }
        if (request.titulo() == null || request.titulo().isBlank()) {
            throw new IllegalArgumentException("titulo es obligatorio");
        }

        if (!usuariosClient.existeUsuario(usuarioId)) {
            throw new IllegalArgumentException("Usuario no encontrado: " + usuarioId);
        }

        TramitesClient.TramiteResumen tramite = tramitesClient.obtenerTramite(request.tramiteId())
                .orElseThrow(() -> new IllegalArgumentException("Trámite no encontrado: " + request.tramiteId()));

        Solicitud s = new Solicitud();
        s.setUsuarioId(usuarioId);
        s.setTramiteId(request.tramiteId());
        s.setTramiteNombre(tramite.nombre());
        s.setTitulo(request.titulo().trim());
        s.setDescripcion(request.descripcion());
        s.setEstado("RECIBIDA");
        s.agregarEvento("RECIBIDA", "Solicitud registrada");
        return repository.save(s);
    }

    public List<Solicitud> listar(String usuarioId) {
        if (usuarioId == null || usuarioId.isBlank()) {
            return repository.findAllByOrderByFechaCreacionDesc();
        }
        return repository.findByUsuarioIdOrderByFechaCreacionDesc(usuarioId.trim());
    }

    public Solicitud obtener(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Solicitud no encontrada: " + id));
    }

    @Transactional
    public Solicitud actualizarEstado(Long id, ActualizarEstadoRequest request) {
        Solicitud s = obtener(id);
        if (request.estado() == null || request.estado().isBlank()) {
            throw new IllegalArgumentException("estado es obligatorio");
        }
        String nuevo = request.estado().trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (!ESTADOS.contains(nuevo)) {
            throw new IllegalArgumentException("Estado no válido. Usa: " + String.join(", ", ESTADOS));
        }
        s.setEstado(nuevo);
        s.agregarEvento(nuevo, request.comentario());
        return repository.save(s);
    }
}
