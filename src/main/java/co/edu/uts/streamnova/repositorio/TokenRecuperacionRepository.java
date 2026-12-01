package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.TokenRecuperacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.Optional;

public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {
    Optional<TokenRecuperacion> findByTokenHash(String tokenHash);
    long countByUsuarioIdAndCreadoEnAfter(Long usuarioId, Instant desde);
}
