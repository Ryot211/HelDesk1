package com.ryot.helpdesk.service;

import com.ryot.helpdesk.dto.Ticket.*;
import com.ryot.helpdesk.dto.Ticket.TicketAdjunto.TicketAdjuntoCrearDto;
import com.ryot.helpdesk.dto.Ticket.TicketAdjunto.TicketAjuntoDto;
import com.ryot.helpdesk.dto.Ticket.TicketComentario.ArchivoDescargaDto;
import com.ryot.helpdesk.dto.Ticket.TicketComentario.TicketComentarioCrearDto;
import com.ryot.helpdesk.dto.Ticket.TicketComentario.TicketComentarioDto;
import com.ryot.helpdesk.entity.*;
import com.ryot.helpdesk.exception.BusinessException;
import com.ryot.helpdesk.mapper.TicketAdjuntoMapper;
import com.ryot.helpdesk.mapper.TicketComentarioMapper;
import com.ryot.helpdesk.mapper.TicketHistorialMapper;
import com.ryot.helpdesk.mapper.TicketMapper;
import com.ryot.helpdesk.repository.*;
import com.ryot.helpdesk.utils.SisVars;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    @Autowired
    private TicketRepo ticketRepo;
    @Autowired
    private CategoriaTicketRepo categoriaTicketRepo;
    @Autowired
    private DepartamentoRepo departamentoRepo;
    @Autowired
    private UsuarioRepo usuarioRepo;
    @Autowired
    private TicketMapper ticketMapper;
    @Autowired
    private TicketComentarioRepo ticketComentarioRepo;
    @Autowired
    private TicketComentarioMapper ticketComentarioMapper;
    @Autowired
    private TicketAdjuntoRepo ticketAdjuntoRepo;
    @Autowired
    private TicketAdjuntoMapper ticketAdjuntoMapper;
    @Autowired
    private TicketHistorialRepo ticketHistorialRepo;
    @Autowired
    private TicketHistorialMapper  ticketHistorialMapper;
    @Autowired
    private ArchivoStorageService archivoStorageService;

    @Transactional (readOnly = true)
    public List<TicketDto> listarTodos(){
        Usuario usuario = obtenerUsuarioAutenticado();

        List<Ticket> tickets = gestionaTickets(usuario)
                ? ticketRepo.findAllByOrderByIdDesc()
                : ticketRepo.findByUsuarioCreacionIdOrderByIdDesc(usuario.getId());
        return ticketMapper.toDtos(tickets);
    }
    @Transactional (readOnly = true)
    public List<TicketDto> listarPorEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            throw new BusinessException("El estado es obligatorio");
        }

        Usuario usuario = obtenerUsuarioAutenticado();

        List<Ticket> tickets = gestionaTickets(usuario)
                ? ticketRepo.findByEstadoOrderByIdDesc(estado)
                : ticketRepo.findByEstadoAndUsuarioCreacionIdOrderByIdDesc(estado, usuario.getId());
        return ticketMapper.toDtos(tickets);
    }

    @Transactional (readOnly = true)
    public TicketDto buscarPorId(Long id) {
        Ticket ticket = ticketRepo.findById(id)
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + id));

        validarAccesoTicket(ticket, obtenerUsuarioAutenticado());

        return ticketMapper.toDto(ticket);
    }
    @Transactional
    public TicketDto crear(TicketCrearDto dto) {
        validarCrear(dto);

        CategoriaTicket categoria = categoriaTicketRepo.findById(dto.getCategoriaId())
                .orElseThrow(() -> new BusinessException("No existe la categoría con id: " + dto.getCategoriaId()));

        Departamento departamento = departamentoRepo.findById(dto.getDepartamentoSolicitanteId())
                .orElseThrow(() -> new BusinessException("No existe el departamento con id: " + dto.getDepartamentoSolicitanteId()));

        Usuario creadoPor = obtenerUsuarioAutenticado();

        Ticket ticket = new Ticket();
        ticket.setCodigo(generarCodigoTicket());
        ticket.setTitulo(dto.getTitulo());
        ticket.setDescripcion(dto.getDescripcion());
        ticket.setPrioridad(dto.getPrioridad() == null || dto.getPrioridad().isBlank() ? "MEDIA" : dto.getPrioridad());
        ticket.setEstado(SisVars.REGISTRADO);
        ticket.setCategoria(categoria);
        ticket.setDepartamento(departamento);
        ticket.setUsuarioCreacion(creadoPor);
        ticket.setFechaCreacion(LocalDateTime.now());

        Ticket guardado = ticketRepo.save(ticket);
        registrarHistorial(
                guardado,
                creadoPor,
                SisVars.HIST_CREACION,
                null,
                guardado.getEstado(),
                null,
                guardado.getPrioridad(),
                null,
                SisVars.HIST_CREACION
        );

        return ticketMapper.toDto(guardado);
    }

    @Transactional
    public TicketDto asignar(TicketAsignarDto dto) {
        if (dto.getTicketId() == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        if (dto.getAsignadoId() == null) {
            throw new BusinessException("El usuario asignado es obligatorio");
        }

        Ticket ticket = ticketRepo.findById(dto.getTicketId())
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + dto.getTicketId()));

        Usuario asignadoA = usuarioRepo.findById(dto.getAsignadoId())
                .orElseThrow(() -> new BusinessException("No existe el usuario asignado con id: " + dto.getAsignadoId()));
        Usuario usuarioAccion = obtenerUsuarioAutenticado();

        String estadoAnterior = ticket.getEstado();
        ticket.setUsuarioAsignado(asignadoA);
        ticket.setEstado(SisVars.ASIGNADO);
        ticket.setFechaAsignacion(LocalDateTime.now());

        Ticket actualizado = ticketRepo.save(ticket);

        registrarHistorial(
                actualizado,
                usuarioAccion,
                SisVars.HIST_ASIGNACION,
                estadoAnterior,
                actualizado.getEstado(),
                null,
                null,
                asignadoA,
                SisVars.HIST_ASIGNACION
        );
        return ticketMapper.toDto(actualizado);
    }
    @Transactional
    public TicketDto cambiarEstado(TicketEstadoDto dto) {
        if (dto.getTicketId() == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        if (dto.getEstado() == null || dto.getEstado().isBlank()) {
            throw new BusinessException("El estado es obligatorio");
        }

        validarEstado(dto.getEstado());

        Ticket ticket = ticketRepo.findById(dto.getTicketId())
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + dto.getTicketId()));
        Usuario usuarioAccion = obtenerUsuarioAutenticado();

        String estadoAnterior = ticket.getEstado();
        ticket.setEstado(dto.getEstado());

        if (SisVars.EN_PROCESO.equals(dto.getEstado()) && ticket.getFechaInicioAtencion() == null) {
            ticket.setFechaInicioAtencion(LocalDateTime.now());
        }

        if (SisVars.RESUELTO.equals(dto.getEstado())) {
            ticket.setFechaResolucion(LocalDateTime.now());
        }

        if (SisVars.CERRADO.equals(dto.getEstado())) {
            ticket.setFechaCierre(LocalDateTime.now());
        }

        Ticket actualizado = ticketRepo.save(ticket);
        registrarHistorial(
                actualizado,
                usuarioAccion,
                SisVars.HIST_CAMBIO_ESTADO,
                estadoAnterior,
                actualizado.getEstado(),
                null,
                null,
                actualizado.getUsuarioAsignado(),
                SisVars.OBS_CAMBIO_ESTADO
        );

        return ticketMapper.toDto(actualizado);
    }

    @Transactional
    public TicketDto cerrarConSolucion(TicketSolucionDto dto) {
        if (dto.getTicketId() == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        if (dto.getSolucion() == null || dto.getSolucion().isBlank()) {
            throw new BusinessException("La solución es obligatoria");
        }

        Ticket ticket = ticketRepo.findById(dto.getTicketId())
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + dto.getTicketId()));

        Usuario cerradoPor = obtenerUsuarioAutenticado();
        String estadoAnterior = ticket.getEstado();

        ticket.setSolucion(dto.getSolucion());
        ticket.setUsuarioFinalizado(cerradoPor);

        ticket.setEstado(SisVars.CERRADO);

        if (ticket.getFechaResolucion() == null) {
            ticket.setFechaResolucion(LocalDateTime.now());
        }

        ticket.setFechaCierre(LocalDateTime.now());

        Ticket actualizado = ticketRepo.save(ticket);
        registrarHistorial(
                actualizado,
                cerradoPor,
                SisVars.HIST_CIERRE,
                estadoAnterior,
                actualizado.getEstado(),
                null,
                null,
                actualizado.getUsuarioAsignado(),
                SisVars.OBS_TICKET_CERRADO_SOLUCION
        );


        return ticketMapper.toDto(actualizado);
    }

    private void validarCrear(TicketCrearDto dto) {
        if (dto.getTitulo() == null || dto.getTitulo().isBlank()) {
            throw new BusinessException("El título del ticket es obligatorio");
        }

        if (dto.getDescripcion() == null || dto.getDescripcion().isBlank()) {
            throw new BusinessException("La descripción del ticket es obligatoria");
        }

        if (dto.getCategoriaId() == null) {
            throw new BusinessException("La categoría del ticket es obligatoria");
        }

        if (dto.getDepartamentoSolicitanteId() == null) {
            throw new BusinessException("El departamento solicitante es obligatorio");
        }
    }

    private void validarEstado(String estado) {
        List<String> estadosPermitidos = List.of(
                SisVars.REGISTRADO,
                SisVars.ASIGNADO,
                SisVars.EN_PROCESO,
                SisVars.RESUELTO,
                SisVars.CERRADO,
                SisVars.ANULADO,
                SisVars.REABIERTO
        );

        if (!estadosPermitidos.contains(estado)) {
            throw new BusinessException("Estado no permitido: " + estado);
        }
    }

    private String generarCodigoTicket() {
        int anio = LocalDate.now().getYear();
        long secuencial = ticketRepo.count() + 1;

        String codigo;

        do {
            codigo = String.format("HD-%d-%06d", anio, secuencial);
            secuencial++;
        } while (ticketRepo.existsByCodigo(codigo));

        return codigo;
    }

//Ticket comentario

    @Transactional(readOnly = true)
    public List<TicketComentarioDto> listarComentarios(Long ticketId) {
        if (ticketId == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        Usuario usuario = obtenerUsuarioAutenticado();
        validarAccesoTicket(buscarTicket(ticketId), usuario);

        List<TicketComentario> comentarios =
                ticketComentarioRepo.findByTicketIdOrderByFechaCreacionAsc(ticketId);

        if (!gestionaTickets(usuario)) {
            comentarios = comentarios.stream()
                    .filter(comentario -> !SisVars.INTERNO.equals(comentario.getTipo()))
                    .toList();
        }

        return ticketComentarioMapper.toDto(comentarios);
    }
    @Transactional
    public TicketComentarioDto agregarComentario(TicketComentarioCrearDto dto) {
        validarCrearComentario(dto);

        Ticket ticket = ticketRepo.findById(dto.getTicketId())
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + dto.getTicketId()));

        Usuario usuario = obtenerUsuarioAutenticado();
        validarAccesoTicket(ticket, usuario);

        String tipo = dto.getTipo() == null || dto.getTipo().isBlank()
                ? SisVars.PUBLICO
                : dto.getTipo();

        if (!gestionaTickets(usuario) && !SisVars.PUBLICO.equals(tipo)) {
            throw new AccessDeniedException("Solo el equipo de soporte puede registrar comentarios internos");
        }

        TicketComentario comentario = new TicketComentario();
        comentario.setTicket(ticket);
        comentario.setUsuario(usuario);
        comentario.setComentario(dto.getComentario());
        comentario.setFechaCreacion(LocalDateTime.now());
        comentario.setTipo(tipo);

        TicketComentario guardado = ticketComentarioRepo.save(comentario);
        registrarHistorial(
                ticket,
                usuario,
                SisVars.HIST_COMENTARIO,
                null,
                null,
                null,
                null,
                ticket.getUsuarioAsignado(),
                SisVars.INTERNO.equals(tipo)
                        ? SisVars.OBS_COMENTARIO_INTERNO_AGREGADO
                        : SisVars.OBS_COMENTARIO_AGREGADO
        );
        return ticketComentarioMapper.toDto(guardado);
    }


    private void validarCrearComentario(TicketComentarioCrearDto dto) {
        if (dto.getTicketId() == null) {
            throw new BusinessException("El ticket es obligatorio");
        }

        if (dto.getComentario() == null || dto.getComentario().isBlank()) {
            throw new BusinessException("El comentario es obligatorio");
        }

        if (dto.getTipo() != null && !dto.getTipo().isBlank()) {
            validarTipoComentario(dto.getTipo());
        }
    }

    private void validarTipoComentario(String tipo) {
        List<String> tiposPermitidos = List.of(
                SisVars.PUBLICO,
                SisVars.INTERNO,
                SisVars.SISTEMA
        );

        if (!tiposPermitidos.contains(tipo)) {
            throw new BusinessException("Tipo de comentario no permitido: " + tipo);
        }
    }

//    Ticket Adjunto

    @Transactional(readOnly = true)
    public List<TicketAjuntoDto> listarAdjuntos(Long ticketId) {
        if (ticketId == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        validarAccesoTicket(buscarTicket(ticketId), obtenerUsuarioAutenticado());

        List<TicketAdjunto> adjuntos =
                ticketAdjuntoRepo.findByTicketIdAndEstadoRegistroOrderByFechaCreacionDesc(
                        ticketId,
                        SisVars.Activo
                );

        return ticketAdjuntoMapper.toDto(adjuntos);
    }

    @Transactional
    public TicketAjuntoDto registrarAdjunto(TicketAdjuntoCrearDto dto) {
        validarRegistrarAdjunto(dto);

        Ticket ticket = ticketRepo.findById(dto.getTicketId())
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + dto.getTicketId()));

        Usuario subidoPor = obtenerUsuarioAutenticado();

        TicketAdjunto adjunto = new TicketAdjunto();
        adjunto.setTicket(ticket);
        adjunto.setUsuario(subidoPor);
        adjunto.setNombreOriginal(dto.getNombreOriginal());
        adjunto.setNombreAchivo(dto.getNombreArchivo());
        // La ruta enviada por el cliente se ignora: permitiría descargar archivos de otros tickets
        adjunto.setRutaArchivo(
                archivoStorageService.resolverRutaTicket(dto.getTicketId(), dto.getNombreArchivo())
        );
        adjunto.setTipoContenido(dto.getTipoContenido());
        adjunto.setTamanioBytes(dto.getTamanioBytes());
        adjunto.setEstadoRegistro(SisVars.Activo);
        adjunto.setFechaCreacion(LocalDateTime.now());

        TicketAdjunto guardado = ticketAdjuntoRepo.save(adjunto);
        registrarHistorial(
                ticket,
                subidoPor,
                SisVars.HIST_ADJUNTO,
                null,
                null,
                null,
                null,
                ticket.getUsuarioAsignado(),
                SisVars.OBS_ADJUNTO_REGISTRADO

        );
        return ticketAdjuntoMapper.toDto(guardado);
    }

    @Transactional
    public TicketAjuntoDto subirAdjunto(Long ticketId, MultipartFile archivo) {
        Ticket ticket = ticketRepo.findById(ticketId)
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + ticketId));

        Usuario usuarioAutenticado = obtenerUsuarioAutenticado();
        validarAccesoTicket(ticket, usuarioAutenticado);

        ArchivoGuardadoDto archivoGuardado = archivoStorageService.guardarArchivoTicket(
                ticketId,
                archivo
        );

        TicketAdjunto adjunto = new TicketAdjunto();
        adjunto.setTicket(ticket);
        adjunto.setUsuario(usuarioAutenticado);
        adjunto.setNombreOriginal(archivoGuardado.getNombreOriginal());

        // Usa el setter real de tu entidad.
        // Si en tu entidad está con typo, usa setNombreAchivo(...)
        adjunto.setNombreAchivo(archivoGuardado.getNombreArchivo());

        adjunto.setRutaArchivo(archivoGuardado.getRutaArchivo());
        adjunto.setTipoContenido(archivoGuardado.getTipoContenido());
        adjunto.setTamanioBytes(archivoGuardado.getTamanioBytes());
        adjunto.setEstadoRegistro(SisVars.Activo);
        adjunto.setFechaCreacion(LocalDateTime.now());

        TicketAdjunto guardado = ticketAdjuntoRepo.save(adjunto);

        registrarHistorial(
                ticket,
                usuarioAutenticado,
                SisVars.HIST_ADJUNTO,
                null,
                null,
                null,
                null,
                ticket.getUsuarioAsignado(),
                SisVars.OBS_ADJUNTO_REGISTRADO
        );

        return ticketAdjuntoMapper.toDto(guardado);
    }
    private Usuario obtenerUsuarioAutenticado() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().
                getName();

        return usuarioRepo.findByEmailIgnoreCase(email)
                .orElseThrow(()-> new BusinessException("Usuario no encontrado"));
    }

    private Ticket buscarTicket(Long ticketId) {
        return ticketRepo.findById(ticketId)
                .orElseThrow(() -> new BusinessException("No existe el ticket con id: " + ticketId));
    }

    private boolean gestionaTickets(Usuario usuario) {
        String rol = usuario.getRol() == null ? null : usuario.getRol().getCodigo();

        return SisVars.ADMIN.equals(rol) || SisVars.SOPORTE.equals(rol);
    }

    /** Responde igual que si no existiera, para no revelar tickets ajenos. */
    private void validarAccesoTicket(Ticket ticket, Usuario usuario) {
        if (!puedeVerTicket(ticket, usuario)) {
            throw new BusinessException("No existe el ticket con id: " + ticket.getId());
        }
    }

    private boolean puedeVerTicket(Ticket ticket, Usuario usuario) {
        return gestionaTickets(usuario)
                || (ticket.getUsuarioCreacion() != null
                && usuario.getId().equals(ticket.getUsuarioCreacion().getId()));
    }

    @Transactional
    public void inactivarAdjunto(Long id) {
        if (id == null) {
            throw new BusinessException("El id del adjunto es obligatorio");
        }

        TicketAdjunto adjunto = ticketAdjuntoRepo.findById(id)
                .orElseThrow(() -> new BusinessException("No existe el adjunto con id: " + id));

        Usuario usuario = obtenerUsuarioAutenticado();
        validarAccesoAdjunto(adjunto, usuario);

        if (!gestionaTickets(usuario) && !usuario.getId().equals(adjunto.getUsuario().getId())) {
            throw new AccessDeniedException("Solo puedes eliminar los adjuntos que subiste");
        }

        adjunto.setEstadoRegistro(SisVars.INACTIVO);
        adjunto.setFechaCreacion(LocalDateTime.now());
        registrarHistorial(
                adjunto.getTicket(),
                usuario,
                SisVars.HIST_ADJUNTO,
                null,
                null,
                null,
                null,
                adjunto.getTicket().getUsuarioAsignado(),
                "Adjunto inactivado"
        );

        ticketAdjuntoRepo.save(adjunto);
    }

    private void validarAccesoAdjunto(TicketAdjunto adjunto, Usuario usuario) {
        if (!puedeVerTicket(adjunto.getTicket(), usuario)) {
            throw new BusinessException("No existe el adjunto con id: " + adjunto.getId());
        }
    }

    private void validarRegistrarAdjunto(TicketAdjuntoCrearDto dto) {
        if (dto.getTicketId() == null) {
            throw new BusinessException("El ticket es obligatorio");
        }

        if (dto.getNombreOriginal() == null || dto.getNombreOriginal().isBlank()) {
            throw new BusinessException("El nombre original del archivo es obligatorio");
        }

        if (dto.getNombreArchivo() == null || dto.getNombreArchivo().isBlank()) {
            throw new BusinessException("El nombre interno del archivo es obligatorio");
        }
    }
//Ticket Historial

    @Transactional(readOnly = true)
    public List<TicketHistorialDto> listarHistorial(Long ticketId) {
        if(ticketId == null) {
            throw new BusinessException("El id del ticket es obligatorio");
        }

        Usuario usuario = obtenerUsuarioAutenticado();
        validarAccesoTicket(buscarTicket(ticketId), usuario);

        List<TicketHistorial> historial =
                ticketHistorialRepo.findByTicketIdOrderByFechaCreacionDesc(ticketId);

        if (!gestionaTickets(usuario)) {
            historial = historial.stream()
                    .filter(evento -> !SisVars.OBS_COMENTARIO_INTERNO_AGREGADO.equals(evento.getObservacion()))
                    .toList();
        }
        return ticketHistorialMapper.toDto(historial);
    }

    private void registrarHistorial(
            Ticket ticket,
            Usuario usuario,
            String accion,
            String estadoAnterior,
            String estadoNuevo,
            String prioridadAnterior,
            String prioridadNueva,
            Usuario usuarioAsignado,
            String observacion
    ){
        TicketHistorial historial = new TicketHistorial();
        historial.setTicket(ticket);
        historial.setUsuario(usuario);
        historial.setAccion(accion);

        historial.setEstadoAnteior(estadoAnterior);
        historial.setEstadoNuevo(estadoNuevo);
        historial.setPrioridadAnterior(prioridadAnterior);
        historial.setPrioridadNueva(prioridadNueva);

        historial.setUsuarioAsignado(usuarioAsignado);
        historial.setFechaCreacion(LocalDateTime.now());

        historial.setObservacion(observacion);
        ticketHistorialRepo.save(historial);
    }
    @Transactional(readOnly = true)
    public ArchivoDescargaDto descargarAdjunto(Long adjuntoId) {

        if (adjuntoId == null) {
            throw new BusinessException("El id del adjunto es obligatorio.");
        }

        TicketAdjunto adjunto = ticketAdjuntoRepo.findById(adjuntoId)
                .orElseThrow(() -> new BusinessException("No existe el adjunto con id: " + adjuntoId));

        validarAccesoAdjunto(adjunto, obtenerUsuarioAutenticado());

        if (!SisVars.Activo.equals(adjunto.getEstadoRegistro())) {
            throw new BusinessException("El adjunto no está activo.");
        }

        Resource resource = archivoStorageService.cargarArchivo(
                adjunto.getTicket().getId(),
                adjunto.getRutaArchivo()
        );

        String tipoContenido = adjunto.getTipoContenido();

        if (tipoContenido == null || tipoContenido.isBlank()) {
            tipoContenido = "application/octet-stream";
        }

        return new ArchivoDescargaDto(
                resource,
                adjunto.getNombreOriginal(),
                tipoContenido
        );
    }


    @Transactional(readOnly = true)
    public DashboardResumenDto obtenerResumenDashboard(){
        Long totalTickets = ticketRepo.count();
        Long ticketsAbiertos = ticketRepo.countByEstado(SisVars.REGISTRADO);
        Long ticketsEnAtencion = ticketRepo.countByEstado(SisVars.ASIGNADO);
        Long ticketsCerrados = ticketRepo.countByEstado(SisVars.CERRADO);
        Long ticketsFinalizados = ticketRepo.countByEstado(SisVars.RESUELTO);

        return new DashboardResumenDto(
                totalTickets,
                ticketsAbiertos,
                ticketsEnAtencion,
                ticketsCerrados,
                ticketsFinalizados
        );

    }
}
