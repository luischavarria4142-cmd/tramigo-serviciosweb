package com.tramigo.seguimiento;

import com.tramigo.seguimiento.client.TramitesClient;
import com.tramigo.seguimiento.client.UsuariosClient;
import com.tramigo.seguimiento.dto.CrearSolicitudRequest;
import com.tramigo.seguimiento.model.Solicitud;
import com.tramigo.seguimiento.service.SeguimientoService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class SeguimientoServiceApplicationTests {

    @Autowired
    private SeguimientoService service;

    @MockitoBean
    private UsuariosClient usuariosClient;

    @MockitoBean
    private TramitesClient tramitesClient;

    @Test
    void creaSolicitudConUuidYValidaUsuarioYTramite() {
        String uuid = UUID.randomUUID().toString();
        Mockito.when(usuariosClient.existeUsuario(uuid)).thenReturn(true);
        Mockito.when(tramitesClient.obtenerTramite(1))
                .thenReturn(Optional.of(new TramitesClient.TramiteResumen(1, "ine", "Credencial para Votar (INE)")));

        Solicitud creada = service.crear(new CrearSolicitudRequest(uuid, 1, "Renovación INE", "Cita programada"));
        assertNotNull(creada.getId());
        assertEquals(uuid, creada.getUsuarioId());
        assertEquals(1, creada.getTramiteId());
        assertEquals("Credencial para Votar (INE)", creada.getTramiteNombre());
        assertEquals("RECIBIDA", creada.getEstado());
    }

    @Test
    void rechazaUsuarioOTramiteInexistente() {
        String uuid = UUID.randomUUID().toString();
        Mockito.when(usuariosClient.existeUsuario(uuid)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> service.crear(new CrearSolicitudRequest(uuid, 1, "Prueba", "Desc")));

        Mockito.when(usuariosClient.existeUsuario(uuid)).thenReturn(true);
        Mockito.when(tramitesClient.obtenerTramite(999)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.crear(new CrearSolicitudRequest(uuid, 999, "Prueba", "Desc")));
    }
}
