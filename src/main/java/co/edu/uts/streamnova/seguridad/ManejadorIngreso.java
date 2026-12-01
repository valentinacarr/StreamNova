package co.edu.uts.streamnova.seguridad;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.Usuario;
import co.edu.uts.streamnova.repositorio.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;

/**
 * HU-01: cuenta intentos fallidos, bloquea al quinto y responde con el mismo
 * mensaje sin importar cuál dato falló (REQ-STR-002).
 */
@Component
public class ManejadorIngreso implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private final UsuarioRepository usuarios;
    private final AuditoriaDao auditoria;

    public ManejadorIngreso(UsuarioRepository usuarios, AuditoriaDao auditoria) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    @Override
    @Transactional
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
            throws IOException {
        usuarios.findByCorreoIgnoreCase(auth.getName()).ifPresent(u -> {
            u.registrarIngresoExitoso();
            usuarios.save(u);
        });
        auditoria.registrar(auth.getName(), "INGRESO", "Usuario", null, null, null, null);
        res.sendRedirect(req.getContextPath() + "/inicio");
    }

    @Override
    @Transactional
    public void onAuthenticationFailure(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex)
            throws IOException {
        CodigoError codigo = CodigoError.CREDENCIALES_INVALIDAS;
        String correo = req.getParameter("correo") == null ? "" : req.getParameter("correo").trim();

        if (ex instanceof LockedException) {
            codigo = CodigoError.CUENTA_BLOQUEADA;
        } else if (ex instanceof BadCredentialsException) {
            Usuario u = usuarios.findByCorreoIgnoreCase(correo).orElse(null);
            if (u != null) {
                boolean bloqueada = u.registrarIntentoFallido(Instant.now());
                usuarios.save(u);
                if (bloqueada) {
                    auditoria.registrar(u.getCorreo(), "CUENTA_BLOQUEADA", "Usuario", u.getId(),
                            "ACTIVA", "BLOQUEADA 15 min", "5 intentos fallidos consecutivos");
                }
            }
        }
        // Una cuenta sin acceso (DisabledException) recibe el mismo mensaje genérico.
        res.sendRedirect(req.getContextPath() + "/login?error=" + codigo.name());
    }
}
