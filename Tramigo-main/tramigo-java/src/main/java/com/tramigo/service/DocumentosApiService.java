package com.tramigo.service;

import com.tramigo.model.Documento;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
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
import java.util.List;

/**
 * Cliente HTTP hacia documentos-service vía API Gateway.
 */
@Service
public class DocumentosApiService {

    private final RestClient restClient;

    public DocumentosApiService(@Value("${tramigo.api.base-url:http://localhost:8090}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public List<Documento> listarPorUsuario(String usuarioId) {
        List<Documento> docs = restClient.get()
                .uri("/api/documentos/usuario/{usuarioId}", usuarioId)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Documento>>() {});
        return docs == null ? List.of() : docs;
    }

    public Documento subirDocumento(String usuarioId, MultipartFile archivo, String nombre) throws IOException {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("usuarioId", usuarioId);
        body.add("archivo", ApiClientSupport.multipartFilePart(archivo, "documento"));
        if (nombre != null && !nombre.trim().isEmpty()) {
            body.add("nombre", nombre.trim());
        }

        try {
            SubidaResponse response = restClient.post()
                    .uri("/api/documentos")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(SubidaResponse.class);
            return response != null ? response.getDocumento() : null;
        } catch (HttpStatusCodeException e) {
            throw new IllegalArgumentException(
                    ApiClientSupport.extractErrorMessage(e, "No se pudo subir el documento."));
        }
    }

    public ResponseEntity<byte[]> descargarArchivo(Integer docId, String usuarioId) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/documentos/{id}/archivo")
                        .queryParam("usuarioId", usuarioId)
                        .build(docId))
                .retrieve()
                .toEntity(byte[].class);
    }

    public boolean eliminarDocumento(Integer docId, String usuarioId) {
        try {
            restClient.delete()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/documentos/{id}")
                            .queryParam("usuarioId", usuarioId)
                            .build(docId))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return false;
        }
    }

    private static class SubidaResponse {
        private boolean success;
        private String message;
        private Documento documento;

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

        public Documento getDocumento() {
            return documento;
        }

        public void setDocumento(Documento documento) {
            this.documento = documento;
        }
    }
}
