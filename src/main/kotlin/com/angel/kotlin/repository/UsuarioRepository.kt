package com.angel.kotlin.repository

import com.angel.kotlin.model.Usuario
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

// @Repository: marca esta interfaz como componente de acceso a datos.
// (Con JpaRepository no es obligatorio, Spring la detecta igual, pero deja claro su rol.)
@Repository
// Es una "interface": no se implementa a mano. Spring genera el código al arrancar.
// ": JpaRepository<Usuario, Long>" = hereda todos los métodos CRUD para la entidad Usuario,
// cuyo id es de tipo Long. Gratis: save, findById, findAll, deleteById, existsById, count...
interface UsuarioRepository : JpaRepository<Usuario, Long> {

    // Spring arma la consulta leyendo el NOMBRE del método:
    // findBy + Email -> SELECT * FROM usuarios WHERE email = ?
    // "Usuario?" -> devuelve null si no existe. Se usará en el login.
    fun findByEmail(email: String): Usuario?

    // existsBy + Email -> devuelve true si ya hay un usuario con ese email.
    // Se usará en el registro para no permitir emails duplicados.
    fun existsByEmail(email: String): Boolean
}
