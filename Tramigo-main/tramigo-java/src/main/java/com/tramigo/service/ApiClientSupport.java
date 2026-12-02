package com.tramigo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Utilidades compartidas para los clientes RestClient hacia el API Gateway.
 */
final class ApiClientSupport {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private ApiClientSupport() {
    }

    static String extractErrorMessage(HttpStatusCodeException ex, String fallback) {
        String body = ex.getResponseBodyAsString();
        if (body != null && !body.isBlank()) {
            try {
                JsonNode node = OBJECT_MAPPER.readTree(body);
                if (node.hasNonNull("message") && !node.get("message").asText().isBlank()) {
                    return node.get("message").asText();
                }
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }

    static HttpEntity<ByteArrayResource> multipartFilePart(MultipartFile file, String fallbackFilename) throws IOException {
        String original = file.getOriginalFilename();
        String filename = (original == null || original.isBlank()) ? fallbackFilename : original;

        ByteArrayResource resource = new ByteArrayResource(file.getBytes()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };

        HttpHeaders headers = new HttpHeaders();
        if (file.getContentType() != null && !file.getContentType().isBlank()) {
            headers.setContentType(MediaType.parseMediaType(file.getContentType()));
        } else {
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        }
        return new HttpEntity<>(resource, headers);
    }
}
