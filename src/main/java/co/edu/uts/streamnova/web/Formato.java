package co.edu.uts.streamnova.web;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Utilidad de presentación usada desde Thymeleaf como ${@fmt...}. */
@Component("fmt")
public class Formato {
    public static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter LOCAL = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(BOGOTA);
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneId.of("UTC"));

    public String cop(long valor) {
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CO"));
        return "$ " + nf.format(valor);
    }

    public String fecha(Instant instante) {
        return instante == null ? "" : LOCAL.format(instante);
    }

    public String utc(Instant instante) {
        return instante == null ? "" : UTC.format(instante);
    }

    /** Escapa el texto (evita XSS) y convierte las URL http(s) en enlaces. */
    public String enlazar(String texto) {
        if (texto == null) return "";
        return HtmlUtils.htmlEscape(texto).replaceAll("(https?://[^\\s<]+)", "<a href=\"$1\">$1</a>");
    }
}
