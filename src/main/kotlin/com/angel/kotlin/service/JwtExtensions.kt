package com.angel.kotlin.security

import org.springframework.security.oauth2.jwt.Jwt

// Funciones de extensión sobre Jwt (el token ya validado que Spring nos entrega).
// Permiten escribir jwt.usuarioId() o jwt.esAdmin() en los controllers.

// Devuelve el id del usuario guardado en el claim "id" (lo puso JwtService al crear el token).
// claims["id"] es de tipo Any (puede venir como Int o Long), por eso:
//   "as? Number" -> intenta convertirlo a número; si no puede, da null
//   "?: error(...)" -> si es null, lanza una excepción con ese mensaje
fun Jwt.usuarioId(): Long {
    val id = claims["id"] as? Number ?: error("El token no contiene el id del usuario")
    return id.toLong()
}

// true si el claim "rol" del token es "ADMIN".
// getClaimAsString devuelve String? (null si no existe); comparar con == funciona igual con null.
fun Jwt.esAdmin(): Boolean = getClaimAsString("rol") == "ADMIN"