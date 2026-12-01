package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;

/** Persona con acceso al sistema. Las reglas de bloqueo (RN-08) viven en la entidad. */
@Entity
@Table(name = "usuario")
public class Usuario {
    public static final int MAX_INTENTOS = 5;
    public static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false, unique = true, length = 160)
    private String correo;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    @Column(name = "acepto_tratamiento", nullable = false)
    private boolean aceptoTratamiento;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn = Instant.now();

    protected Usuario() { }

    public Usuario(String nombre, String correo, String passwordHash, Rol rol, boolean aceptoTratamiento) {
        this.nombre = nombre.trim();
        this.correo = correo.trim().toLowerCase();
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.aceptoTratamiento = aceptoTratamiento;
    }

    /** REQ-STR-003: al quinto intento fallido consecutivo la cuenta se bloquea 15 minutos. */
    public boolean registrarIntentoFallido(Instant ahora) {
        intentosFallidos++;
        if (intentosFallidos >= MAX_INTENTOS) {
            bloqueadoHasta = ahora.plus(DURACION_BLOQUEO);
            intentosFallidos = 0;
            return true;
        }
        return false;
    }

    public void registrarIngresoExitoso() {
        intentosFallidos = 0;
        bloqueadoHasta = null;
    }

    public boolean estaBloqueado(Instant ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /** REQ-STR-008: nueva contraseña (ya cifrada); también desbloquea la cuenta. */
    public void cambiarClave(String nuevoHash) {
        this.passwordHash = nuevoHash;
        registrarIngresoExitoso();
    }

    public void retirarAcceso() { this.activo = false; }
    public void restaurarAcceso() { this.activo = true; }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getCorreo() { return correo; }
    public String getPasswordHash() { return passwordHash; }
    public Rol getRol() { return rol; }
    public boolean isActivo() { return activo; }
    public int getIntentosFallidos() { return intentosFallidos; }
    public Instant getBloqueadoHasta() { return bloqueadoHasta; }
    public boolean isAceptoTratamiento() { return aceptoTratamiento; }
    public Instant getCreadoEn() { return creadoEn; }
}
