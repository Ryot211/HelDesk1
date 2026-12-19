package com.ryot.helpdesk.security;

import com.ryot.helpdesk.config.SecurityConfig;
import com.ryot.helpdesk.controller.CategoriaTickerController;
import com.ryot.helpdesk.controller.DepartamentoController;
import com.ryot.helpdesk.controller.RolController;
import com.ryot.helpdesk.controller.TicketController;
import com.ryot.helpdesk.controller.UsuarioController;
import com.ryot.helpdesk.entity.Rol;
import com.ryot.helpdesk.entity.Usuario;
import com.ryot.helpdesk.exception.GlobalExceptionHandler;
import com.ryot.helpdesk.repository.UsuarioRepo;
import com.ryot.helpdesk.service.CategoriaTicketService;
import com.ryot.helpdesk.service.DepartamentoService;
import com.ryot.helpdesk.service.JwtService;
import com.ryot.helpdesk.service.RolService;
import com.ryot.helpdesk.service.TicketService;
import com.ryot.helpdesk.service.UsuarioService;
import com.ryot.helpdesk.utils.SisVars;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Levanta la cadena de seguridad real (JWT, roles y modo demo) con los servicios
 * simulados, sin base de datos.
 */
@SpringJUnitWebConfig(SeguridadApiBase.Config.class)
@TestPropertySource(properties = {
        "app.jwt.secret=clave-solo-para-tests-clave-solo-para-tests",
        "app.jwt.expiration-ms=60000",
        "app.cors.allowed-origins=http://localhost:5173"
})
abstract class SeguridadApiBase {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({
            SecurityConfig.class,
            JwtAuthenticationFilter.class,
            JwtService.class,
            GlobalExceptionHandler.class,
            TicketController.class,
            UsuarioController.class,
            RolController.class,
            DepartamentoController.class,
            CategoriaTickerController.class
    })
    static class Config {
    }

    @MockitoBean
    protected UsuarioRepo usuarioRepo;
    @MockitoBean
    protected TicketService ticketService;
    @MockitoBean
    protected UsuarioService usuarioService;
    @MockitoBean
    protected RolService rolService;
    @MockitoBean
    protected DepartamentoService departamentoService;
    @MockitoBean
    protected CategoriaTicketService categoriaTicketService;

    @Autowired
    protected JwtService jwtService;

    protected MockMvc mvc;

    @BeforeEach
    void prepararMvc(
            @Autowired WebApplicationContext contexto,
            @Autowired @Qualifier("springSecurityFilterChain") Filter seguridad
    ) {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).addFilters(seguridad).build();
    }

    protected Usuario usuarioConRol(String codigoRol) {
        Rol rol = new Rol();
        rol.setCodigo(codigoRol);
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("actor@test.com");
        usuario.setEstadoRegistro(SisVars.Activo);
        usuario.setRol(rol);
        when(usuarioRepo.findByEmailIgnoreCase("actor@test.com")).thenReturn(Optional.of(usuario));
        return usuario;
    }

    protected ResultActions llamar(String ruta, String token) throws Exception {
        return mvc.perform(post(ruta)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"));
    }

    protected ResultActions llamarComo(String codigoRol, String ruta) throws Exception {
        return llamar(ruta, jwtService.generarToken(usuarioConRol(codigoRol)));
    }
}
