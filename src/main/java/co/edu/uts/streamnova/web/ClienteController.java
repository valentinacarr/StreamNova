package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * HU-09: el cliente confirma la compra y pasa a la pasarela.
 * HU-10: ve sus datos de acceso cuando el pago se aprueba (solo el titular).
 * HU-11: ve solo sus compras. HU-12 (adelanto): ve sus suscripciones y días restantes.
 */
@Controller
@RequestMapping("/cliente")
public class ClienteController {

    private final PlanRepository planes;
    private final OrdenRepository ordenes;
    private final UsuarioRepository usuarios;
    private final SuscripcionRepository suscripciones;
    private final CredencialAccesoRepository credenciales;
    private final CorreoSalienteRepository correos;
    private final CuponRepository cupones;
    private final AuditoriaDao auditoria;

    public ClienteController(PlanRepository planes, OrdenRepository ordenes, UsuarioRepository usuarios,
                             SuscripcionRepository suscripciones, CredencialAccesoRepository credenciales,
                             CorreoSalienteRepository correos, CuponRepository cupones, AuditoriaDao auditoria) {
        this.cupones = cupones;
        this.planes = planes;
        this.ordenes = ordenes;
        this.usuarios = usuarios;
        this.suscripciones = suscripciones;
        this.credenciales = credenciales;
        this.correos = correos;
        this.auditoria = auditoria;
    }

    @PostMapping("/comprar/{planId}")
    @Transactional
    public String comprar(@PathVariable Long planId, Principal principal) {
        Plan plan = planes.findById(planId).orElse(null);
        Usuario cliente = usuarios.findByCorreoIgnoreCase(principal.getName()).orElseThrow();
        try {
            if (plan == null) throw new ReglaNegocioException(CodigoError.PLAN_NO_DISPONIBLE);
            Orden orden = ordenes.save(new Orden(cliente, plan));                 // REQ-STR-028
            auditoria.registrar(cliente.getCorreo(), "ORDEN_CREADA", "Orden", orden.getCodigo(),
                    null, "PENDIENTE", plan.getNombre() + " por $" + orden.getMontoCop());
            // Antes de pagar, el cliente ve el resumen y puede aplicar un cupón (HU-14)
            return "redirect:/cliente/compras/" + orden.getCodigo();
        } catch (ReglaNegocioException e) {                                       // REQ-STR-030
            return "redirect:/catalogo?error=" + e.getCodigo().name();
        }
    }

    /** HU-14: aplicar un cupón vigente, no usado antes y no acumulable (RN-05). */
    @PostMapping("/compras/{codigo}/cupon")
    @Transactional
    public String aplicarCupon(@PathVariable String codigo, @RequestParam("cupon") String codigoCupon,
                               Principal principal, Model model, HttpServletResponse res, RedirectAttributes flash) {
        Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
        if (orden == null || !orden.perteneceA(principal.getName())) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            model.addAttribute("error", CodigoError.ACCESO_DENEGADO);
            return "error-negocio";
        }
        try {
            if (orden.getCupon() != null) throw new ReglaNegocioException(CodigoError.CUPON_NO_ACUMULABLE);
            Cupon cupon = cupones.findByCodigoIgnoreCase(codigoCupon.trim())
                    .orElseThrow(() -> new ReglaNegocioException(CodigoError.CUPON_INVALIDO));
            if (ordenes.existsByClienteIdAndCuponIdAndEstadoNot(orden.getCliente().getId(), cupon.getId(), EstadoOrden.FALLIDA)) {
                throw new ReglaNegocioException(CodigoError.CUPON_YA_USADO);
            }
            long antes = orden.getMontoCop();
            orden.aplicarCupon(cupon, LocalDate.now(Formato.BOGOTA));
            ordenes.save(orden);
            auditoria.registrar(principal.getName(), "CUPON_APLICADO", "Orden", orden.getCodigo(),
                    "$" + antes, "$" + orden.getMontoCop(), cupon.getCodigo() + " (" + cupon.getPorcentaje() + " %)");
            flash.addFlashAttribute("ok", "Cupón " + cupon.getCodigo() + " aplicado: ahorras " + cupon.getPorcentaje() + " %.");
        } catch (ReglaNegocioException e) {                                // REQ-STR-045/046
            flash.addFlashAttribute("error", e.getCodigo());
        }
        return "redirect:/cliente/compras/" + orden.getCodigo();
    }

    @GetMapping("/compras")
    public String compras(Principal principal, Model model) {
        model.addAttribute("ordenes", ordenes.findByClienteCorreoIgnoreCaseOrderByCreadaEnDesc(principal.getName()));
        return "cliente/compras";
    }

    /** Detalle de una compra. Si está PAGADA, muestra los datos de acceso solo al titular (RN-04). */
    @GetMapping("/compras/{codigo}")
    public String detalle(@PathVariable String codigo, Principal principal, Model model, HttpServletResponse res) {
        Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
        if (orden == null || !orden.perteneceA(principal.getName())) {   // REQ-STR-038
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            model.addAttribute("error", CodigoError.ACCESO_DENEGADO);
            return "error-negocio";
        }
        model.addAttribute("orden", orden);
        suscripciones.findByOrdenId(orden.getId()).ifPresent(s -> {
            model.addAttribute("suscripcion", s);
            model.addAttribute("diasRestantes", s.diasRestantes(Instant.now()));
            credenciales.findBySuscripcionId(s.getId()).ifPresent(c -> model.addAttribute("credencial", c));
        });
        return "cliente/orden";
    }

    @GetMapping("/suscripciones")
    @Transactional
    public String misSuscripciones(Principal principal, Model model) {
        Instant ahora = Instant.now();
        List<Suscripcion> lista = suscripciones.findByClienteCorreoIgnoreCaseOrderByFechaVencimientoDesc(principal.getName());
        for (Suscripcion s : lista) {                         // REQ-STR-041 (al consultar)
            if (s.actualizarEstado(ahora)) suscripciones.save(s);
        }
        model.addAttribute("suscripciones", lista);
        model.addAttribute("ahora", ahora);
        return "cliente/suscripciones";
    }

    /** Bandeja del servicio de correo simulado: solo los correos dirigidos al usuario. */
    @GetMapping("/correos")
    public String misCorreos(Principal principal, Model model) {
        model.addAttribute("correos", correos.findByDestinatarioIgnoreCaseOrderByEnviadoEnDesc(principal.getName()));
        return "cliente/correos";
    }
}
