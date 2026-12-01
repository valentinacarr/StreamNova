package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * HU-02: enlace de recuperación de un solo uso que vence a los 30 minutos (RN-10).
 * En la base solo se guarda el hash SHA-256 del token, nunca el token.
 */
@Entity
@Table(name = "token_recuperacion")
public class TokenRecuperacion {
    public static final Duration VIGENCIA = Duration.ofMinutes(30);
    public static final int MAX_SOLICITUDES_HORA = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "usado_en")
    private Instant usadoEn;

    protected TokenRecuperacion() { }

    /** Devuelve el token en claro (solo para el enlace del correo) y deja guardado su hash. */
    public static String nuevoTokenEnClaro() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static TokenRecuperacion para(Usuario usuario, String tokenEnClaro, Instant ahora) {
        TokenRecuperacion t = new TokenRecuperacion();
        t.usuario = usuario;
        t.tokenHash = hash(tokenEnClaro);
        t.creadoEn = ahora;
        t.expiraEn = ahora.plus(VIGENCIA);
        return t;
    }

    public static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** AC-005.2 y AC-008.1: un enlace usado es inválido y uno vencido responde ENLACE_VENCIDO. */
    public void validar(Instant ahora) {
        if (usadoEn != null) throw new ReglaNegocioException(CodigoError.ENLACE_INVALIDO);
        if (!ahora.isBefore(expiraEn)) throw new ReglaNegocioException(CodigoError.ENLACE_VENCIDO);
    }

    public void marcarUsado(Instant ahora) {
        validar(ahora);
        usadoEn = ahora;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getExpiraEn() { return expiraEn; }
    public Instant getUsadoEn() { return usadoEn; }
}
