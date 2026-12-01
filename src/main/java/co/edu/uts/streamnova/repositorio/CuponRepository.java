package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.Cupon;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CuponRepository extends JpaRepository<Cupon, Long> {
    Optional<Cupon> findByCodigoIgnoreCase(String codigo);
    boolean existsByCodigoIgnoreCase(String codigo);
    List<Cupon> findAllByOrderByFechaFinDesc();
}
