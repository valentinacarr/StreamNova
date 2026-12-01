package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.ServicioStreaming;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ServicioStreamingRepository extends JpaRepository<ServicioStreaming, Long> {
    Optional<ServicioStreaming> findByNombreIgnoreCase(String nombre);
    List<ServicioStreaming> findAllByOrderByNombreAsc();
}
