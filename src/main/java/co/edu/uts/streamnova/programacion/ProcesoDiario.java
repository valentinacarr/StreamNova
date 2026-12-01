package co.edu.uts.streamnova.programacion;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.CorreoSaliente;
import co.edu.uts.streamnova.dominio.EstadoSuscripcion;
import co.edu.uts.streamnova.dominio.Suscripcion;
import co.edu.uts.streamnova.repositorio.CorreoSalienteRepository;
import co.edu.uts.streamnova.repositorio.SuscripcionRepository;
import co.edu.uts.streamnova.web.Formato;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Tarea programada del framework (@Scheduled), no una capa Service: corre sola cada día
 * y el Administrador también puede lanzarla a mano para la demostración.
 * HU-12: marca como VENCIDA cada suscripción que llegó a su fecha (REQ-STR-041).
 * HU-13: avisa por correo, una sola vez, cuando faltan 3 días o menos (REQ-STR-042);
 *        si el correo falla, lo audita y el aviso queda pendiente para el día siguiente (REQ-STR-043).
 */
@Component
public class ProcesoDiario {

    private static final Logger log = LoggerFactory.getLogger(ProcesoDiario.class);

    public record Resultado(int vencidas, int avisos, int fallos) { }

    private final SuscripcionRepository suscripciones;
    private final CorreoSalienteRepository correos;
    private final AuditoriaDao auditoria;
    private final Formato fmt;
    private final boolean fallaSimulada;

    public ProcesoDiario(SuscripcionRepository suscripciones, CorreoSalienteRepository correos, AuditoriaDao auditoria,
                         Formato fmt, @Value("${streamnova.correo.falla-simulada}") boolean fallaSimulada) {
        this.suscripciones = suscripciones;
        this.correos = correos;
        this.auditoria = auditoria;
        this.fmt = fmt;
        this.fallaSimulada = fallaSimulada;
    }

    @Scheduled(cron = "${streamnova.proceso-diario.cron}", zone = "America/Bogota")
    public void programado() {
        Resultado r = ejecutar(Instant.now(), "sistema");
        log.info("Proceso diario: {} vencidas, {} avisos, {} fallos", r.vencidas(), r.avisos(), r.fallos());
    }

    @Transactional
    public Resultado ejecutar(Instant ahora, String quien) {
        int vencidas = 0, avisos = 0, fallos = 0;
        for (Suscripcion s : suscripciones.findByEstado(EstadoSuscripcion.VIGENTE)) {
            if (s.actualizarEstado(ahora)) {
                suscripciones.save(s);
                auditoria.registrar(quien, "SUSCRIPCION_VENCIDA", "Suscripcion", s.getId(), "VIGENTE", "VENCIDA",
                        s.getOrden().getCodigo());
                vencidas++;
                continue;
            }
            if (s.necesitaAviso(ahora)) {
                try {
                    if (fallaSimulada) throw new IllegalStateException("Servicio de correo no disponible (simulado)");
                    correos.save(new CorreoSaliente(s.getCliente().getCorreo(),
                            "StreamNova: tu plan " + s.getPlan().getNombre() + " vence pronto",
                            "Hola " + s.getCliente().getNombre() + ",\n\n"
                                    + "A tu suscripción de " + s.getPlan().getNombre() + " le quedan "
                                    + s.diasRestantes(ahora) + " día(s).\n"
                                    + "Vence: " + fmt.fecha(s.getFechaVencimiento()) + "\n\n"
                                    + "Renuévala desde el catálogo para no quedarte sin servicio.",
                            "AVISO_VENCIMIENTO"));
                    s.marcarAvisoEnviado();
                    suscripciones.save(s);
                    auditoria.registrar(quien, "AVISO_VENCIMIENTO", "Suscripcion", s.getId(), null,
                            "Aviso enviado", s.getCliente().getCorreo());
                    avisos++;
                } catch (RuntimeException e) {
                    auditoria.registrar(quien, "AVISO_FALLIDO", "Suscripcion", s.getId(), null,
                            "Se reintenta mañana", e.getMessage());
                    fallos++;
                }
            }
        }
        return new Resultado(vencidas, avisos, fallos);
    }
}
