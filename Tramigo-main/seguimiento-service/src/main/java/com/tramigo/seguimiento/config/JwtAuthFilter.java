package com.tramigo.seguimiento.config;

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
 * Protege los endpoints de seguimiento mediante JWT y valida permisos por rol/propietario.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ATTR_USER_ID = "tramigo.auth.userId";
    public static final String ATTR_USER_ROLE = "tramigo.auth.role";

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
        if (!path.startsWith("/api/seguimiento")) {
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

        request.setAttribute(ATTR_USER_ID, userId);
        request.setAttribute(ATTR_USER_ROLE, rol);

        if ("PUT".equalsIgnoreCase(request.getMethod()) && path.endsWith("/estado") && !isAdmin) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "Solo un ADMIN puede cambiar el estado de la solicitud");
            return;
        }

        if ("GET".equalsIgnoreCase(request.getMethod()) && path.equals("/api/seguimiento/solicitudes")) {
            String usuarioIdParam = request.getParameter("usuarioId");
            if (!isAdmin && (usuarioIdParam == null || !usuarioIdParam.equals(userId))) {
                sendError(response, HttpServletResponse.SC_FORBIDDEN, "Solo puedes consultar tus propias solicitudes");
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
