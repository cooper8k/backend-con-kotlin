package com.angel.kotlin.exception

// Excepciones propias de la aplicación.
// El service las lanza con "throw" y GlobalExceptionHandler las convierte en una respuesta HTTP.
//
// Todas heredan de RuntimeException (": RuntimeException(message)" le pasa el mensaje al padre).
// Importante: las transacciones de Spring (@Transactional) hacen rollback automático
// solo con RuntimeException.

// 404: lo que se busca no existe
// Uso: throw RecursoNoEncontradoException("Usuario con id 5 no encontrado")
class RecursoNoEncontradoException(message: String) : RuntimeException(message)

// 409: choca con algo que ya existe (eje: mail ya esta registrado)
// Uso: throw ConflictoException("El email ya está registrado")
class ConflictoException(message: String) : RuntimeException(message)


// 401: email o contraseña incorrectos en el login
// El mensaje tiene valor por defecto, así que se puede lanzar sin argumentos:
// throw CredencialesInvalidasException()
// Por seguridad el mensaje no dice QUÉ falló (email o contraseña),
// para que nadie pueda averiguar qué emails están registrados.
class CredencialesInvalidasException(
    message: String = "Email o contraseña incorrectos",
) : RuntimeException(message)
