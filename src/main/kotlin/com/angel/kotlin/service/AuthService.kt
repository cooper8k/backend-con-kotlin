package com.angel.kotlin.service

import com.angel.kotlin.dto.AuthResponse
import com.angel.kotlin.dto.LoginRequest
import com.angel.kotlin.dto.RegisterRequest
import com.angel.kotlin.dto.toResponse
import com.angel.kotlin.exception.ConflictoException
import com.angel.kotlin.exception.CredencialesInvalidasException
import com.angel.kotlin.model.Usuario
import com.angel.kotlin.repository.UsuarioRepository
import com.angel.kotlin.security.JwtService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// @Service: Spring crea una instancia de esta clase y la inyecta donde se necesite (el controller).
// Las dependencias llegan por el constructor (inyección de dependencias):
//   - usuarioRepository: para leer/guardar usuarios en la BD
//   - passwordEncoder: BCrypt (el @Bean que creamos en SecurityConfig)
//   - jwtService: para generar el token
@Service
class AuthService(
    private val usuarioRepository: UsuarioRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
) {

    // @Transactional: todo lo que pasa dentro del método es una sola transacción en la BD.
    // Si algo falla a la mitad (se lanza una RuntimeException), se deshace todo (rollback).
    @Transactional
    fun registrar(request: RegisterRequest): AuthResponse {
        // Normalizamos el email: sin espacios y en minúsculas.
        // Así "Juan@Mail.com" y "juan@mail.com" se consideran el mismo usuario.
        val email = request.email.trim().lowercase()

        // Regla de negocio: no se puede registrar un email que ya existe -> 409 Conflict.
        if (usuarioRepository.existsByEmail(email)) {
            throw ConflictoException("El email ya está registrado")
        }

        // Ciframos la contraseña con BCrypt ANTES de guardarla.
        // En Spring Security 7, encode() puede devolver null (está marcado @Nullable),
        // por eso Kotlin lo ve como String? y usamos requireNotNull para obtener un String.
        val passwordCifrada = requireNotNull(passwordEncoder.encode(request.password)) {
            "No se pudo cifrar la contraseña"
        }

        // Creamos la entidad (sin id: lo genera la BD) y la guardamos.
        // No pasamos "rol" ni "activo": usan sus valores por defecto (USER y true).
        // save() devuelve el usuario ya guardado, con su id.
        val usuario = usuarioRepository.save(
            Usuario(
                nombre = request.nombre.trim(),
                email = email,
                password = passwordCifrada,
            )
        )

        // Al registrarse, queda con la sesión iniciada: devolvemos el token directamente.
        return crearRespuesta(usuario)
    }

    // readOnly = true: transacción solo de lectura (más liviana; aquí no modificamos nada).
    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val email = request.email.trim().lowercase()

        // Buscamos al usuario por email. findByEmail devuelve Usuario? (null si no existe).
        // "?: throw ..." (Elvis): si es null, lanza la excepción y el método termina aquí.
        // Después de esta línea, Kotlin sabe que "usuario" NO es null.
        val usuario = usuarioRepository.findByEmail(email)
            ?: throw CredencialesInvalidasException()

        // matches(textoPlano, hashGuardado): BCrypt compara sin descifrar (no se puede descifrar).
        // También rechazamos usuarios desactivados.
        // Usamos la MISMA excepción (y mensaje) en todos los casos, para no revelar
        // si el email existe o si lo que falló fue la contraseña.
        if (!usuario.activo || !passwordEncoder.matches(request.password, usuario.password)) {
            throw CredencialesInvalidasException()
        }

        return crearRespuesta(usuario)
    }

    // Función auxiliar privada: arma el AuthResponse (token + datos del usuario).
    // La usan registrar() y login() para no repetir código.
    private fun crearRespuesta(usuario: Usuario) = AuthResponse(
        token = jwtService.generarToken(usuario),
        expiraEnSegundos = jwtService.expiracionSegundos,
        usuario = usuario.toResponse(), // función de extensión de UsuarioDtos.kt (sin password)
        // "tipo" no se pasa: usa su valor por defecto "Bearer".
    )
}