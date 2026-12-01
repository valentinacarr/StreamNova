package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.Instant;

/** Huella inmutable de una acción (REQ-STR-025, 031, 055). Hibernate nunca emite UPDATE sobre ella. */
@Entity
@Immutable
@Table(name = "registro_auditoria")
public class RegistroAuditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_correo", nullable = false, length = 160)
    private String usuarioCorreo;

    @Column(nullable = false, length = 40)
    private String accion;

    @Column(nullable = false, length = 40)
    private String entidad;

    @Column(name = "entidad_id", length = 40)
    private String entidadId;

    @Column(name = "estado_anterior", length = 200)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", length = 200)
    private String estadoNuevo;

    @Column(length = 300)
    private String motivo;

    @Column(name = "fecha_utc", nullable = false)
    private Instant fechaUtc = Instant.now();

    protected RegistroAuditoria() { }

    public RegistroAuditoria(String usuarioCorreo, String accion, String entidad, String entidadId,
                             String estadoAnterior, String estadoNuevo, String motivo) {
        this.usuarioCorreo = usuarioCorreo;
        this.accion = accion;
        this.entidad = entidad;
        this.entidadId = entidadId;
        this.estadoAnterior = recortar(estadoAnterior, 200);
        this.estadoNuevo = recortar(estadoNuevo, 200);
        this.motivo = recortar(motivo, 300);
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() { return id; }
    public String getUsuarioCorreo() { return usuarioCorreo; }
    public String getAccion() { return accion; }
    public String getEntidad() { return entidad; }
    public String getEntidadId() { return entidadId; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public String getEstadoNuevo() { return estadoNuevo; }
    public String getMotivo() { return motivo; }
    public Instant getFechaUtc() { return fechaUtc; }
}
