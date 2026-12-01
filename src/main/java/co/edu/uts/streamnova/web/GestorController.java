package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.PlanRepository;
import co.edu.uts.streamnova.repositorio.ServicioStreamingRepository;
import co.edu.uts.streamnova.repositorio.SuscripcionRepository;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** HU-07 (publicar y ajustar planes), HU-08 (retirar planes) y carga masiva de planes por CSV. */
@Controller
@RequestMapping("/gestor")
public class GestorController {

    private final PlanRepository planes;
    private final ServicioStreamingRepository servicios;
    private final SuscripcionRepository suscripciones;
    private final AuditoriaDao auditoria;

    public GestorController(PlanRepository planes, ServicioStreamingRepository servicios,
                            SuscripcionRepository suscripciones, AuditoriaDao auditoria) {
        this.planes = planes;
        this.servicios = servicios;
        this.suscripciones = suscripciones;
        this.auditoria = auditoria;
    }

    // ---------- HU-07: títulos destacados del plan (máximo 5) ----------

    @GetMapping("/planes/{id}/titulos")
    public String titulos(@PathVariable Long id, Model model) {
        model.addAttribute("plan", planes.findById(id).orElseThrow());
        if (!model.containsAttribute("form")) model.addAttribute("form", new TituloForm());
        model.addAttribute("max", Plan.MAX_TITULOS);
        return "gestor/titulos";
    }

    @PostMapping("/planes/{id}/titulos")
    @Transactional
    public String destacar(@PathVariable Long id, @Valid @ModelAttribute("form") TituloForm form, BindingResult br,
                           Model model, Principal principal, RedirectAttributes flash) {
        Plan p = planes.findById(id).orElseThrow();
        model.addAttribute("plan", p);
        model.addAttribute("max", Plan.MAX_TITULOS);
        if (br.hasErrors()) return "gestor/titulos";
        try {
            if (form.getPosterUrl() != null && !form.getPosterUrl().isBlank()
                    && !form.getPosterUrl().trim().startsWith("https://")) {
                throw new ReglaNegocioException(CodigoError.URL_INVALIDA);
            }
            p.destacarTitulo(form.getTitulo(), form.getSinopsis(), form.getPosterUrl(), form.getTmdbId());
            planes.save(p);
        } catch (ReglaNegocioException e) {                                  // REQ-STR-024
            model.addAttribute("error", e.getCodigo());
            return "gestor/titulos";
        }
        auditoria.registrar(principal.getName(), "TITULO_DESTACADO", "Plan", p.getId(), null,
                form.getTitulo(), p.getTitulos().size() + " de " + Plan.MAX_TITULOS + " títulos");
        flash.addFlashAttribute("ok", "Título destacado: " + form.getTitulo());
        return "redirect:/gestor/planes/" + id + "/titulos";
    }

    @PostMapping("/planes/{id}/titulos/{tituloId}/quitar")
    @Transactional
    public String quitarTitulo(@PathVariable Long id, @PathVariable Long tituloId, Principal principal,
                               RedirectAttributes flash) {
        Plan p = planes.findById(id).orElseThrow();
        String nombre = p.getTitulos().stream().filter(t -> t.getId().equals(tituloId))
                .map(TituloDestacado::getTitulo).findFirst().orElse(null);
        if (nombre != null && p.quitarTitulo(tituloId)) {
            planes.save(p);
            auditoria.registrar(principal.getName(), "TITULO_QUITADO", "Plan", p.getId(), nombre, null, null);
            flash.addFlashAttribute("ok", "Se quitó el título: " + nombre);
        }
        return "redirect:/gestor/planes/" + id + "/titulos";
    }

    @GetMapping("/planes")
    public String lista(Model model) {
        model.addAttribute("planes", planes.findAllByOrderByServicioNombreAscPrecioCopAsc());
        return "gestor/planes";
    }

    @GetMapping("/planes/nuevo")
    public String nuevo(Model model) {
        PlanForm f = new PlanForm();
        f.setPantallas(1);
        model.addAttribute("form", f);
        model.addAttribute("servicios", servicios.findAllByOrderByNombreAsc());
        return "gestor/plan-form";
    }

    @GetMapping("/planes/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Plan p = planes.findById(id).orElseThrow();
        PlanForm f = new PlanForm();
        f.setId(p.getId());
        f.setServicio(p.getServicio().getNombre());
        f.setNombre(p.getNombre());
        f.setDescripcion(p.getDescripcion());
        f.setPrecioCop(p.getPrecioCop());
        f.setPantallas(p.getPantallas());
        model.addAttribute("form", f);
        model.addAttribute("servicios", servicios.findAllByOrderByNombreAsc());
        return "gestor/plan-form";
    }

    @PostMapping("/planes/guardar")
    @Transactional
    public String guardar(@Valid @ModelAttribute("form") PlanForm form, BindingResult br, Model model,
                          Principal principal, RedirectAttributes flash) {
        model.addAttribute("servicios", servicios.findAllByOrderByNombreAsc());
        if (form.getId() != null && (form.getMotivo() == null || form.getMotivo().isBlank())) {
            br.rejectValue("motivo", "motivo", "Indica el motivo del cambio (queda en la auditoría).");
        }
        if (br.hasErrors()) return "gestor/plan-form";

        ServicioStreaming servicio = obtenerServicio(form.getServicio());
        try {
            if (form.getId() == null) {
                Plan p = planes.save(new Plan(servicio, form.getNombre(), form.getDescripcion(),
                        form.getPrecioCop(), form.getPantallas()));
                auditoria.registrar(principal.getName(), "PLAN_PUBLICADO", "Plan", p.getId(),
                        null, p.resumen(), form.getMotivo());
                flash.addFlashAttribute("ok", "Plan publicado: " + p.getNombre());
            } else {
                Plan p = planes.findById(form.getId()).orElseThrow();
                String antes = p.resumen();
                p.actualizar(servicio, form.getNombre(), form.getDescripcion(), form.getPrecioCop(), form.getPantallas());
                planes.save(p);
                auditoria.registrar(principal.getName(), "PLAN_AJUSTADO", "Plan", p.getId(),
                        antes, p.resumen(), form.getMotivo());                         // REQ-STR-025
                flash.addFlashAttribute("ok", "Plan actualizado: " + p.getNombre());
            }
        } catch (ReglaNegocioException e) {                                           // REQ-STR-022
            model.addAttribute("error", e.getCodigo());
            return "gestor/plan-form";
        }
        return "redirect:/gestor/planes";
    }

    /** REQ-STR-027: antes de retirar se muestran las suscripciones vigentes y se pide confirmación. */
    @GetMapping("/planes/{id}/retirar")
    public String confirmarRetiro(@PathVariable Long id, Model model) {
        Plan p = planes.findById(id).orElseThrow();
        model.addAttribute("plan", p);
        model.addAttribute("vigentes", suscripciones.countByPlanIdAndFechaVencimientoAfter(id, Instant.now()));
        return "gestor/retirar";
    }

    @PostMapping("/planes/{id}/retirar")
    @Transactional
    public String retirar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                          Principal principal, RedirectAttributes flash) {
        Plan p = planes.findById(id).orElseThrow();
        String antes = p.getEstado().name();
        p.retirar();                                                                  // REQ-STR-026
        planes.save(p);
        auditoria.registrar(principal.getName(), "PLAN_RETIRADO", "Plan", p.getId(), antes, p.getEstado().name(), motivo);
        flash.addFlashAttribute("ok", "Plan retirado de la venta: " + p.getNombre() + ". Las suscripciones vigentes continúan.");
        return "redirect:/gestor/planes";
    }

    @PostMapping("/planes/{id}/reactivar")
    @Transactional
    public String reactivar(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        Plan p = planes.findById(id).orElseThrow();
        String antes = p.getEstado().name();
        p.volverAVender();
        planes.save(p);
        auditoria.registrar(principal.getName(), "PLAN_REACTIVADO", "Plan", p.getId(), antes, p.getEstado().name(), null);
        flash.addFlashAttribute("ok", "Plan de nuevo a la venta: " + p.getNombre());
        return "redirect:/gestor/planes";
    }

    /**
     * Carga de datos local: CSV con columnas servicio;nombre;precio_cop;pantallas;descripcion
     * (primera fila = encabezado). Cada fila pasa por las mismas reglas del formulario.
     */
    @PostMapping("/planes/cargar")
    @Transactional
    public String cargarCsv(@RequestParam("archivo") MultipartFile archivo, Principal principal,
                            RedirectAttributes flash) throws IOException {
        if (archivo.isEmpty()) {
            flash.addFlashAttribute("error", CodigoError.ARCHIVO_INVALIDO);
            return "redirect:/gestor/planes";
        }
        int cargados = 0;
        List<String> errores = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(archivo.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            int n = 0;
            while ((linea = r.readLine()) != null) {
                n++;
                if (n == 1 || linea.isBlank()) continue;
                String[] c = linea.split("[;,]", 5);
                try {
                    if (c.length < 4) throw new ReglaNegocioException(CodigoError.ARCHIVO_INVALIDO);
                    Plan p = planes.save(new Plan(obtenerServicio(c[0]), c[1].trim(),
                            c.length > 4 ? c[4].trim() : null,
                            Long.parseLong(c[2].trim()), Integer.parseInt(c[3].trim())));
                    auditoria.registrar(principal.getName(), "PLAN_PUBLICADO", "Plan", p.getId(),
                            null, p.resumen(), "Carga CSV: " + archivo.getOriginalFilename());
                    cargados++;
                } catch (NumberFormatException e) {
                    errores.add("Fila " + n + ": " + CodigoError.ARCHIVO_INVALIDO.name());
                } catch (ReglaNegocioException e) {
                    errores.add("Fila " + n + ": " + e.getCodigo().name());
                }
            }
        }
        flash.addFlashAttribute("ok", cargados + " plan(es) cargado(s) desde " + archivo.getOriginalFilename());
        if (!errores.isEmpty()) flash.addFlashAttribute("erroresCsv", errores);
        return "redirect:/gestor/planes";
    }

    private ServicioStreaming obtenerServicio(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim();
        if (limpio.isEmpty()) throw new ReglaNegocioException(CodigoError.ARCHIVO_INVALIDO);
        return servicios.findByNombreIgnoreCase(limpio)
                .orElseGet(() -> servicios.save(new ServicioStreaming(limpio)));
    }

    public static class TituloForm {
        @NotBlank(message = "Escribe el título.")
        @Size(max = 150)
        private String titulo;
        @Size(max = 1000, message = "Máximo 1000 caracteres.")
        private String sinopsis;
        @Size(max = 500)
        private String posterUrl;
        private Integer tmdbId;

        public String getTitulo() { return titulo; }
        public void setTitulo(String titulo) { this.titulo = titulo; }
        public String getSinopsis() { return sinopsis; }
        public void setSinopsis(String sinopsis) { this.sinopsis = sinopsis; }
        public String getPosterUrl() { return posterUrl; }
        public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
        public Integer getTmdbId() { return tmdbId; }
        public void setTmdbId(Integer tmdbId) { this.tmdbId = tmdbId; }
    }

    public static class PlanForm {
        private Long id;
        @NotBlank(message = "Indica el servicio de streaming.")
        private String servicio;
        @NotBlank(message = "Escribe el nombre del plan.")
        private String nombre;
        private String descripcion;
        @NotNull(message = "Escribe el precio en COP.")
        private Long precioCop;
        @NotNull(message = "Indica el número de pantallas.")
        private Integer pantallas;
        private String motivo;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getServicio() { return servicio; }
        public void setServicio(String servicio) { this.servicio = servicio; }
        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public String getDescripcion() { return descripcion; }
        public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
        public Long getPrecioCop() { return precioCop; }
        public void setPrecioCop(Long precioCop) { this.precioCop = precioCop; }
        public Integer getPantallas() { return pantallas; }
        public void setPantallas(Integer pantallas) { this.pantallas = pantallas; }
        public String getMotivo() { return motivo; }
        public void setMotivo(String motivo) { this.motivo = motivo; }
    }
}
