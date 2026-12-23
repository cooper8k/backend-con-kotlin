package com.angel.kotlin.security

import org.springframework.boot.context.properties.ConfigurationProperties

// @ConfigurationProperties: Spring llena esta clase con las propiedades que empiezan con "app.jwt"
// de application.properties. Así no usamos Strings sueltos por el código.
//   app.jwt.secret               -> secret
//   app.jwt.expiracion-segundos  -> expiracionSegundos  (Spring convierte el guion a camelCase)
// Para que funcione hay que "activarla" con @EnableConfigurationProperties (está en SecurityConfig).
@ConfigurationProperties(prefix = "app.jwt")
data class JwtProperties(
    val secret: String,
    val expiracionSegundos: Long,
)
