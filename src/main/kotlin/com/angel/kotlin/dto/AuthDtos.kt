package com.angel.kotlin.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

// DTO = Data Transfer Object: define qué datos ENTRAN (Request) o SALEN (Response) de la API.
// Así no exponemos la entidad Usuario directamente.

// "data class": clase para guardar datos. Kotlin genera solo equals, hashCode, toString y copy.
// Propiedades "val" = inmutables (un DTO solo transporta datos, no se modifica).

// Lo que el cliente envía para registrarse (POST /api/auth/register).
// No tiene "rol": así nadie puede registrarse como ADMIN mandándolo en el JSON.
data class RegisterRequest(
    // @field: pone la anotación en el CAMPO, que es donde la busca el validador.
    // Sin "@field:" la validación se ignora en silencio (error típico en Kotlin).
    // @NotBlank: no puede ser null, vacío ("") ni solo espacios ("   ").
    @field:NotBlank(message = "El nombre es obligatorio")
    // @Size(max = 100): igual que el largo de la columna en la base.
    @field:Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    val nombre: String,

    @field:NotBlank(message = "El email es obligatorio")
    // @Email: valida que tenga formato de email (algo@algo).
    @field:Email(message = "El email no es válido")
    val email: String,

    @field:NotBlank(message = "La contraseña es obligatoria")
    // max = 72 porque BCrypt solo usa los primeros 72 bytes de la contraseña.
    @field:Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    val password: String,
)

// Lo que el cliente envía para iniciar sesión (POST /api/auth/login).
data class LoginRequest(
    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,

    // En el login no validamos el largo: solo comparamos con la guardada.
    @field:NotBlank(message = "La contraseña es obligatoria")
    val password: String,
)

// Lo que devolvemos tras un login/registro exitoso.
data class AuthResponse(
    // El token JWT que el cliente enviará en cada petición protegida.
    val token: String,
    // Tipo de token. "= Bearer" es un valor por defecto: no hace falta pasarlo al crear el objeto.
    // El cliente lo usará así en el header: Authorization: Bearer <token>
    val tipo: String = "Bearer",
    // En cuántos segundos vence el token.
    val expiraEnSegundos: Long,
    // Datos públicos del usuario (sin contraseña). UsuarioResponse está en UsuarioDtos.kt.
    val usuario: UsuarioResponse,
)
