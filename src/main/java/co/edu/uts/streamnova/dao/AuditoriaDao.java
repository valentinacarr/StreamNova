package co.edu.uts.streamnova.dao;

import co.edu.uts.streamnova.dominio.RegistroAuditoria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DAO con EntityManager para la auditoría. Solo inserta y consulta:
 * no expone actualizar ni borrar (REQ-STR-055).
 */
@Repository
public class AuditoriaDao {

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public void registrar(String usuario, String accion, String entidad, Object entidadId,
                          String antes, String despues, String motivo) {
        em.persist(new RegistroAuditoria(usuario, accion, entidad,
                entidadId == null ? null : entidadId.toString(), antes, despues, motivo));
    }

    /** REQ-STR-054: filtros opcionales por usuario, acción y fechas, del más reciente al más antiguo. */
    @Transactional(readOnly = true)
    public List<RegistroAuditoria> filtrar(String usuario, String accion, Instant desde, Instant hasta, int limite) {
        StringBuilder jpql = new StringBuilder("SELECT r FROM RegistroAuditoria r WHERE 1=1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (usuario != null && !usuario.isBlank()) {
            jpql.append(" AND LOWER(r.usuarioCorreo) LIKE :usuario");
            params.put("usuario", "%" + usuario.trim().toLowerCase() + "%");
        }
        if (accion != null && !accion.isBlank()) {
            jpql.append(" AND r.accion = :accion");
            params.put("accion", accion);
        }
        if (desde != null) {
            jpql.append(" AND r.fechaUtc >= :desde");
            params.put("desde", desde);
        }
        if (hasta != null) {
            jpql.append(" AND r.fechaUtc < :hasta");
            params.put("hasta", hasta);
        }
        jpql.append(" ORDER BY r.fechaUtc DESC, r.id DESC");
        TypedQuery<RegistroAuditoria> q = em.createQuery(jpql.toString(), RegistroAuditoria.class);
        params.forEach(q::setParameter);
        return q.setMaxResults(limite).getResultList();
    }

    @Transactional(readOnly = true)
    public List<String> accionesDistintas() {
        return em.createQuery("SELECT DISTINCT r.accion FROM RegistroAuditoria r ORDER BY r.accion", String.class)
                .getResultList();
    }
}
