-- Tickets demo con comentarios e historial, para que la demo no arranque vacia.
-- Solo se cargan si todavia no hay tickets: una base con datos propios no se toca.
-- Las fechas se expresan como horas antes de la ejecucion de la migracion.
DO
$$
BEGIN
    IF EXISTS (SELECT 1 FROM helpdesk.ticket) THEN
        RETURN;
    END IF;

    CREATE TEMP TABLE demo_ticket ON COMMIT DROP AS
    SELECT *
    FROM (VALUES
        (1, 'Impresora de Administración no imprime',
         'La impresora del segundo piso muestra "papel atascado", pero la bandeja está limpia.',
         'CERRADO', 'BAJA', 'Hardware', 'Administracion', 'usuario', 'soporte',
         480, 478, 476, 474, 472,
         'Se retiró un resto de papel del fusor y se imprimió una página de prueba.'),
        (2, 'No puedo ingresar al correo después de vacaciones',
         'Al volver de vacaciones el correo rechaza mi contraseña en la computadora y en el celular.',
         'CERRADO', 'ALTA', 'Accesos', 'Administracion', 'usuario', 'soporte',
         432, 431, 430, 429, 428,
         'La contraseña había caducado. Se restableció y se actualizó en ambos dispositivos.'),
        (3, 'Instalar lector de PDF en equipos de Recursos Humanos',
         'Se necesitan tres instalaciones para firmar contratos digitales.',
         'CERRADO', 'MEDIA', 'Software', 'Recursos Humanos', 'admin', 'soporte',
         384, 380, 360, 354, 336,
         'Se instaló la versión aprobada en los tres equipos y se validó la firma digital.'),
        (4, 'Cambio de mouse inalámbrico',
         'El mouse se desconecta cada pocos minutos.',
         'ANULADO', 'BAJA', 'Hardware', 'Administracion', 'usuario', NULL,
         312, NULL, NULL, NULL, NULL, NULL),
        (5, 'Sin conexión a internet en el segundo piso',
         'Desde las 08:30 ningún equipo del segundo piso navega. La red del primer piso funciona.',
         'CERRADO', 'CRITICA', 'Redes', 'Tecnologia', 'admin', 'soporte',
         264, 264, 263, 261, 260,
         'Falló la fuente del switch del segundo piso. Se reemplazó y se registró el equipo en inventario.'),
        (6, 'Excel se cierra al abrir el reporte mensual',
         'El archivo pesa unos 40 MB y Excel se cierra sin mostrar ningún error.',
         'RESUELTO', 'MEDIA', 'Software', 'Administracion', 'usuario', 'soporte',
         168, 165, 150, 124, NULL, NULL),
        (7, 'La VPN se desconecta cada 10 minutos',
         'Varias personas en teletrabajo pierden la sesión de VPN de forma intermitente.',
         'RESUELTO', 'ALTA', 'Redes', 'Tecnologia', 'soporte', 'admin',
         144, 143, 141, 98, NULL, NULL),
        (8, 'Laptop se apaga sin aviso',
         'Se apaga aunque la batería marque más de 50 %. Ocurre dos o tres veces al día.',
         'REABIERTO', 'ALTA', 'Hardware', 'Administracion', 'usuario', 'soporte',
         120, 118, 116, 96, NULL, NULL),
        (9, 'Cuentas bloqueadas tras el cambio de política de contraseñas',
         'Ocho personas quedaron bloqueadas al aplicarse la nueva política.',
         'EN_PROCESO', 'CRITICA', 'Accesos', 'Recursos Humanos', 'admin', 'soporte',
         30, 29, 28, NULL, NULL, NULL),
        (10, 'Wi-Fi lento en la sala de reuniones',
         'Las videollamadas se congelan cuando hay más de cinco personas conectadas.',
         'EN_PROCESO', 'MEDIA', 'Redes', 'Administracion', 'usuario', 'soporte',
         52, 48, 26, NULL, NULL, NULL),
        (11, 'Error al emitir facturas con descuento',
         'El sistema de facturación muestra "valor no válido" al aplicar un descuento mayor al 15 %.',
         'ASIGNADO', 'ALTA', 'Software', 'Administracion', 'admin', 'soporte',
         22, 20, NULL, NULL, NULL, NULL),
        (12, 'Acceso a la carpeta compartida de Presupuesto',
         'Necesito permiso de lectura y escritura para preparar el presupuesto del próximo trimestre.',
         'ASIGNADO', 'MEDIA', 'Accesos', 'Administracion', 'usuario', 'soporte',
         18, 16, NULL, NULL, NULL, NULL),
        (13, 'El monitor parpadea de forma intermitente',
         'Parpadea sobre todo por la mañana. Ya probé con otro cable y sigue igual.',
         'REGISTRADO', 'MEDIA', 'Hardware', 'Administracion', 'usuario', NULL,
         6, NULL, NULL, NULL, NULL, NULL),
        (14, 'El sistema de asistencia no guarda las marcaciones',
         'Desde hoy las marcaciones de entrada aparecen como pendientes y no se guardan.',
         'REGISTRADO', 'ALTA', 'Software', 'Recursos Humanos', 'admin', NULL,
         2, NULL, NULL, NULL, NULL, NULL)
    ) AS v(n, titulo, descripcion, estado, prioridad, categoria, departamento, creador, asignado,
           h_creacion, h_asignacion, h_inicio, h_resolucion, h_cierre, solucion);

    ALTER TABLE demo_ticket ADD COLUMN codigo varchar(50);
    UPDATE demo_ticket SET codigo = 'HD-' || to_char(CURRENT_DATE, 'YYYY') || '-' || lpad(n::text, 6, '0');

    CREATE TEMP TABLE demo_usuario ON COMMIT DROP AS
    SELECT split_part(u.email, '@', 1) AS alias, u.id
    FROM helpdesk.usuario u
    WHERE u.email IN ('admin@helpdesk.demo', 'soporte@helpdesk.demo', 'usuario@helpdesk.demo');

    INSERT INTO helpdesk.ticket (codigo, titulo, descripcion, estado, prioridad, categoria_id, departamento_id,
                                 usuario_creacion, usuario_asignado, usuario_finalizado, solucion,
                                 fecha_creacion, fecha_asignacion, fecha_inicio_atencion, fecha_resolucion, fecha_cierre)
    SELECT d.codigo, d.titulo, d.descripcion, d.estado, d.prioridad,
           (SELECT min(c.id) FROM helpdesk.categoria_ticket c WHERE c.nombre = d.categoria),
           (SELECT min(dep.id) FROM helpdesk.departamento dep WHERE dep.nombre = d.departamento),
           uc.id, ua.id,
           CASE WHEN d.estado = 'CERRADO' THEN ua.id END,
           d.solucion,
           LOCALTIMESTAMP - make_interval(hours => d.h_creacion),
           LOCALTIMESTAMP - make_interval(hours => d.h_asignacion),
           LOCALTIMESTAMP - make_interval(hours => d.h_inicio),
           LOCALTIMESTAMP - make_interval(hours => d.h_resolucion),
           LOCALTIMESTAMP - make_interval(hours => d.h_cierre)
    FROM demo_ticket d
    JOIN demo_usuario uc ON uc.alias = d.creador
    LEFT JOIN demo_usuario ua ON ua.alias = d.asignado
    ORDER BY d.n;

    INSERT INTO helpdesk.ticket_comentario (ticket_id, usuario_id, comentario, tipo, fecha_creacion)
    SELECT t.id, u.id, c.comentario, c.tipo, LOCALTIMESTAMP - make_interval(hours => c.horas)
    FROM (VALUES
        (1, 'soporte', 'PUBLICO', 475, 'Estoy revisando la impresora. Mientras tanto pueden usar la del primer piso.'),
        (1, 'usuario', 'PUBLICO', 473, 'Ya imprime con normalidad, gracias.'),
        (2, 'soporte', 'PUBLICO', 430, 'Tu contraseña caducó durante las vacaciones. Te ayudo a restablecerla.'),
        (5, 'soporte', 'INTERNO', 262, 'Pedir una fuente de repuesto para no quedarnos sin stock.'),
        (5, 'soporte', 'PUBLICO', 261, 'La conexión ya está restablecida. Seguimos monitoreando.'),
        (6, 'soporte', 'PUBLICO', 149, '¿Puedes compartir la ruta del archivo? Quiero reproducir el error.'),
        (6, 'usuario', 'PUBLICO', 147, 'Está en la carpeta Reportes, es el del mes pasado.'),
        (6, 'soporte', 'PUBLICO', 124, 'El archivo tenía miles de filas vacías con formato. Lo limpié y ahora abre bien.'),
        (7, 'admin', 'INTERNO', 120, 'El corte coincide con la renovación del certificado. Ajustar el tiempo de sesión.'),
        (8, 'soporte', 'PUBLICO', 97, 'Se actualizó el firmware y pasó la prueba de carga.'),
        (8, 'usuario', 'PUBLICO', 72, 'Volvió a apagarse hoy durante una reunión.'),
        (8, 'soporte', 'INTERNO', 48, 'Probable falla de la batería. Verificar si sigue en garantía.'),
        (9, 'soporte', 'PUBLICO', 24, 'Cinco de las ocho cuentas ya están activas. Continúo con las restantes.'),
        (10, 'soporte', 'PUBLICO', 25, 'Voy a medir la señal en la sala y probar otro canal.'),
        (12, 'soporte', 'PUBLICO', 15, 'Estoy esperando la aprobación de la persona responsable de la carpeta.')
    ) AS c(n, autor, tipo, horas, comentario)
    JOIN demo_ticket d ON d.n = c.n
    JOIN helpdesk.ticket t ON t.codigo = d.codigo
    JOIN demo_usuario u ON u.alias = c.autor
    ORDER BY c.horas DESC;

    -- Historial con las mismas acciones y observaciones que registra TicketService
    INSERT INTO helpdesk.ticket_historial (ticket_id, usuario_id, accion, estado_anteior, estado_nuevo,
                                           prioridad_nueva, usuario_asignado_nuevo, observacion, fecha_creacion)
    SELECT e.ticket_id, e.usuario_id, e.accion, e.estado_anterior, e.estado_nuevo,
           e.prioridad, e.asignado_id, e.observacion, e.fecha
    FROM (
        SELECT t.id AS ticket_id, t.usuario_creacion AS usuario_id, 'CREACION' AS accion,
               NULL AS estado_anterior, 'REGISTRADO' AS estado_nuevo, t.prioridad AS prioridad,
               NULL::bigint AS asignado_id, 'CREACION' AS observacion, t.fecha_creacion AS fecha, 1 AS orden
        FROM helpdesk.ticket t
        UNION ALL
        SELECT t.id, (SELECT id FROM demo_usuario WHERE alias = 'admin'), 'ASIGNACION',
               'REGISTRADO', 'ASIGNADO', NULL, t.usuario_asignado, 'ASIGNACION', t.fecha_asignacion, 2
        FROM helpdesk.ticket t WHERE t.fecha_asignacion IS NOT NULL
        UNION ALL
        SELECT t.id, t.usuario_asignado, 'CAMBIO_ESTADO',
               'ASIGNADO', 'EN_PROCESO', NULL, t.usuario_asignado, 'CAMBIO DE ESTADO DEL TICKET', t.fecha_inicio_atencion, 3
        FROM helpdesk.ticket t WHERE t.fecha_inicio_atencion IS NOT NULL
        UNION ALL
        SELECT t.id, t.usuario_asignado, 'CAMBIO_ESTADO',
               'EN_PROCESO', 'RESUELTO', NULL, t.usuario_asignado, 'CAMBIO DE ESTADO DEL TICKET', t.fecha_resolucion, 4
        FROM helpdesk.ticket t WHERE t.fecha_resolucion IS NOT NULL
        UNION ALL
        SELECT t.id, t.usuario_finalizado, 'CIERRE',
               'RESUELTO', 'CERRADO', NULL, t.usuario_asignado, 'TICKET CERRADO CON SOLUCIÓN', t.fecha_cierre, 5
        FROM helpdesk.ticket t WHERE t.fecha_cierre IS NOT NULL
        UNION ALL
        SELECT t.id, u.id, 'CAMBIO_ESTADO',
               CASE t.estado WHEN 'ANULADO' THEN 'REGISTRADO' ELSE 'RESUELTO' END, t.estado,
               NULL, t.usuario_asignado, 'CAMBIO DE ESTADO DEL TICKET',
               LOCALTIMESTAMP - make_interval(hours => CASE t.estado WHEN 'ANULADO' THEN 300 ELSE 70 END), 6
        FROM helpdesk.ticket t
        JOIN demo_usuario u ON u.alias = 'soporte'
        WHERE t.estado IN ('ANULADO', 'REABIERTO')
        UNION ALL
        SELECT c.ticket_id, c.usuario_id, 'COMENTARIO', NULL, NULL, NULL, t.usuario_asignado,
               CASE c.tipo WHEN 'INTERNO' THEN 'COMENTARIO INTERNO AGREGADO' ELSE 'COMENTARIO AGREGADO' END,
               c.fecha_creacion, 7
        FROM helpdesk.ticket_comentario c
        JOIN helpdesk.ticket t ON t.id = c.ticket_id
    ) e
    ORDER BY e.fecha, e.orden;
END
$$;
