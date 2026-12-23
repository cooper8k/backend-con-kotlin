package com.angel.kotlin.config

import com.angel.kotlin.model.Rol
import com.angel.kotlin.model.Usuario
import com.angel.kotlin.repository.UsuarioRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

// @Component: Spring crea esta clase al arrancar (como @Service, pero genérico).
// ApplicationRunner: interfaz cuyo método run() Spring ejecuta UNA vez, cuando la app ya arrancó.
@Component
class AdminInicial(
    private val usuarioRepository: UsuarioRepository,
    private val passwordEncoder: PasswordEncoder,
    // @Value: inyecta el valor de una propiedad de application.properties.
    // En Kotlin el "$" dentro de un String significa interpolación, por eso se escapa: "\${...}".
    @Value("\${app.admin.email}") private val adminEmail: String,
    @Value("\${app.admin.password}") private val adminPassword: String,
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    // "override": estamos implementando el método run() que exige ApplicationRunner.
    override fun run(args: ApplicationArguments) {
        // Si no se configuró el admin en el .env, no hacemos nada.
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.info("Admin inicial no configurado (ADMIN_EMAIL / ADMIN_PASSWORD vacíos)")
            return
        }

        val email = adminEmail.trim().lowercase()

        // Si ya existe, no lo volvemos a crear.
        if (usuarioRepository.existsByEmail(email)) return

        usuarioRepository.save(
            Usuario(
                nombre = "Administrador",
                email = email,
                password = requireNotNull(passwordEncoder.encode(adminPassword)),
                rol = Rol.ADMIN, // aquí sí indicamos el rol (en el registro normal siempre es USER)
            )
        )
        log.info("Admin inicial creado: {}", email)
    }
}