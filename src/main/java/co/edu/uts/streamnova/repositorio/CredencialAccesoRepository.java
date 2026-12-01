package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.CredencialAcceso;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CredencialAccesoRepository extends JpaRepository<CredencialAcceso, Long> {
    Optional<CredencialAcceso> findBySuscripcionId(Long suscripcionId);
}
