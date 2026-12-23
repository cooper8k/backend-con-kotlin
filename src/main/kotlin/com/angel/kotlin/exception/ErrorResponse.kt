package com.angel.kotlin.exception

import java.time.Instant

// Formato único de TODOS los errores que devuelve la API.
// Así el front siempre sabe qué forma tiene un error. Ejemplo:
// {
//   "timestamp": "2026-12-18T02:40:00Z",
//   "status": 404,
//   "error": "Not Found",
//   "message": "Usuario con id 5 no encontrado",
//   "path": "/api/usuarios/5",
//   "errores": null
// }
data class ErrorResponse(
    // Momento del error. "= Instant.now()" -> por defecto toma la hora actual.
    val timestamp: Instant = Instant.now(),
    // Código HTTP numérico (400, 401, 404, 409, 500...).
    val status: Int,
    // Nombre estándar del código ("Not Found", "Bad Request"...).
    val error: String,
    // Mensaje legible explicando qué pasó.
    val message: String,
    // Ruta que se llamó (ej: /api/usuarios/5).
    val path: String,
    // Solo para errores de validación: mapa campo -> mensaje.
    // Ej: { "email": "El email no es válido" }. En los demás errores queda null.
    val errores: Map<String, String>? = null,
)
