package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Instant;

/** Notificación de la pasarela ya procesada. Su transacción es única (REQ-STR-034). */
@Entity
@Table(name = "notificacion_pago")
public class NotificacionPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaccion_id", nullable = false, unique = true, length = 40)
    private String transaccionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id")
    private Orden orden;

    @Column(name = "estado_pasarela", nullable = false, length = 20)
    private String estadoPasarela;

    @Column(name = "monto_cop", nullable = false)
    private long montoCop;

    @Column(name = "recibida_en", nullable = false)
    private Instant recibidaEn = Instant.now();

    protected NotificacionPago() { }

    public NotificacionPago(String transaccionId, Orden orden, String estadoPasarela, long montoCop) {
        this.transaccionId = transaccionId;
        this.orden = orden;
        this.estadoPasarela = estadoPasarela;
        this.montoCop = montoCop;
    }

    public Long getId() { return id; }
    public String getTransaccionId() { return transaccionId; }
    public Orden getOrden() { return orden; }
    public String getEstadoPasarela() { return estadoPasarela; }
    public long getMontoCop() { return montoCop; }
    public Instant getRecibidaEn() { return recibidaEn; }
}
