package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

/** Intento de compra de un plan (HU-09). */
@Entity
@Table(name = "orden")
public class Orden {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "plan_id")
    private Plan plan;

    @Column(name = "monto_cop", nullable = false)
    private long montoCop;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoOrden estado = EstadoOrden.PENDIENTE;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn = Instant.now();

    /** HU-14: cupón aplicado (como máximo uno) y descuento en COP. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cupon_id")
    private Cupon cupon;

    @Column(name = "descuento_cop", nullable = false)
    private long descuentoCop;

    protected Orden() { }

    /**
     * REQ-STR-044/045/046: solo en órdenes PENDIENTE, un único cupón por orden y el cupón debe estar vigente.
     * Que el cliente no lo haya usado antes lo verifica el controlador con el repositorio.
     */
    public void aplicarCupon(Cupon nuevo, LocalDate hoy) {
        if (estado != EstadoOrden.PENDIENTE) throw new ReglaNegocioException(CodigoError.ORDEN_YA_PROCESADA);
        if (cupon != null) throw new ReglaNegocioException(CodigoError.CUPON_NO_ACUMULABLE);
        if (!nuevo.estaVigente(hoy)) throw new ReglaNegocioException(CodigoError.CUPON_VENCIDO);
        this.cupon = nuevo;
        this.descuentoCop = nuevo.descuentoSobre(montoCop);
        this.montoCop = montoCop - descuentoCop;
    }

    public long getMontoBaseCop() { return montoCop + descuentoCop; }
    public Cupon getCupon() { return cupon; }
    public long getDescuentoCop() { return descuentoCop; }

    /** REQ-STR-028/030: la orden nace PENDIENTE y no se puede comprar un plan retirado. */
    public Orden(Usuario cliente, Plan plan) {
        if (!plan.estaALaVenta()) throw new ReglaNegocioException(CodigoError.PLAN_NO_DISPONIBLE);
        this.cliente = cliente;
        this.plan = plan;
        this.montoCop = plan.getPrecioCop();
        this.codigo = "SN-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase()
                + ThreadLocalRandom.current().nextInt(10, 99);
    }

    /** RN-03: solo una orden PENDIENTE puede pasar a PAGADA o FALLIDA. */
    public void registrarResultadoPago(boolean aprobado) {
        if (estado != EstadoOrden.PENDIENTE) throw new ReglaNegocioException(CodigoError.ORDEN_YA_PROCESADA);
        estado = aprobado ? EstadoOrden.PAGADA : EstadoOrden.FALLIDA;
    }

    public boolean perteneceA(String correo) { return cliente.getCorreo().equalsIgnoreCase(correo); }

    /** Para la carga inicial de datos de ejemplo con fecha y estado dados. */
    public static Orden historica(Usuario cliente, Plan plan, EstadoOrden estado, Instant fecha, String codigo) {
        Orden o = new Orden();
        o.cliente = cliente;
        o.plan = plan;
        o.montoCop = plan.getPrecioCop();
        o.estado = estado;
        o.creadaEn = fecha;
        o.codigo = codigo;
        return o;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public Usuario getCliente() { return cliente; }
    public Plan getPlan() { return plan; }
    public long getMontoCop() { return montoCop; }
    public EstadoOrden getEstado() { return estado; }
    public Instant getCreadaEn() { return creadaEn; }
}
