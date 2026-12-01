package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.CorreoSalienteRepository;
import co.edu.uts.streamnova.repositorio.TokenRecuperacionRepository;
import co.edu.uts.streamnova.repositorio.UsuarioRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;

/** HU-02: recuperar el acceso con el correo (RN-09, RN-10). */
@Controller
@RequestMapping("/recuperar")
public class RecuperacionController {

    private final UsuarioRepository usuarios;
    private final TokenRecuperacionRepository tokens;
    private final CorreoSalienteRepository correos;
    private final PasswordEncoder encoder;
    private final AuditoriaDao auditoria;

    public RecuperacionController(UsuarioRepository usuarios, TokenRecuperacionRepository tokens,
                                  CorreoSalienteRepository correos, PasswordEncoder encoder, AuditoriaDao auditoria) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.correos = correos;
        this.encoder = encoder;
        this.auditoria = auditoria;
    }

    @GetMapping
    public String formulario() {
        return "recuperar";
    }

    /**
     * REQ-STR-005/006/007: la respuesta es la misma exista o no el correo; solo se envía
     * el enlace si existe, y desde la sexta solicitud en una hora se responde RECUPERACION_LIMITADA.
     */
    @PostMapping
    @Transactional
    public String solicitar(@RequestParam String correo, Model model) {
        Instant ahora = Instant.now();
        Usuario u = usuarios.findByCorreoIgnoreCase(correo.trim()).filter(Usuario::isActivo).orElse(null);
        if (u != null) {
            long recientes = tokens.countByUsuarioIdAndCreadoEnAfter(u.getId(), ahora.minus(Duration.ofHours(1)));
            if (recientes >= TokenRecuperacion.MAX_SOLICITUDES_HORA) {
                auditoria.registrar(u.getCorreo(), "RECUPERACION_LIMITADA", "Usuario", u.getId(), null, null,
                        recientes + " solicitudes en la última hora");
                model.addAttribute("error", CodigoError.RECUPERACION_LIMITADA);
                return "recuperar";
            }
            String token = TokenRecuperacion.nuevoTokenEnClaro();
            tokens.save(TokenRecuperacion.para(u, token, ahora));
            String enlace = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/recuperar/{t}").buildAndExpand(token).toUriString();
            correos.save(new CorreoSaliente(u.getCorreo(), "StreamNova: recupera tu acceso",
                    "Hola " + u.getNombre() + ",\n\n"
                            + "Para definir una contraseña nueva abre este enlace:\n" + enlace + "\n\n"
                            + "El enlace sirve una sola vez y vence en 30 minutos.\n"
                            + "Si no lo pediste, ignora este correo.",
                    "RECUPERACION"));
            auditoria.registrar(u.getCorreo(), "RECUPERACION_SOLICITADA", "Usuario", u.getId(), null, null, null);
        }
        model.addAttribute("enviado", true);
        return "recuperar";
    }

    @GetMapping("/{token}")
    public String abrirEnlace(@PathVariable String token, Model model, HttpServletResponse res) {
        try {
            buscar(token).validar(Instant.now());
        } catch (ReglaNegocioException e) {                 // AC-005.2 / AC-008.1
            res.setStatus(HttpServletResponse.SC_GONE);
            model.addAttribute("error", e.getCodigo());
            return "error-negocio";
        }
        model.addAttribute("token", token);
        return "recuperar-nueva";
    }

    /** REQ-STR-008: actualiza la contraseña e invalida el enlace. */
    @PostMapping("/{token}")
    @Transactional
    public String definirClave(@PathVariable String token, @RequestParam String password,
                               Model model, HttpServletResponse res) {
        if (password == null || !password.matches(AuthController.POLITICA_CLAVE)) {
            model.addAttribute("token", token);
            model.addAttribute("errorClave", AuthController.MENSAJE_CLAVE);
            return "recuperar-nueva";
        }
        try {
            TokenRecuperacion t = buscar(token);
            t.marcarUsado(Instant.now());
            Usuario u = t.getUsuario();
            u.cambiarClave(encoder.encode(password));
            tokens.save(t);
            usuarios.save(u);
            auditoria.registrar(u.getCorreo(), "CLAVE_RESTABLECIDA", "Usuario", u.getId(), null, null, "Enlace de recuperación");
        } catch (ReglaNegocioException e) {
            res.setStatus(HttpServletResponse.SC_GONE);
            model.addAttribute("error", e.getCodigo());
            return "error-negocio";
        }
        return "redirect:/login?restablecida";
    }

    private TokenRecuperacion buscar(String token) {
        return tokens.findByTokenHash(TokenRecuperacion.hash(token))
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.ENLACE_INVALIDO));
    }
}
