package com.ryot.helpdesk.repository;

import com.ryot.helpdesk.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepo extends JpaRepository<Ticket, Long> {

    List<Ticket> findAllByOrderByIdDesc();

    List<Ticket> findByEstadoOrderByIdDesc(String Estado);

    List<Ticket> findByUsuarioCreacionIdOrderByIdDesc(Long usuarioId);

    List<Ticket> findByEstadoAndUsuarioCreacionIdOrderByIdDesc(String estado, Long usuarioId);

    boolean existsByCodigo(String codigo);

    Long countByEstado(String Estado);

}
