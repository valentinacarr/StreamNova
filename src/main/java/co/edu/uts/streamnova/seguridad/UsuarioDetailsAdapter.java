package co.edu.uts.streamnova.seguridad;

import co.edu.uts.streamnova.dominio.Usuario;
import co.edu.uts.streamnova.repositorio.UsuarioRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Adaptador que el framework exige para leer usuarios: va directo al repositorio JPA.
 * No es una capa Service del dominio.
 */
@Component
public class UsuarioDetailsAdapter implements UserDetailsService {

    private final UsuarioRepository usuarios;

    public UsuarioDetailsAdapter(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String correo) {
        Usuario u = usuarios.findByCorreoIgnoreCase(correo.trim())
                .orElseThrow(() -> new UsernameNotFoundException("CREDENCIALES_INVALIDAS"));
        return User.withUsername(u.getCorreo())
                .password(u.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + u.getRol().getCodigo())))
                .disabled(!u.isActivo())                        // REQ-STR-014: acceso retirado
                .accountLocked(u.estaBloqueado(Instant.now()))  // REQ-STR-003: bloqueo temporal
                .build();
    }
}
