# Matriz de trazabilidad — StreamNova (SPEC-STR-001)

Cada requisito EARS se rastrea hasta su criterio de aceptación, su prueba y el código que lo cumple.

- **Prueba unitaria:** `ReglasDominioTest` (src/test/java/.../dominio). No necesita base de datos.
- **Prueba de integración:** `StreamNovaIntegracionTest` (src/test/java/...). Corre contra MySQL/MariaDB de XAMPP en la base `streamnova_test`. Si MySQL está apagado, se salta.
- **Manual:** se verificó en el navegador, criterio por criterio.

Resultado de la última ejecución (`mvn test`): **37 pruebas, 0 fallos** (15 unitarias y 22 de integración).

| HU | Sprint | Requisitos | Criterios | Prueba automática | Código principal |
|---|---|---|---|---|---|
| HU-01 Entrar | 1 | REQ-001…004 | AC-001.1, AC-002.1, AC-003.1, AC-004.1 | `clienteEntra`, `mismoMensaje`, `bloqueo`, `quintoIntentoBloquea`; AC-004.1 manual (salir invalida la sesión) | `SeguridadConfig`, `ManejadorIngreso`, `UsuarioDetailsAdapter`, `Usuario` |
| HU-02 Recuperar acceso | 3 (venía del 1) | REQ-005…008 | AC-005.1, AC-005.2, AC-006.1, AC-007.1, AC-008.1 | `recuperarAcceso`, `correoInexistente`, `recuperacionLimitada`, `enlaceVencido`, `enlaceUsado` | `RecuperacionController`, `TokenRecuperacion` |
| HU-03 Abrir cuenta | 1 | REQ-009…011 | AC-009.1, AC-009.2, AC-010.1, AC-011.1 | `politicaClave`, `registroRechazado` | `AuthController` |
| HU-04 Personal | 1 | REQ-012…015 | AC-012.1, AC-013.1, AC-014.1, AC-015.1 | `accesoDenegado`; AC-012/013/014 manual | `AdminController`, `SeguridadConfig` |
| HU-05 Comparar planes | 1 | REQ-016, 017 | AC-016.1, AC-017.1 | `planRetirado` | `CatalogoController` |
| HU-06 Contenido del plan | 2 | REQ-018…020 | AC-018.1, AC-019.1, AC-020.1 | Manual (TMDB simulado: títulos locales; página de créditos) | `plan.html`, `creditos.html` |
| HU-07 Oferta al día | 2 | REQ-021…025 | AC-021.1…AC-025.1 | `gestorPrecioCero`, `precioBorde`, `limiteTitulos` | `GestorController`, `Plan` |
| HU-08 Retirar plan | 2 | REQ-026, 027 | AC-026.1, AC-027.1 | `planRetirado`, `planRetiradoNoSeCompra`; AC-027.1 manual | `GestorController` |
| HU-09 Pagar en línea | 2 | REQ-028…031 | AC-028.1…AC-031.1 | `pagoAprobado`, `planRetiradoNoSeCompra`; AC-029.1 manual (botón "pasarela no responde") | `ClienteController`, `PasarelaSimuladaController` |
| HU-10 Recibir acceso | 2 | REQ-032…036 | AC-032.1…AC-036.1 | `pagoAprobado`, `pagoDeclinado`, `firmaInvalida`, `suscripcionDe30Dias`, `ordenFallidaSinAcceso`, `firmaAlterada` | `NotificacionPagoController`, `FirmaPasarela`, `Suscripcion`, `CredencialAcceso` |
| HU-11 Mis compras | 3 | REQ-037, 038 | AC-037.1, AC-038.1 | `ordenAjena` | `ClienteController` |
| HU-12 Vencimientos | 3 | REQ-039…041 | AC-039.1, AC-040.1, AC-041.1 | `ordenAjena`, `suscripcionDe30Dias`, `vencimiento`, `marcaVencidas` | `ProcesoDiario`, `Suscripcion` |
| HU-13 Aviso de vencimiento | 3 | REQ-042, 043 | AC-042.1, AC-043.1 | `avisoUnico`, `avisoUnaSolaVez`; AC-043.1 manual con `CORREO_FALLA=true` | `ProcesoDiario` |
| HU-14 Cupón | 3 | REQ-044…046 | AC-044.1, AC-045.1, AC-046.1 | `cupones`, `cuponDiezPorCiento`, `cuponVencido`, `cuponNoAcumulable` | `ClienteController`, `Orden`, `Cupon` |
| HU-15 Promociones | 3 | REQ-047, 048 | AC-047.1, AC-048.1 | `gestorPromociones`, `porcentajeBorde` | `PromocionesController`, `Cupon` |
| HU-16 Buscar compras | 3 | REQ-049, 050 | AC-049.1, AC-050.1 | `soporteBusca` | `SoporteController` |
| HU-17 Reenviar acceso | 3 | REQ-051…053 | AC-051.1, AC-052.1, AC-053.1 | `soporteReenvia` | `SoporteController`, `ReenvioAcceso` |
| HU-18 Auditoría | 3 | REQ-054, 055 | AC-054.1, AC-055.1 | `accesoDenegado`; filtros manuales | `AuditorController`, `AuditoriaDao`, `RegistroAuditoria` (@Immutable) |
| HU-19 CSV de auditoría | 3* | REQ-056, 057 | AC-056.1, AC-057.1 | Manual | `AuditorController` |
| HU-20 Ventas por plan | 3* | REQ-058, 059 | AC-058.1, AC-059.1 | `ventasPorPlan` | `PromocionesController`, `ReporteVentasDao` |

## Requisitos no funcionales

| NFR | Cómo se cumple | Verificación |
|---|---|---|
| NFR-STR-001: el catálogo carga en menos de 2 s | Consulta indexada con pocos planes; la página no llama servicios externos | Manual con las herramientas del navegador |
| NFR-STR-002: las claves quedan fuera del repositorio | `DB_PASSWORD`, `PASARELA_SECRETO`, etc. se leen de variables de entorno | Revisión de `application.properties` |

## Pendiente o con alcance reducido (comunicado al PO)

- Wompi, TMDB y el correo son **simulaciones locales**, porque son APIs REST externas y la restricción del curso no acepta REST.
- Para HU-06, HU-08 (AC-027.1), HU-09 (AC-029.1), HU-13 (AC-043.1), HU-18 (filtros) y HU-19 la verificación es manual. Quedan como siguientes pruebas por automatizar.
