package com.ryot.helpdesk.security;

import com.ryot.helpdesk.entity.Usuario;
import com.ryot.helpdesk.utils.SisVars;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PermisosPorRolTest extends SeguridadApiBase {

    @Test
    void sinToken_responde401ConJson() throws Exception {
        mvc.perform(post("/api/tickets/listar"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Debes iniciar sesión para continuar"));
    }

    @Test
    void tokenInvalido_responde401() throws Exception {
        llamar("/api/tickets/listar", "no-es-un-jwt").andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {SisVars.ADMIN, SisVars.SOPORTE, SisVars.USUARIO_FINAL})
    void catalogosDelFormulario_disponiblesParaTodosLosRoles(String rol) throws Exception {
        llamarComo(rol, "/api/categorias-ticket/listar").andExpect(status().isOk());
        llamarComo(rol, "/api/departamentos/Listar").andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/categorias-ticket/guardar",
            "/api/categorias-ticket/listar-todos",
            "/api/departamentos/guardar",
            "/api/departamentos/Listar-todos",
            "/api/roles/listar",
            "/api/usuarios/crear"
    })
    void administracion_soloAdmin(String ruta) throws Exception {
        llamarComo(SisVars.SOPORTE, ruta).andExpect(status().isForbidden());
        llamarComo(SisVars.USUARIO_FINAL, ruta)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("No tienes permisos para realizar esta acción"));
        llamarComo(SisVars.ADMIN, ruta).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/tickets/asignar",
            "/api/tickets/cambiar-estado",
            "/api/tickets/cerrar",
            "/api/tickets/adjuntos/registrar"
    })
    void gestionDeTickets_negadaAlUsuarioFinal(String ruta) throws Exception {
        llamarComo(SisVars.USUARIO_FINAL, ruta).andExpect(status().isForbidden());
        verifyNoInteractions(ticketService);

        llamarComo(SisVars.SOPORTE, ruta).andExpect(status().isOk());
        llamarComo(SisVars.ADMIN, ruta).andExpect(status().isOk());
    }

    @Test
    void modoDemoApagado_noBloqueaCambios() throws Exception {
        llamarComo(SisVars.ADMIN, "/api/usuarios/inactivar").andExpect(status().isOk());
    }

    @Test
    void tokenDeUsuarioInactivado_responde401() throws Exception {
        Usuario usuario = usuarioConRol(SisVars.ADMIN);
        String token = jwtService.generarToken(usuario);
        llamar("/api/usuarios/listar", token).andExpect(status().isOk());

        usuario.setEstadoRegistro(SisVars.INACTIVO);

        llamar("/api/usuarios/listar", token).andExpect(status().isUnauthorized());
    }

    @Test
    void cambioDeRol_aplicaAlTokenYaEmitido() throws Exception {
        Usuario usuario = usuarioConRol(SisVars.ADMIN);
        String token = jwtService.generarToken(usuario);

        usuario.getRol().setCodigo(SisVars.USUARIO_FINAL);

        llamar("/api/usuarios/listar", token).andExpect(status().isForbidden());
    }
}
