package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.EstadoPlan;
import co.edu.uts.streamnova.dominio.Rol;
import co.edu.uts.streamnova.repositorio.PlanRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class InicioController {

    private final PlanRepository planes;

    public InicioController(PlanRepository planes) {
        this.planes = planes;
    }

    @GetMapping("/")
    public String index(Model model) {
        var aLaVenta = planes.findByEstadoOrderByPrecioCopAsc(EstadoPlan.A_LA_VENTA);
        model.addAttribute("planes", aLaVenta.stream().limit(3).toList());
        model.addAttribute("todos", aLaVenta);
        model.addAttribute("totalPlanes", aLaVenta.size());
        model.addAttribute("totalServicios", aLaVenta.stream().map(p -> p.getServicio().getId()).distinct().count());
        return "index";
    }

    /** HU-01: después de entrar, cada rol llega a su propia pantalla. */
    @GetMapping("/inicio")
    public String inicio(Authentication auth) {
        String rol = auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return switch (rol) {
            case Rol.ADMINISTRADOR -> "redirect:/admin/personal";
            case Rol.GESTOR -> "redirect:/gestor/planes";
            case Rol.AGENTE -> "redirect:/soporte";
            case Rol.AUDITOR -> "redirect:/auditor";
            default -> "redirect:/catalogo";
        };
    }

    /** REQ-STR-020: créditos y atribución de TMDB. */
    @GetMapping("/creditos")
    public String creditos() {
        return "creditos";
    }

    /** REQ-STR-015: cualquier acción no permitida para el rol responde ACCESO_DENEGADO (HTTP 403). */
    @RequestMapping("/acceso-denegado")
    public String accesoDenegado(Model model) {
        model.addAttribute("error", CodigoError.ACCESO_DENEGADO);
        return "error-negocio";
    }
}
