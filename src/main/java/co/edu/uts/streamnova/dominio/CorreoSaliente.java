package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.time.Instant;

/** Correo "enviado" por el servicio de correo simulado (bandeja de pruebas). */
@Entity
@Table(name = "correo_saliente")
public class CorreoSaliente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String destinatario;

    @Column(nullable = false, length = 200)
    private String asunto;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String cuerpo;

    @Column(nullable = false, length = 40)
    private String tipo;

    @Column(name = "enviado_en", nullable = false)
    private Instant enviadoEn = Instant.now();

    protected CorreoSaliente() { }

    public CorreoSaliente(String destinatario, String asunto, String cuerpo, String tipo) {
        this.destinatario = destinatario;
        this.asunto = asunto;
        this.cuerpo = cuerpo;
        this.tipo = tipo;
    }

    public Long getId() { return id; }
    public String getDestinatario() { return destinatario; }
    public String getAsunto() { return asunto; }
    public String getCuerpo() { return cuerpo; }
    public String getTipo() { return tipo; }
    public Instant getEnviadoEn() { return enviadoEn; }
}
