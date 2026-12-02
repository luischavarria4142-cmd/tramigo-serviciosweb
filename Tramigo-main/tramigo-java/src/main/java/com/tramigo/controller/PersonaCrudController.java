package com.tramigo.controller;

import com.tramigo.model.Persona;
import com.tramigo.service.UsuariosApiService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

@Controller
public class PersonaCrudController {

    private final UsuariosApiService usuariosApiService;

    public PersonaCrudController(UsuariosApiService usuariosApiService) {
        this.usuariosApiService = usuariosApiService;
    }

    @GetMapping("/crud")
    public String crud(@RequestParam(value = "q", required = false) String q, Model model) {
        try {
            List<Persona> personas = usuariosApiService.listarPersonas(q);
            model.addAttribute("personas", personas);
        } catch (RestClientException e) {
            model.addAttribute("personas", List.of());
            model.addAttribute("errorMessage",
                    "No se pudo conectar con usuarios-service. Verifica que los microservicios estén activos.");
        }
        model.addAttribute("query", q != null ? q : "");
        return "crud";
    }

    @PostMapping("/agregar")
    public String agregar(@RequestParam("id") Integer id,
                          @RequestParam("nombre") String nombre,
                          @RequestParam("edad") Integer edad,
                          RedirectAttributes redirectAttributes) {
        try {
            usuariosApiService.crearPersona(new Persona(id, nombre.trim(), edad));
            redirectAttributes.addFlashAttribute("successMessage", "¡Persona " + nombre.trim() + " agregada exitosamente!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/crud";
    }

    @GetMapping("/editar/{id}")
    public String editarForm(@PathVariable("id") Integer id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Optional<Persona> personaOpt = usuariosApiService.buscarPersona(id);
            if (personaOpt.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Persona no encontrada");
                return "redirect:/crud";
            }
            model.addAttribute("persona", personaOpt.get());
            return "editar";
        } catch (RestClientException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo consultar la persona.");
            return "redirect:/crud";
        }
    }

    @PostMapping("/editar/{id}")
    public String editarGuardar(@PathVariable("id") Integer id,
                                @RequestParam("nombre") String nombre,
                                @RequestParam("edad") Integer edad,
                                RedirectAttributes redirectAttributes) {
        try {
            usuariosApiService.actualizarPersona(id, nombre, edad);
            redirectAttributes.addFlashAttribute("successMessage", "Datos actualizados correctamente");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/crud";
    }

    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            usuariosApiService.eliminarPersona(id);
            redirectAttributes.addFlashAttribute("successMessage", "Persona eliminada correctamente");
        } catch (RestClientException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo eliminar la persona.");
        }
        return "redirect:/crud";
    }
}
