package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** HU-15: promoción con código único, porcentaje entre 1 y 50 y fecha de fin (RN-05). */
@Entity
@Table(name = "cupon")
public class Cupon {
    public static final int PORCENTAJE_MINIMO = 1;
    public static final int PORCENTAJE_MAXIMO = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false)
    private int porcentaje;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(name = "creado_por", nullable = false, length = 160)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn = Instant.now();

    protected Cupon() { }

    /** REQ-STR-047/048: porcentaje entre 1 y 50 y fecha de fin no anterior a hoy. */
    public Cupon(String codigo, int porcentaje, LocalDate fechaFin, LocalDate hoy, String creadoPor) {
        String limpio = codigo == null ? "" : codigo.trim().toUpperCase();
        if (!limpio.matches("[A-Z0-9_-]{3,30}")
                || porcentaje < PORCENTAJE_MINIMO || porcentaje > PORCENTAJE_MAXIMO
                || fechaFin == null || fechaFin.isBefore(hoy)) {
            throw new ReglaNegocioException(CodigoError.CUPON_INVALIDO);
        }
        this.codigo = limpio;
        this.porcentaje = porcentaje;
        this.fechaFin = fechaFin;
        this.creadoPor = creadoPor;
    }

    /** Vigente hasta las 23:59 del día de fin (AC-045.1). */
    public boolean estaVigente(LocalDate hoy) { return !hoy.isAfter(fechaFin); }

    /** Descuento redondeado al peso más cercano. */
    public long descuentoSobre(long montoCop) { return Math.round(montoCop * porcentaje / 100.0); }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public int getPorcentaje() { return porcentaje; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getCreadoPor() { return creadoPor; }
    public Instant getCreadoEn() { return creadoEn; }
}
