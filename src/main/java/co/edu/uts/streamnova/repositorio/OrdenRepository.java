package co.edu.uts.streamnova.repositorio;

import co.edu.uts.streamnova.dominio.EstadoOrden;
import co.edu.uts.streamnova.dominio.Orden;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrdenRepository extends JpaRepository<Orden, Long> {
    Optional<Orden> findByCodigoIgnoreCase(String codigo);
    List<Orden> findByClienteCorreoIgnoreCaseOrderByCreadaEnDesc(String correo);
    long countByPlanIdAndEstadoAndCreadaEnAfter(Long planId, EstadoOrden estado, Instant desde);
    /** RN-05: un cupón es de un solo uso por cliente (las órdenes FALLIDA no cuentan). */
    boolean existsByClienteIdAndCuponIdAndEstadoNot(Long clienteId, Long cuponId, EstadoOrden estado);
    long countByCuponIdAndEstado(Long cuponId, EstadoOrden estado);
}
