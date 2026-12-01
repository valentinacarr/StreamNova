package co.edu.uts.streamnova.config;

import co.edu.uts.streamnova.dao.AuditoriaDao;
import co.edu.uts.streamnova.dominio.*;
import co.edu.uts.streamnova.repositorio.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Carga datos ficticios la primera vez que arranca (tabla rol vacía).
 * Todos los usuarios de prueba usan la contraseña Demo1234.
 */
@Component
public class CargaInicial implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);
    public static final String CLAVE_DEMO = "Demo1234";

    private final RolRepository roles;
    private final UsuarioRepository usuarios;
    private final ServicioStreamingRepository servicios;
    private final PlanRepository planes;
    private final OrdenRepository ordenes;
    private final TituloDestacadoRepository titulos;
    private final SuscripcionRepository suscripciones;
    private final CredencialAccesoRepository credenciales;
    private final CuponRepository cupones;
    private final AuditoriaDao auditoria;
    private final PasswordEncoder encoder;

    public CargaInicial(RolRepository roles, UsuarioRepository usuarios, ServicioStreamingRepository servicios,
                        PlanRepository planes, OrdenRepository ordenes, TituloDestacadoRepository titulos,
                        SuscripcionRepository suscripciones, CredencialAccesoRepository credenciales,
                        CuponRepository cupones, AuditoriaDao auditoria, PasswordEncoder encoder) {
        this.cupones = cupones;
        this.roles = roles;
        this.usuarios = usuarios;
        this.servicios = servicios;
        this.planes = planes;
        this.ordenes = ordenes;
        this.titulos = titulos;
        this.suscripciones = suscripciones;
        this.credenciales = credenciales;
        this.auditoria = auditoria;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (roles.count() == 0) cargarDatosBase();
        if (titulos.count() == 0) cargarTitulos();
        if (suscripciones.count() == 0) cargarSuscripciones();
        if (cupones.count() == 0) cargarSprint3();
    }

    /** Sprint 3: cupones de ejemplo y una suscripción a 3 días de vencer para demostrar el aviso (HU-13). */
    private void cargarSprint3() {
        LocalDate hoy = LocalDate.now(co.edu.uts.streamnova.web.Formato.BOGOTA);
        cupones.save(new Cupon("VERANO10", 10, hoy.plusMonths(1), hoy, "gestor@streamnova.test"));
        cupones.save(new Cupon("BIENVENIDA20", 20, hoy.plusMonths(2), hoy, "gestor@streamnova.test"));
        cupones.save(new Cupon("ULTIMODIA15", 15, hoy, hoy, "gestor@streamnova.test"));

        usuarios.findByCorreoIgnoreCase("andres@correo.test").ifPresent(andres -> {
            if (ordenes.findByCodigoIgnoreCase("SN-DEMO007").isPresent()) return;
            planes.findAll().stream().filter(p -> p.getNombre().equals("Netflix Estándar")).findFirst().ifPresent(plan -> {
                Instant pago = Instant.now().minus(Duration.ofDays(27)).minus(Duration.ofHours(12));
                Orden o = ordenes.save(Orden.historica(andres, plan, EstadoOrden.PAGADA, pago, "SN-DEMO007"));
                Suscripcion s = suscripciones.save(Suscripcion.activar(o, pago));
                credenciales.save(CredencialAcceso.generar(s, pago));
            });
        });
        auditoria.registrar("sistema", "CARGA_INICIAL", "Cupon", null, null,
                "3 cupones y 1 suscripción por vencer", "Datos de ejemplo del Sprint 3");
    }

    /** Sprint 2: títulos destacados de ejemplo (sinopsis propias, sin pósters reales). */
    private void cargarTitulos() {
        Map<String, String[][]> porServicio = Map.of(
                "Netflix", new String[][]{
                        {"Stranger Things", "Un grupo de amigos enfrenta fenómenos sobrenaturales en un pequeño pueblo de los años 80."},
                        {"Dark", "Cuatro familias descubren que el tiempo en su pueblo no avanza en línea recta."},
                        {"The Crown", "Drama sobre el reinado de Isabel II y los momentos que marcaron la monarquía."}},
                "Disney+", new String[][]{
                        {"The Mandalorian", "Un cazarrecompensas solitario protege a un pequeño ser buscado en toda la galaxia."},
                        {"Loki", "El dios del engaño queda atrapado en una agencia que vigila la línea del tiempo."},
                        {"Bluey", "Las aventuras diarias de una familia de perros que convierte todo en juego."}},
                "Max", new String[][]{
                        {"The Last of Us", "Tras una pandemia, un sobreviviente acompaña a una adolescente a través del país."},
                        {"Succession", "Los hijos de un magnate de los medios luchan por heredar el imperio familiar."},
                        {"House of the Dragon", "La casa Targaryen se divide en una guerra por el trono."}},
                "Prime Video", new String[][]{
                        {"The Boys", "Un grupo de justicieros se enfrenta a superhéroes corruptos y famosos."},
                        {"Reacher", "Un exinvestigador militar recorre el país resolviendo crímenes a su manera."},
                        {"Fallout", "Una joven sale de su refugio subterráneo a un mundo devastado."}});
        int total = 0;
        for (Plan p : planes.findAll()) {
            String[][] lista = porServicio.get(p.getServicio().getNombre());
            if (lista == null) continue;
            for (String[] t : lista) {
                p.destacarTitulo(t[0], t[1], null, null);
                total++;
            }
            planes.save(p);
        }
        auditoria.registrar("sistema", "CARGA_INICIAL", "TituloDestacado", null, null,
                total + " títulos destacados", "Datos de ejemplo del Sprint 2");
    }

    /** Sprint 2: cada orden PAGADA sin suscripción recibe su suscripción y datos de acceso. */
    private void cargarSuscripciones() {
        int total = 0;
        for (Orden o : ordenes.findAll()) {
            if (o.getEstado() != EstadoOrden.PAGADA || suscripciones.existsByOrdenId(o.getId())) continue;
            Suscripcion s = suscripciones.save(Suscripcion.activar(o, o.getCreadaEn()));
            credenciales.save(CredencialAcceso.generar(s, o.getCreadaEn()));
            total++;
        }
        if (total > 0) {
            auditoria.registrar("sistema", "CARGA_INICIAL", "Suscripcion", null, null,
                    total + " suscripciones de órdenes pagadas", "Datos de ejemplo del Sprint 2");
        }
    }

    private void cargarDatosBase() {

        Rol cliente = roles.save(new Rol(Rol.CLIENTE, "Cliente"));
        Rol admin = roles.save(new Rol(Rol.ADMINISTRADOR, "Administrador"));
        Rol gestor = roles.save(new Rol(Rol.GESTOR, "Gestor de catálogo"));
        Rol agente = roles.save(new Rol(Rol.AGENTE, "Agente de soporte"));
        Rol auditor = roles.save(new Rol(Rol.AUDITOR, "Auditor"));

        String hash = encoder.encode(CLAVE_DEMO);
        usuarios.save(new Usuario("Ana Administradora", "admin@streamnova.test", hash, admin, true));
        usuarios.save(new Usuario("Carlos Gestor", "gestor@streamnova.test", hash, gestor, true));
        usuarios.save(new Usuario("Sara Soporte", "soporte@streamnova.test", hash, agente, true));
        usuarios.save(new Usuario("Mateo Auditor", "auditor@streamnova.test", hash, auditor, true));
        Usuario laura = usuarios.save(new Usuario("Laura Pérez", "laura@correo.test", hash, cliente, true));
        Usuario andres = usuarios.save(new Usuario("Andrés Gómez", "andres@correo.test", hash, cliente, true));

        Map<String, ServicioStreaming> s = new HashMap<>();
        for (String nombre : new String[]{"Netflix", "Disney+", "Max", "Prime Video", "Paramount+"}) {
            s.put(nombre, servicios.save(new ServicioStreaming(nombre)));
        }

        Plan netflixBasico = planes.save(new Plan(s.get("Netflix"), "Netflix Básico", "Calidad HD en un dispositivo a la vez.", 18_900, 1));
        Plan netflixPremium = planes.save(new Plan(s.get("Netflix"), "Netflix Premium", "4K + HDR, ideal para familias.", 44_900, 4));
        planes.save(new Plan(s.get("Netflix"), "Netflix Estándar", "Full HD en dos pantallas.", 33_900, 2));
        Plan disney = planes.save(new Plan(s.get("Disney+"), "Disney+ Estándar", "Disney, Pixar, Marvel y Star Wars.", 31_900, 2));
        planes.save(new Plan(s.get("Disney+"), "Disney+ Premium", "4K UHD y descargas en más dispositivos.", 45_900, 4));
        Plan max = planes.save(new Plan(s.get("Max"), "Max Estándar", "Series de HBO y películas de estreno.", 29_900, 2));
        Plan prime = planes.save(new Plan(s.get("Prime Video"), "Prime Video", "Películas, series y deportes en vivo.", 14_900, 3));
        Plan paramount = planes.save(new Plan(s.get("Paramount+"), "Paramount+ Básico", "Plan que ya no se ofrece.", 16_900, 2));
        paramount.retirar();
        planes.save(paramount);

        Instant ahora = Instant.now();
        ordenes.save(Orden.historica(laura, netflixPremium, EstadoOrden.PAGADA, ahora.minus(Duration.ofDays(5)), "SN-DEMO001"));
        ordenes.save(Orden.historica(laura, disney, EstadoOrden.PAGADA, ahora.minus(Duration.ofDays(40)), "SN-DEMO002"));
        ordenes.save(Orden.historica(laura, max, EstadoOrden.FALLIDA, ahora.minus(Duration.ofDays(2)), "SN-DEMO003"));
        ordenes.save(Orden.historica(andres, prime, EstadoOrden.PAGADA, ahora.minus(Duration.ofDays(10)), "SN-DEMO004"));
        ordenes.save(Orden.historica(andres, netflixBasico, EstadoOrden.PAGADA, ahora.minus(Duration.ofDays(1)), "SN-DEMO005"));
        ordenes.save(Orden.historica(laura, paramount, EstadoOrden.PAGADA, ahora.minus(Duration.ofDays(12)), "SN-DEMO006"));

        auditoria.registrar("sistema", "CARGA_INICIAL", "Sistema", null, null,
                "5 roles, 6 usuarios, 8 planes, 6 órdenes", "Datos ficticios para el entorno local");
        log.info("StreamNova: datos de prueba cargados. Usuarios *@streamnova.test / *@correo.test, clave {}", CLAVE_DEMO);
    }
}
