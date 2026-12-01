package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.EstadoPlan;
import co.edu.uts.streamnova.dominio.Plan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PlanRepository extends JpaRepository<Plan, Long> {
    List<Plan> findByEstadoOrderByPrecioCopAsc(EstadoPlan estado);
    List<Plan> findByEstadoAndServicioIdOrderByPrecioCopAsc(EstadoPlan estado, Long servicioId);
    List<Plan> findAllByOrderByServicioNombreAscPrecioCopAsc();
}
