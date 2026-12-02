package com.tramigo.usuarios.config;

import com.tramigo.usuarios.service.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Protege los endpoints REST de usuarios y personas mediante JWT (o clave interna entre microservicios).
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final String internalKey;
    private final boolean securityEnabled;

    public JwtAuthFilter(JwtService jwtService,
                         @Value("${tramigo.internal.key:tramigo-internal-secret-2026}") String internalKey,
                         @Value("${tramigo.security.enabled:true}") boolean securityEnabled) {
        this.jwtService = jwtService;
        this.internalKey = internalKey;
        this.securityEnabled = securityEnabled;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!securityEnabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        if (!path.startsWith("/api/usuarios") && !path.startsWith("/api/personas")) {
            filterChain.doFilter(request, response);
            return;
        }

        // Llamadas internas de validación desde documentos-service o seguimiento-service
        if ("GET".equalsIgnoreCase(request.getMethod())
                && path.startsWith("/api/usuarios/")
                && internalKey.equals(request.getHeader("X-Internal-Key"))) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token de autenticación requerido");
            return;
        }

        Claims claims;
        try {
            claims = jwtService.validarToken(authHeader.substring(7).trim());
        } catch (Exception e) {
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token inválido o expirado");
            return;
        }

        String userId = claims.getSubject();
        String rol = String.valueOf(claims.get("rol"));
        boolean isAdmin = "ADMIN".equalsIgnoreCase(rol);

        if (path.equals("/api/usuarios") && "GET".equalsIgnoreCase(request.getMethod()) && !isAdmin) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "Se requiere rol ADMIN");
            return;
        }

        if (path.startsWith("/api/usuarios/") && !isAdmin) {
            String remainder = path.substring("/api/usuarios/".length());
            String targetId = remainder.contains("/") ? remainder.substring(0, remainder.indexOf('/')) : remainder;
            if (!targetId.equals(userId)) {
                sendError(response, HttpServletResponse.SC_FORBIDDEN, "No tienes permiso sobre este usuario");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void sendError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"success\":false,\"message\":\"" + message.replace("\"", "'") + "\"}");
    }
}
