package co.edu.uts.streamnova.dominio;

/** Códigos de error definidos en la especificación SPEC-STR-001. */
public enum CodigoError {
    CREDENCIALES_INVALIDAS("Correo o contraseña incorrectos."),
    CUENTA_BLOQUEADA("La cuenta está bloqueada temporalmente por 5 intentos fallidos. Intenta de nuevo en 15 minutos."),
    TRATAMIENTO_NO_ACEPTADO("Debes aceptar el tratamiento de datos personales (Ley 1581 de 2012)."),
    CORREO_DUPLICADO("Ese correo ya pertenece a una cuenta."),
    ACCESO_DENEGADO("Tu rol no permite realizar esta acción."),
    PLAN_NO_DISPONIBLE("El plan no está disponible para la venta."),
    PRECIO_INVALIDO("El precio debe ser mayor que cero."),
    PANTALLAS_INVALIDAS("El número de pantallas debe estar entre 1 y 10."),
    ORDEN_YA_PROCESADA("La orden ya fue procesada."),
    SIN_RESULTADOS("No se encontraron resultados."),
    LIMITE_TITULOS("Un plan puede tener como máximo 5 títulos destacados."),
    PASARELA_NO_DISPONIBLE("La pasarela de pagos no respondió. Tu orden sigue PENDIENTE: puedes intentarlo de nuevo."),
    FIRMA_INVALIDA("La notificación de pago no tiene una firma válida y fue rechazada."),
    ORDEN_NO_PAGADA("La orden no está pagada."),
    URL_INVALIDA("La URL del póster debe empezar por https://."),
    ENLACE_VENCIDO("El enlace de recuperación venció (dura 30 minutos). Solicita uno nuevo."),
    ENLACE_INVALIDO("El enlace de recuperación no es válido o ya fue usado."),
    RECUPERACION_LIMITADA("Hiciste demasiadas solicitudes. Intenta de nuevo en una hora."),
    CUPON_INVALIDO("El cupón no existe o sus datos no son válidos (código único y porcentaje entre 1 y 50)."),
    CUPON_VENCIDO("El cupón ya venció."),
    CUPON_YA_USADO("Ya usaste este cupón en otra compra."),
    CUPON_NO_ACUMULABLE("Esta orden ya tiene un cupón; no se pueden acumular."),
    LIMITE_REENVIOS("Esta orden ya tuvo 3 reenvíos en las últimas 24 horas."),
    RANGO_INVALIDO("La fecha inicial no puede ser posterior a la final."),
    ARCHIVO_INVALIDO("El archivo CSV no tiene el formato esperado.");

    private final String mensaje;

    CodigoError(String mensaje) { this.mensaje = mensaje; }

    public String getMensaje() { return mensaje; }
}
