package co.edu.uts.streamnova.dominio;

import org.assertj.core.api.ThrowableAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

/**
 * Pruebas de las reglas de negocio que viven en las entidades. No necesitan base de datos.
 * Cada prueba indica el criterio de aceptación (AC) de SPEC-STR-001 que verifica.
 */
class ReglasDominioTest {

    private final Rol rolCliente = new Rol(Rol.CLIENTE, "Cliente");
    private final ServicioStreaming netflix = new ServicioStreaming("Netflix");

    private Usuario cliente() {
        return new Usuario("Laura", "laura@test.co", "hash", rolCliente, true);
    }

    private static CodigoError codigoDe(ThrowableAssert.ThrowingCallable accion) {
        Throwable t = catchThrowable(accion);
        assertThat(t).isInstanceOf(ReglaNegocioException.class);
        return ((ReglaNegocioException) t).getCodigo();
    }

    // ---------- HU-01 ----------
    @Test @DisplayName("AC-003.1: el quinto intento fallido bloquea la cuenta 15 minutos")
    void quintoIntentoBloquea() {
        Usuario u = cliente();
        Instant ahora = Instant.now();
        for (int i = 0; i < 4; i++) assertThat(u.registrarIntentoFallido(ahora)).isFalse();
        assertThat(u.registrarIntentoFallido(ahora)).isTrue();
        assertThat(u.estaBloqueado(ahora.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(u.estaBloqueado(ahora.plus(Duration.ofMinutes(16)))).isFalse();
    }

    // ---------- HU-02 ----------
    @Test @DisplayName("AC-005.2: un enlace generado hace 31 minutos responde ENLACE_VENCIDO")
    void enlaceVencido() {
        Instant hace31 = Instant.now().minus(Duration.ofMinutes(31));
        TokenRecuperacion t = TokenRecuperacion.para(cliente(), TokenRecuperacion.nuevoTokenEnClaro(), hace31);
        assertThat(codigoDe(() -> t.validar(Instant.now()))).isEqualTo(CodigoError.ENLACE_VENCIDO);
    }

    @Test @DisplayName("AC-008.1: un enlace ya usado responde ENLACE_INVALIDO")
    void enlaceUsado() {
        TokenRecuperacion t = TokenRecuperacion.para(cliente(), TokenRecuperacion.nuevoTokenEnClaro(), Instant.now());
        t.marcarUsado(Instant.now());
        assertThat(codigoDe(() -> t.validar(Instant.now()))).isEqualTo(CodigoError.ENLACE_INVALIDO);
    }

    // ---------- HU-07 ----------
    @Test @DisplayName("AC-022.1 (borde): precio $0 se rechaza con PRECIO_INVALIDO y $1 se acepta")
    void precioBorde() {
        assertThat(codigoDe(() -> new Plan(netflix, "Gratis", null, 0, 1))).isEqualTo(CodigoError.PRECIO_INVALIDO);
        assertThat(new Plan(netflix, "Un peso", null, 1, 1).getPrecioCop()).isEqualTo(1);
    }

    @Test @DisplayName("AC-024.1 (borde): con 5 títulos, el sexto responde LIMITE_TITULOS y el plan conserva 5")
    void limiteTitulos() {
        Plan p = new Plan(netflix, "Premium", null, 44_900, 4);
        for (int i = 1; i <= 5; i++) p.destacarTitulo("Título " + i, null, null, null);
        assertThat(codigoDe(() -> p.destacarTitulo("Sexto", null, null, null))).isEqualTo(CodigoError.LIMITE_TITULOS);
        assertThat(p.getTitulos()).hasSize(5);
    }

    // ---------- HU-09 / HU-10 ----------
    @Test @DisplayName("AC-030.1: un plan retirado no genera orden (PLAN_NO_DISPONIBLE)")
    void planRetiradoNoSeCompra() {
        Plan p = new Plan(netflix, "Viejo", null, 10_000, 1);
        p.retirar();
        assertThat(codigoDe(() -> new Orden(cliente(), p))).isEqualTo(CodigoError.PLAN_NO_DISPONIBLE);
    }

    @Test @DisplayName("AC-032.1: pago aprobado → suscripción que vence en 30 días (30 días restantes)")
    void suscripcionDe30Dias() {
        Orden o = new Orden(cliente(), new Plan(netflix, "Estándar", null, 33_900, 2));
        o.registrarResultadoPago(true);
        Instant ahora = Instant.now();
        Suscripcion s = Suscripcion.activar(o, ahora);
        assertThat(Duration.between(s.getFechaInicio(), s.getFechaVencimiento())).isEqualTo(Duration.ofDays(30));
        assertThat(s.diasRestantes(ahora)).isEqualTo(30);
    }

    @Test @DisplayName("AC-033.1: una orden FALLIDA no puede activar suscripción")
    void ordenFallidaSinAcceso() {
        Orden o = new Orden(cliente(), new Plan(netflix, "Estándar", null, 33_900, 2));
        o.registrarResultadoPago(false);
        assertThat(o.getEstado()).isEqualTo(EstadoOrden.FALLIDA);
        assertThat(codigoDe(() -> Suscripcion.activar(o, Instant.now()))).isEqualTo(CodigoError.ORDEN_NO_PAGADA);
    }

    @Test @DisplayName("AC-035.1: una firma alterada no es válida")
    void firmaAlterada() {
        String firma = FirmaPasarela.firmar("TX-1", "SN-1", "APPROVED", 50_000, "secreto");
        assertThat(FirmaPasarela.esValida("TX-1", "SN-1", "APPROVED", 50_000, "secreto", firma)).isTrue();
        assertThat(FirmaPasarela.esValida("TX-1", "SN-1", "APPROVED", 1, "secreto", firma)).isFalse();
        assertThat(FirmaPasarela.esValida("TX-1", "SN-1", "APPROVED", 50_000, "otro", firma)).isFalse();
    }

    // ---------- HU-12 / HU-13 ----------
    @Test @DisplayName("AC-041.1 (borde): al pasar la fecha de vencimiento la suscripción queda VENCIDA")
    void vencimiento() {
        Orden o = new Orden(cliente(), new Plan(netflix, "Básico", null, 18_900, 1));
        o.registrarResultadoPago(true);
        Instant pago = Instant.now().minus(Duration.ofDays(30));
        Suscripcion s = Suscripcion.activar(o, pago);
        assertThat(s.getEstado()).isEqualTo(EstadoSuscripcion.VENCIDA);
        assertThat(s.diasRestantes(Instant.now())).isZero();
    }

    @Test @DisplayName("AC-042.1 (borde): a 3 días necesita aviso, y una vez enviado no se repite")
    void avisoUnaSolaVez() {
        Orden o = new Orden(cliente(), new Plan(netflix, "Básico", null, 18_900, 1));
        o.registrarResultadoPago(true);
        Instant ahora = Instant.now();
        Suscripcion s = Suscripcion.activar(o, ahora.minus(Duration.ofDays(27)));
        assertThat(s.diasRestantes(ahora)).isEqualTo(3);
        assertThat(s.necesitaAviso(ahora)).isTrue();
        s.marcarAvisoEnviado();
        assertThat(s.necesitaAviso(ahora)).isFalse();
        Suscripcion lejos = Suscripcion.activar(o, ahora);
        assertThat(lejos.necesitaAviso(ahora)).isFalse();
    }

    // ---------- HU-14 / HU-15 ----------
    @Test @DisplayName("AC-044.1: cupón del 10 % sobre $50.000 deja el total en $45.000")
    void cuponDiezPorCiento() {
        LocalDate hoy = LocalDate.now();
        Orden o = new Orden(cliente(), new Plan(netflix, "Cincuenta", null, 50_000, 2));
        o.aplicarCupon(new Cupon("VERANO10", 10, hoy.plusDays(5), hoy, "gestor"), hoy);
        assertThat(o.getMontoCop()).isEqualTo(45_000);
        assertThat(o.getDescuentoCop()).isEqualTo(5_000);
        assertThat(o.getMontoBaseCop()).isEqualTo(50_000);
    }

    @Test @DisplayName("AC-045.1 (borde): un cupón que vence hoy, aplicado mañana, responde CUPON_VENCIDO")
    void cuponVencido() {
        LocalDate hoy = LocalDate.now();
        Cupon c = new Cupon("HOY15", 15, hoy, hoy, "gestor");
        assertThat(c.estaVigente(hoy)).isTrue();
        Orden o = new Orden(cliente(), new Plan(netflix, "Cincuenta", null, 50_000, 2));
        assertThat(codigoDe(() -> o.aplicarCupon(c, hoy.plusDays(1)))).isEqualTo(CodigoError.CUPON_VENCIDO);
        assertThat(o.getMontoCop()).isEqualTo(50_000);
    }

    @Test @DisplayName("AC-046.1: un segundo cupón responde CUPON_NO_ACUMULABLE y el total no cambia")
    void cuponNoAcumulable() {
        LocalDate hoy = LocalDate.now();
        Orden o = new Orden(cliente(), new Plan(netflix, "Cincuenta", null, 50_000, 2));
        o.aplicarCupon(new Cupon("UNO10", 10, hoy, hoy, "g"), hoy);
        assertThat(codigoDe(() -> o.aplicarCupon(new Cupon("DOS20", 20, hoy, hoy, "g"), hoy)))
                .isEqualTo(CodigoError.CUPON_NO_ACUMULABLE);
        assertThat(o.getMontoCop()).isEqualTo(45_000);
    }

    @Test @DisplayName("AC-048.1 (borde): una promoción del 50 % se acepta y una del 51 % responde CUPON_INVALIDO")
    void porcentajeBorde() {
        LocalDate hoy = LocalDate.now();
        assertThat(new Cupon("MITAD", 50, hoy, hoy, "g").getPorcentaje()).isEqualTo(50);
        assertThat(codigoDe(() -> new Cupon("MUCHO", 51, hoy, hoy, "g"))).isEqualTo(CodigoError.CUPON_INVALIDO);
    }
}
