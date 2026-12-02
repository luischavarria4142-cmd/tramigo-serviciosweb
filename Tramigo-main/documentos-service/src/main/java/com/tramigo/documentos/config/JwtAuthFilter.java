package com.tramigo.documentos.config;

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
 * Protege los endpoints de documentos mediante JWT y valida que el usuario acceda solo a sus archivos.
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
        if (!path.startsWith("/api/documentos")) {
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

        String userId = claims.getSubject();
        String rol = String.valueOf(claims.get("rol"));
        boolean isAdmin = "ADMIN".equalsIgnoreCase(rol);

        if (!isAdmin) {
            if (path.startsWith("/api/documentos/usuario/")) {
                String pathUserId = path.substring("/api/documentos/usuario/".length());
                if (!pathUserId.equals(userId)) {
                    sendError(response, HttpServletResponse.SC_FORBIDDEN, "No tienes permiso sobre estos documentos");
                    return;
                }
            } else {
                String queryUserId = request.getParameter("usuarioId");
                if (queryUserId != null && !queryUserId.equals(userId)) {
                    sendError(response, HttpServletResponse.SC_FORBIDDEN, "No tienes permiso sobre este documento");
                    return;
                }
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
