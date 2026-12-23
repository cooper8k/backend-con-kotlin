package com.angel.kotlin.controller

import com.angel.kotlin.dto.UsuarioResponse
import com.angel.kotlin.dto.UsuarioUpdateRequest
import com.angel.kotlin.security.esAdmin
import com.angel.kotlin.security.usuarioId
import com.angel.kotlin.service.UsuarioService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

// Todas estas rutas requieren token (en SecurityConfig: anyRequest -> authenticated).
@RestController
@RequestMapping("/api/usuarios")
class UsuarioController(
    private val usuarioService: UsuarioService,
) {

    // GET /api/usuarios/me -> el perfil del usuario dueño del token.
    // @AuthenticationPrincipal: Spring nos pasa el token ya validado (Jwt) del usuario que llama.
    // Usamos el id del token (no el email) porque el email puede cambiar al editar el perfil.
    @GetMapping("/me")
    fun miPerfil(@AuthenticationPrincipal jwt: Jwt): UsuarioResponse =
        usuarioService.obtener(jwt.usuarioId())

    // GET /api/usuarios -> lista todos. Solo ADMIN (regla en SecurityConfig, ver 7.4).
    @GetMapping
    fun listar(): List<UsuarioResponse> = usuarioService.listar()

    // GET /api/usuarios/5
    // @PathVariable: toma el {id} de la URL y lo convierte a Long.
    // Si mandan algo que no es número (ej: /api/usuarios/abc) -> error 400/500 controlado.
    @GetMapping("/{id}")
    fun obtener(@PathVariable id: Long, @AuthenticationPrincipal jwt: Jwt): UsuarioResponse {
        verificarDuenoOAdmin(id, jwt)
        return usuarioService.obtener(id)
    }

    // PUT /api/usuarios/5 con JSON { "nombre": "...", "email": "..." }
    @PutMapping("/{id}")
    fun actualizar(
        @PathVariable id: Long,
        @Valid @RequestBody request: UsuarioUpdateRequest,
        @AuthenticationPrincipal jwt: Jwt,
    ): UsuarioResponse {
        verificarDuenoOAdmin(id, jwt)
        return usuarioService.actualizar(id, request)
    }

    // DELETE /api/usuarios/5 -> solo ADMIN (regla que ya está en SecurityConfig).
    // 204 No Content: se eliminó y no hay nada que devolver en el cuerpo.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@PathVariable id: Long) = usuarioService.eliminar(id)

    // Regla de acceso: solo puedes ver/editar TU propio usuario, salvo que seas ADMIN.
    // Si no se cumple, lanzamos AccessDeniedException -> GlobalExceptionHandler responde 403.
    private fun verificarDuenoOAdmin(id: Long, jwt: Jwt) {
        if (!jwt.esAdmin() && jwt.usuarioId() != id) {
            throw AccessDeniedException("No puedes acceder a otro usuario")
        }
    }
}