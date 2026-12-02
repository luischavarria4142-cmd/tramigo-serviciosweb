package com.tramigo.service;

import com.tramigo.model.Persona;
import com.tramigo.model.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cliente HTTP hacia usuarios-service vía API Gateway.
 */
@Service
public class UsuariosApiService {

    private final RestClient restClient;

    public UsuariosApiService(@Value("${tramigo.api.base-url:http://localhost:8090}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public Optional<Usuario> autenticar(String correo, String contrasena) {
        Map<String, String> payload = Map.of(
                "correo", correo == null ? "" : correo.trim(),
                "contrasena", contrasena == null ? "" : contrasena
        );
        try {
            AuthResponse response = restClient.post()
                    .uri("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(AuthResponse.class);
            if (response != null && response.isSuccess() && response.getUsuario() != null) {
                return Optional.of(response.getUsuario());
            }
            return Optional.empty();
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest e) {
            return Optional.empty();
        }
    }

    public boolean existeCorreo(String correo) {
        Map<?, ?> response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/auth/existe-correo")
                        .queryParam("correo", correo == null ? "" : correo.trim())
                        .build())
                .retrieve()
                .body(Map.class);
        return response != null && Boolean.TRUE.equals(response.get("existe"));
    }

    public Usuario registrarUsuario(String nombre, String apellido, String telefono, String correo, String contrasena) {
        Map<String, String> payload = new HashMap<>();
        payload.put("nombre", nombre == null ? "" : nombre.trim());
        payload.put("apellido", apellido == null ? "" : apellido.trim());
        payload.put("telefono", telefono == null ? "" : telefono.trim());
        payload.put("correo", correo == null ? "" : correo.trim());
        payload.put("contrasena", contrasena == null ? "" : contrasena);

        try {
            AuthResponse response = restClient.post()
                    .uri("/api/auth/registro")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(AuthResponse.class);
            if (response == null || response.getUsuario() == null) {
                throw new IllegalStateException("Respuesta vacía del servicio de usuarios.");
            }
            return response.getUsuario();
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "No se pudo registrar el usuario."));
        }
    }

    public Optional<Usuario> buscarPorId(String usuarioId) {
        try {
            Usuario usuario = restClient.get()
                    .uri("/api/usuarios/{id}", usuarioId)
                    .retrieve()
                    .body(Usuario.class);
            return Optional.ofNullable(usuario);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public Usuario actualizarPerfil(String usuarioId, String nombre, String apellido, String telefono, String fotoPerfil) {
        Map<String, String> payload = new HashMap<>();
        payload.put("nombre", nombre == null ? "" : nombre.trim());
        payload.put("apellido", apellido == null ? "" : apellido.trim());
        payload.put("telefono", telefono == null ? "" : telefono.trim());
        if (fotoPerfil != null && !fotoPerfil.isBlank()) {
            payload.put("fotoPerfil", fotoPerfil);
        }

        try {
            AuthResponse response = restClient.put()
                    .uri("/api/usuarios/{id}", usuarioId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(AuthResponse.class);
            return response != null ? response.getUsuario() : null;
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "No se pudo actualizar el perfil."));
        }
    }

    public String subirFotoPerfil(String usuarioId, MultipartFile foto) throws IOException {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("foto", ApiClientSupport.multipartFilePart(foto, "foto.png"));

        try {
            Map<?, ?> response = restClient.post()
                    .uri("/api/usuarios/{id}/foto", usuarioId)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response == null || response.get("fotoPerfil") == null) {
                throw new IllegalStateException("No se recibió el nombre de la foto subida.");
            }
            return String.valueOf(response.get("fotoPerfil"));
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "Formato de imagen no permitido o error al subir."));
        }
    }

    public boolean cambiarPassword(String usuarioId, String oldPassword, String newPassword) {
        Map<String, String> payload = Map.of(
                "oldPassword", oldPassword == null ? "" : oldPassword,
                "newPassword", newPassword == null ? "" : newPassword
        );
        try {
            restClient.put()
                    .uri("/api/usuarios/{id}/password", usuarioId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.BadRequest e) {
            return false;
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new IllegalArgumentException("Usuario no encontrado.");
            }
            throw e;
        }
    }

    public List<Persona> listarPersonas(String q) {
        List<Persona> lista = restClient.get()
                .uri(uriBuilder -> {
                    uriBuilder.path("/api/personas");
                    if (q != null && !q.trim().isEmpty()) {
                        uriBuilder.queryParam("q", q.trim());
                    }
                    return uriBuilder.build();
                })
                .retrieve()
                .body(new ParameterizedTypeReference<List<Persona>>() {});
        return lista == null ? List.of() : lista;
    }

    public Optional<Persona> buscarPersona(Integer id) {
        try {
            Persona persona = restClient.get()
                    .uri("/api/personas/{id}", id)
                    .retrieve()
                    .body(Persona.class);
            return Optional.ofNullable(persona);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public Persona crearPersona(Persona persona) {
        try {
            return restClient.post()
                    .uri("/api/personas")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(persona)
                    .retrieve()
                    .body(Persona.class);
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "No se pudo registrar la persona."));
        }
    }

    public Persona actualizarPersona(Integer id, String nombre, Integer edad) {
        Persona payload = new Persona(id, nombre == null ? "" : nombre.trim(), edad);
        try {
            return restClient.put()
                    .uri("/api/personas/{id}", id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Persona.class);
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "No se pudo actualizar la persona."));
        }
    }

    public void eliminarPersona(Integer id) {
        try {
            restClient.delete()
                    .uri("/api/personas/{id}", id)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
        }
    }

    public ResponseEntity<byte[]> obtenerFotoPerfil(String filename) {
        return restClient.get()
                .uri("/uploads/perfiles/{filename}", filename)
                .retrieve()
                .toEntity(byte[].class);
    }

    private static class AuthResponse {
        private boolean success;
        private String message;
        private Usuario usuario;

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public Usuario getUsuario() {
            return usuario;
        }

        public void setUsuario(Usuario usuario) {
            this.usuario = usuario;
        }
    }
}
