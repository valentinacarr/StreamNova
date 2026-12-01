package co.edu.uts.streamnova.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Firma de las notificaciones de la pasarela (REQ-STR-035), al estilo del checksum de Wompi:
 * SHA-256 de los datos del evento concatenados con un secreto que no está en el repositorio.
 */
public final class FirmaPasarela {

    private FirmaPasarela() { }

    public static String firmar(String transaccionId, String referencia, String estado, long montoCop, String secreto) {
        try {
            String datos = transaccionId + referencia + estado + montoCop + secreto;
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(datos.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean esValida(String transaccionId, String referencia, String estado, long montoCop,
                                   String secreto, String firma) {
        if (firma == null) return false;
        String esperada = firmar(transaccionId, referencia, estado, montoCop, secreto);
        return MessageDigest.isEqual(esperada.getBytes(StandardCharsets.UTF_8), firma.getBytes(StandardCharsets.UTF_8));
    }
}
