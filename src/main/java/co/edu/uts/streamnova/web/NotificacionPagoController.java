package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Instant;

/**
 * HU-10: recibe la notificación de la pasarela y, si el pago fue aprobado, entrega el acceso.
 * Endpoint MVC interno (formulario), no REST. Sin capa Service: usa repositorios y el DAO.
 */
@Controller
public class NotificacionPagoController {

    private final OrdenRepository ordenes;
    private final NotificacionPagoRepository notificaciones;
    private final SuscripcionRepository suscripciones;
    private final CredencialAccesoRepository credenciales;
    private final CorreoSalienteRepository correos;
    private final AuditoriaDao auditoria;
    private final Formato fmt;
    private final String secreto;

    public NotificacionPagoController(OrdenRepository ordenes, NotificacionPagoRepository notificaciones,
                                      SuscripcionRepository suscripciones, CredencialAccesoRepository credenciales,
                                      CorreoSalienteRepository correos, AuditoriaDao auditoria, Formato fmt,
                                      @Value("${streamnova.pasarela.secreto}") String secreto) {
        this.ordenes = ordenes;
        this.notificaciones = notificaciones;
        this.suscripciones = suscripciones;
        this.credenciales = credenciales;
        this.correos = correos;
        this.auditoria = auditoria;
        this.fmt = fmt;
        this.secreto = secreto;
    }

    @PostMapping("/pagos/notificacion")
    @Transactional
    public String recibir(@RequestParam String transaccionId, @RequestParam String referencia,
                          @RequestParam String estado, @RequestParam long montoCop, @RequestParam String firma,
                          Model model, HttpServletResponse res) {
        Orden orden = ordenes.findByCodigoIgnoreCase(referencia).orElse(null);

        // REQ-STR-035: sin firma válida (o con un monto distinto al de la orden) se rechaza y se audita
        boolean firmaValida = FirmaPasarela.esValida(transaccionId, referencia, estado, montoCop, secreto, firma);
        if (orden == null || !firmaValida || orden.getMontoCop() != montoCop) {
            auditoria.registrar("pasarela", "NOTIFICACION_RECHAZADA", "Orden", referencia, null, null,
                    "FIRMA_INVALIDA en transacción " + transaccionId);
            res.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("error", CodigoError.FIRMA_INVALIDA);
            return "error-negocio";
        }

        // REQ-STR-034: una notificación ya procesada se ignora, sin segunda entrega
        if (notificaciones.existsByTransaccionId(transaccionId) || orden.getEstado() != EstadoOrden.PENDIENTE) {
            auditoria.registrar("pasarela", "NOTIFICACION_IGNORADA", "Orden", referencia,
                    orden.getEstado().name(), orden.getEstado().name(), "Ya procesada: " + transaccionId);
            return "redirect:/cliente/compras/" + orden.getCodigo();
        }
        notificaciones.save(new NotificacionPago(transaccionId, orden, estado, montoCop));

        Instant ahora = Instant.now();
        boolean aprobado = "APPROVED".equals(estado);
        orden.registrarResultadoPago(aprobado);                       // REQ-STR-032 / 033
        ordenes.save(orden);
        auditoria.registrar("pasarela", "ORDEN_ESTADO", "Orden", orden.getCodigo(),
                "PENDIENTE", orden.getEstado().name(), "Pasarela: " + estado + " (" + transaccionId + ")"); // REQ-STR-031

        if (aprobado) {
            Suscripcion s = suscripciones.save(Suscripcion.activar(orden, ahora));
            credenciales.save(CredencialAcceso.generar(s, ahora));                // RN-04
            auditoria.registrar("pasarela", "SUSCRIPCION_ACTIVADA", "Suscripcion", s.getId(), null,
                    "VIGENTE hasta " + fmt.utc(s.getFechaVencimiento()), orden.getCodigo());
            correos.save(new CorreoSaliente(orden.getCliente().getCorreo(),              // REQ-STR-036
                    "StreamNova: confirmación de tu compra " + orden.getCodigo(),
                    "Hola " + orden.getCliente().getNombre() + ",\n\n"
                            + "Tu pago fue aprobado.\n"
                            + "Plan: " + orden.getPlan().getNombre() + "\n"
                            + "Monto: " + fmt.cop(orden.getMontoCop()) + " COP\n"
                            + "Vence: " + fmt.fecha(s.getFechaVencimiento()) + "\n\n"
                            + "Tus datos de acceso están en StreamNova > Mis suscripciones.\n"
                            + "Por seguridad no los enviamos en este correo.",
                    "CONFIRMACION_COMPRA"));
        }
        return "redirect:/cliente/compras/" + orden.getCodigo();
    }
}
