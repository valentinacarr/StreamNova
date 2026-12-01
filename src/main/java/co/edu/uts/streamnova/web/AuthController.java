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
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** HU-01 (entrar) y HU-03 (abrir mi cuenta de cliente). */
@Controller
public class AuthController {

    /** RN-09: mínimo 8 caracteres, al menos una letra y un número. */
    public static final String POLITICA_CLAVE = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$";
    public static final String MENSAJE_CLAVE = "Mínimo 8 caracteres, con al menos una letra y un número.";

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder encoder;
    private final AuditoriaDao auditoria;

    public AuthController(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder encoder, AuditoriaDao auditoria) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.encoder = encoder;
        this.auditoria = auditoria;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String error, Model model) {
        if (error != null) {
            try {
                model.addAttribute("error", CodigoError.valueOf(error));
            } catch (IllegalArgumentException e) {
                model.addAttribute("error", CodigoError.CREDENCIALES_INVALIDAS);
            }
        }
        return "login";
    }

    @GetMapping("/registro")
    public String registroForm(Model model) {
        model.addAttribute("form", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    @Transactional
    public String registrar(@Valid @ModelAttribute("form") RegistroForm form, BindingResult br, Model model) {
        if (!form.isAceptoTratamiento()) {          // REQ-STR-010
            model.addAttribute("error", CodigoError.TRATAMIENTO_NO_ACEPTADO);
            return "registro";
        }
        if (br.hasErrors()) {
            return "registro";
        }
        if (usuarios.existsByCorreoIgnoreCase(form.getCorreo().trim())) {   // REQ-STR-011
            model.addAttribute("error", CodigoError.CORREO_DUPLICADO);
            return "registro";
        }
        Rol cliente = roles.findByCodigo(Rol.CLIENTE).orElseThrow();
        Usuario u = usuarios.save(new Usuario(form.getNombre(), form.getCorreo(),
                encoder.encode(form.getPassword()), cliente, true));           // REQ-STR-009
        auditoria.registrar(u.getCorreo(), "REGISTRO_CLIENTE", "Usuario", u.getId(),
                null, "ACTIVO / CLIENTE", "Aceptó tratamiento de datos (Ley 1581 de 2012)");
        return "redirect:/login?registrado";
    }

    public static class RegistroForm {
        @NotBlank(message = "Escribe tu nombre.")
        @Size(max = 120)
        private String nombre;

        @NotBlank(message = "Escribe tu correo.")
        @Email(message = "El correo no es válido.")
        @Size(max = 160)
        private String correo;

        @Pattern(regexp = POLITICA_CLAVE, message = MENSAJE_CLAVE)
        private String password;

        private boolean aceptoTratamiento;

        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public String getCorreo() { return correo; }
        public void setCorreo(String correo) { this.correo = correo; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public boolean isAceptoTratamiento() { return aceptoTratamiento; }
        public void setAceptoTratamiento(boolean aceptoTratamiento) { this.aceptoTratamiento = aceptoTratamiento; }
    }
}
