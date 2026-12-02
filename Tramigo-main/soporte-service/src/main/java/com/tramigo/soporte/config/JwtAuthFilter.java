package com.tramigo.soporte.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Protege los endpoints administrativos de soporte:
 * - POST /api/soporte es público (formulario de contacto).
 * - GET /api/soporte/correo requiere usuario autenticado (dueño del correo o ADMIN).
 * - GET /api/soporte, GET /api/soporte/{id} y PUT /api/soporte/{id}/estado requieren rol ADMIN.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final SecretKey key;
    private final boolean securityEnabled;

    public JwtAuthFilter(
            @Value("${tramigo.jwt.secret:TramigoSuperSecretKeyForJwtSigning2026MustBeAtLeast32BytesLong!}") String secret,
            @Value("${tramigo.security.enabled:true}") boolean securityEnabled) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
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
        if (!path.startsWith("/api/soporte")) {
            filterChain.doFilter(request, response);
            return;
        }

        if ("POST".equalsIgnoreCase(request.getMethod()) && path.equals("/api/soporte")) {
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
            claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authHeader.substring(7).trim())
                    .getPayload();
        } catch (Exception e) {
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token inválido o expirado");
            return;
        }

        String rol = String.valueOf(claims.get("rol"));
        boolean isAdmin = "ADMIN".equalsIgnoreCase(rol);

        if (path.equals("/api/soporte/correo") && "GET".equalsIgnoreCase(request.getMethod())) {
            String correoParam = request.getParameter("correo");
            String correoToken = String.valueOf(claims.get("correo"));
            if (!isAdmin && (correoParam == null || !correoParam.equalsIgnoreCase(correoToken))) {
                sendError(response, HttpServletResponse.SC_FORBIDDEN, "Solo puedes consultar tus propios tickets");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        if (!isAdmin) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "Se requiere rol ADMIN para administrar soporte");
            return;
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
