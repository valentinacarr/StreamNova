package co.edu.uts.streamnova.dao;

import co.edu.uts.streamnova.dominio.EstadoOrden;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** HU-20: ventas por plan en un periodo (solo órdenes PAGADA). DAO con EntityManager y JPQL. */
@Repository
public class ReporteVentasDao {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public List<VentaPorPlan> ventasPorPlan(Instant desde, Instant hasta) {
        return em.createQuery("""
                SELECT new co.edu.uts.streamnova.dao.VentaPorPlan(
                       s.nombre, p.nombre, COUNT(o), SUM(o.montoCop))
                FROM Orden o JOIN o.plan p JOIN p.servicio s
                WHERE o.estado = :pagada AND o.creadaEn >= :desde AND o.creadaEn < :hasta
                GROUP BY p.id, s.nombre, p.nombre
                ORDER BY SUM(o.montoCop) DESC
                """, VentaPorPlan.class)
                .setParameter("pagada", EstadoOrden.PAGADA)
                .setParameter("desde", desde)
                .setParameter("hasta", hasta)
                .getResultList();
    }
}
