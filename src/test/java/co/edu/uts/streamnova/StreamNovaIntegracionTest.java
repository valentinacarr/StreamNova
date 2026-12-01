package co.edu.uts.streamnova;

import co.edu.uts.streamnova.dao.ReporteVentasDao;
import co.edu.uts.streamnova.dao.VentaPorPlan;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.programacion.ProcesoDiario;
import co.edu.uts.streamnova.repositorio.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Pruebas de integración contra MySQL/MariaDB REAL (XAMPP), en una base aparte: streamnova_test.
 * Si MySQL no está encendido, estas pruebas se SALTAN (no fallan). No se usa H2.
 * Cada prueba crea sus propios datos con correos únicos, así se puede ejecutar muchas veces.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/streamnova_test?createDatabaseIfNotExist=true&serverTimezone=UTC",
        "streamnova.proceso-diario.cron=-"
})
@AutoConfigureMockMvc
@EnabledIf("mysqlDisponible")
class StreamNovaIntegracionTest {

    static boolean mysqlDisponible() {
        String clave = System.getenv().getOrDefault("DB_PASSWORD", "");
        String usuario = System.getenv().getOrDefault("DB_USER", "root");
        try (var c = DriverManager.getConnection("jdbc:mysql://localhost:3306/?connectTimeout=1500", usuario, clave)) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired RolRepository roles;
    @Autowired PlanRepository planes;
    @Autowired ServicioStreamingRepository servicios;
    @Autowired OrdenRepository ordenes;
    @Autowired SuscripcionRepository suscripciones;
    @Autowired CredencialAccesoRepository credenciales;
    @Autowired CorreoSalienteRepository correos;
    @Autowired CuponRepository cupones;
    @Autowired ProcesoDiario procesoDiario;
    @Autowired ReporteVentasDao reporte;
    @Autowired PasswordEncoder encoder;
    @Value("${streamnova.pasarela.secreto}") String secreto;

    // ---------------- ayudas ----------------
    private static String uid() { return UUID.randomUUID().toString().substring(0, 8); }

    private Usuario nuevoUsuario(String rol) {
        return usuarios.save(new Usuario("Prueba " + rol, rol.toLowerCase() + "-" + uid() + "@test.co",
                encoder.encode("Demo1234"), roles.findByCodigo(rol).orElseThrow(), true));
    }

    private static RequestPostProcessor como(Usuario u) {
        return user(u.getCorreo()).roles(u.getRol().getCodigo());
    }

    private Plan nuevoPlan(long precio) {
        ServicioStreaming s = servicios.findByNombreIgnoreCase("Servicio Pruebas")
                .orElseGet(() -> servicios.save(new ServicioStreaming("Servicio Pruebas")));
        return planes.save(new Plan(s, "Plan prueba " + uid(), null, precio, 2));
    }

    private Orden nuevaOrden(Usuario cliente, Plan plan, Boolean pagada) {
        Orden o = new Orden(cliente, plan);
        if (pagada != null) o.registrarResultadoPago(pagada);
        o = ordenes.save(o);
        if (Boolean.TRUE.equals(pagada)) {
            Suscripcion s = suscripciones.save(Suscripcion.activar(o, Instant.now()));
            credenciales.save(CredencialAcceso.generar(s, Instant.now()));
        }
        return o;
    }

    private long correosDe(Usuario u, String tipo) {
        return correos.countByDestinatarioIgnoreCaseAndTipo(u.getCorreo(), tipo);
    }

    private org.springframework.test.web.servlet.ResultActions notificar(Orden o, String tx, String estado, String firma)
            throws Exception {
        return mvc.perform(post("/pagos/notificacion").with(csrf())
                .param("transaccionId", tx).param("referencia", o.getCodigo()).param("estado", estado)
                .param("montoCop", String.valueOf(o.getMontoCop())).param("firma", firma));
    }

    // ================= HU-01 Entrar =================
    @Test @DisplayName("AC-001.1: un cliente entra y llega a su menú (catálogo)")
    void clienteEntra() throws Exception {
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        mvc.perform(formLogin("/login").userParameter("correo").user(u.getCorreo()).password("Demo1234"))
                .andExpect(redirectedUrl("/inicio"));
        mvc.perform(get("/inicio").with(como(u))).andExpect(redirectedUrl("/catalogo"));
    }

    @Test @DisplayName("AC-002.1: correo existente o inexistente con clave mala reciben el mismo CREDENCIALES_INVALIDAS")
    void mismoMensaje() throws Exception {
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        mvc.perform(formLogin("/login").userParameter("correo").user(u.getCorreo()).password("Mala1234"))
                .andExpect(redirectedUrl("/login?error=CREDENCIALES_INVALIDAS"));
        mvc.perform(formLogin("/login").userParameter("correo").user("no-existe-" + uid() + "@test.co").password("Mala1234"))
                .andExpect(redirectedUrl("/login?error=CREDENCIALES_INVALIDAS"));
    }

    @Test @DisplayName("AC-003.1 (borde): tras 5 fallos, la clave correcta responde CUENTA_BLOQUEADA")
    void bloqueo() throws Exception {
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        for (int i = 0; i < 5; i++) {
            mvc.perform(formLogin("/login").userParameter("correo").user(u.getCorreo()).password("Mala1234"));
        }
        mvc.perform(formLogin("/login").userParameter("correo").user(u.getCorreo()).password("Demo1234"))
                .andExpect(redirectedUrl("/login?error=CUENTA_BLOQUEADA"));
    }

    // ================= HU-02 Recuperar acceso =================
    @Test @DisplayName("AC-005.1 / AC-008.1: el enlace llega al correo, sirve una vez y luego es ENLACE_INVALIDO")
    void recuperarAcceso() throws Exception {
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        mvc.perform(post("/recuperar").with(csrf()).param("correo", u.getCorreo()))
                .andExpect(model().attribute("enviado", true));
        CorreoSaliente correo = correos.findByDestinatarioIgnoreCaseOrderByEnviadoEnDesc(u.getCorreo()).get(0);
        Matcher m = Pattern.compile("/recuperar/([A-Za-z0-9_-]+)").matcher(correo.getCuerpo());
        assertThat(m.find()).isTrue();
        String token = m.group(1);
        mvc.perform(post("/recuperar/" + token).with(csrf()).param("password", "Nueva1234"))
                .andExpect(redirectedUrl("/login?restablecida"));
        mvc.perform(formLogin("/login").userParameter("correo").user(u.getCorreo()).password("Nueva1234"))
                .andExpect(redirectedUrl("/inicio"));
        mvc.perform(get("/recuperar/" + token)).andExpect(status().isGone())
                .andExpect(content().string(containsString("ENLACE_INVALIDO")));
    }

    @Test @DisplayName("AC-006.1: un correo inexistente recibe la misma respuesta y no se envía correo")
    void correoInexistente() throws Exception {
        String correo = "nadie-" + uid() + "@test.co";
        mvc.perform(post("/recuperar").with(csrf()).param("correo", correo))
                .andExpect(model().attribute("enviado", true));
        assertThat(correos.findByDestinatarioIgnoreCaseOrderByEnviadoEnDesc(correo)).isEmpty();
    }

    @Test @DisplayName("AC-007.1 (borde): la sexta solicitud en una hora responde RECUPERACION_LIMITADA sin enviar correo")
    void recuperacionLimitada() throws Exception {
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        for (int i = 0; i < 5; i++) mvc.perform(post("/recuperar").with(csrf()).param("correo", u.getCorreo()));
        mvc.perform(post("/recuperar").with(csrf()).param("correo", u.getCorreo()))
                .andExpect(model().attribute("error", CodigoError.RECUPERACION_LIMITADA));
        assertThat(correosDe(u, "RECUPERACION")).isEqualTo(5);
    }

    // ================= HU-03 Abrir cuenta =================
    @Test @DisplayName("AC-009.2 (borde): clave de 7 caracteres se rechaza y la de 8 con letra y número se acepta")
    void politicaClave() throws Exception {
        String correo = "nuevo-" + uid() + "@test.co";
        mvc.perform(post("/registro").with(csrf()).param("nombre", "Sofía").param("correo", correo)
                        .param("password", "abc1234").param("aceptoTratamiento", "true"))
                .andExpect(view().name("registro"));
        assertThat(usuarios.existsByCorreoIgnoreCase(correo)).isFalse();
        mvc.perform(post("/registro").with(csrf()).param("nombre", "Sofía").param("correo", correo)
                        .param("password", "abcd1234").param("aceptoTratamiento", "true"))
                .andExpect(redirectedUrl("/login?registrado"));
        assertThat(usuarios.findByCorreoIgnoreCase(correo).orElseThrow().getRol().getCodigo()).isEqualTo(Rol.CLIENTE);
    }

    @Test @DisplayName("AC-010.1 / AC-011.1: sin aceptar tratamiento o con correo repetido no se abre la cuenta")
    void registroRechazado() throws Exception {
        mvc.perform(post("/registro").with(csrf()).param("nombre", "Sofía").param("correo", "x-" + uid() + "@test.co")
                        .param("password", "abcd1234"))
                .andExpect(model().attribute("error", CodigoError.TRATAMIENTO_NO_ACEPTADO));
        Usuario u = nuevoUsuario(Rol.CLIENTE);
        mvc.perform(post("/registro").with(csrf()).param("nombre", "Otra").param("correo", u.getCorreo())
                        .param("password", "abcd1234").param("aceptoTratamiento", "true"))
                .andExpect(model().attribute("error", CodigoError.CORREO_DUPLICADO));
    }

    // ================= HU-04 / RN-07 Roles =================
    @Test @DisplayName("AC-015.1 / AC-055.1: un Cliente no entra a la gestión del personal y el Administrador no entra a la auditoría")
    void accesoDenegado() throws Exception {
        mvc.perform(get("/admin/personal").with(como(nuevoUsuario(Rol.CLIENTE))))
                .andExpect(status().isForbidden()).andExpect(forwardedUrl("/acceso-denegado"));
        mvc.perform(get("/acceso-denegado")).andExpect(content().string(containsString("ACCESO_DENEGADO")));
        mvc.perform(get("/auditor").with(como(nuevoUsuario(Rol.ADMINISTRADOR))))
                .andExpect(status().isForbidden());
    }

    // ================= HU-05 / HU-07 / HU-08 Catálogo =================
    @Test @DisplayName("AC-016.1 / AC-017.1: un plan retirado no aparece y su dirección responde PLAN_NO_DISPONIBLE")
    void planRetirado() throws Exception {
        Plan p = nuevoPlan(12_000);
        mvc.perform(get("/catalogo")).andExpect(content().string(containsString(p.getNombre())));
        p.retirar();
        planes.save(p);
        mvc.perform(get("/catalogo")).andExpect(content().string(not(containsString(p.getNombre()))));
        mvc.perform(get("/catalogo/" + p.getId())).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("PLAN_NO_DISPONIBLE")));
    }

    @Test @DisplayName("AC-022.1 (borde): el Gestor no puede publicar un plan de $0 (PRECIO_INVALIDO)")
    void gestorPrecioCero() throws Exception {
        Usuario g = nuevoUsuario(Rol.GESTOR);
        mvc.perform(post("/gestor/planes/guardar").with(csrf()).with(como(g))
                        .param("servicio", "Servicio Pruebas").param("nombre", "Gratis " + uid())
                        .param("precioCop", "0").param("pantallas", "1"))
                .andExpect(model().attribute("error", CodigoError.PRECIO_INVALIDO));
        mvc.perform(post("/gestor/planes/guardar").with(csrf()).with(como(g))
                        .param("servicio", "Servicio Pruebas").param("nombre", "Un peso " + uid())
                        .param("precioCop", "1").param("pantallas", "1"))
                .andExpect(redirectedUrl("/gestor/planes"));
    }

    // ================= HU-09 / HU-10 Pago y entrega =================
    @Test @DisplayName("AC-028.1 / AC-032.1 / AC-034.1 / AC-036.1: pago aprobado entrega acceso una sola vez y envía correo")
    void pagoAprobado() throws Exception {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Plan p = nuevoPlan(50_000);
        mvc.perform(post("/cliente/comprar/" + p.getId()).with(csrf()).with(como(c)))
                .andExpect(redirectedUrlPattern("/cliente/compras/SN-*"));
        Orden o = ordenes.findByClienteCorreoIgnoreCaseOrderByCreadaEnDesc(c.getCorreo()).get(0);
        assertThat(o.getEstado()).isEqualTo(EstadoOrden.PENDIENTE);
        assertThat(o.getMontoCop()).isEqualTo(50_000);

        String tx = "TX-" + uid();
        String firma = FirmaPasarela.firmar(tx, o.getCodigo(), "APPROVED", 50_000, secreto);
        notificar(o, tx, "APPROVED", firma).andExpect(redirectedUrl("/cliente/compras/" + o.getCodigo()));
        notificar(o, tx, "APPROVED", firma).andExpect(redirectedUrl("/cliente/compras/" + o.getCodigo()));

        assertThat(ordenes.findById(o.getId()).orElseThrow().getEstado()).isEqualTo(EstadoOrden.PAGADA);
        assertThat(suscripciones.findByClienteCorreoIgnoreCaseOrderByFechaVencimientoDesc(c.getCorreo())).hasSize(1);
        assertThat(correosDe(c, "CONFIRMACION_COMPRA")).isEqualTo(1);
        mvc.perform(get("/cliente/compras/" + o.getCodigo()).with(como(c)))
                .andExpect(content().string(containsString("Tus datos de acceso")));
    }

    @Test @DisplayName("AC-033.1: pago declinado deja la orden FALLIDA y sin entrega")
    void pagoDeclinado() throws Exception {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Orden o = nuevaOrden(c, nuevoPlan(30_000), null);
        String tx = "TX-" + uid();
        notificar(o, tx, "DECLINED", FirmaPasarela.firmar(tx, o.getCodigo(), "DECLINED", o.getMontoCop(), secreto));
        assertThat(ordenes.findById(o.getId()).orElseThrow().getEstado()).isEqualTo(EstadoOrden.FALLIDA);
        assertThat(suscripciones.existsByOrdenId(o.getId())).isFalse();
    }

    @Test @DisplayName("AC-035.1: una notificación con firma inválida se rechaza (FIRMA_INVALIDA) y la orden no cambia")
    void firmaInvalida() throws Exception {
        Orden o = nuevaOrden(nuevoUsuario(Rol.CLIENTE), nuevoPlan(30_000), null);
        notificar(o, "TX-" + uid(), "APPROVED", "firma-falsa")
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("FIRMA_INVALIDA")));
        assertThat(ordenes.findById(o.getId()).orElseThrow().getEstado()).isEqualTo(EstadoOrden.PENDIENTE);
    }

    @Test @DisplayName("AC-038.1 / AC-039.1: un cliente no puede ver la orden de otro (ACCESO_DENEGADO)")
    void ordenAjena() throws Exception {
        Orden o = nuevaOrden(nuevoUsuario(Rol.CLIENTE), nuevoPlan(30_000), true);
        mvc.perform(get("/cliente/compras/" + o.getCodigo()).with(como(nuevoUsuario(Rol.CLIENTE))))
                .andExpect(status().isForbidden());
    }

    // ================= HU-12 / HU-13 Proceso diario =================
    @Test @DisplayName("AC-042.1 (borde): con 3 días restantes, dos corridas del proceso envían un solo aviso")
    void avisoUnico() {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Orden o = nuevaOrden(c, nuevoPlan(20_000), null);
        o.registrarResultadoPago(true);
        o = ordenes.save(o);
        suscripciones.save(Suscripcion.activar(o, Instant.now().minus(Duration.ofDays(27))));
        procesoDiario.ejecutar(Instant.now(), "prueba");
        procesoDiario.ejecutar(Instant.now(), "prueba");
        assertThat(correosDe(c, "AVISO_VENCIMIENTO")).isEqualTo(1);
    }

    @Test @DisplayName("AC-041.1: el proceso diario marca VENCIDA una suscripción que ya pasó su fecha")
    void marcaVencidas() {
        Orden o = nuevaOrden(nuevoUsuario(Rol.CLIENTE), nuevoPlan(20_000), null);
        o.registrarResultadoPago(true);
        o = ordenes.save(o);
        Suscripcion s = Suscripcion.activar(o, Instant.now().minus(Duration.ofDays(29)).minus(Duration.ofHours(23)));
        s = suscripciones.save(s);
        procesoDiario.ejecutar(Instant.now().plus(Duration.ofHours(2)), "prueba");
        assertThat(suscripciones.findById(s.getId()).orElseThrow().getEstado()).isEqualTo(EstadoSuscripcion.VENCIDA);
    }

    // ================= HU-14 / HU-15 Cupones =================
    @Test @DisplayName("AC-044.1 / AC-046.1 / RN-05: cupón del 10 %, no acumulable y de un solo uso por cliente")
    void cupones() throws Exception {
        LocalDate hoy = LocalDate.now();
        Cupon diez = cupones.save(new Cupon("T10" + uid().toUpperCase(), 10, hoy.plusDays(3), hoy, "prueba"));
        Cupon veinte = cupones.save(new Cupon("T20" + uid().toUpperCase(), 20, hoy.plusDays(3), hoy, "prueba"));
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Plan p = nuevoPlan(50_000);
        Orden o = nuevaOrden(c, p, null);

        mvc.perform(post("/cliente/compras/" + o.getCodigo() + "/cupon").with(csrf()).with(como(c)).param("cupon", diez.getCodigo()));
        assertThat(ordenes.findById(o.getId()).orElseThrow().getMontoCop()).isEqualTo(45_000);

        mvc.perform(post("/cliente/compras/" + o.getCodigo() + "/cupon").with(csrf()).with(como(c)).param("cupon", veinte.getCodigo()))
                .andExpect(flash().attribute("error", CodigoError.CUPON_NO_ACUMULABLE));
        assertThat(ordenes.findById(o.getId()).orElseThrow().getMontoCop()).isEqualTo(45_000);

        Orden otra = nuevaOrden(c, p, null);
        mvc.perform(post("/cliente/compras/" + otra.getCodigo() + "/cupon").with(csrf()).with(como(c)).param("cupon", diez.getCodigo()))
                .andExpect(flash().attribute("error", CodigoError.CUPON_YA_USADO));
    }

    @Test @DisplayName("AC-047.1 / AC-048.1: el Gestor lanza una promoción del 50 % y la del 51 % se rechaza")
    void gestorPromociones() throws Exception {
        Usuario g = nuevoUsuario(Rol.GESTOR);
        String ok = "P50" + uid().toUpperCase(), mal = "P51" + uid().toUpperCase();
        String fin = LocalDate.now().plusDays(10).toString();
        mvc.perform(post("/gestor/cupones").with(csrf()).with(como(g)).param("codigo", ok).param("porcentaje", "50").param("fechaFin", fin));
        mvc.perform(post("/gestor/cupones").with(csrf()).with(como(g)).param("codigo", mal).param("porcentaje", "51").param("fechaFin", fin))
                .andExpect(flash().attribute("error", CodigoError.CUPON_INVALIDO));
        assertThat(cupones.existsByCodigoIgnoreCase(ok)).isTrue();
        assertThat(cupones.existsByCodigoIgnoreCase(mal)).isFalse();
    }

    // ================= HU-16 / HU-17 Soporte =================
    @Test @DisplayName("AC-049.1 / AC-050.1: el Agente encuentra las compras sin ver datos de acceso; sin coincidencias → SIN_RESULTADOS")
    void soporteBusca() throws Exception {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Orden o = nuevaOrden(c, nuevoPlan(30_000), true);
        String clave = credenciales.findBySuscripcionId(suscripciones.findByOrdenId(o.getId()).orElseThrow().getId())
                .orElseThrow().getClaveServicio();
        Usuario agente = nuevoUsuario(Rol.AGENTE);
        mvc.perform(get("/soporte").param("q", c.getCorreo()).with(como(agente)))
                .andExpect(content().string(containsString(o.getCodigo())))
                .andExpect(content().string(not(containsString(clave))));
        mvc.perform(get("/soporte").param("q", "nadie-" + uid() + "@test.co").with(como(agente)))
                .andExpect(model().attribute("error", CodigoError.SIN_RESULTADOS));
    }

    @Test @DisplayName("AC-051.1 / AC-052.1 / AC-053.1: reenvío solo de órdenes pagadas y máximo 3 en 24 h")
    void soporteReenvia() throws Exception {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Usuario agente = nuevoUsuario(Rol.AGENTE);
        Orden pagada = nuevaOrden(c, nuevoPlan(30_000), true);
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/soporte/reenviar/" + pagada.getCodigo()).with(csrf()).with(como(agente)))
                    .andExpect(flash().attributeExists("ok"));
        }
        mvc.perform(post("/soporte/reenviar/" + pagada.getCodigo()).with(csrf()).with(como(agente)))
                .andExpect(flash().attribute("error", CodigoError.LIMITE_REENVIOS));
        assertThat(correosDe(c, "REENVIO_ACCESO")).isEqualTo(3);

        Orden fallida = nuevaOrden(c, nuevoPlan(30_000), false);
        mvc.perform(post("/soporte/reenviar/" + fallida.getCodigo()).with(csrf()).with(como(agente)))
                .andExpect(flash().attribute("error", CodigoError.ORDEN_NO_PAGADA));
    }

    // ================= HU-20 Ventas =================
    @Test @DisplayName("AC-058.1 / AC-059.1: 4 pagadas de $50.000 y 1 fallida → 4 órdenes y $200.000; rango invertido → RANGO_INVALIDO")
    void ventasPorPlan() throws Exception {
        Usuario c = nuevoUsuario(Rol.CLIENTE);
        Plan p = nuevoPlan(50_000);
        for (int i = 0; i < 4; i++) nuevaOrden(c, p, true);
        nuevaOrden(c, p, false);
        VentaPorPlan fila = reporte.ventasPorPlan(Instant.now().minus(Duration.ofDays(1)), Instant.now().plus(Duration.ofDays(1)))
                .stream().filter(v -> v.plan().equals(p.getNombre())).findFirst().orElseThrow();
        assertThat(fila.ordenes()).isEqualTo(4);
        assertThat(fila.totalCop()).isEqualTo(200_000);

        LocalDate hoy = LocalDate.now();
        mvc.perform(get("/gestor/ventas").with(como(nuevoUsuario(Rol.GESTOR)))
                        .param("desde", hoy.toString()).param("hasta", hoy.minusDays(1).toString()))
                .andExpect(model().attribute("error", CodigoError.RANGO_INVALIDO));
    }
}
