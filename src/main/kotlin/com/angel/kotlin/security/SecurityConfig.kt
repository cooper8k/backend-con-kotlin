package com.angel.kotlin.security

import com.nimbusds.jose.jwk.source.ImmutableSecret
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.web.servlet.HandlerExceptionResolver
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

// @Configuration: clase de configuración. Sus métodos @Bean crean objetos que Spring
// guarda y "inyecta" donde se necesiten (en services, controllers, etc.).
@Configuration
// Activa JwtProperties para que Spring la llene con app.jwt.* y se pueda inyectar.
@EnableConfigurationProperties(JwtProperties::class)
// "private val jwtProperties" en el constructor = inyección de dependencias:
// Spring ve que la clase necesita un JwtProperties y se lo pasa automáticamente.
class SecurityConfig(private val jwtProperties: JwtProperties) {

    // Clave secreta para firmar/verificar los tokens, creada a partir del texto del .env.
    // HmacSHA256 = algoritmo HS256 (firma simétrica: la misma clave firma y verifica).
    private val secretKey: SecretKey =
        SecretKeySpec(jwtProperties.secret.toByteArray(), "HmacSHA256")

    // BCrypt para cifrar contraseñas. El service lo usará con:
    //   passwordEncoder.encode("clave")            -> genera el hash para guardar
    //   passwordEncoder.matches("clave", hash)     -> true/false en el login
    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    // JwtEncoder: CREA y firma tokens (lo usará JwtService en el login/registro).
    @Bean
    fun jwtEncoder(): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(secretKey))

    // JwtDecoder: VALIDA los tokens que llegan (firma correcta y que no estén vencidos).
    // Spring Security lo usa automáticamente en cada petición protegida.
    @Bean
    fun jwtDecoder(): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build()

    // Le dice a Spring cómo sacar el ROL del token.
    // Guardamos el rol en el claim "rol" (ej: "ADMIN") y Spring lo convierte en "ROLE_ADMIN",
    // que es el formato que entiende hasRole("ADMIN").
    // ".apply { ... }" = crea el objeto y lo configura en el mismo bloque.
    @Bean
    fun jwtAuthenticationConverter(): JwtAuthenticationConverter {
        val authoritiesConverter = JwtGrantedAuthoritiesConverter().apply {
            setAuthoritiesClaimName("rol")
            setAuthorityPrefix("ROLE_")
        }
        return JwtAuthenticationConverter().apply {
            setJwtGrantedAuthoritiesConverter(authoritiesConverter)
        }
    }

    // La "cadena de filtros" de seguridad: define qué rutas son públicas, cuáles protegidas
    // y cómo se autentica. Todas las peticiones pasan por aquí antes de llegar al controller.
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        // El componente de Spring que ejecuta los @ExceptionHandler.
        // Lo usamos para que los errores de seguridad pasen por GlobalExceptionHandler.
        @Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver,
    ): SecurityFilterChain {

        // 401: no hay token o es inválido/vencido -> se lo pasamos a GlobalExceptionHandler.
        val entryPoint = AuthenticationEntryPoint { request, response, ex ->
            resolver.resolveException(request, response, null, ex)
        }
        // 403: hay token válido pero el rol no tiene permiso -> también a GlobalExceptionHandler.
        val deniedHandler = AccessDeniedHandler { request, response, ex ->
            resolver.resolveException(request, response, null, ex)
        }

        // "http { ... }" es el DSL de Kotlin para Spring Security (por eso el import de "invoke").
        http {
            // CSRF protege formularios con sesión/cookies. Con JWT en header no aplica.
            csrf { disable() }

            // STATELESS: el servidor no guarda sesión; cada petición se valida solo con su token.
            sessionManagement {
                sessionCreationPolicy = SessionCreationPolicy.STATELESS
            }

            // Reglas de acceso. Se evalúan en orden: gana la primera que coincide.
            authorizeHttpRequests {
                // Registro y login: públicos (todavía no tienes token).
                authorize("/api/auth/**", permitAll)
                // Ruta interna donde Spring manda los errores; si no es pública, todo error da 401.
                authorize("/error", permitAll)
                // Borrar usuarios: solo ADMIN.
                authorize(HttpMethod.DELETE, "/api/usuarios/**", hasRole("ADMIN"))
                // Listar todos los usuarios: solo ADMIN.
                // Es la ruta exacta "/api/usuarios", así que NO afecta a "/api/usuarios/me" ni a "/{id}".
                authorize(HttpMethod.GET, "/api/usuarios", hasRole("ADMIN"))
                // Todo lo demás: requiere token válido.
                authorize(anyRequest, authenticated)
            }

            // Activa la validación de JWT: lee "Authorization: Bearer <token>",
            // lo valida con jwtDecoder() y saca el rol con jwtAuthenticationConverter().
            oauth2ResourceServer {
                jwt {
                    jwtAuthenticationConverter = jwtAuthenticationConverter()
                }
                // Token inválido o vencido -> 401 en JSON.
                authenticationEntryPoint = entryPoint
            }

            // Sin token -> 401 en JSON. Sin permiso -> 403 en JSON.
            exceptionHandling {
                authenticationEntryPoint = entryPoint
                accessDeniedHandler = deniedHandler
            }
        }
        return http.build()
    }
}