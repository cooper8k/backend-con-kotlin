package com.angel.kotlin.dto

import com.angel.kotlin.model.Rol
import com.angel.kotlin.model.Usuario
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

// Versión "pública" del usuario que devuelve la API.
// NO tiene "password": ni siquiera el hash sale nunca de la API.
data class UsuarioResponse(
    val id: Long,
    val nombre: String,
    val email: String,
    val rol: Rol,
    val activo: Boolean,
    // Instant? = puede ser null.
    val creadoEn: Instant?,
)

// Lo que el cliente envía para editar un usuario (PUT /api/usuarios/{id}).
// Solo nombre y email: la contraseña y el rol se cambian por otros caminos.
data class UsuarioUpdateRequest(
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    val nombre: String,

    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,
)

// Función de extensión: "agrega" el método toResponse() a la clase Usuario sin modificarla.
// Uso: usuario.toResponse()  -> convierte la entidad en el DTO de respuesta (sin la contraseña).
// Dentro de la función, "nombre", "email", etc. son las propiedades del Usuario.
// "= UsuarioResponse(...)": función de una sola expresión (equivale a { return UsuarioResponse(...) }).
fun Usuario.toResponse() = UsuarioResponse(
    // En la entidad el id es Long? (nullable) y aquí necesitamos Long.
    // requireNotNull: si es null lanza un error con este mensaje; si no, devuelve el valor como Long.
    id = requireNotNull(id) { "El usuario no tiene id (¿no fue guardado?)" },
    // Parámetros con nombre (campo = valor): más legible y no importa el orden.
    nombre = nombre,
    email = email,
    rol = rol,
    activo = activo,
    creadoEn = creadoEn,
)
