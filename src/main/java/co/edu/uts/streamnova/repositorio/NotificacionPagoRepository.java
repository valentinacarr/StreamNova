package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.NotificacionPago;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificacionPagoRepository extends JpaRepository<NotificacionPago, Long> {
    boolean existsByTransaccionId(String transaccionId);
}
