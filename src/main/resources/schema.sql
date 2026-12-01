-- StreamNova - Modelo físico (MySQL / MariaDB de XAMPP)
-- Se ejecuta en cada arranque; IF NOT EXISTS conserva los datos ya cargados.

CREATE TABLE IF NOT EXISTS rol (
    id      BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    codigo  VARCHAR(20)  NOT NULL UNIQUE,
    nombre  VARCHAR(60)  NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS usuario (
    id                   BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre               VARCHAR(120) NOT NULL,
    correo               VARCHAR(160) NOT NULL UNIQUE,
    password_hash        VARCHAR(100) NOT NULL,
    rol_id               BIGINT       NOT NULL,
    activo               BOOLEAN      NOT NULL DEFAULT TRUE,
    intentos_fallidos    INT          NOT NULL DEFAULT 0,
    bloqueado_hasta      DATETIME(6)  NULL,
    acepto_tratamiento   BOOLEAN      NOT NULL DEFAULT FALSE,
    creado_en            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_usuario_rol FOREIGN KEY (rol_id) REFERENCES rol(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS servicio_streaming (
    id      BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre  VARCHAR(80) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS plan (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    servicio_id    BIGINT       NOT NULL,
    nombre         VARCHAR(120) NOT NULL,
    descripcion    VARCHAR(500),
    precio_cop     BIGINT       NOT NULL,
    duracion_dias  INT          NOT NULL DEFAULT 30,
    pantallas      INT          NOT NULL,
    estado         VARCHAR(20)  NOT NULL DEFAULT 'A_LA_VENTA',
    CONSTRAINT fk_plan_servicio FOREIGN KEY (servicio_id) REFERENCES servicio_streaming(id),
    CONSTRAINT ck_plan_precio CHECK (precio_cop > 0),
    CONSTRAINT ck_plan_duracion CHECK (duracion_dias > 0),
    CONSTRAINT ck_plan_pantallas CHECK (pantallas BETWEEN 1 AND 10)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- HU-14 / HU-15 (Sprint 3): cupones de promoción (RN-05: 1 a 50 %, un uso por cliente, no acumulables).
-- Se crea antes que "orden" porque la orden lo referencia.
CREATE TABLE IF NOT EXISTS cupon (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    codigo      VARCHAR(30)  NOT NULL UNIQUE,
    porcentaje  INT          NOT NULL,
    fecha_fin   DATE         NOT NULL,
    creado_por  VARCHAR(160) NOT NULL,
    creado_en   DATETIME(6)  NOT NULL,
    CONSTRAINT ck_cupon_porcentaje CHECK (porcentaje BETWEEN 1 AND 50)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS orden (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    codigo         VARCHAR(20)  NOT NULL UNIQUE,
    cliente_id     BIGINT       NOT NULL,
    plan_id        BIGINT       NOT NULL,
    monto_cop      BIGINT       NOT NULL,
    estado         VARCHAR(20)  NOT NULL DEFAULT 'PENDIENTE',
    creada_en      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    cupon_id       BIGINT       NULL,
    descuento_cop  BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_orden_cliente FOREIGN KEY (cliente_id) REFERENCES usuario(id),
    CONSTRAINT fk_orden_plan FOREIGN KEY (plan_id) REFERENCES plan(id),
    CONSTRAINT fk_orden_cupon FOREIGN KEY (cupon_id) REFERENCES cupon(id),
    CONSTRAINT ck_orden_monto CHECK (monto_cop > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS registro_auditoria (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    usuario_correo   VARCHAR(160) NOT NULL,
    accion           VARCHAR(40)  NOT NULL,
    entidad          VARCHAR(40)  NOT NULL,
    entidad_id       VARCHAR(40),
    estado_anterior  VARCHAR(200),
    estado_nuevo     VARCHAR(200),
    motivo           VARCHAR(300),
    fecha_utc        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_auditoria_fecha (fecha_utc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===================== Sprint 2 =====================

-- HU-06 / HU-07: hasta 5 títulos destacados por plan (RN-12)
CREATE TABLE IF NOT EXISTS titulo_destacado (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    plan_id     BIGINT        NOT NULL,
    tmdb_id     INT           NULL,
    titulo      VARCHAR(150)  NOT NULL,
    sinopsis    VARCHAR(1000),
    poster_url  VARCHAR(500),
    CONSTRAINT fk_titulo_plan FOREIGN KEY (plan_id) REFERENCES plan(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- HU-10: derecho de uso que nace de una orden PAGADA (RN-11: 30 días)
CREATE TABLE IF NOT EXISTS suscripcion (
    id                 BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    orden_id           BIGINT       NOT NULL UNIQUE,
    cliente_id         BIGINT       NOT NULL,
    plan_id            BIGINT       NOT NULL,
    fecha_inicio       DATETIME(6)  NOT NULL,
    fecha_vencimiento  DATETIME(6)  NOT NULL,
    estado             VARCHAR(20)  NOT NULL DEFAULT 'VIGENTE',
    aviso_enviado      BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_suscripcion_orden FOREIGN KEY (orden_id) REFERENCES orden(id),
    CONSTRAINT fk_suscripcion_cliente FOREIGN KEY (cliente_id) REFERENCES usuario(id),
    CONSTRAINT fk_suscripcion_plan FOREIGN KEY (plan_id) REFERENCES plan(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- HU-10 / RN-04: datos de acceso, solo visibles para el titular
CREATE TABLE IF NOT EXISTS credencial_acceso (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    suscripcion_id    BIGINT       NOT NULL UNIQUE,
    usuario_servicio  VARCHAR(120) NOT NULL,
    clave_servicio    VARCHAR(120) NOT NULL,
    entregada_en      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_credencial_suscripcion FOREIGN KEY (suscripcion_id) REFERENCES suscripcion(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- HU-10: notificaciones de la pasarela ya procesadas (REQ-STR-034: idempotencia)
CREATE TABLE IF NOT EXISTS notificacion_pago (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaccion_id   VARCHAR(40)  NOT NULL UNIQUE,
    orden_id         BIGINT       NOT NULL,
    estado_pasarela  VARCHAR(20)  NOT NULL,
    monto_cop        BIGINT       NOT NULL,
    recibida_en      DATETIME(6)  NOT NULL,
    CONSTRAINT fk_notificacion_orden FOREIGN KEY (orden_id) REFERENCES orden(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Servicio de correo simulado (bandeja de pruebas): REQ-STR-036
CREATE TABLE IF NOT EXISTS correo_saliente (
    id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    destinatario  VARCHAR(160)  NOT NULL,
    asunto        VARCHAR(200)  NOT NULL,
    cuerpo        TEXT          NOT NULL,
    tipo          VARCHAR(40)   NOT NULL,
    enviado_en    DATETIME(6)   NOT NULL,
    INDEX idx_correo_destinatario (destinatario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===================== Sprint 3 =====================

-- HU-02: enlace de recuperación de un solo uso, vence a los 30 min (RN-10). Se guarda el HASH del token.
CREATE TABLE IF NOT EXISTS token_recuperacion (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    usuario_id  BIGINT       NOT NULL,
    token_hash  CHAR(64)     NOT NULL UNIQUE,
    creado_en   DATETIME(6)  NOT NULL,
    expira_en   DATETIME(6)  NOT NULL,
    usado_en    DATETIME(6)  NULL,
    CONSTRAINT fk_token_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- HU-17: reenvíos del acceso hechos por soporte (máximo 3 por orden en 24 h)
CREATE TABLE IF NOT EXISTS reenvio_acceso (
    id             BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    orden_id       BIGINT       NOT NULL,
    agente_correo  VARCHAR(160) NOT NULL,
    enviado_en     DATETIME(6)  NOT NULL,
    CONSTRAINT fk_reenvio_orden FOREIGN KEY (orden_id) REFERENCES orden(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============ Actualización de bases creadas en sprints anteriores ============
-- Solo MariaDB (XAMPP) entiende "IF NOT EXISTS" en ALTER TABLE: agrega lo que falte sin borrar nada.
-- En MySQL 8 (la nube) las tablas ya nacen completas arriba; estas líneas se ignoran
-- porque allí se arranca con DB_SCRIPT_TOLERANTE=true. Deben ir AL FINAL del archivo.
ALTER TABLE suscripcion ADD COLUMN IF NOT EXISTS aviso_enviado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE orden ADD COLUMN IF NOT EXISTS cupon_id BIGINT NULL;
ALTER TABLE orden ADD COLUMN IF NOT EXISTS descuento_cop BIGINT NOT NULL DEFAULT 0;
ALTER TABLE orden ADD CONSTRAINT fk_orden_cupon FOREIGN KEY IF NOT EXISTS (cupon_id) REFERENCES cupon(id);
