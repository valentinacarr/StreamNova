package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.RegistroAuditoria;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** HU-18 (filtrar la auditoría) y HU-19 (exportar a CSV). Solo lectura: no hay editar ni borrar. */
@Controller
@RequestMapping("/auditor")
public class AuditorController {

    private static final int LIMITE = 500;
    private final AuditoriaDao auditoria;
    private final Formato fmt;

    public AuditorController(AuditoriaDao auditoria, Formato fmt) {
        this.auditoria = auditoria;
        this.fmt = fmt;
    }

    @GetMapping
    public String filtrar(@RequestParam(required = false) String usuario,
                          @RequestParam(required = false) String accion,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                          @RequestParam(required = false) String sinResultados,
                          Model model) {
        List<RegistroAuditoria> registros = consultar(usuario, accion, desde, hasta);
        if (sinResultados != null || registros.isEmpty()) {
            model.addAttribute("error", CodigoError.SIN_RESULTADOS);
        }
        model.addAttribute("registros", registros);
        model.addAttribute("acciones", auditoria.accionesDistintas());
        model.addAttribute("usuario", usuario);
        model.addAttribute("accion", accion);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        return "auditor/auditoria";
    }

    @GetMapping("/exportar")
    public ResponseEntity<String> exportar(@RequestParam(required = false) String usuario,
                           @RequestParam(required = false) String accion,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        List<RegistroAuditoria> registros = consultar(usuario, accion, desde, hasta);
        if (registros.isEmpty()) {                                          // REQ-STR-057: no se genera archivo
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/auditor?sinResultados")).build();
        }
        StringBuilder csv = new StringBuilder("﻿fecha_utc;usuario;accion;entidad;entidad_id;estado_anterior;estado_nuevo;motivo\n");
        for (RegistroAuditoria r : registros) {
            csv.append(String.join(";", fmt.utc(r.getFechaUtc()), c(r.getUsuarioCorreo()), c(r.getAccion()),
                    c(r.getEntidad()), c(r.getEntidadId()), c(r.getEstadoAnterior()), c(r.getEstadoNuevo()),
                    c(r.getMotivo()))).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=auditoria-streamnova.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString());
    }

    private List<RegistroAuditoria> consultar(String usuario, String accion, LocalDate desde, LocalDate hasta) {
        Instant d = desde == null ? null : desde.atStartOfDay(Formato.BOGOTA).toInstant();
        Instant h = hasta == null ? null : hasta.plusDays(1).atStartOfDay(Formato.BOGOTA).toInstant();
        return auditoria.filtrar(usuario, accion, d, h, LIMITE);
    }

    private static String c(String valor) {
        if (valor == null) return "";
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }
}
