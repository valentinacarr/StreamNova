package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.security.SecureRandom;
import java.time.Instant;

/**
 * Datos de acceso al servicio de streaming (RN-04): se crean solo tras el pago aprobado
 * y únicamente los ve el titular. Son datos ficticios del prototipo.
 */
@Entity
@Table(name = "credencial_acceso")
public class CredencialAcceso {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "suscripcion_id", unique = true)
    private Suscripcion suscripcion;

    @Column(name = "usuario_servicio", nullable = false, length = 120)
    private String usuarioServicio;

    @Column(name = "clave_servicio", nullable = false, length = 120)
    private String claveServicio;

    @Column(name = "entregada_en", nullable = false)
    private Instant entregadaEn;

    protected CredencialAcceso() { }

    public static CredencialAcceso generar(Suscripcion suscripcion, Instant ahora) {
        CredencialAcceso c = new CredencialAcceso();
        c.suscripcion = suscripcion;
        String servicio = suscripcion.getPlan().getServicio().getNombre().toLowerCase().replaceAll("[^a-z0-9]", "");
        c.usuarioServicio = "sn" + (100000 + RANDOM.nextInt(900000)) + "@" + servicio + ".demo";
        StringBuilder clave = new StringBuilder();
        for (int i = 0; i < 12; i++) clave.append(ALFABETO.charAt(RANDOM.nextInt(ALFABETO.length())));
        c.claveServicio = clave.toString();
        c.entregadaEn = ahora;
        return c;
    }

    public Long getId() { return id; }
    public Suscripcion getSuscripcion() { return suscripcion; }
    public String getUsuarioServicio() { return usuarioServicio; }
    public String getClaveServicio() { return claveServicio; }
    public Instant getEntregadaEn() { return entregadaEn; }
}
