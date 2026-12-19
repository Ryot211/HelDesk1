package com.ryot.helpdesk.security;

import com.ryot.helpdesk.utils.SisVars;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.TestPropertySource;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "app.demo.enabled=true")
class ModoDemoTest extends SeguridadApiBase {

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/usuarios/crear",
            "/api/usuarios/actualizar",
            "/api/usuarios/inactivar",
            "/api/usuarios/cambiar-password",
            "/api/roles/guardar",
            "/api/roles/inactivar/1",
            "/api/departamentos/guardar",
            "/api/departamentos/inactivar/1",
            "/api/categorias-ticket/guardar",
            "/api/categorias-ticket/inactivar",
            "/api/tickets/adjuntos/subir",
            "/api/tickets/adjuntos/registrar",
            "/api/tickets/adjuntos/inactivar/1"
    })
    void cambiosProtegidos_bloqueadosInclusoParaAdmin(String ruta) throws Exception {
        llamarComo(SisVars.ADMIN, ruta)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value(ModoDemoFilter.MENSAJE));

        verifyNoInteractions(usuarioService, rolService, departamentoService, categoriaTicketService, ticketService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/usuarios/listar",
            "/api/usuarios/listar-todos",
            "/api/usuarios/buscar/1",
            "/api/roles/listar",
            "/api/departamentos/Listar",
            "/api/departamentos/Listar-todos",
            "/api/categorias-ticket/listar",
            "/api/tickets/adjuntos/listar/1",
            "/api/tickets/crear",
            "/api/tickets/comentarios/agregar",
            "/api/tickets/asignar",
            "/api/tickets/cerrar"
    })
    void lecturaYFlujoDeTickets_siguenDisponibles(String ruta) throws Exception {
        llamarComo(SisVars.ADMIN, ruta).andExpect(status().isOk());
    }

    @Test
    void sinToken_responde401AntesQueElMensajeDeDemo() throws Exception {
        mvc.perform(post("/api/usuarios/crear")).andExpect(status().isUnauthorized());
    }
}
