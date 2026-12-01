package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;

/** Derecho de uso nacido de una orden PAGADA (HU-10, RN-11: dura 30 días desde el pago). */
@Entity
@Table(name = "suscripcion")
public class Suscripcion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "orden_id", unique = true)
    private Orden orden;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "plan_id")
    private Plan plan;

    @Column(name = "fecha_inicio", nullable = false)
    private Instant fechaInicio;

    @Column(name = "fecha_vencimiento", nullable = false)
    private Instant fechaVencimiento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSuscripcion estado = EstadoSuscripcion.VIGENTE;

    /** HU-13: el aviso de vencimiento se envía una sola vez. */
    @Column(name = "aviso_enviado", nullable = false)
    private boolean avisoEnviado;

    public static final int DIAS_AVISO = 3;

    protected Suscripcion() { }

    /**
     * REQ-STR-042/043: necesita aviso si está vigente, le quedan 3 días o menos y aún no se avisó.
     * Si un envío falla, el aviso sigue pendiente y el proceso del día siguiente lo reintenta.
     */
    public boolean necesitaAviso(Instant ahora) {
        return !avisoEnviado && estaVigente(ahora) && diasRestantes(ahora) <= DIAS_AVISO;
    }

    public void marcarAvisoEnviado() { this.avisoEnviado = true; }
    public boolean isAvisoEnviado() { return avisoEnviado; }

    /** RN-04 / RN-11: solo una orden PAGADA activa una suscripción de 30 días. */
    public static Suscripcion activar(Orden orden, Instant fechaPago) {
        if (orden.getEstado() != EstadoOrden.PAGADA) throw new ReglaNegocioException(CodigoError.ORDEN_NO_PAGADA);
        Suscripcion s = new Suscripcion();
        s.orden = orden;
        s.cliente = orden.getCliente();
        s.plan = orden.getPlan();
        s.fechaInicio = fechaPago;
        s.fechaVencimiento = fechaPago.plus(Duration.ofDays(orden.getPlan().getDuracionDias()));
        s.actualizarEstado(Instant.now());
        return s;
    }

    public boolean estaVigente(Instant ahora) { return fechaVencimiento.isAfter(ahora); }

    /** REQ-STR-041: al llegar la fecha de vencimiento pasa a VENCIDA. Devuelve true si cambió. */
    public boolean actualizarEstado(Instant ahora) {
        if (estado == EstadoSuscripcion.VIGENTE && !estaVigente(ahora)) {
            estado = EstadoSuscripcion.VENCIDA;
            return true;
        }
        return false;
    }

    /** Días restantes redondeados hacia arriba: una suscripción pagada hoy muestra 30. */
    public long diasRestantes(Instant ahora) {
        if (!estaVigente(ahora)) return 0;
        long segundos = Duration.between(ahora, fechaVencimiento).getSeconds();
        return (segundos + 86_399) / 86_400;
    }

    public boolean perteneceA(String correo) { return cliente.getCorreo().equalsIgnoreCase(correo); }

    public Long getId() { return id; }
    public Orden getOrden() { return orden; }
    public Usuario getCliente() { return cliente; }
    public Plan getPlan() { return plan; }
    public Instant getFechaInicio() { return fechaInicio; }
    public Instant getFechaVencimiento() { return fechaVencimiento; }
    public EstadoSuscripcion getEstado() { return estado; }
}
