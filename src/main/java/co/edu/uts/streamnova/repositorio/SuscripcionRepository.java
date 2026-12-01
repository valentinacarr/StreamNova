package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.Suscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SuscripcionRepository extends JpaRepository<Suscripcion, Long> {
    List<Suscripcion> findByClienteCorreoIgnoreCaseOrderByFechaVencimientoDesc(String correo);
    Optional<Suscripcion> findByOrdenId(Long ordenId);
    boolean existsByOrdenId(Long ordenId);
    long countByPlanIdAndFechaVencimientoAfter(Long planId, Instant ahora);
    List<Suscripcion> findByEstado(co.edu.uts.streamnova.dominio.EstadoSuscripcion estado);
}
