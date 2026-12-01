package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Instant;

/** HU-17: reenvío del acceso al titular hecho por un agente de soporte. */
@Entity
@Table(name = "reenvio_acceso")
public class ReenvioAcceso {
    public static final int MAX_REENVIOS_24H = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id")
    private Orden orden;

    @Column(name = "agente_correo", nullable = false, length = 160)
    private String agenteCorreo;

    @Column(name = "enviado_en", nullable = false)
    private Instant enviadoEn = Instant.now();

    protected ReenvioAcceso() { }

    public ReenvioAcceso(Orden orden, String agenteCorreo) {
        this.orden = orden;
        this.agenteCorreo = agenteCorreo;
    }

    public Long getId() { return id; }
    public Orden getOrden() { return orden; }
    public String getAgenteCorreo() { return agenteCorreo; }
    public Instant getEnviadoEn() { return enviadoEn; }
}
