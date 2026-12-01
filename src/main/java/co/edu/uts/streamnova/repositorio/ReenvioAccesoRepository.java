package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.ReenvioAcceso;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;

public interface ReenvioAccesoRepository extends JpaRepository<ReenvioAcceso, Long> {
    long countByOrdenIdAndEnviadoEnAfter(Long ordenId, Instant desde);
}
