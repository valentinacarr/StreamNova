StreamNova: tienda de suscripciones de streaming
=================================================

Aplicación web para comprar y administrar planes de suscripción de servicios de streaming, hecha con **Spring MVC, Thymeleaf, Bootstrap 5, JPA (Hibernate) y MySQL**. Tiene 5 roles (Cliente, Administrador, Gestor de catálogo, Agente de soporte y Auditor), 14 entidades y 20 historias de usuario. Se desarrolló en tres sprints de Scrum, con desarrollo dirigido por especificaciones (SDD).

**Sin capa Service, sin REST y sin servlets escritos a mano:** los controladores MVC usan directamente los repositorios de Spring Data y DAO con `EntityManager`, y las reglas de negocio están dentro de las entidades.

🔗 **Demo en línea: https://streamnova-sm46.onrender.com**. Usa el plan gratis de Render: si nadie la ha usado en un rato, la primera visita tarda cerca de un minuto en despertar.

Usuarios de prueba, todos con la clave `Demo1234`: `laura@correo.test` (Cliente), `admin@streamnova.test`, `gestor@streamnova.test`, `soporte@streamnova.test` y `auditor@streamnova.test`.

APP UI
------

<img src="docs/capturas/01-inicio.png" width="32%"> <img src="docs/capturas/03-catalogo.png" width="32%"> <img src="docs/capturas/04-ficha-plan.png" width="32%">
<img src="docs/capturas/05-compra-cupon.png" width="32%"> <img src="docs/capturas/06-pasarela.png" width="32%"> <img src="docs/capturas/07-datos-acceso.png" width="32%">
<img src="docs/capturas/08-suscripciones.png" width="32%"> <img src="docs/capturas/09-gestor-planes.png" width="32%"> <img src="docs/capturas/10-gestor-ventas.png" width="32%">
<img src="docs/capturas/02-entrar.png" width="32%"> <img src="docs/capturas/11-soporte.png" width="32%"> <img src="docs/capturas/12-auditoria.png" width="32%">

Reglas de negocio dentro de la entidad JPA (sin capa Service)
-------------------------------------------------------------

La misma clase es la entidad que JPA guarda en MySQL y también hace cumplir las reglas de la especificación. Por ejemplo, un cupón solo se aplica a órdenes pendientes, no se acumula y debe estar vigente (RN-05):

```java
@Entity
@Table(name = "orden")
public class Orden {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cupon_id")
    private Cupon cupon;                     // HU-14: como máximo un cupón

    @Column(name = "descuento_cop", nullable = false)
    private long descuentoCop;
    ...
    public void aplicarCupon(Cupon nuevo, LocalDate hoy) {
        if (estado != EstadoOrden.PENDIENTE) throw new ReglaNegocioException(CodigoError.ORDEN_YA_PROCESADA);
        if (cupon != null) throw new ReglaNegocioException(CodigoError.CUPON_NO_ACUMULABLE);
        if (!nuevo.estaVigente(hoy)) throw new ReglaNegocioException(CodigoError.CUPON_VENCIDO);
        this.cupon = nuevo;
        this.descuentoCop = nuevo.descuentoSobre(montoCop);
        this.montoCop = montoCop - descuentoCop;
    }
}
```

Controlador MVC que usa los repositorios directamente
-----------------------------------------------------

No hay `@Service` entre el controlador y los datos. El controlador consulta los repositorios, la entidad aplica la regla y el DAO deja el registro de auditoría:

```java
@PostMapping("/compras/{codigo}/cupon")
@Transactional
public String aplicarCupon(@PathVariable String codigo, @RequestParam("cupon") String codigoCupon, ...) {
    Orden orden = ordenes.findByCodigoIgnoreCase(codigo).orElse(null);
    ...
    Cupon cupon = cupones.findByCodigoIgnoreCase(codigoCupon.trim())
            .orElseThrow(() -> new ReglaNegocioException(CodigoError.CUPON_INVALIDO));
    if (ordenes.existsByClienteIdAndCuponIdAndEstadoNot(cliente.getId(), cupon.getId(), EstadoOrden.FALLIDA)) {
        throw new ReglaNegocioException(CodigoError.CUPON_YA_USADO);       // un uso por cliente
    }
    orden.aplicarCupon(cupon, LocalDate.now(Formato.BOGOTA));
    ordenes.save(orden);
    auditoria.registrar(principal.getName(), "CUPON_APLICADO", "Orden", orden.getCodigo(), ...);
    return "redirect:/cliente/compras/" + orden.getCodigo();
}
```

DAO con EntityManager y JPQL
----------------------------

Los reportes y la auditoría usan un DAO con `EntityManager`. La auditoría solo se inserta y se consulta: la entidad es `@Immutable` y no hay métodos para editarla ni borrarla.

```java
@Repository
public class ReporteVentasDao {
    @PersistenceContext
    private EntityManager em;

    public List<VentaPorPlan> ventasPorPlan(Instant desde, Instant hasta) {
        return em.createQuery("""
                SELECT new co.edu.uts.streamnova.dao.VentaPorPlan(s.nombre, p.nombre, COUNT(o), SUM(o.montoCop))
                FROM Orden o JOIN o.plan p JOIN p.servicio s
                WHERE o.estado = :pagada AND o.creadaEn >= :desde AND o.creadaEn < :hasta
                GROUP BY p.id, s.nombre, p.nombre ORDER BY SUM(o.montoCop) DESC
                """, VentaPorPlan.class)
                .setParameter("pagada", EstadoOrden.PAGADA)
                .setParameter("desde", desde).setParameter("hasta", hasta)
                .getResultList();
    }
}
```

Cada rol ve solo lo suyo (Spring Security)
------------------------------------------

```java
http.authorizeHttpRequests(a -> a
        .requestMatchers("/", "/catalogo/**", "/registro", "/login", "/recuperar/**").permitAll()
        .requestMatchers("/cliente/**", "/pasarela/**").hasRole(Rol.CLIENTE)
        .requestMatchers("/admin/**").hasRole(Rol.ADMINISTRADOR)
        .requestMatchers("/gestor/**").hasRole(Rol.GESTOR)
        .requestMatchers("/soporte/**").hasRole(Rol.AGENTE)
        .requestMatchers("/auditor/**").hasRole(Rol.AUDITOR)
        .anyRequest().authenticated())
    .formLogin(f -> f.loginPage("/login").successHandler(manejador).failureHandler(manejador))
    .exceptionHandling(e -> e.accessDeniedPage("/acceso-denegado"));   // ACCESO_DENEGADO
```

Las contraseñas se guardan con BCrypt. Al quinto intento fallido la cuenta se bloquea 15 minutos, y el mensaje de error es el mismo exista o no el correo.

Pasarela de pagos con notificación firmada
------------------------------------------

La pasarela es una **simulación local del flujo de Wompi**, porque Wompi es una API REST externa y el curso no acepta REST. La pasarela envía su resultado firmado con SHA-256, y StreamNova lo verifica antes de entregar el acceso. Una notificación repetida se ignora:

```java
boolean firmaValida = FirmaPasarela.esValida(transaccionId, referencia, estado, montoCop, secreto, firma);
if (orden == null || !firmaValida || orden.getMontoCop() != montoCop) {
    auditoria.registrar("pasarela", "NOTIFICACION_RECHAZADA", ...);            // FIRMA_INVALIDA
    return "error-negocio";
}
if (notificaciones.existsByTransaccionId(transaccionId) || orden.getEstado() != EstadoOrden.PENDIENTE) {
    return "redirect:/cliente/compras/" + orden.getCodigo();                    // sin segunda entrega
}
orden.registrarResultadoPago("APPROVED".equals(estado));
if (aprobado) {
    Suscripcion s = suscripciones.save(Suscripcion.activar(orden, ahora));      // 30 días
    credenciales.save(CredencialAcceso.generar(s, ahora));                      // solo los ve el titular
}
```

Tarea diaria programada
-----------------------

Todos los días a las 6:00 a. m. (hora de Colombia) se marcan las suscripciones vencidas y se avisa por correo, una sola vez, cuando faltan 3 días. Si el correo falla, queda registrado y se reintenta al día siguiente.

```java
@Scheduled(cron = "${streamnova.proceso-diario.cron}", zone = "America/Bogota")
public void programado() { ejecutar(Instant.now(), "sistema"); }
```

Modelo de datos
---------------

14 tablas en [`schema.sql`](src/main/resources/schema.sql) (InnoDB, utf8mb4, con llaves foráneas y CHECK):

```
rol 1──N usuario 1──N orden N──1 plan N──1 servicio_streaming
          │              │  │        └──1:N titulo_destacado (máx. 5)
          │              │  └──N:1 cupon
          │              ├──1:1 suscripcion 1──1 credencial_acceso
          │              ├──1:N notificacion_pago
          │              └──1:N reenvio_acceso
          └──1:N token_recuperacion
correo_saliente, registro_auditoria (independientes, solo inserción)
```

Pruebas automáticas
-------------------

37 pruebas en verde con `mvn test`:

- **15 pruebas de reglas de negocio.** No usan base de datos.
- **22 pruebas de integración** con MockMvc contra **MySQL real**, en una base aparte llamada `streamnova_test`. No se usa H2. Si MySQL está apagado, se saltan solas.

La [matriz de trazabilidad](TRAZABILIDAD.md) relaciona cada requisito con su criterio de aceptación, su prueba y su código.

```java
@Test @DisplayName("AC-044.1: cupón del 10 % sobre $50.000 deja el total en $45.000")
void cuponDiezPorCiento() {
    Orden o = new Orden(cliente(), new Plan(netflix, "Cincuenta", null, 50_000, 2));
    o.aplicarCupon(new Cupon("VERANO10", 10, hoy.plusDays(5), hoy, "gestor"), hoy);
    assertThat(o.getMontoCop()).isEqualTo(45_000);
}
```

Project Structure
-----------------

```
streamnova/
├── src/main/java/co/edu/uts/streamnova/
│   ├── dominio/        14 entidades JPA con sus reglas + CodigoError
│   ├── repositorio/    interfaces Spring Data JPA
│   ├── dao/            AuditoriaDao y ReporteVentasDao (EntityManager)
│   ├── web/            controladores MVC por rol (Cliente, Admin, Gestor, Soporte, Auditor, Pasarela…)
│   ├── seguridad/      Spring Security: login, bloqueo y permisos por rol
│   ├── programacion/   ProcesoDiario (@Scheduled)
│   └── config/         carga de datos de ejemplo
├── src/main/resources/
│   ├── templates/      vistas Thymeleaf + Bootstrap
│   ├── static/         css/app.css y js/animaciones.js
│   ├── schema.sql      modelo físico (MySQL / MariaDB)
│   └── application.properties
├── src/test/java/      ReglasDominioTest y StreamNovaIntegracionTest
├── docs/capturas/      capturas de la aplicación
├── Dockerfile · render.yaml   despliegue en Render
└── TRAZABILIDAD.md     requisitos → criterios → pruebas → código
```

Cómo ejecutarlo en local (XAMPP)
--------------------------------

1. En el **XAMPP Control Panel**, pulsa **Start** en **MySQL**.
2. Dentro de la carpeta del proyecto, ejecuta `mvn spring-boot:run`, o corre `StreamNovaApplication` desde IntelliJ.
3. Abre **http://localhost:8098**. La base `streamnova` se crea sola, con datos de ejemplo.

| Variable | Para qué | Valor por defecto |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión a MySQL | `localhost:3306/streamnova`, `root`, vacía |
| `PORT` | Puerto web | `8098` |
| `PASARELA_SECRETO` | Secreto con que se firman las notificaciones de pago | valor de desarrollo |
| `BANDEJA_PRUEBAS` | Bandeja pública de correos simulados (`/dev/bandeja`) | `true` |

Despliegue en línea (Render + TiDB Cloud)
-----------------------------------------

La demo corre en **Render** (plan gratis, con Docker) y usa como base de datos **TiDB Cloud Starter**, que es compatible con MySQL y gratis.

1. En [TiDB Cloud](https://tidbcloud.com), crea una instancia **Starter** compatible con MySQL; conviene la región Oregón (us-west-2), cerca de Render. Luego abre **Connect** y copia el host, el puerto, el usuario y la contraseña.
2. En [Render](https://render.com), elige **New → Blueprint** y selecciona este repositorio. Render lee `render.yaml` y construye el `Dockerfile`.
3. Llena las variables:
   - `DB_URL` con `jdbc:mysql://HOST:4000/streamnova?createDatabaseIfNotExist=true&sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&serverTimezone=UTC`
   - `DB_USER` y `DB_PASSWORD` con los datos de TiDB.
4. Al terminar, Render da un enlace `https://streamnova-xxxx.onrender.com`. En el plan gratis, la app se duerme si nadie la usa y tarda cerca de un minuto en despertar.

Equipo
------

Proyecto de **Programación Java**, UTS, 2026.
Valentina Carreño y David Delgado · Docente: Julián Barney Jaimes Rincón.
Todos los datos son ficticios (Ley 1581 de 2012).
