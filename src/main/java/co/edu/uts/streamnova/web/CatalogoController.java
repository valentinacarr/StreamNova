package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.EstadoPlan;
import co.edu.uts.streamnova.dominio.Plan;
import co.edu.uts.streamnova.repositorio.PlanRepository;
import co.edu.uts.streamnova.repositorio.ServicioStreamingRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** HU-05: comparar los planes disponibles por precio, duración y pantallas. */
@Controller
public class CatalogoController {

    private final PlanRepository planes;
    private final ServicioStreamingRepository servicios;

    public CatalogoController(PlanRepository planes, ServicioStreamingRepository servicios) {
        this.planes = planes;
        this.servicios = servicios;
    }

    @GetMapping("/catalogo")
    public String catalogo(@RequestParam(required = false) Long servicio,
                           @RequestParam(defaultValue = "precio") String orden,
                           @RequestParam(required = false) String error,
                           Model model) {
        // REQ-STR-016/017: solo planes a la venta
        List<Plan> lista = new ArrayList<>(servicio == null
                ? planes.findByEstadoOrderByPrecioCopAsc(EstadoPlan.A_LA_VENTA)
                : planes.findByEstadoAndServicioIdOrderByPrecioCopAsc(EstadoPlan.A_LA_VENTA, servicio));
        if ("pantallas".equals(orden)) {
            lista.sort(Comparator.comparingInt(Plan::getPantallas).reversed()
                    .thenComparingLong(Plan::getPrecioCop));
        }
        model.addAttribute("planes", lista);
        model.addAttribute("servicios", servicios.findAllByOrderByNombreAsc());
        model.addAttribute("servicioSel", servicio);
        model.addAttribute("orden", orden);
        if (CodigoError.PLAN_NO_DISPONIBLE.name().equals(error)) {
            model.addAttribute("error", CodigoError.PLAN_NO_DISPONIBLE);
        }
        return "catalogo";
    }

    @GetMapping("/catalogo/{id}")
    public String ficha(@PathVariable Long id, Model model, HttpServletResponse res) {
        Plan plan = planes.findById(id).orElse(null);
        if (plan == null || !plan.estaALaVenta()) {          // AC-017.1
            res.setStatus(HttpServletResponse.SC_NOT_FOUND);
            model.addAttribute("error", CodigoError.PLAN_NO_DISPONIBLE);
            return "error-negocio";
        }
        model.addAttribute("plan", plan);
        return "plan";
    }
}
