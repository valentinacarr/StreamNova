package co.edu.uts.streamnova.seguridad;

import co.edu.uts.streamnova.dominio.Rol;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * RN-07 / REQ-STR-015: cada ruta queda restringida al rol que la necesita.
 * Spring Security trabaja con filtros del framework; no se programan servlets a mano.
 */
@Configuration
@EnableWebSecurity
public class SeguridadConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // RN-08: contraseñas cifradas
    }

    @Bean
    public SecurityFilterChain cadenaSeguridad(HttpSecurity http, ManejadorIngreso manejador) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/catalogo", "/catalogo/**", "/registro", "/login", "/creditos",
                        "/recuperar", "/recuperar/**", "/dev/bandeja",
                        "/acceso-denegado", "/error", "/css/**", "/js/**", "/img/**").permitAll()
                // La pasarela la valida por su firma (REQ-STR-035), no por sesión
                .requestMatchers("/pagos/notificacion").permitAll()
                .requestMatchers("/cliente/**", "/pasarela/**").hasRole(Rol.CLIENTE)
                .requestMatchers("/admin/**").hasRole(Rol.ADMINISTRADOR)
                .requestMatchers("/gestor/**").hasRole(Rol.GESTOR)
                .requestMatchers("/soporte/**").hasRole(Rol.AGENTE)
                .requestMatchers("/auditor/**").hasRole(Rol.AUDITOR)
                .anyRequest().authenticated())
            .formLogin(f -> f
                .loginPage("/login")
                .usernameParameter("correo")
                .passwordParameter("password")
                .successHandler(manejador)
                .failureHandler(manejador)
                .permitAll())
            .logout(l -> l
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?salida")
                .invalidateHttpSession(true)   // REQ-STR-004
                .deleteCookies("JSESSIONID")
                .permitAll())
            .exceptionHandling(e -> e.accessDeniedPage("/acceso-denegado"));
        return http.build();
    }
}
