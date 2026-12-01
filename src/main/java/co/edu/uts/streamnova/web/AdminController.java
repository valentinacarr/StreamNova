package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.Rol;
import co.edu.uts.streamnova.dominio.Usuario;
import co.edu.uts.streamnova.repositorio.RolRepository;
import co.edu.uts.streamnova.repositorio.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import co.edu.uts.streamnova.programacion.ProcesoDiario;

import java.security.Principal;
import java.time.Instant;

/** HU-04: dar y retirar el acceso al personal con el rol de su función. */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder encoder;
    private final AuditoriaDao auditoria;
    private final ProcesoDiario procesoDiario;

    public AdminController(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder encoder,
                           AuditoriaDao auditoria, ProcesoDiario procesoDiario) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.encoder = encoder;
        this.auditoria = auditoria;
        this.procesoDiario = procesoDiario;
    }

    @GetMapping("/personal")
    public String personal(Model model) {
        if (!model.containsAttribute("form")) model.addAttribute("form", new PersonalForm());
        cargarListas(model);
        return "admin/personal";
    }

    @PostMapping("/personal")
    @Transactional
    public String darAcceso(@Valid @ModelAttribute("form") PersonalForm form, BindingResult br,
                            Model model, Principal principal, RedirectAttributes flash) {
        if (br.hasErrors()) {
            cargarListas(model);
            return "admin/personal";
        }
        if (usuarios.existsByCorreoIgnoreCase(form.getCorreo().trim())) {     // REQ-STR-013
            model.addAttribute("error", CodigoError.CORREO_DUPLICADO);
            cargarListas(model);
            return "admin/personal";
        }
        Rol rol = roles.findByCodigo(form.getRol()).orElseThrow();
        Usuario u = usuarios.save(new Usuario(form.getNombre(), form.getCorreo(),
                encoder.encode(form.getPasswordTemporal()), rol, true));       // REQ-STR-012
        auditoria.registrar(principal.getName(), "ACCESO_OTORGADO", "Usuario", u.getId(),
                null, u.getCorreo() + " / " + rol.getCodigo(), null);
        flash.addFlashAttribute("ok", "Acceso otorgado a " + u.getCorreo() + " con rol " + rol.getNombre());
        return "redirect:/admin/personal";
    }

    @PostMapping("/personal/{id}/retirar")
    @Transactional
    public String retirar(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        Usuario u = usuarios.findById(id).orElseThrow();
        if (u.getCorreo().equalsIgnoreCase(principal.getName())) {
            flash.addFlashAttribute("error", CodigoError.ACCESO_DENEGADO);
            return "redirect:/admin/personal";
        }
        u.retirarAcceso();                                                     // REQ-STR-014
        usuarios.save(u);
        auditoria.registrar(principal.getName(), "ACCESO_RETIRADO", "Usuario", u.getId(),
                "ACTIVO", "SIN ACCESO", u.getCorreo());
        flash.addFlashAttribute("ok", "Se retiró el acceso a " + u.getCorreo() + ". Su historial se conserva.");
        return "redirect:/admin/personal";
    }

    @PostMapping("/personal/{id}/restaurar")
    @Transactional
    public String restaurar(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        Usuario u = usuarios.findById(id).orElseThrow();
        u.restaurarAcceso();
        usuarios.save(u);
        auditoria.registrar(principal.getName(), "ACCESO_RESTAURADO", "Usuario", u.getId(),
                "SIN ACCESO", "ACTIVO", u.getCorreo());
        flash.addFlashAttribute("ok", "Se restauró el acceso a " + u.getCorreo());
        return "redirect:/admin/personal";
    }

    /** HU-12/13: lanzar a mano el proceso diario (también corre solo a las 6:00 a. m.). */
    @PostMapping("/proceso-diario")
    public String procesoDiario(Principal principal, RedirectAttributes flash) {
        ProcesoDiario.Resultado r = procesoDiario.ejecutar(Instant.now(), principal.getName());
        flash.addFlashAttribute("ok", "Proceso diario: " + r.vencidas() + " suscripción(es) vencida(s), "
                + r.avisos() + " aviso(s) enviado(s), " + r.fallos() + " fallo(s) de correo.");
        return "redirect:/admin/personal";
    }

    private void cargarListas(Model model) {
        model.addAttribute("usuarios", usuarios.findAllByOrderByRolCodigoAscNombreAsc());
        model.addAttribute("roles", roles.findAll());
    }

    public static class PersonalForm {
        @NotBlank(message = "Escribe el nombre.")
        private String nombre;

        @NotBlank(message = "Escribe el correo.")
        @Email(message = "El correo no es válido.")
        private String correo;

        @NotBlank(message = "Elige un rol.")
        private String rol;

        @Pattern(regexp = AuthController.POLITICA_CLAVE, message = AuthController.MENSAJE_CLAVE)
        private String passwordTemporal;

        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public String getCorreo() { return correo; }
        public void setCorreo(String correo) { this.correo = correo; }
        public String getRol() { return rol; }
        public void setRol(String rol) { this.rol = rol; }
        public String getPasswordTemporal() { return passwordTemporal; }
        public void setPasswordTemporal(String passwordTemporal) { this.passwordTemporal = passwordTemporal; }
    }
}
