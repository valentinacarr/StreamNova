package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * HU-16: el agente encuentra las compras de un cliente por correo o código de orden.
 * HU-17: reenvía el acceso al correo del titular sin verlo nunca (RN-04).
 */
@Controller
@RequestMapping("/soporte")
public class SoporteController {

    private final OrdenRepository ordenes;
    private final SuscripcionRepository suscripciones;
    private final CredencialAccesoRepository credenciales;
    private final CorreoSalienteRepository correos;
    private final ReenvioAccesoRepository reenvios;
    private final AuditoriaDao auditoria;

    public SoporteController(OrdenRepository ordenes, SuscripcionRepository suscripciones,
                             CredencialAccesoRepository credenciales, CorreoSalienteRepository correos,
                             ReenvioAccesoRepository reenvios, AuditoriaDao auditoria) {
        this.ordenes = ordenes;
        this.suscripciones = suscripciones;
        this.credenciales = credenciales;
        this.correos = correos;
        this.reenvios = reenvios;
        this.auditoria = auditoria;
    }

    @GetMapping
    public String buscar(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("q", q);
        if (q == null || q.isBlank()) return "soporte/buscar";

        String termino = q.trim();
        List<Orden> resultado = termino.contains("@")
                ? ordenes.findByClienteCorreoIgnoreCaseOrderByCreadaEnDesc(termino)
                : ordenes.findByCodigoIgnoreCase(termino).map(List::of).orElse(List.of());
        if (resultado.isEmpty() && !model.containsAttribute("error")) {
            model.addAttribute("error", CodigoError.SIN_RESULTADOS);   // REQ-STR-050
        }
        model.addAttribute("ordenes", resultado);
        return "soporte/buscar";
    }

    /** REQ-STR-051/052/053: solo órdenes PAGADA, máximo 3 reenvíos por orden en 24 h, y se audita. */
    @PostMapping("/reenviar/{codigo}")
    @Transactional
    public String reenviar(@PathVariable String codigo, @RequestParam(required = false) String q,
                           Principal principal, RedirectAttributes flash) {
        String volver = "redirect:/soporte?q=" + URLEncoder.encode(q == null || q.isBlank() ? codigo : q, StandardCharsets.UTF_8);
        Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
        try {
            if (orden == null || orden.getEstado() != EstadoOrden.PAGADA) {
                throw new ReglaNegocioException(CodigoError.ORDEN_NO_PAGADA);
            }
            if (reenvios.countByOrdenIdAndEnviadoEnAfter(orden.getId(), Instant.now().minus(Duration.ofHours(24)))
                    >= ReenvioAcceso.MAX_REENVIOS_24H) {
                throw new ReglaNegocioException(CodigoError.LIMITE_REENVIOS);
            }
            Suscripcion s = suscripciones.findByOrdenId(orden.getId())
                    .orElseThrow(() -> new ReglaNegocioException(CodigoError.ORDEN_NO_PAGADA));
            CredencialAcceso c = credenciales.findBySuscripcionId(s.getId())
                    .orElseThrow(() -> new ReglaNegocioException(CodigoError.ORDEN_NO_PAGADA));
            // Los datos viajan solo al correo del titular; el agente nunca los ve.
            correos.save(new CorreoSaliente(orden.getCliente().getCorreo(),
                    "StreamNova: tus datos de acceso de " + orden.getPlan().getNombre(),
                    "Hola " + orden.getCliente().getNombre() + ",\n\n"
                            + "Soporte reenvió tus datos de acceso a pedido tuyo.\n"
                            + "Usuario: " + c.getUsuarioServicio() + "\n"
                            + "Contraseña: " + c.getClaveServicio() + "\n\n"
                            + "Orden " + orden.getCodigo() + ". Si no lo pediste, cambia tu contraseña.",
                    "REENVIO_ACCESO"));
            reenvios.save(new ReenvioAcceso(orden, principal.getName()));
            auditoria.registrar(principal.getName(), "ACCESO_REENVIADO", "Orden", orden.getCodigo(), null,
                    "Enviado al titular", orden.getCliente().getCorreo());
            flash.addFlashAttribute("ok", "Se reenviaron los datos de acceso al correo del titular de " + orden.getCodigo() + ".");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getCodigo());
        }
        return volver;
    }
}
