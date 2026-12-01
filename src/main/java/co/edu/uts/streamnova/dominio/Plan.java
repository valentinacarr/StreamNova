package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/** Oferta a la venta (RN-01, RN-02). Las validaciones de negocio viven en la entidad. */
@Entity
@Table(name = "plan")
public class Plan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "servicio_id")
    private ServicioStreaming servicio;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    @Column(name = "precio_cop", nullable = false)
    private long precioCop;

    @Column(name = "duracion_dias", nullable = false)
    private int duracionDias = 30;

    @Column(nullable = false)
    private int pantallas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPlan estado = EstadoPlan.A_LA_VENTA;

    /** HU-07: hasta 5 títulos destacados por plan. */
    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<TituloDestacado> titulos = new ArrayList<>();

    public static final int MAX_TITULOS = 5;

    protected Plan() { }

    /** REQ-STR-023/024: se guardan hasta 5 títulos; el sexto se rechaza con LIMITE_TITULOS. */
    public TituloDestacado destacarTitulo(String titulo, String sinopsis, String posterUrl, Integer tmdbId) {
        if (titulos.size() >= MAX_TITULOS) throw new ReglaNegocioException(CodigoError.LIMITE_TITULOS);
        TituloDestacado t = new TituloDestacado(this, titulo, sinopsis, posterUrl, tmdbId);
        titulos.add(t);
        return t;
    }

    public boolean quitarTitulo(Long tituloId) {
        return titulos.removeIf(t -> t.getId() != null && t.getId().equals(tituloId));
    }

    public List<TituloDestacado> getTitulos() { return titulos; }

    public Plan(ServicioStreaming servicio, String nombre, String descripcion, long precioCop, int pantallas) {
        actualizar(servicio, nombre, descripcion, precioCop, pantallas);
    }

    /** REQ-STR-021/022: el precio debe ser mayor que cero; duración fija de 30 días (RN-01). */
    public void actualizar(ServicioStreaming servicio, String nombre, String descripcion, long precioCop, int pantallas) {
        if (precioCop <= 0) throw new ReglaNegocioException(CodigoError.PRECIO_INVALIDO);
        if (pantallas < 1 || pantallas > 10) throw new ReglaNegocioException(CodigoError.PANTALLAS_INVALIDAS);
        this.servicio = servicio;
        this.nombre = nombre.trim();
        this.descripcion = descripcion;
        this.precioCop = precioCop;
        this.pantallas = pantallas;
        this.duracionDias = 30;
    }

    public boolean estaALaVenta() { return estado == EstadoPlan.A_LA_VENTA; }
    public void retirar() { estado = EstadoPlan.RETIRADO; }
    public void volverAVender() { estado = EstadoPlan.A_LA_VENTA; }

    public String resumen() {
        return nombre + " | $" + precioCop + " | " + pantallas + " pantallas | " + estado;
    }

    public Long getId() { return id; }
    public ServicioStreaming getServicio() { return servicio; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public long getPrecioCop() { return precioCop; }
    public int getDuracionDias() { return duracionDias; }
    public int getPantallas() { return pantallas; }
    public EstadoPlan getEstado() { return estado; }
}
