package com.angel.kotlin.service

import com.angel.kotlin.dto.UsuarioResponse
import com.angel.kotlin.dto.UsuarioUpdateRequest
import com.angel.kotlin.dto.toResponse
import com.angel.kotlin.exception.ConflictoException
import com.angel.kotlin.exception.RecursoNoEncontradoException
import com.angel.kotlin.model.Usuario
import com.angel.kotlin.repository.UsuarioRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// CRUD de usuarios. La "C" (crear) es el registro, que está en AuthService.
// Aquí: listar (R), obtener uno (R), actualizar (U) y eliminar (D).
@Service
class UsuarioService(
    private val usuarioRepository: UsuarioRepository,
) {

    // Lista todos los usuarios.
    // findAll() devuelve List<Usuario>; con .map { } convertimos cada uno a UsuarioResponse.
    // "it" = nombre automático del parámetro en una lambda de un solo parámetro (cada usuario).
    @Transactional(readOnly = true)
    fun listar(): List<UsuarioResponse> =
        usuarioRepository.findAll().map { it.toResponse() }

    // Obtiene un usuario por id (404 si no existe).
    @Transactional(readOnly = true)
    fun obtener(id: Long): UsuarioResponse = buscarPorId(id).toResponse()

    // Obtiene el usuario por email. Lo usaremos en GET /api/usuarios/me
    // ("mi perfil"), con el email que viene dentro del token.
    @Transactional(readOnly = true)
    fun obtenerPorEmail(email: String): UsuarioResponse {
        val usuario = usuarioRepository.findByEmail(email)
            ?: throw RecursoNoEncontradoException("Usuario no encontrado")
        return usuario.toResponse()
    }

    // Actualiza nombre y email.
    @Transactional
    fun actualizar(id: Long, request: UsuarioUpdateRequest): UsuarioResponse {
        val usuario = buscarPorId(id)
        val nuevoEmail = request.email.trim().lowercase()

        // Si cambia el email, verificamos que el nuevo no lo tenga otro usuario -> 409.
        // (Si es el mismo email de siempre, no hace falta revisar.)
        if (nuevoEmail != usuario.email && usuarioRepository.existsByEmail(nuevoEmail)) {
            throw ConflictoException("El email ya está registrado")
        }

        // Modificamos la entidad (por eso sus propiedades son "var").
        usuario.nombre = request.nombre.trim()
        usuario.email = nuevoEmail

        // save() guarda los cambios y devuelve el usuario actualizado.
        // (Dato: dentro de @Transactional, JPA guardaría los cambios igual al terminar el método,
        //  aunque no llames a save. Se llama "dirty checking". Lo dejamos explícito para que se entienda.)
        return usuarioRepository.save(usuario).toResponse()
    }

    // Elimina un usuario por id (404 si no existe).
    // Sin "= ..." ni tipo de retorno: la función devuelve Unit (equivale a void en Java).
    @Transactional
    fun eliminar(id: Long) {
        if (!usuarioRepository.existsById(id)) {
            throw RecursoNoEncontradoException("Usuario con id $id no encontrado")
        }
        usuarioRepository.deleteById(id)
    }

    // Función auxiliar privada: busca por id o lanza 404.
    // findByIdOrNull es una extensión de Spring Data para Kotlin: devuelve Usuario? en vez de
    // Optional<Usuario> (que es lo que devuelve findById, más incómodo en Kotlin).
    // "$id" dentro del String = interpolación: inserta el valor de la variable.
    private fun buscarPorId(id: Long): Usuario =
        usuarioRepository.findByIdOrNull(id)
            ?: throw RecursoNoEncontradoException("Usuario con id $id no encontrado")
}