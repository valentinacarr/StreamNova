package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.CorreoSaliente;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CorreoSalienteRepository extends JpaRepository<CorreoSaliente, Long> {
    List<CorreoSaliente> findByDestinatarioIgnoreCaseOrderByEnviadoEnDesc(String destinatario);
    List<CorreoSaliente> findTop100ByOrderByEnviadoEnDesc();
    long countByDestinatarioIgnoreCaseAndTipo(String destinatario, String tipo);
}
