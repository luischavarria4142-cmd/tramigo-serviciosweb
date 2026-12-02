package com.tramigo.controller;

import com.tramigo.model.Documento;
import com.tramigo.service.DocumentosApiService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class DocumentoController {

    private final DocumentosApiService documentosApiService;

    public DocumentoController(DocumentosApiService documentosApiService) {
        this.documentosApiService = documentosApiService;
    }

    @GetMapping("/mis_documentos")
    public String misDocumentos(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        String usuarioId = (String) session.getAttribute("usuario_id");
        if (usuarioId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Debes iniciar sesión para acceder a tus documentos.");
            return "redirect:/login";
        }

        try {
            List<Documento> documentos = documentosApiService.listarPorUsuario(usuarioId);
            model.addAttribute("documentos", documentos);
        } catch (RestClientException e) {
            model.addAttribute("documentos", List.of());
            model.addAttribute("errorMessage",
                    "No se pudieron consultar tus documentos. Verifica que los microservicios estén activos.");
        }
        return "documentos";
    }

    @PostMapping("/mis_documentos")
    public String subirDocumento(@RequestParam("archivo_doc") MultipartFile archivo,
                                 @RequestParam(value = "nombre_doc", required = false) String nombreDoc,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        String usuarioId = (String) session.getAttribute("usuario_id");
        if (usuarioId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Debes iniciar sesión para subir documentos.");
            return "redirect:/login";
        }

        if (archivo == null || archivo.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Selecciona un archivo válido.");
            return "redirect:/mis_documentos";
        }

        try {
            documentosApiService.subirDocumento(usuarioId, archivo, nombreDoc);
            redirectAttributes.addFlashAttribute("successMessage", "Documento subido correctamente.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error al guardar documento: " + e.getMessage());
        }

        return "redirect:/mis_documentos";
    }

    @GetMapping("/mis_documentos/{docId}/archivo")
    public ResponseEntity<byte[]> descargarDocumento(@PathVariable("docId") Integer docId,
                                                     @RequestParam(value = "download", defaultValue = "false") boolean download,
                                                     HttpSession session) {
        String usuarioId = (String) session.getAttribute("usuario_id");
        if (usuarioId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            ResponseEntity<byte[]> upstream = documentosApiService.descargarArchivo(docId, usuarioId);
            HttpHeaders headers = new HttpHeaders();
            MediaType contentType = upstream.getHeaders().getContentType();
            headers.setContentType(contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM);

            ContentDisposition upstreamDisposition = upstream.getHeaders().getContentDisposition();
            String filename = upstreamDisposition.getFilename();
            if (download) {
                headers.setContentDisposition(
                        (filename != null ? ContentDisposition.attachment().filename(filename) : ContentDisposition.attachment()).build());
            } else if (upstreamDisposition.getType() != null) {
                headers.setContentDisposition(upstreamDisposition);
            }

            return new ResponseEntity<>(upstream.getBody(), headers, HttpStatus.OK);
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/eliminar_documento/{docId}")
    public String eliminarDocumento(@PathVariable("docId") Integer docId,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String usuarioId = (String) session.getAttribute("usuario_id");
        if (usuarioId == null) {
            return "redirect:/login";
        }

        try {
            if (documentosApiService.eliminarDocumento(docId, usuarioId)) {
                redirectAttributes.addFlashAttribute("successMessage", "Documento eliminado.");
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", "Documento no encontrado o no tienes permiso para eliminarlo.");
            }
        } catch (RestClientException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo eliminar el documento.");
        }

        return "redirect:/mis_documentos";
    }
}
