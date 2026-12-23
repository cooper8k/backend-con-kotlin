package com.angel.kotlin.security

import com.angel.kotlin.model.Usuario
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.time.Instant

// @Service: componente con lógica. Spring crea una instancia y la inyecta donde se pida.
// Recibe por constructor el JwtEncoder (creado en SecurityConfig) y las propiedades.
@Service
class JwtService(
    private val jwtEncoder: JwtEncoder,
    private val jwtProperties: JwtProperties,
) {

    // Expone la duración para ponerla en AuthResponse.expiraEnSegundos.
    // "get() = ..." = propiedad calculada: cada vez que se lee, devuelve este valor.
    val expiracionSegundos: Long
        get() = jwtProperties.expiracionSegundos

    // Genera un token JWT firmado para el usuario.
    fun generarToken(usuario: Usuario): String {
        val ahora = Instant.now()

        // Claims = los datos que viajan DENTRO del token.
        // Ojo: un JWT está firmado, NO cifrado. Cualquiera puede leer su contenido
        // (ej: en jwt.io), así que nunca pongas datos sensibles como la contraseña.
        val claims = JwtClaimsSet.builder()
            .issuer("kotlin-api")                                   // quién emitió el token
            .issuedAt(ahora)                                        // cuándo se creó
            .expiresAt(ahora.plusSeconds(expiracionSegundos))       // cuándo vence
            .subject(usuario.email)                                 // a quién pertenece
            .claim("id", requireNotNull(usuario.id))                // id del usuario
            .claim("rol", usuario.rol.name)                         // "USER" o "ADMIN"
            .build()

        // Header: indica con qué algoritmo se firmó (HS256, igual que en SecurityConfig).
        val header = JwsHeader.with(MacAlgorithm.HS256).build()

        // Firma y devuelve el token como texto: "xxxxx.yyyyy.zzzzz"
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}