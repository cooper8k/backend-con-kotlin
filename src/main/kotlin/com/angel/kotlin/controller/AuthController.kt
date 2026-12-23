package com.angel.kotlin.controller

import com.angel.kotlin.dto.AuthResponse
import com.angel.kotlin.dto.LoginRequest
import com.angel.kotlin.dto.RegisterRequest
import com.angel.kotlin.service.AuthService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import sun.util.logging.resources.logging


@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
) {
    // POST /api/auth/register
    // @ResponseStatus(CREATED): responde 201 Created en vez del 200 por defecto
    // (lo correcto cuando se crea algo nuevo).
    // @RequestBody: el JSON del cuerpo de la petición se convierte en un RegisterRequest.
    // @Valid: ejecuta las validaciones del DTO (@NotBlank, @Email...). Si fallan, Spring lanza
    //         MethodArgumentNotValidException -> GlobalExceptionHandler responde 400.


    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun registrar(@Valid @RequestBody request: RegisterRequest): AuthResponse =
        authService.registrar(request)

    @PostMapping(
        "/login"
    )
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse =
        authService.login(request)
}