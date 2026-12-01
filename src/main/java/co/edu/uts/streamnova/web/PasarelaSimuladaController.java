package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.EstadoOrden;
import co.edu.uts.streamnova.dominio.FirmaPasarela;
import co.edu.uts.streamnova.dominio.Orden;
import co.edu.uts.streamnova.repositorio.OrdenRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.UUID;

/**
 * Pasarela de pagos SIMULADA (sandbox local), en lugar de Wompi.
 * Imita su flujo: el cliente paga en la página de la pasarela y la pasarela envía una
 * notificación FIRMADA a StreamNova (/pagos/notificacion). Todo con vistas MVC, sin REST.
 */
@Controller
@RequestMapping("/pasarela")
public class PasarelaSimuladaController {

    private final OrdenRepository ordenes;
    private final AuditoriaDao auditoria;
    private final String secreto;

    public PasarelaSimuladaController(OrdenRepository ordenes, AuditoriaDao auditoria,
                                      @Value("${streamnova.pasarela.secreto}") String secreto) {
        this.ordenes = ordenes;
        this.auditoria = auditoria;
        this.secreto = secreto;
    }

    @GetMapping("/checkout/{codigo}")
    public String checkout(@PathVariable String codigo, Principal principal, Model model, HttpServletResponse res) {
        Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
        if (orden == null || !orden.perteneceA(principal.getName())) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            model.addAttribute("error", CodigoError.ACCESO_DENEGADO);
            return "error-negocio";
        }
        if (orden.getEstado() != EstadoOrden.PENDIENTE) {
            return "redirect:/cliente/compras/" + orden.getCodigo();
        }
        model.addAttribute("orden", orden);
        return "pasarela/checkout";
    }

    /**
     * El cliente elige el resultado del pago de prueba. La pasarela arma el evento,
     * lo firma y lo envía a StreamNova desde una página que se autoenvía.
     */
    @PostMapping("/checkout/{codigo}")
    public String pagar(@PathVariable String codigo, @RequestParam String resultado,
                        Principal principal, Model model, HttpServletResponse res, RedirectAttributes flash) {
        Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
        if (orden == null || !orden.perteneceA(principal.getName())) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            model.addAttribute("error", CodigoError.ACCESO_DENEGADO);
            return "error-negocio";
        }
        if ("SIN_RESPUESTA".equals(resultado)) {                    // REQ-STR-029
            auditoria.registrar(principal.getName(), "PASARELA_NO_DISPONIBLE", "Orden", orden.getCodigo(),
                    "PENDIENTE", "PENDIENTE", "La pasarela no respondió en 10 s");
            flash.addFlashAttribute("error", CodigoError.PASARELA_NO_DISPONIBLE);
            return "redirect:/pasarela/checkout/" + orden.getCodigo();
        }

        String estado = switch (resultado) {
            case "APROBADO", "FIRMA_ALTERADA" -> "APPROVED";
            case "ERROR" -> "ERROR";
            default -> "DECLINED";
        };
        String transaccionId = "TX-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase();
        String firma = FirmaPasarela.firmar(transaccionId, orden.getCodigo(), estado, orden.getMontoCop(), secreto);
        if ("FIRMA_ALTERADA".equals(resultado)) {
            firma = "0" + firma.substring(1);   // prueba de REQ-STR-035: alguien alteró el evento
        }
        model.addAttribute("transaccionId", transaccionId);
        model.addAttribute("referencia", orden.getCodigo());
        model.addAttribute("estado", estado);
        model.addAttribute("montoCop", orden.getMontoCop());
        model.addAttribute("firma", firma);
        return "pasarela/notificando";
    }
}
