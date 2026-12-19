package com.ryot.helpdesk.service;

import com.ryot.helpdesk.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArchivoStorageServiceTest {

    @TempDir
    private Path uploads;

    private final ArchivoStorageService service = new ArchivoStorageService();

    @BeforeEach
    void configurarCarpeta() {
        ReflectionTestUtils.setField(service, "uploadDir", uploads.toString());
    }

    private Path archivoDelTicket(long ticketId) throws IOException {
        Path carpeta = Files.createDirectories(uploads.resolve("tickets/" + ticketId));
        return Files.writeString(carpeta.resolve("informe.txt"), "contenido");
    }

    @Test
    void cargarArchivo_delMismoTicket() throws IOException {
        Path archivo = archivoDelTicket(1L);

        assertThat(service.cargarArchivo(1L, archivo.toString()).exists()).isTrue();
    }

    @Test
    void cargarArchivo_deOtroTicket_lanzaExcepcion() throws IOException {
        Path ajeno = archivoDelTicket(2L);

        assertThatThrownBy(() -> service.cargarArchivo(1L, ajeno.toString()))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Ruta de archivo no permitida.");
    }

    @Test
    void resolverRutaTicket_descartaCarpetasDelNombre() {
        String ruta = service.resolverRutaTicket(1L, "../2/informe.txt");

        assertThat(Path.of(ruta)).isEqualTo(uploads.resolve("tickets/1/informe.txt").toAbsolutePath());
    }
}
