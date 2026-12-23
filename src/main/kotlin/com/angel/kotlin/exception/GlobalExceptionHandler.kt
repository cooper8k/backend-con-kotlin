package com.angel.kotlin.exception

import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException

// @RestControllerAdvice: manejador GLOBAL de errores.
// Atrapa las excepciones lanzadas desde cualquier controller (y lo que este llame, como los services)
// y devuelve una respuesta JSON en vez del error por defecto de Spring.
// Los errores de Spring Security (401/403) también llegan aquí,
// porque SecurityConfig los redirige con el HandlerExceptionResolver.
@RestControllerAdvice
class GlobalExceptionHandler {

    // Logger para registrar errores en la consola/logs.
    // javaClass = la clase actual, así el log indica de dónde viene el mensaje.
    private val log = LoggerFactory.getLogger(javaClass)

    // @ExceptionHandler(X::class): este método atiende las excepciones de tipo X.
    // "X::class" es la forma de referirse a una clase en Kotlin (en Java: X.class).
    // Spring le pasa la excepción (ex) y la petición (request) automáticamente.
    // "= build(...)": función de una sola expresión, devuelve lo que retorna build.
    @ExceptionHandler(RecursoNoEncontradoException::class)
    fun handleNoEncontrado(ex: RecursoNoEncontradoException, request: HttpServletRequest) =
        build(HttpStatus.NOT_FOUND, ex.message, request) // 404

    @ExceptionHandler(ConflictoException::class)
    fun handleConflicto(ex: ConflictoException, request: HttpServletRequest) =
        build(HttpStatus.CONFLICT, ex.message, request) // 409

    @ExceptionHandler(CredencialesInvalidasException::class)
    fun handleCredenciales(ex: CredencialesInvalidasException, request: HttpServletRequest) =
        build(HttpStatus.UNAUTHORIZED, ex.message, request) // 401

    // Falla de @Valid en un DTO (ej: email mal escrito, nombre vacío)
    // Spring lanza MethodArgumentNotValidException con la lista de campos que fallaron.
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidacion(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest
    ): ResponseEntity<ErrorResponse> {
        // fieldErrors = lista de errores por campo.
        // associate { ... } convierte esa lista en un Map (campo -> mensaje).
        // "a to b" crea un par clave/valor.
        // "?:" (Elvis): si defaultMessage es null, usa "Valor inválido".
        val errores = ex.bindingResult.fieldErrors.associate { error ->
            error.field to (error.defaultMessage ?: "Valor inválido")
        }
        return build(HttpStatus.BAD_REQUEST, "Hay campos con errores", request, errores) // 400
    }

    // JSON mal formado o con campos obligatorios que faltan
    // En Kotlin, si falta un campo no-nullable (ej: no mandan "email"), no se puede crear
    // el data class y Spring lanza esta excepción ANTES de llegar a la validación.
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleJsonInvalido(ex: HttpMessageNotReadableException, request: HttpServletRequest) =
        build(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es válido o le faltan campos", request) // 400

    // Cualquier otro error no previsto
    // Exception::class atrapa todo lo demás (Spring siempre elige el handler más específico primero).
    @ExceptionHandler(Exception::class)
    fun handleGeneral(ex: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        // Se registra el error completo (con stacktrace) en el log para poder investigarlo.
        // "${...}" dentro de un String = interpolación: inserta el valor de la expresión.
        log.error("Error no controlado en ${request.requestURI}", ex)
        // Al cliente solo le llega un mensaje genérico: nunca exponer detalles internos.
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado", request) // 500
    }

    // Función auxiliar privada: arma la respuesta HTTP con el ErrorResponse.
    // La usan todos los handlers para no repetir código.
    private fun build(
        status: HttpStatus,
        // String? porque ex.message puede ser null.
        message: String?,
        request: HttpServletRequest,
        // "= null" -> parámetro opcional, solo lo pasa el handler de validación.
        errores: Map<String, String>? = null,
    ): ResponseEntity<ErrorResponse> =
        // ResponseEntity = respuesta HTTP completa: código de estado + cuerpo (body).
        ResponseEntity.status(status).body(
            ErrorResponse(
                status = status.value(),        // 404 (número)
                error = status.reasonPhrase,    // "Not Found" (texto)
                message = message ?: status.reasonPhrase, // si no hay mensaje, usa el texto del código
                path = request.requestURI,      // ruta que se llamó
                errores = errores,
            )
        )


    // 401: no hay token, o es inválido o está vencido
    @ExceptionHandler(AuthenticationException::class)
    fun handleNoAutenticado(ex: AuthenticationException, request: HttpServletRequest) =
        build(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión (token ausente, inválido o vencido)", request)

    // 403: el token es válido, pero el rol no tiene permiso para esta acción
    @ExceptionHandler(AccessDeniedException::class)
    fun handleSinPermiso(ex: AccessDeniedException, request: HttpServletRequest) =
        build(HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta acción", request)
}

