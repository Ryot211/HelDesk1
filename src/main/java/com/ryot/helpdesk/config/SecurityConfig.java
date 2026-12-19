package com.ryot.helpdesk.config;

import com.ryot.helpdesk.security.JwtAuthenticationFilter;
import com.ryot.helpdesk.security.ModoDemoFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Arrays;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${app.demo.enabled:false}")
    private boolean demoActiva;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver
    ) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())

                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // 401 y 403 salen con el mismo JSON que el resto de errores (GlobalExceptionHandler)
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint((request, response, ex) ->
                                resolver.resolveException(request, response, null, ex))
                        .accessDeniedHandler((request, response, ex) ->
                                resolver.resolveException(request, response, null, ex))
                )

                .authorizeHttpRequests(auth -> auth
                        // Un error interno no debe convertirse en 401 al pasar por /error
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // Necesario para CORS
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Login público
                        .requestMatchers("/api/auth/login").permitAll()

                        // Health check (despliegue)
                        .requestMatchers("/actuator/health").permitAll()

                        // Swagger / OpenAPI
                        .requestMatchers("/v3/api-docs/**").permitAll()
                        .requestMatchers("/swagger-ui/**").permitAll()
                        .requestMatchers("/swagger-ui.html").permitAll()

                        // Usuarios
                        .requestMatchers("/api/usuarios/listar").hasAnyRole("ADMIN", "SOPORTE")
                        .requestMatchers("/api/usuarios/buscar/**").hasAnyRole("ADMIN", "SOPORTE")
                        .requestMatchers("/api/usuarios/crear").hasRole("ADMIN")
                        .requestMatchers("/api/usuarios/actualizar").hasRole("ADMIN")
                        .requestMatchers("/api/usuarios/inactivar").hasRole("ADMIN")
                        .requestMatchers("/api/usuarios/listar-todos").hasRole("ADMIN")
                        .requestMatchers("/api/usuarios/cambiar-password").hasRole("ADMIN")

                        // Catálogos que necesita el formulario de nuevo ticket
                        .requestMatchers(
                                "/api/categorias-ticket/listar",
                                "/api/departamentos/Listar"
                        ).hasAnyRole("ADMIN", "SOPORTE", "USUARIO_FINAL")

                        // Catálogos (administración)
                        .requestMatchers("/api/categorias-ticket/**").hasRole("ADMIN")
                        .requestMatchers("/api/departamentos/**").hasRole("ADMIN")
                        .requestMatchers("/api/roles/**").hasRole("ADMIN")

                        // Gestión de tickets
                        .requestMatchers(
                                "/api/tickets/asignar",
                                "/api/tickets/cambiar-estado",
                                "/api/tickets/cerrar",
                                "/api/tickets/adjuntos/registrar"
                        ).hasAnyRole("ADMIN", "SOPORTE")

                        // Tickets, comentarios, historial y adjuntos (TicketService valida la propiedad)
                        .requestMatchers("/api/tickets/**").hasAnyRole(
                                "ADMIN",
                                "SOPORTE",
                                "USUARIO_FINAL"
                        )

                        .anyRequest().authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                )

                // Después de autorizar: primero el 401/403 por rol, luego el bloqueo de la demo
                .addFilterAfter(new ModoDemoFilter(demoActiva), AuthorizationFilter.class)

                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOriginPatterns(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .toList());

        configuration.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "DELETE",
                "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept"
        ));

        configuration.setExposedHeaders(List.of(
                "Content-Disposition"
        ));

        configuration.setAllowCredentials(true);

        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}