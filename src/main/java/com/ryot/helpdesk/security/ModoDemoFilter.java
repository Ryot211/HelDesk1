package com.ryot.helpdesk.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.stream.Stream;

/**
 * Protege la demo pública, donde cualquiera entra con las cuentas publicadas.
 * Bajo las rutas protegidas solo se permiten las de lectura: un endpoint nuevo
 * queda bloqueado mientras no se agregue aquí.
 */
public class ModoDemoFilter extends OncePerRequestFilter {

    public static final String MENSAJE =
            "Esta acción está deshabilitada en la demo pública para que todos puedan probarla.";

    private static final RequestMatcher[] RUTAS_PROTEGIDAS = rutas(
            "/api/usuarios/**",
            "/api/roles/**",
            "/api/departamentos/**",
            "/api/categorias-ticket/**",
            "/api/tickets/adjuntos/**"
    );

    private static final RequestMatcher[] RUTAS_LECTURA = rutas(
            "/api/*/listar",
            "/api/*/listar-todos",
            "/api/*/buscar/{id}",
            "/api/departamentos/Listar",
            "/api/departamentos/Listar-todos",
            "/api/tickets/adjuntos/listar/{id}",
            "/api/tickets/adjuntos/descargar/{id}"
    );

    private final boolean activo;

    public ModoDemoFilter(boolean activo) {
        this.activo = activo;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (activo && coincide(RUTAS_PROTEGIDAS, request) && !coincide(RUTAS_LECTURA, request)) {
            throw new AccessDeniedException(MENSAJE);
        }

        filterChain.doFilter(request, response);
    }

    private static boolean coincide(RequestMatcher[] rutas, HttpServletRequest request) {
        return Stream.of(rutas).anyMatch(ruta -> ruta.matches(request));
    }

    private static RequestMatcher[] rutas(String... patrones) {
        return Stream.of(patrones)
                .map(patron -> PathPatternRequestMatcher.withDefaults().matcher(patron))
                .toArray(RequestMatcher[]::new);
    }
}
