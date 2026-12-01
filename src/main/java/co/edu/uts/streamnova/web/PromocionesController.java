package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dao.ReporteVentasDao;
import co.edu.uts.streamnova.dao.VentaPorPlan;
import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.Cupon;
import co.edu.uts.streamnova.dominio.EstadoOrden;
import co.edu.uts.streamnova.dominio.ReglaNegocioException;
import co.edu.uts.streamnova.repositorio.CuponRepository;
import co.edu.uts.streamnova.repositorio.OrdenRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** HU-15 (lanzar promociones) y HU-20 (ventas por plan) del Gestor de catálogo. */
@Controller
@RequestMapping("/gestor")
public class PromocionesController {

    private final CuponRepository cupones;
    private final OrdenRepository ordenes;
    private final ReporteVentasDao reporte;
    private final AuditoriaDao auditoria;

    public PromocionesController(CuponRepository cupones, OrdenRepository ordenes, ReporteVentasDao reporte,
                                 AuditoriaDao auditoria) {
        this.cupones = cupones;
        this.ordenes = ordenes;
        this.reporte = reporte;
        this.auditoria = auditoria;
    }

    @GetMapping("/cupones")
    public String cupones(Model model) {
        List<Cupon> lista = cupones.findAllByOrderByFechaFinDesc();
        Map<Long, Long> usos = new HashMap<>();
        lista.forEach(c -> usos.put(c.getId(), ordenes.countByCuponIdAndEstado(c.getId(), EstadoOrden.PAGADA)));
        model.addAttribute("cupones", lista);
        model.addAttribute("usos", usos);
        model.addAttribute("hoy", LocalDate.now(Formato.BOGOTA));
        return "gestor/cupones";
    }

    /** REQ-STR-047/048: código único, porcentaje entre 1 y 50 y fecha de fin. */
    @PostMapping("/cupones")
    @Transactional
    public String lanzar(@RequestParam String codigo, @RequestParam(required = false) Integer porcentaje,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                         Principal principal, RedirectAttributes flash) {
        try {
            if (cupones.existsByCodigoIgnoreCase(codigo.trim())) throw new ReglaNegocioException(CodigoError.CUPON_INVALIDO);
            Cupon c = cupones.save(new Cupon(codigo, porcentaje == null ? 0 : porcentaje, fechaFin,
                    LocalDate.now(Formato.BOGOTA), principal.getName()));
            auditoria.registrar(principal.getName(), "CUPON_CREADO", "Cupon", c.getCodigo(), null,
                    c.getPorcentaje() + " % hasta " + c.getFechaFin(), null);
            flash.addFlashAttribute("ok", "Promoción " + c.getCodigo() + " lanzada: " + c.getPorcentaje() + " % hasta el " + c.getFechaFin());
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getCodigo());
        }
        return "redirect:/gestor/cupones";
    }

    /** HU-20: órdenes PAGADA y total en COP por plan dentro del rango (por defecto, los últimos 30 días). */
    @GetMapping("/ventas")
    public String ventas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                         Model model) {
        LocalDate hoy = LocalDate.now(Formato.BOGOTA);
        if (hasta == null) hasta = hoy;
        if (desde == null) desde = hasta.minusDays(29);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        if (desde.isAfter(hasta)) {                                          // REQ-STR-059
            model.addAttribute("error", CodigoError.RANGO_INVALIDO);
            model.addAttribute("filas", List.of());
            return "gestor/ventas";
        }
        List<VentaPorPlan> filas = reporte.ventasPorPlan(desde.atStartOfDay(Formato.BOGOTA).toInstant(),
                hasta.plusDays(1).atStartOfDay(Formato.BOGOTA).toInstant());
        long max = filas.stream().mapToLong(VentaPorPlan::totalCop).max().orElse(1);
        model.addAttribute("filas", filas);
        model.addAttribute("max", Math.max(max, 1));
        model.addAttribute("totalOrdenes", filas.stream().mapToLong(VentaPorPlan::ordenes).sum());
        model.addAttribute("totalCop", filas.stream().mapToLong(VentaPorPlan::totalCop).sum());
        return "gestor/ventas";
    }
}
