package com.tramigo.controller;

import com.tramigo.service.UsuariosApiService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Reenvía las imágenes de perfil almacenadas en usuarios-service.
 */
@Controller
public class UploadsController {

    private final UsuariosApiService usuariosApiService;

    public UploadsController(UsuariosApiService usuariosApiService) {
        this.usuariosApiService = usuariosApiService;
    }

    @GetMapping("/uploads/perfiles/{filename}")
    public ResponseEntity<byte[]> obtenerFotoPerfil(@PathVariable("filename") String filename) {
        try {
            ResponseEntity<byte[]> upstream = usuariosApiService.obtenerFotoPerfil(filename);
            HttpHeaders headers = new HttpHeaders();
            MediaType contentType = upstream.getHeaders().getContentType();
            headers.setContentType(contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM);
            return new ResponseEntity<>(upstream.getBody(), headers, HttpStatus.OK);
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        }
    }
}
