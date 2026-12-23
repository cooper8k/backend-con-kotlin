# Curso práctico: Backend con Kotlin + Spring Boot

Guía paso a paso para construir desde cero una API REST con **registro, inicio de sesión con JWT y CRUD de usuarios**, usando **Kotlin**, **Spring Boot 4** y **PostgreSQL**.

La guía está escrita como una clase: cada tema explica **qué** se hace, **por qué** se hace así y **cómo** funciona por dentro. Incluye el código real del proyecto, los errores más comunes y ejercicios.

> El código completo y comentado línea por línea está en [`src/main/kotlin/com/angel/kotlin/`](src/main/kotlin/com/angel/kotlin/).

---

## Índice

**Parte 1: Configuración inicial**
- [1. Herramientas](#1-herramientas)
- [2. Crear el proyecto](#2-crear-el-proyecto)
- [3. Entender `build.gradle.kts`](#3-entender-buildgradlekts)
- [4. Conectar la base de datos](#4-conectar-la-base-de-datos)
- [5. Secretos, `.env` y git](#5-secretos-env-y-git)

**Parte 2: Arquitectura**
- [6. Pensar antes de programar](#6-pensar-antes-de-programar)
- [7. Arquitectura por capas](#7-arquitectura-por-capas)

**Parte 3: Las capas de datos**
- [8. Model: la entidad](#8-model-la-entidad)
- [9. Repository: acceso a datos](#9-repository-acceso-a-datos)
- [10. DTOs: lo que entra y sale de la API](#10-dtos-lo-que-entra-y-sale-de-la-api)

**Parte 4: Excepciones y manejo de errores**
- [11. Por qué manejar los errores](#11-por-qué-manejar-los-errores)
- [12. Excepciones propias](#12-excepciones-propias)
- [13. El formato único de error](#13-el-formato-único-de-error)
- [14. El manejador global](#14-el-manejador-global)

**Parte 5: Seguridad**
- [15. Conceptos: autenticación y autorización](#15-conceptos-autenticación-y-autorización)
- [16. Contraseñas: hashing con BCrypt](#16-contraseñas-hashing-con-bcrypt)
- [17. Tokens: qué es un JWT](#17-tokens-qué-es-un-jwt)
- [18. Configurar el JWT](#18-configurar-el-jwt)
- [19. `SecurityConfig`: el corazón de la seguridad](#19-securityconfig-el-corazón-de-la-seguridad)
- [20. Generar el token: `JwtService`](#20-generar-el-token-jwtservice)
- [21. Leer el token: `JwtExtensions`](#21-leer-el-token-jwtextensions)
- [22. El recorrido completo de una petición protegida](#22-el-recorrido-completo-de-una-petición-protegida)

**Parte 6: Lógica y endpoints**
- [23. Services: la lógica de negocio](#23-services-la-lógica-de-negocio)
- [24. Controllers: los endpoints](#24-controllers-los-endpoints)
- [25. Datos iniciales: el admin](#25-datos-iniciales-el-admin)

**Parte 7: Probar y mantener**
- [26. Probar la API](#26-probar-la-api)
- [27. Solución de problemas](#27-solución-de-problemas)
- [28. Próximos pasos](#28-próximos-pasos)
- [Anexo: Kotlin para este proyecto](#anexo-kotlin-para-este-proyecto)

---

# Parte 1: Configuración inicial

## 1. Herramientas

| Herramienta | Para qué | Versión usada |
|---|---|---|
| **JDK** | Ejecutar Kotlin/Java | 21 o superior (probado con 25) |
| **Gradle** | Compilar, descargar dependencias y ejecutar | Viene incluido (`gradlew`) |
| **PostgreSQL** | Base de datos | Aiven (en la nube) |
| **VS Code** + **Kotlin by JetBrains** | Editor | Extensión `JetBrains.kotlin-server` |
| **Postman** | Probar la API | — |

### Sobre el editor

- En VS Code instala **solo** la extensión oficial **Kotlin by JetBrains** (`JetBrains.kotlin-server`).
- **No** instales a la vez la extensión "Kotlin" de *fwcd*: es antigua, choca con la oficial y produce errores en bucle (*"server crashed 5 times"*).
- La extensión oficial todavía es una versión temprana y a veces muestra errores que no son reales. Ver [Solución de problemas](#27-solución-de-problemas).
- **IntelliJ IDEA Community** (gratis) es la alternativa con mejor soporte para Kotlin.

---

## 2. Crear el proyecto

En [start.spring.io](https://start.spring.io) elige:

- **Project:** Gradle - Kotlin
- **Language:** Kotlin
- **Spring Boot:** la última versión estable
- **Group:** `com.angel` · **Artifact:** `kotlin`

### Dependencias y para qué sirve cada una

| Dependencia | Para qué |
|---|---|
| **Spring Web** (`starter-webmvc`) | Crear endpoints REST (`@RestController`) y servir JSON |
| **Spring Data JPA** (`starter-data-jpa`) | Trabajar con la base usando objetos (entidades) en vez de SQL. Trae Hibernate |
| **Validation** (`starter-validation`) | Validar datos de entrada (`@NotBlank`, `@Email`, `@Size`) |
| **Spring Security** (`starter-security`) | Proteger la API: autenticación y permisos |
| **OAuth2 Resource Server** (`starter-oauth2-resource-server`) | Crear y validar tokens **JWT** (se agregó después) |
| **PostgreSQL Driver** | Permite a Java hablar con PostgreSQL |
| **DevTools** | Reinicia la app automáticamente al recompilar (solo en desarrollo) |

> 💡 **Starter** es un paquete que agrupa varias librerías y su configuración automática. Con una línea tienes todo lo necesario para ese tema.

---

## 3. Entender `build.gradle.kts`

Es el archivo que define **cómo se construye** el proyecto. Veamos cada parte:

### 3.1 Plugins

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"              // compilar Kotlin para la JVM
    kotlin("plugin.spring") version "2.4.21"    // abre las clases de Spring (ver abajo)
    kotlin("plugin.jpa") version "2.4.21"       // constructor vacío para entidades (ver abajo)
    id("org.springframework.boot") version "4.2.0"            // tareas bootRun, bootJar
    id("io.spring.dependency-management") version "1.1.7"     // versiones compatibles de las dependencias
}
```

**¿Por qué hacen falta `plugin.spring` y `plugin.jpa`?** Kotlin y Spring tienen dos diferencias que hay que resolver:

| Problema | Por qué | Solución |
|---|---|---|
| En Kotlin **todas las clases son `final`** por defecto (no se pueden heredar) | Spring crea **proxies**, subclases "envoltorio", para cosas como `@Transactional`. Para eso necesita heredar | `plugin.spring` abre automáticamente las clases con `@Component`, `@Service`, `@Configuration`, `@Transactional`, etc. |
| JPA exige que las entidades tengan un **constructor vacío** | Hibernate crea los objetos vacíos y después llena sus campos con los datos de la base | `plugin.jpa` genera ese constructor para las clases `@Entity` |

### 3.2 Versión de Java

```kotlin
java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}
```

Compila para Java 21, aunque tengas instalada una versión más nueva.

### 3.3 Dependencias

```kotlin
dependencies {
    implementation("...")       // necesaria para compilar y ejecutar
    runtimeOnly("...")          // solo al ejecutar (ej: el driver de la base)
    developmentOnly("...")      // solo en desarrollo (DevTools)
    testImplementation("...")   // solo para los tests
}
```

### 3.4 Opciones del compilador

```kotlin
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xemit-jvm-type-annotations")
    }
}
```

`-Xjsr305=strict` hace que Kotlin **respete las anotaciones de nulabilidad de Spring**. Si un método de Spring está marcado como "puede devolver null", Kotlin lo trata como `String?` y te obliga a manejar el caso null. Por eso más adelante verás `requireNotNull(passwordEncoder.encode(...))`.

### 3.5 `allOpen` para las entidades

```kotlin
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}
```

Abre (quita el `final` de) las entidades JPA. Hibernate necesita extenderlas para cargar datos de forma diferida (*lazy loading*).

---

## 4. Conectar la base de datos

### 4.1 La configuración en `application.properties`

```properties
spring.application.name=kotlin

# Lee las variables desde el archivo .env en la raíz del proyecto
spring.config.import=optional:file:.env[.properties]

# --- Conexión a PostgreSQL ---
spring.datasource.url=jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}?sslmode=require
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASSWORD}
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.hikari.maximum-pool-size=5

# --- JPA / Hibernate ---
spring.jpa.hibernate.ddl-auto=create-drop
spring.jpa.open-in-view=false
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
```

### 4.2 Explicación línea por línea

| Propiedad | Qué hace y por qué |
|---|---|
| `spring.config.import=optional:file:.env[.properties]` | Spring **no lee `.env` por sí solo**. Esta línea lo importa como si fuera un archivo de propiedades. `optional:` evita que la app falle si el archivo no existe |
| `${DB_HOST}` | Se reemplaza por el valor de la variable `DB_HOST`. Así **la contraseña nunca está en el código** |
| `${VAR:valor}` | Si `VAR` no existe, usa `valor` (valor por defecto) |
| `jdbc:postgresql://host:puerto/base` | La "dirección" de la base para Java (JDBC) |
| `?sslmode=require` | Exige una conexión cifrada (Aiven lo pide) |
| `hikari.maximum-pool-size=5` | **Hikari** es el *pool de conexiones*: mantiene conexiones abiertas y las reutiliza, porque abrir una conexión es lento. Lo limitamos a 5 porque el plan de Aiven permite solo 20 |
| `ddl-auto=create-drop` | Quién crea las tablas (ver tabla abajo) |
| `open-in-view=false` | Por defecto Spring mantiene la conexión a la base abierta hasta que termina de generar el JSON. Eso puede disparar consultas "ocultas" y retener conexiones. En una API REST se desactiva |
| `show-sql=true` + `format_sql=true` | Muestra en consola el SQL que ejecuta Hibernate. Muy útil para aprender |

### 4.3 ¿Quién crea las tablas? (`ddl-auto`)

| Valor | Qué hace | Cuándo usarlo |
|---|---|---|
| `create-drop` | Crea las tablas al arrancar y **las borra al apagar** | Aprender y experimentar (lo que usamos) |
| `create` | Borra y crea al arrancar | Rara vez |
| `update` | Crea o modifica tablas **sin borrar datos** | Desarrollo |
| `validate` | Solo verifica que las tablas coincidan con las entidades | Producción, junto con Flyway |
| `none` | No hace nada | Producción, junto con Flyway |

> ⚠️ **Nunca uses `create-drop`, `create` ni `update` en producción.** Se pierden datos o quedan cambios sin control. En producción se usan **migraciones** (Flyway).

### 4.4 Verificar la conexión

```powershell
.\gradlew.bat test
```

El test `contextLoads()` arranca la aplicación completa. Si dice `BUILD SUCCESSFUL`, se conectó a la base.

> ⚠️ **Error común:** `UnknownHostException`. El host está mal escrito o el servicio de la base está **apagado o reconstruyéndose**. En Aiven, el nombre del host solo existe cuando el servicio está en estado *Running*.

---

## 5. Secretos, `.env` y git

### 5.1 ¿Por qué un `.env`?

Las credenciales (contraseña de la base, clave del JWT) **nunca** van en el código:
- Si subes el código a GitHub, cualquiera las ve.
- Cada entorno (tu PC, el servidor) tiene credenciales distintas.

### 5.2 Los dos archivos

**`.env`**: los valores reales. **No se sube a git.**
```properties
DB_HOST=tu-host.aivencloud.com
DB_PORT=12345
DB_NAME=defaultdb
DB_USER=avnadmin
DB_PASSWORD=tu_contraseña
JWT_SECRET=clave_aleatoria_de_64_caracteres
JWT_EXPIRACION_SEGUNDOS=3600
ADMIN_EMAIL=admin@ejemplo.com
ADMIN_PASSWORD=clave_del_admin
```

**`.env.example`**: la misma lista **sin valores**. **Sí se sube**, para que otros sepan qué variables necesitan.
```properties
DB_HOST=
DB_PORT=
DB_NAME=
DB_USER=
DB_PASSWORD=
JWT_SECRET=
JWT_EXPIRACION_SEGUNDOS=
ADMIN_EMAIL=
ADMIN_PASSWORD=
```

### 5.3 `.gitignore`

Al final del `.gitignore` se agrega:
```
### Env ###
.env
```

### 5.4 git

```powershell
git init -b main
git add .
git commit -m "Mensaje que describe el cambio"
git remote add origin https://github.com/usuario/repositorio.git
git push -u origin main
```

> 💡 Antes del primer `git push`, revisa con `git diff --cached --name-only` qué archivos se van a subir. Confirma que `.env` **no** aparece.

### 5.5 Clonar el proyecto en otra PC

```powershell
git clone https://github.com/usuario/repositorio.git
cd repositorio
copy .env.example .env     # y llenar los valores
.\gradlew.bat bootRun
```

---

# Parte 2: Arquitectura

## 6. Pensar antes de programar

El error más común es abrir el editor y empezar a crear clases. Antes, responde:

1. **¿Qué hace el sistema?** *"Los usuarios se registran, inician sesión y gestionan su perfil; un admin gestiona a todos."*
2. **¿Qué entidades hay y cómo se relacionan?** *Por ahora solo `Usuario`.*
3. **¿Qué endpoints necesitas?** Una tabla con método, ruta, quién y qué (ver [sección 24](#24-controllers-los-endpoints)).
4. **¿Qué roles hay?** *`USER` gestiona su propio perfil; `ADMIN` gestiona a todos.*

---

## 7. Arquitectura por capas

### 7.1 Estructura de carpetas

```
src/main/kotlin/com/angel/kotlin
├── KotlinApplication.kt   → punto de entrada (función main)
├── config/       → configuración general y datos iniciales (AdminInicial)
├── controller/   → endpoints REST (AuthController, UsuarioController)
├── dto/          → objetos de entrada/salida (AuthDtos, UsuarioDtos)
├── exception/    → excepciones propias y manejador global
├── model/        → entidades JPA (Usuario, Rol)
├── repository/   → acceso a la base (UsuarioRepository)
├── security/     → BCrypt, JWT y reglas de acceso
└── service/      → lógica de negocio (AuthService, UsuarioService)
```

### 7.2 El recorrido de una petición

```
              ┌────────────┐   ┌───────────┐   ┌────────────┐   ┌──────┐
Cliente ────► │ Controller │──►│  Service  │──►│ Repository │──►│  BD  │
 (JSON)       │ recibe y   │   │ reglas de │   │ consultas  │   │      │
              │ valida DTO │   │ negocio   │   │            │   │      │
              └────────────┘   └───────────┘   └────────────┘   └──────┘
Cliente ◄──── Controller ◄──── Service (convierte la entidad en DTO de respuesta)
```

### 7.3 Por qué separar en capas

| Capa | Responsabilidad | No debe |
|---|---|---|
| **Controller** | Recibir HTTP, validar el DTO, llamar al service, responder | Tener lógica de negocio ni usar el repository |
| **Service** | Reglas del negocio ("email único", "cifrar contraseña") | Saber de HTTP |
| **Repository** | Leer y guardar en la base | Tener lógica |
| **Model** | Representar una tabla | Llegar al cliente directamente |
| **DTO** | Definir qué entra y qué sale de la API | Tener lógica |

**Ventaja:** cada parte se puede cambiar y probar por separado. Si mañana cambias PostgreSQL por MySQL, solo cambia la configuración, no los controllers.

### 7.4 Orden de construcción

Se construye **desde la base de datos hacia afuera**, porque cada capa usa la anterior:

```
model → repository → dto → exception → security → service → controller
```

### 7.5 ¿Cómo encuentra Spring las clases?

```kotlin
@SpringBootApplication
class KotlinApplication

fun main(args: Array<String>) {
    runApplication<KotlinApplication>(*args)
}
```

`@SpringBootApplication` incluye `@ComponentScan`: al arrancar, Spring busca **todas** las clases con `@Component`, `@Service`, `@RestController`, `@Configuration`, etc. dentro de `com.angel.kotlin` **y sus subpaquetes**, y las crea. **No hace falta registrar nada en la clase `main`.**

### 7.6 Inyección de dependencias

```kotlin
@Service
class AuthService(
    private val usuarioRepository: UsuarioRepository,
    private val passwordEncoder: PasswordEncoder,
)
```

Nunca escribimos `UsuarioRepository()`. Spring ve que `AuthService` necesita un `UsuarioRepository`, busca el que ya creó y **se lo pasa por el constructor**. A esto se le llama **inyección de dependencias**. Así cada clase declara lo que necesita y Spring lo conecta todo.

---

# Parte 3: Las capas de datos

## 8. Model: la entidad

**Archivos:** [`model/Usuario.kt`](src/main/kotlin/com/angel/kotlin/model/Usuario.kt), [`model/Rol.kt`](src/main/kotlin/com/angel/kotlin/model/Rol.kt)

Una **entidad** es una clase que representa una **tabla**. Cada objeto es una **fila**.

### 8.1 El rol

```kotlin
enum class Rol {
    USER,
    ADMIN,
}
```

Un `enum` es un tipo con valores fijos. Un usuario solo puede ser `USER` o `ADMIN`, y cualquier otro valor da un error de compilación.

### 8.2 La entidad `Usuario`

```kotlin
@Entity
@Table(name = "usuarios")
class Usuario(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(nullable = false, length = 100)
    var nombre: String,

    @Column(nullable = false, unique = true, length = 150)
    var email: String,

    // Se guarda el hash BCrypt, nunca la contraseña en texto plano
    @Column(nullable = false)
    var password: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var rol: Rol = Rol.USER,

    @Column(nullable = false)
    var activo: Boolean = true,

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    var creadoEn: Instant? = null,

    @UpdateTimestamp
    var actualizadoEn: Instant? = null,
)
```

### 8.3 Las anotaciones

| Anotación | Qué hace |
|---|---|
| `@Entity` | La clase es una tabla |
| `@Table(name = "usuarios")` | Nombre de la tabla. Sin esto se llamaría `usuario` |
| `@Id` | Clave primaria |
| `@GeneratedValue(IDENTITY)` | La base genera el id (1, 2, 3...) al insertar |
| `@Column(nullable = false)` | `NOT NULL` |
| `@Column(unique = true)` | No se permiten valores repetidos |
| `@Column(length = 100)` | `varchar(100)` |
| `@Enumerated(EnumType.STRING)` | Guarda el enum como texto (`"ADMIN"`) |
| `@CreationTimestamp` | Hibernate pone la fecha al insertar |
| `@UpdateTimestamp` | Hibernate actualiza la fecha en cada modificación |

### 8.4 La tabla que genera Hibernate

```sql
create table usuarios (
    id bigint generated by default as identity,
    nombre varchar(100) not null,
    email varchar(150) not null unique,
    password varchar(255) not null,
    rol varchar(20) not null check (rol in ('USER','ADMIN')),
    activo boolean not null,
    creado_en timestamp(6) with time zone not null,
    actualizado_en timestamp(6) with time zone not null,
    primary key (id)
)
```

Hibernate convierte `creadoEn` (camelCase) en `creado_en` (snake_case).

### 8.5 Decisiones de diseño

| Decisión | Por qué |
|---|---|
| `id: Long? = null` | Antes de guardar, el usuario **no tiene id**: lo asigna la base. Después de `save()` ya lo tiene |
| `var` y no `val` | Las propiedades se modifican al editar el usuario |
| `class` y **no** `data class` | El `equals`/`hashCode` automático de `data class` usa todos los campos, y eso choca con cómo Hibernate maneja los objetos (proxies, id que cambia de null a valor) |
| `EnumType.STRING` | Por defecto el enum se guarda como número (0, 1). Si después cambias el orden del enum, **todos los datos quedan mal**. Como texto es seguro |
| `activo` | Permite desactivar un usuario sin borrarlo |
| `password` guarda el **hash** | La contraseña se cifra en el service antes de llegar aquí ([sección 16](#16-contraseñas-hashing-con-bcrypt)) |

---

## 9. Repository: acceso a datos

**Archivo:** [`repository/UsuarioRepository.kt`](src/main/kotlin/com/angel/kotlin/repository/UsuarioRepository.kt)

```kotlin
@Repository
interface UsuarioRepository : JpaRepository<Usuario, Long> {

    fun findByEmail(email: String): Usuario?

    fun existsByEmail(email: String): Boolean
}
```

### 9.1 Cómo funciona

- Es una **interfaz**: **no** se implementa. Spring genera el código al arrancar.
- `JpaRepository<Usuario, Long>` indica la entidad y **el tipo de su id**.
- `@Repository` es opcional con `JpaRepository`, pero deja claro el rol de la clase.

### 9.2 Métodos que vienen gratis

| Método | Qué hace |
|---|---|
| `save(usuario)` | Inserta (si no tiene id) o actualiza (si tiene) |
| `findById(id)` | Busca por id (devuelve `Optional`) |
| `findByIdOrNull(id)` | Versión para Kotlin: devuelve `Usuario?` |
| `findAll()` | Lista todos |
| `deleteById(id)` | Borra |
| `existsById(id)` | `true` / `false` |
| `count()` | Cuántos hay |

### 9.3 Consultas por nombre de método

Spring **lee el nombre del método** y genera el SQL:

| Método | SQL generado |
|---|---|
| `findByEmail(email)` | `SELECT * FROM usuarios WHERE email = ?` |
| `existsByEmail(email)` | Comprueba si existe, sin traer el usuario |
| `findByRol(rol)` | `WHERE rol = ?` |
| `findByActivoTrue()` | `WHERE activo = true` |
| `findByNombreContaining(txt)` | `WHERE nombre LIKE %txt%` |
| `findByEmailAndActivo(e, a)` | `WHERE email = ? AND activo = ?` |

El nombre del campo tiene que coincidir **exactamente** con la propiedad de la entidad (`email` → `Email`).

### 9.4 `Usuario?` en vez de `Optional`

En Java se usa `Optional<Usuario>`. En Kotlin es más natural devolver `Usuario?` (puede ser null) y manejarlo con `?:`:

```kotlin
val usuario = usuarioRepository.findByEmail(email) ?: throw CredencialesInvalidasException()
```

> 📝 **Ejercicio:** agrega un método que liste solo los usuarios con rol `ADMIN`.

---

## 10. DTOs: lo que entra y sale de la API

**Archivos:** [`dto/AuthDtos.kt`](src/main/kotlin/com/angel/kotlin/dto/AuthDtos.kt), [`dto/UsuarioDtos.kt`](src/main/kotlin/com/angel/kotlin/dto/UsuarioDtos.kt)

### 10.1 ¿Por qué no usar la entidad directamente?

| Problema si expones la entidad | Solución con DTO |
|---|---|
| La respuesta incluiría el **hash de la contraseña** | `UsuarioResponse` no tiene `password` |
| El cliente podría enviar `"rol": "ADMIN"` y registrarse como admin | `RegisterRequest` no tiene `rol` |
| El cliente podría enviar `id`, `creadoEn`... | El DTO solo tiene los campos permitidos |
| Cambiar una columna rompería la API | La API depende del DTO, no de la tabla |

### 10.2 Los DTOs de autenticación

```kotlin
data class RegisterRequest(
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    val nombre: String,

    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,

    @field:NotBlank(message = "La contraseña es obligatoria")
    @field:Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    val password: String,
)

data class LoginRequest(
    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,

    @field:NotBlank(message = "La contraseña es obligatoria")
    val password: String,
)

data class AuthResponse(
    val token: String,
    val tipo: String = "Bearer",
    val expiraEnSegundos: Long,
    val usuario: UsuarioResponse,
)
```

### 10.3 Los DTOs de usuario

```kotlin
data class UsuarioResponse(
    val id: Long,
    val nombre: String,
    val email: String,
    val rol: Rol,
    val activo: Boolean,
    val creadoEn: Instant?,
)

data class UsuarioUpdateRequest(
    @field:NotBlank(message = "El nombre es obligatorio")
    @field:Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    val nombre: String,

    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,
)

// Convierte la entidad en su DTO de respuesta (sin la contraseña)
fun Usuario.toResponse() = UsuarioResponse(
    id = requireNotNull(id) { "El usuario no tiene id (¿no fue guardado?)" },
    nombre = nombre,
    email = email,
    rol = rol,
    activo = activo,
    creadoEn = creadoEn,
)
```

### 10.4 `data class`

Es una clase pensada para **guardar datos**. Kotlin le genera automáticamente `equals`, `hashCode`, `toString` y `copy`. Es ideal para los DTOs. Se usa `val` (inmutable) porque un DTO solo transporta información.

### 10.5 Las anotaciones de validación

Analicemos una línea:

```kotlin
@field:NotBlank(message = "El email es obligatorio")
```

| Parte | Significado |
|---|---|
| `@` | Es una **anotación**: información extra para quien lea el código (aquí, el validador) |
| `field:` | **Dónde** se coloca la anotación (ver abajo) |
| `NotBlank` | **La regla**: no puede estar vacío |
| `message = "..."` | **El mensaje** que recibe el cliente si la regla falla |

**Validaciones más usadas:**

| Anotación | `null` | `""` | `"   "` | Uso |
|---|---|---|---|---|
| `@NotNull` | ❌ | ✅ | ✅ | Cualquier tipo |
| `@NotEmpty` | ❌ | ❌ | ✅ | Textos y listas |
| `@NotBlank` | ❌ | ❌ | ❌ | **Textos (la más estricta)** |

Otras: `@Email` (formato de email), `@Size(min, max)` (largo), `@Min` / `@Max` (números), `@Pattern(regexp)` (expresión regular), `@Past` / `@Future` (fechas).

Si un campo tiene varias anotaciones, **se revisan todas**.

### 10.6 ¿Qué significa `@field:`? (muy importante en Kotlin)

Una propiedad de Kotlin en el constructor genera **tres cosas** en la JVM:

```kotlin
data class RegisterRequest(val email: String)
```

equivale en Java a:

```java
public class RegisterRequest {
    private final String email;                 // 1. el CAMPO
    public RegisterRequest(String email) { }    // 2. el PARÁMETRO del constructor
    public String getEmail() { return email; }  // 3. el GETTER
}
```

Si escribes solo `@Email`, Kotlin la pone en el **parámetro**. El validador la busca en el **campo**, así que **no la encuentra y no valida nada, sin dar ningún error**.

| Prefijo | Dónde queda la anotación |
|---|---|
| `@field:` | En el campo ← **el que usa el validador** |
| `@param:` | En el parámetro del constructor |
| `@get:` | En el getter |

> ⚠️ **Error típico de Kotlin:** olvidar `@field:` en las validaciones. Compila, arranca y funciona, pero **acepta cualquier dato**.

### 10.7 Decisiones de diseño

| Decisión | Por qué |
|---|---|
| `RegisterRequest` **no** tiene `rol` | Nadie puede registrarse como admin mandándolo en el JSON |
| `password` con `max = 72` | BCrypt solo usa los primeros 72 bytes |
| `LoginRequest` no valida el largo de la contraseña | Solo se compara; no se está creando |
| `tipo: String = "Bearer"` | Valor por defecto: no hace falta pasarlo |
| `UsuarioUpdateRequest` solo tiene nombre y email | La contraseña y el rol se cambian por otros caminos más controlados |

### 10.8 La función de extensión `toResponse()`

```kotlin
fun Usuario.toResponse() = UsuarioResponse(...)
```

- **"Agrega"** un método a `Usuario` sin modificar la clase. Se usa así: `usuario.toResponse()`.
- Dentro de la función, `nombre`, `email`, etc. son las propiedades del usuario.
- `requireNotNull(id)`: en la entidad el id es `Long?`, pero en la respuesta es `Long`. Garantiza que no es null; si lo fuera, lanza un error.
- En Java se usaría una librería como MapStruct. En Kotlin basta con esto.

---

# Parte 4: Excepciones y manejo de errores

## 11. Por qué manejar los errores

Sin manejo de errores, cuando algo falla Spring devuelve una respuesta genérica, muchas veces un **500 Internal Server Error**, aunque el problema sea del cliente (un email repetido, un id que no existe), y a veces con detalles internos.

**Queremos tres cosas:**
1. **El código HTTP correcto** para cada situación.
2. **El mismo formato JSON** para todos los errores, para que el front los maneje fácil.
3. **No exponer detalles internos** (SQL, stacktrace, nombres de clases).

### 11.1 La estrategia

```
   Service detecta un problema
              │
              ▼
   throw ConflictoException("El email ya está registrado")
              │   (la excepción "sube" por el controller)
              ▼
   GlobalExceptionHandler la atrapa
              │
              ▼
   Responde 409 + JSON con formato único
```

El service **no sabe nada de HTTP**: solo lanza una excepción con un nombre claro. El manejador global decide qué código HTTP corresponde.

### 11.2 Los códigos HTTP que usamos

| Código | Nombre | Cuándo |
|---|---|---|
| **200** | OK | Todo bien |
| **201** | Created | Se creó un recurso (registro) |
| **204** | No Content | Se eliminó y no hay nada que devolver |
| **400** | Bad Request | Los datos enviados son inválidos |
| **401** | Unauthorized | No sé quién eres (sin token, token inválido, login fallido) |
| **403** | Forbidden | Sé quién eres, pero no tienes permiso |
| **404** | Not Found | No existe |
| **409** | Conflict | Choca con algo existente (email duplicado) |
| **500** | Internal Server Error | Error inesperado del servidor |

> 💡 **Regla:** los **4xx** son errores **del cliente** (pidió algo mal); los **5xx**, errores **del servidor** (un bug).

---

## 12. Excepciones propias

**Archivo:** [`exception/Exception.kt`](src/main/kotlin/com/angel/kotlin/exception/Exception.kt)

```kotlin
// 404: lo que se busca no existe
class RecursoNoEncontradoException(message: String) : RuntimeException(message)

// 409: choca con algo que ya existe (ej: email ya registrado)
class ConflictoException(message: String) : RuntimeException(message)

// 401: email o contraseña incorrectos en el login
class CredencialesInvalidasException(
    message: String = "Email o contraseña incorrectos",
) : RuntimeException(message)
```

### 12.1 Cómo se lee

```kotlin
class ConflictoException(message: String) : RuntimeException(message)
//    └─ nombre ─────┘  └─ parámetro ──┘   └─ hereda de ─┘└ le pasa el mensaje al padre
```

En Kotlin, `:` significa "hereda de". `RuntimeException(message)` llama al constructor del padre con el mensaje.

### 12.2 ¿Por qué excepciones propias?

- **El nombre dice qué pasó:** `throw RecursoNoEncontradoException(...)` se entiende mucho mejor que `throw RuntimeException(...)`.
- **Permiten un código HTTP distinto para cada caso** en el manejador global.

### 12.3 ¿Por qué `RuntimeException`?

- `@Transactional` **solo hace rollback automático con `RuntimeException`**. Si lanzas una excepción en mitad de una operación, los cambios en la base se deshacen.
- En Kotlin no existen las *checked exceptions* de Java (no hay `throws`), pero heredar de `RuntimeException` sigue siendo lo correcto por el punto anterior.

### 12.4 El mensaje por defecto en `CredencialesInvalidasException`

```kotlin
class CredencialesInvalidasException(
    message: String = "Email o contraseña incorrectos",
) : RuntimeException(message)
```

Permite lanzarla sin argumentos: `throw CredencialesInvalidasException()`.

> 🔒 **Seguridad:** el mensaje **no dice qué falló**. Si dijera "el email no existe", un atacante podría probar emails y averiguar quién está registrado (*enumeración de usuarios*).

### 12.5 Cómo se usan

```kotlin
// En el service:
throw RecursoNoEncontradoException("Usuario con id $id no encontrado")
throw ConflictoException("El email ya está registrado")
throw CredencialesInvalidasException()
```

---

## 13. El formato único de error

**Archivo:** [`exception/ErrorResponse.kt`](src/main/kotlin/com/angel/kotlin/exception/ErrorResponse.kt)

```kotlin
data class ErrorResponse(
    val timestamp: Instant = Instant.now(),
    val status: Int,
    val error: String,
    val message: String,
    val path: String,
    val errores: Map<String, String>? = null,
)
```

| Campo | Contenido | Ejemplo |
|---|---|---|
| `timestamp` | Cuándo pasó (por defecto, ahora) | `"2026-12-18T02:40:00Z"` |
| `status` | Código numérico | `404` |
| `error` | Nombre estándar del código | `"Not Found"` |
| `message` | Explicación legible | `"Usuario con id 5 no encontrado"` |
| `path` | Ruta llamada | `"/api/usuarios/5"` |
| `errores` | Solo en validaciones: campo → mensaje | `{"email": "El email no es válido"}` |

**Ejemplo de un error de validación:**
```json
{
  "timestamp": "2026-12-18T02:40:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Hay campos con errores",
  "path": "/api/auth/register",
  "errores": {
    "email": "El email no es válido",
    "password": "La contraseña debe tener entre 8 y 72 caracteres"
  }
}
```

---

## 14. El manejador global

**Archivo:** [`exception/GlobalExceptionHandler.kt`](src/main/kotlin/com/angel/kotlin/exception/GlobalExceptionHandler.kt)

```kotlin
@RestControllerAdvice
class GlobalExceptionHandler {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(RecursoNoEncontradoException::class)
    fun handleNoEncontrado(ex: RecursoNoEncontradoException, request: HttpServletRequest) =
        build(HttpStatus.NOT_FOUND, ex.message, request)                       // 404

    @ExceptionHandler(ConflictoException::class)
    fun handleConflicto(ex: ConflictoException, request: HttpServletRequest) =
        build(HttpStatus.CONFLICT, ex.message, request)                        // 409

    @ExceptionHandler(CredencialesInvalidasException::class)
    fun handleCredenciales(ex: CredencialesInvalidasException, request: HttpServletRequest) =
        build(HttpStatus.UNAUTHORIZED, ex.message, request)                    // 401

    // Falla de @Valid en un DTO
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidacion(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        val errores = ex.bindingResult.fieldErrors.associate { error ->
            error.field to (error.defaultMessage ?: "Valor inválido")
        }
        return build(HttpStatus.BAD_REQUEST, "Hay campos con errores", request, errores) // 400
    }

    // JSON mal formado o con campos obligatorios que faltan
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleJsonInvalido(ex: HttpMessageNotReadableException, request: HttpServletRequest) =
        build(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es válido o le faltan campos", request) // 400

    // Cualquier otro error no previsto
    @ExceptionHandler(Exception::class)
    fun handleGeneral(ex: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        log.error("Error no controlado en ${request.requestURI}", ex)
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado", request) // 500
    }

    // 401: no hay token, o es inválido o está vencido
    @ExceptionHandler(AuthenticationException::class)
    fun handleNoAutenticado(ex: AuthenticationException, request: HttpServletRequest) =
        build(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión (token ausente, inválido o vencido)", request)

    // 403: el token es válido, pero el rol no tiene permiso para esta acción
    @ExceptionHandler(AccessDeniedException::class)
    fun handleSinPermiso(ex: AccessDeniedException, request: HttpServletRequest) =
        build(HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta acción", request)

    private fun build(
        status: HttpStatus,
        message: String?,
        request: HttpServletRequest,
        errores: Map<String, String>? = null,
    ): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(status).body(
            ErrorResponse(
                status = status.value(),
                error = status.reasonPhrase,
                message = message ?: status.reasonPhrase,
                path = request.requestURI,
                errores = errores,
            )
        )
}
```

### 14.1 Las piezas

| Elemento | Qué hace |
|---|---|
| `@RestControllerAdvice` | Clase que atrapa las excepciones de **todos** los controllers (y de lo que estos llamen) y responde en JSON |
| `@ExceptionHandler(X::class)` | Este método atiende las excepciones de tipo `X`. `X::class` es la forma de referirse a una clase en Kotlin (en Java: `X.class`) |
| Parámetros `ex` y `request` | Spring los pasa automáticamente: la excepción y la petición |
| `ResponseEntity` | Respuesta HTTP completa: código + cuerpo |
| `build(...)` | Función auxiliar para no repetir el armado del `ErrorResponse` |

### 14.2 ¿Cómo elige Spring qué handler usar?

Spring elige **el más específico** para la excepción, **sin importar el orden en el archivo**. Por ejemplo, si se lanza `ConflictoException`:
- Sirve `handleConflicto` (es exactamente `ConflictoException`) ✅ **← gana**
- También serviría `handleGeneral` (porque `ConflictoException` es una `Exception`), pero es menos específico.

Por eso `Exception::class` funciona como "red de seguridad": solo atrapa lo que ningún otro atiende.

### 14.3 Errores de validación (`MethodArgumentNotValidException`)

Cuando un DTO con `@Valid` no cumple sus reglas, Spring lanza esta excepción con la lista de campos que fallaron:

```kotlin
val errores = ex.bindingResult.fieldErrors.associate { error ->
    error.field to (error.defaultMessage ?: "Valor inválido")
}
```

- `fieldErrors`: lista de errores, uno por campo.
- `associate { ... }`: convierte la lista en un `Map`.
- `a to b`: crea un par clave → valor (`"email" to "El email no es válido"`).
- `?:` (Elvis): si el mensaje es null, usa `"Valor inválido"`.

### 14.4 `HttpMessageNotReadableException`: un caso especial de Kotlin

Si el JSON está mal formado **o le falta un campo que en Kotlin no es nullable**:

```json
{ "nombre": "Juan", "password": "clave12345" }   ← falta "email"
```

Kotlin **no puede crear** el `RegisterRequest`, porque `email: String` no acepta null. El error ocurre **antes** de la validación, por lo que nunca llega a `@NotBlank`. Sin este handler, el cliente recibiría un 500 confuso.

### 14.5 El handler general (500) y los logs

```kotlin
log.error("Error no controlado en ${request.requestURI}", ex)
return build(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado", request)
```

- **En el log** se registra el error completo con el *stacktrace*, para que tú lo puedas investigar.
- **Al cliente** solo le llega un mensaje genérico.

> 🔒 **Nunca devuelvas el detalle de un error 500.** Un stacktrace o un SQL le muestran a un atacante cómo está construido tu sistema.

### 14.6 ¿Y los errores de seguridad?

Los errores 401/403 de Spring Security ocurren en los **filtros**, **antes** de llegar al controller, así que normalmente **no** pasarían por aquí. Para que tengan el mismo formato, en `SecurityConfig` los redirigimos a este manejador (ver [sección 19.6](#196-errores-de-seguridad-en-json)). Por eso existen `handleNoAutenticado` y `handleSinPermiso`.

### 14.7 Resumen: qué excepción da qué respuesta

| Situación | Excepción | Código |
|---|---|---|
| Datos inválidos (`@Valid`) | `MethodArgumentNotValidException` | 400 |
| JSON roto o incompleto | `HttpMessageNotReadableException` | 400 |
| Login fallido | `CredencialesInvalidasException` | 401 |
| Sin token o token inválido | `AuthenticationException` | 401 |
| Sin permiso | `AccessDeniedException` | 403 |
| No existe | `RecursoNoEncontradoException` | 404 |
| Email duplicado | `ConflictoException` | 409 |
| Cualquier otra cosa | `Exception` | 500 |

> 📝 **Ejercicio:** en `handleSinPermiso`, cambia el texto fijo por `ex.message`, para que el cliente vea el mensaje específico que lanzó el controller ("No puedes acceder a otro usuario").

---

# Parte 5: Seguridad

## 15. Conceptos: autenticación y autorización

| Concepto | Pregunta | En este proyecto | Si falla |
|---|---|---|---|
| **Autenticación** | ¿Quién eres? | Login con email y contraseña → token JWT | **401** |
| **Autorización** | ¿Qué puedes hacer? | Rol del token (`USER` / `ADMIN`) y reglas | **403** |

**El plan de seguridad:**
1. Las **contraseñas** se guardan cifradas con **BCrypt**.
2. Al iniciar sesión, el servidor entrega un **token JWT** firmado.
3. El cliente envía ese token en cada petición.
4. Spring Security **valida el token** y aplica las **reglas de acceso**.

---

## 16. Contraseñas: hashing con BCrypt

### 16.1 Nunca guardar contraseñas en texto plano

Si alguien roba la base de datos (pasa más de lo que parece) y las contraseñas están en texto plano, el atacante tiene **todas las contraseñas**. Además, mucha gente reutiliza la misma contraseña en otros sitios.

### 16.2 Cifrado o hashing

| | Cifrado (encryption) | Hashing |
|---|---|---|
| ¿Se puede revertir? | Sí, con la clave | **No** (es de un solo sentido) |
| Uso | Datos que necesitas volver a leer | **Contraseñas** |

Para contraseñas se usa **hashing**: el servidor **nunca necesita saber** la contraseña original, solo verificar si la que te dan es la misma.

### 16.3 ¿Por qué BCrypt y no SHA-256 o MD5?

| | MD5 / SHA-256 | BCrypt |
|---|---|---|
| Velocidad | Muy rápido (miles de millones por segundo) | **Lento a propósito** |
| Sal (*salt*) | No incluida | **Incluida automáticamente** |
| Resultado | Un atacante prueba millones de contraseñas por segundo | Probar contraseñas se vuelve muy costoso |

- **Sal (*salt*):** un valor aleatorio que se mezcla con la contraseña antes de calcular el hash. Así, **dos usuarios con la misma contraseña tienen hashes distintos**, y las tablas precalculadas de hashes no sirven.
- **Factor de costo:** cuántas veces se repite el cálculo. Por defecto es 10 (2¹⁰ = 1024 rondas). Se puede subir cuando las computadoras sean más rápidas.

### 16.4 Anatomía de un hash BCrypt

```
$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
 │  │  └────────── sal (22) ─────────┘└───────── hash (31) ──────────┘
 │  └─ costo: 10 (2^10 rondas)
 └─ versión del algoritmo
```

El hash **incluye la sal y el costo**. Por eso para verificar solo hace falta el hash guardado y la contraseña que escribe el usuario.

### 16.5 Cómo se usa en el proyecto

**1. El `@Bean` en `SecurityConfig`:**
```kotlin
@Bean
fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()
```

**2. En el registro (`AuthService`), cifrar antes de guardar:**
```kotlin
val passwordCifrada = requireNotNull(passwordEncoder.encode(request.password)) {
    "No se pudo cifrar la contraseña"
}
```

**3. En el login, comparar:**
```kotlin
passwordEncoder.matches(request.password, usuario.password)   // true o false
```

`matches` **no descifra** el hash (no se puede). Toma la sal del hash guardado, calcula el hash de la contraseña escrita y compara los resultados.

### 16.6 Detalles importantes

| Detalle | Explicación |
|---|---|
| `requireNotNull(...)` | En Spring Security 7, `encode()` está marcado como `@Nullable`, así que Kotlin lo ve como `String?` (por `-Xjsr305=strict`). `requireNotNull` lo convierte en `String` |
| Máximo 72 caracteres | BCrypt solo usa los primeros 72 bytes. Más allá se ignoran. Por eso `@Size(max = 72)` |
| Mínimo 8 caracteres | Una contraseña corta se adivina rápido |
| ¿Dónde se cifra? | **En el service**, no en la entidad. La entidad guarda lo que le des, así que todo usuario nuevo **tiene que** pasar por el service |
| ¿Sale el hash por la API? | **No.** `UsuarioResponse` no tiene `password` |

---

## 17. Tokens: qué es un JWT

### 17.1 El problema

HTTP **no tiene memoria**: cada petición es independiente. Después del login, ¿cómo sabe el servidor quién hace la siguiente petición?

| Opción | Cómo funciona | Desventaja |
|---|---|---|
| **Sesiones** | El servidor guarda "la sesión 123 es Juan" y el cliente envía una cookie con el 123 | El servidor tiene que guardar y compartir las sesiones |
| **JWT** | El servidor entrega un token **firmado** que contiene "soy Juan, rol USER" | No se puede invalidar antes de que venza (ver 17.6) |

Usamos **JWT**: el servidor **no guarda nada** (*stateless*), toda la información viaja en el token.

### 17.2 Estructura de un JWT

Un JWT son **tres partes en Base64URL separadas por puntos**:

```
eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJrb3RsaW4tYXBpIiwic3ViIjoiYW5hQHRlc3QuY29tIi...}.Xk3f9...
└────── HEADER ─────┘└──────────────────── PAYLOAD ─────────────────────────┘└ FIRMA ┘
```

**1. Header:** el algoritmo de firma.
```json
{ "alg": "HS256" }
```

**2. Payload (*claims*):** los datos. Así es un token real de este proyecto, decodificado:
```json
{
  "iss": "kotlin-api",       // issuer: quién lo emitió
  "sub": "ana@test.com",     // subject: a quién pertenece
  "id": 1,                   // id del usuario (claim propio)
  "rol": "USER",             // rol (claim propio)
  "iat": 1797648156,         // issued at: cuándo se creó (segundos desde 1970)
  "exp": 1797651756          // expiration: cuándo vence
}
```

**3. Firma:**
```
HMAC-SHA256( header + "." + payload , CLAVE_SECRETA )
```

### 17.3 ¿Por qué no se puede falsificar?

La firma se calcula con la **clave secreta**, que solo conoce el servidor. Si alguien cambia `"rol": "USER"` por `"rol": "ADMIN"` en el payload, **la firma deja de coincidir** y el servidor rechaza el token con un 401. Sin la clave secreta, no se puede generar una firma válida.

### 17.4 ⚠️ Firmado no es lo mismo que cifrado

El payload está en Base64, que es una **codificación, no un cifrado**. **Cualquiera puede leerlo** (prueba pegando un token en [jwt.io](https://jwt.io)).

> 🔒 **Nunca pongas datos sensibles en el token**: ni contraseñas, ni datos personales privados. La firma garantiza que **no fue modificado**, no que sea secreto.

### 17.5 HS256 y la clave secreta

- **HS256** = HMAC con SHA-256. Es **simétrico**: la **misma clave** firma y verifica.
- Exige una clave de **al menos 256 bits = 32 bytes**. Una clave corta se puede adivinar por fuerza bruta.
- Si la clave se filtra, **cualquiera puede fabricar tokens válidos**, incluso de ADMIN. Por eso va en el `.env`.

### 17.6 Limitaciones de JWT (para saber)

| Limitación | Consecuencia | Solución habitual |
|---|---|---|
| No se puede "cerrar sesión" en el servidor | Un token robado sirve hasta que vence | Tokens de vida corta + *refresh token* |
| Los datos del token pueden quedar viejos | Si cambias el rol de un usuario, su token viejo sigue con el rol anterior | Vida corta, o volver a consultar la base |

Por eso nuestro token **vence en 1 hora** (`JWT_EXPIRACION_SEGUNDOS=3600`).

### 17.7 Cómo lo usa el cliente

```
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJpc3Mi...
```

**Bearer** significa "portador": quien tenga el token tiene el acceso. Es el estándar para enviar tokens.

---

## 18. Configurar el JWT

### 18.1 La dependencia

```kotlin
implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
```

Es el soporte **oficial** de Spring Security para JWT. Trae `JwtEncoder` (crear tokens) y `JwtDecoder` (validarlos), basados en la librería Nimbus. No hace falta una librería externa como jjwt.

### 18.2 Generar una clave secreta segura

En PowerShell:
```powershell
$b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

- Genera **48 bytes aleatorios** con un generador criptográfico (no uses `Get-Random`, que no es seguro).
- Los convierte a texto en Base64, que da 64 caracteres.

### 18.3 Las variables y propiedades

**`.env`:**
```properties
JWT_SECRET=pega_aqui_la_clave_generada
JWT_EXPIRACION_SEGUNDOS=3600
```

**`application.properties`:**
```properties
app.jwt.secret=${JWT_SECRET}
app.jwt.expiracion-segundos=${JWT_EXPIRACION_SEGUNDOS:3600}
```

> ⚠️ **Error común:** escribir `app.jwt.secret=JWT_SECRET`, sin `${}`. Spring toma **literalmente** el texto `"JWT_SECRET"` como clave.

### 18.4 `JwtProperties`: leer la configuración de forma tipada

**Archivo:** [`security/JwtProperties.kt`](src/main/kotlin/com/angel/kotlin/security/JwtProperties.kt)

```kotlin
@ConfigurationProperties(prefix = "app.jwt")
data class JwtProperties(
    val secret: String,
    val expiracionSegundos: Long,
)
```

- `@ConfigurationProperties(prefix = "app.jwt")`: Spring llena la clase con todas las propiedades que empiezan con `app.jwt`.
- `expiracion-segundos` se convierte en `expiracionSegundos` (*relaxed binding*).
- Se activa con `@EnableConfigurationProperties(JwtProperties::class)` en `SecurityConfig`.
- **Ventaja frente a `@Value`:** todo agrupado, con tipos (`Long`), y Spring falla al arrancar si falta algo.

---

## 19. `SecurityConfig`: el corazón de la seguridad

**Archivo:** [`security/SecurityConfig.kt`](src/main/kotlin/com/angel/kotlin/security/SecurityConfig.kt)

```kotlin
@Configuration
@EnableConfigurationProperties(JwtProperties::class)
class SecurityConfig(private val jwtProperties: JwtProperties) {

    private val secretKey: SecretKey =
        SecretKeySpec(jwtProperties.secret.toByteArray(), "HmacSHA256")

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun jwtEncoder(): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(secretKey))

    @Bean
    fun jwtDecoder(): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build()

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

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        @Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver,
    ): SecurityFilterChain {

        val entryPoint = AuthenticationEntryPoint { request, response, ex ->
            resolver.resolveException(request, response, null, ex)
        }
        val deniedHandler = AccessDeniedHandler { request, response, ex ->
            resolver.resolveException(request, response, null, ex)
        }

        http {
            csrf { disable() }
            sessionManagement {
                sessionCreationPolicy = SessionCreationPolicy.STATELESS
            }
            authorizeHttpRequests {
                authorize("/api/auth/**", permitAll)
                authorize("/error", permitAll)
                authorize(HttpMethod.DELETE, "/api/usuarios/**", hasRole("ADMIN"))
                authorize(HttpMethod.GET, "/api/usuarios", hasRole("ADMIN"))
                authorize(anyRequest, authenticated)
            }
            oauth2ResourceServer {
                jwt { jwtAuthenticationConverter = jwtAuthenticationConverter() }
                authenticationEntryPoint = entryPoint
            }
            exceptionHandling {
                authenticationEntryPoint = entryPoint
                accessDeniedHandler = deniedHandler
            }
        }
        return http.build()
    }
}
```

Vamos parte por parte.

### 19.1 `@Configuration` y `@Bean`

- `@Configuration`: clase de configuración.
- `@Bean`: el objeto que devuelve el método **lo guarda Spring** y lo **inyecta** donde se pida. Por ejemplo, `passwordEncoder()` crea el `PasswordEncoder` que después recibe `AuthService` por su constructor.

### 19.2 La clave

```kotlin
private val secretKey: SecretKey = SecretKeySpec(jwtProperties.secret.toByteArray(), "HmacSHA256")
```

Convierte el texto del `.env` en un objeto `SecretKey` para el algoritmo HS256. La **misma** clave se usa para firmar y para verificar.

### 19.3 Encoder y decoder

| Bean | Rol | Quién lo usa |
|---|---|---|
| `jwtEncoder()` | **Crea y firma** tokens | `JwtService`, en el login y el registro |
| `jwtDecoder()` | **Valida** tokens: firma correcta, no vencido | Spring Security, automáticamente en cada petición |

El decoder revisa la **firma** y las **fechas** (`exp`). Tiene una tolerancia de 60 segundos por posibles diferencias de reloj.

### 19.4 Roles: `jwtAuthenticationConverter`

Spring Security trabaja con **authorities** (permisos). Para los roles usa la convención del prefijo `ROLE_`:

```
Token: "rol": "ADMIN"   ──►   converter   ──►   authority: "ROLE_ADMIN"   ──►   hasRole("ADMIN") ✅
```

- `setAuthoritiesClaimName("rol")`: lee los permisos del claim `rol` (por defecto buscaría `scope`).
- `setAuthorityPrefix("ROLE_")`: le antepone `ROLE_` (por defecto pondría `SCOPE_`).
- `hasRole("ADMIN")` busca la authority `ROLE_ADMIN`.

`.apply { ... }` crea el objeto y lo configura en el mismo bloque.

### 19.5 La cadena de filtros (`securityFilterChain`)

Toda petición pasa por una **cadena de filtros** antes de llegar al controller. Aquí la configuramos con el **DSL de Kotlin** (`http { ... }`, que requiere `import org.springframework.security.config.annotation.web.invoke`).

**`csrf { disable() }`**
CSRF es un ataque en el que otra web hace que tu navegador envíe una petición con **tus cookies**. Como usamos un token en el header (no cookies), no aplica, y se desactiva.

**`sessionCreationPolicy = STATELESS`**
El servidor **no crea sesiones**: cada petición se valida solo con su token.

**`authorizeHttpRequests { ... }`: las reglas de acceso**

| Regla | Significado |
|---|---|
| `authorize("/api/auth/**", permitAll)` | Registro y login: **públicos**. `**` = cualquier subruta |
| `authorize("/error", permitAll)` | Ruta interna de errores de Spring. Si no es pública, todo error termina en 401 |
| `authorize(DELETE, "/api/usuarios/**", hasRole("ADMIN"))` | Borrar: solo ADMIN |
| `authorize(GET, "/api/usuarios", hasRole("ADMIN"))` | Listar todos: solo ADMIN. Es la ruta **exacta**, así que no afecta a `/me` ni a `/{id}` |
| `authorize(anyRequest, authenticated)` | Todo lo demás: requiere un token válido |

> ⚠️ **El orden importa:** las reglas se evalúan de arriba abajo y **gana la primera que coincide**. `anyRequest` siempre va **al final**; si fuera primero, las demás nunca se evaluarían.

**`oauth2ResourceServer { jwt { ... } }`**
Activa la validación de JWT: lee el header `Authorization: Bearer <token>`, lo valida con `jwtDecoder()` y saca los roles con `jwtAuthenticationConverter()`.

### 19.6 Errores de seguridad en JSON

**El problema:** cuando falta el token o no hay permiso, Spring Security responde desde sus filtros, **antes** del controller, con una respuesta vacía. No pasa por `GlobalExceptionHandler`.

**La solución:** redirigir esos errores al manejador global.

```kotlin
@Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver
```
`HandlerExceptionResolver` es el componente de Spring que ejecuta los `@ExceptionHandler`. `@Qualifier` elige exactamente ese bean, porque hay varios del mismo tipo.

```kotlin
val entryPoint = AuthenticationEntryPoint { request, response, ex ->
    resolver.resolveException(request, response, null, ex)
}
```

| Componente | Cuándo se ejecuta | Resultado |
|---|---|---|
| `AuthenticationEntryPoint` | No hay token, o es inválido o está vencido | → `handleNoAutenticado` → **401** |
| `AccessDeniedHandler` | Token válido, pero sin el rol necesario | → `handleSinPermiso` → **403** |

El entry point se registra en **dos lugares**:
- En `oauth2ResourceServer`, para los tokens inválidos o vencidos.
- En `exceptionHandling`, para las peticiones sin token.

### 19.7 ¿Dónde se revisa cada permiso?

| Regla | Dónde | Por qué ahí |
|---|---|---|
| Rutas públicas o protegidas | `SecurityConfig` | Depende solo de la ruta |
| "Solo ADMIN puede borrar o listar" | `SecurityConfig` | Depende de la ruta y del rol |
| "Solo tú mismo o un ADMIN puede ver o editar el usuario X" | `UsuarioController` | Depende del **id de la URL comparado con el id del token**: hay que ver los datos |

---

## 20. Generar el token: `JwtService`

**Archivo:** [`security/JwtService.kt`](src/main/kotlin/com/angel/kotlin/security/JwtService.kt)

```kotlin
@Service
class JwtService(
    private val jwtEncoder: JwtEncoder,
    private val jwtProperties: JwtProperties,
) {

    val expiracionSegundos: Long
        get() = jwtProperties.expiracionSegundos

    fun generarToken(usuario: Usuario): String {
        val ahora = Instant.now()

        val claims = JwtClaimsSet.builder()
            .issuer("kotlin-api")                               // quién lo emitió
            .issuedAt(ahora)                                    // cuándo se creó
            .expiresAt(ahora.plusSeconds(expiracionSegundos))   // cuándo vence
            .subject(usuario.email)                             // a quién pertenece
            .claim("id", requireNotNull(usuario.id))            // id del usuario
            .claim("rol", usuario.rol.name)                     // "USER" o "ADMIN"
            .build()

        val header = JwsHeader.with(MacAlgorithm.HS256).build()

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}
```

| Paso | Qué hace |
|---|---|
| `JwtClaimsSet.builder()` | Arma el payload (los claims) |
| Claims estándar: `iss`, `iat`, `exp`, `sub` | Los define la especificación JWT |
| Claims propios: `id`, `rol` | Los que necesitamos para los permisos |
| `JwsHeader.with(HS256)` | El header: el algoritmo con el que se firma |
| `jwtEncoder.encode(...)` | Firma y devuelve el token como texto |

**¿Por qué incluir el `id` en el token?** Para saber quién hace la petición **sin consultar la base**. Lo usamos en `/me` y en la regla "tú mismo o ADMIN".

**¿Por qué `get() = ...`?** Es una **propiedad calculada**: cada vez que se lee, devuelve el valor de `jwtProperties`. La usa `AuthService` para llenar `expiraEnSegundos`.

---

## 21. Leer el token: `JwtExtensions`

**Archivo:** [`service/JwtExtensions.kt`](src/main/kotlin/com/angel/kotlin/service/JwtExtensions.kt) (paquete `com.angel.kotlin.security`)

```kotlin
fun Jwt.usuarioId(): Long {
    val id = claims["id"] as? Number ?: error("El token no contiene el id del usuario")
    return id.toLong()
}

fun Jwt.esAdmin(): Boolean = getClaimAsString("rol") == "ADMIN"
```

- Son **funciones de extensión** sobre `Jwt`, el token ya validado que Spring entrega al controller.
- Permiten escribir `jwt.usuarioId()` y `jwt.esAdmin()`.
- `claims["id"]` es de tipo `Any`, porque al leer el JSON puede venir como `Int` o como `Long`:
  - `as? Number`: intenta tratarlo como número; si no puede, da `null`.
  - `?: error(...)`: si es null, lanza una excepción.
  - `.toLong()`: lo convierte a `Long`.

> 💡 El archivo está en la carpeta `service/`, pero su `package` es `security`. A Kotlin solo le importa el `package`. Lo recomendable es que la carpeta coincida con el paquete.

---

## 22. El recorrido completo de una petición protegida

Ejemplo: `GET /api/usuarios/5` con `Authorization: Bearer eyJ...`

```
1. Llega la petición
        │
2. BearerTokenAuthenticationFilter
   └─ ¿Hay header "Authorization: Bearer ..."?
        ├─ No  → sigue sin usuario (en el paso 4 se rechaza)
        └─ Sí  → extrae el token
        │
3. JwtDecoder valida el token
   ├─ ¿La firma coincide con la clave secreta?   No → 401
   ├─ ¿Está vencido (exp)?                        Sí → 401
   └─ OK → JwtAuthenticationConverter: "rol":"USER" → ROLE_USER
           Se guarda el usuario en el SecurityContext
        │
4. AuthorizationFilter aplica las reglas de SecurityConfig
   └─ GET /api/usuarios/5 → regla "anyRequest → authenticated"
        ├─ Sin usuario autenticado → 401
        └─ Autenticado → pasa
        │
5. UsuarioController.obtener(id = 5, jwt)
   └─ verificarDuenoOAdmin: ¿es ADMIN o su id es 5?
        ├─ No  → AccessDeniedException → 403
        └─ Sí  → continúa
        │
6. UsuarioService.obtener(5)
   └─ ¿Existe?  No → RecursoNoEncontradoException → 404
        │
7. 200 OK + UsuarioResponse en JSON
```

---

# Parte 6: Lógica y endpoints

## 23. Services: la lógica de negocio

### 23.1 `AuthService`: registro y login

**Archivo:** [`service/AuthService.kt`](src/main/kotlin/com/angel/kotlin/service/AuthService.kt)

```kotlin
@Service
class AuthService(
    private val usuarioRepository: UsuarioRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
) {

    @Transactional
    fun registrar(request: RegisterRequest): AuthResponse {
        val email = request.email.trim().lowercase()

        if (usuarioRepository.existsByEmail(email)) {
            throw ConflictoException("El email ya está registrado")
        }

        val passwordCifrada = requireNotNull(passwordEncoder.encode(request.password)) {
            "No se pudo cifrar la contraseña"
        }

        val usuario = usuarioRepository.save(
            Usuario(
                nombre = request.nombre.trim(),
                email = email,
                password = passwordCifrada,
            )
        )
        return crearRespuesta(usuario)
    }

    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val email = request.email.trim().lowercase()

        val usuario = usuarioRepository.findByEmail(email)
            ?: throw CredencialesInvalidasException()

        if (!usuario.activo || !passwordEncoder.matches(request.password, usuario.password)) {
            throw CredencialesInvalidasException()
        }
        return crearRespuesta(usuario)
    }

    private fun crearRespuesta(usuario: Usuario) = AuthResponse(
        token = jwtService.generarToken(usuario),
        expiraEnSegundos = jwtService.expiracionSegundos,
        usuario = usuario.toResponse(),
    )
}
```

**El flujo del registro:**
1. **Normalizar el email** (`trim().lowercase()`), para que `Juan@Mail.com` y `juan@mail.com` sean el mismo.
2. **Regla de negocio:** el email tiene que ser único → `409`.
3. **Cifrar la contraseña** con BCrypt.
4. **Guardar.** `rol` y `activo` toman sus valores por defecto (`USER`, `true`).
5. **Devolver el token**: al registrarse, el usuario queda con la sesión iniciada.

**El flujo del login:**
1. Buscar por email. Si no existe → `401`.
2. Si está inactivo o la contraseña no coincide → `401`, **con la misma excepción**.
3. Devolver el token.

### 23.2 `UsuarioService`: el CRUD

**Archivo:** [`service/UsuarioService.kt`](src/main/kotlin/com/angel/kotlin/service/UsuarioService.kt)

```kotlin
@Service
class UsuarioService(private val usuarioRepository: UsuarioRepository) {

    @Transactional(readOnly = true)
    fun listar(): List<UsuarioResponse> = usuarioRepository.findAll().map { it.toResponse() }

    @Transactional(readOnly = true)
    fun obtener(id: Long): UsuarioResponse = buscarPorId(id).toResponse()

    @Transactional
    fun actualizar(id: Long, request: UsuarioUpdateRequest): UsuarioResponse {
        val usuario = buscarPorId(id)
        val nuevoEmail = request.email.trim().lowercase()

        if (nuevoEmail != usuario.email && usuarioRepository.existsByEmail(nuevoEmail)) {
            throw ConflictoException("El email ya está registrado")
        }
        usuario.nombre = request.nombre.trim()
        usuario.email = nuevoEmail
        return usuarioRepository.save(usuario).toResponse()
    }

    @Transactional
    fun eliminar(id: Long) {
        if (!usuarioRepository.existsById(id)) {
            throw RecursoNoEncontradoException("Usuario con id $id no encontrado")
        }
        usuarioRepository.deleteById(id)
    }

    private fun buscarPorId(id: Long): Usuario =
        usuarioRepository.findByIdOrNull(id)
            ?: throw RecursoNoEncontradoException("Usuario con id $id no encontrado")
}
```

### 23.3 `@Transactional`

| | Qué hace |
|---|---|
| `@Transactional` | Todas las operaciones del método son **una sola transacción**: si algo falla (una `RuntimeException`), **se deshace todo** (rollback) |
| `@Transactional(readOnly = true)` | Transacción solo de lectura, más eficiente |

**Dirty checking:** dentro de una transacción, si modificas una entidad (`usuario.nombre = ...`), JPA guarda el cambio automáticamente al terminar el método, aunque no llames a `save()`. Lo dejamos explícito para que se entienda mejor.

### 23.4 Conceptos de Kotlin en los services

| Código | Significado |
|---|---|
| `?: throw ...` | "Si es null, lanza la excepción". Después de esa línea Kotlin sabe que **no** es null |
| `.map { it.toResponse() }` | Transforma cada elemento. `it` es el elemento actual |
| `"Usuario con id $id"` | Interpolación: inserta el valor de `id` en el texto |
| `findByIdOrNull(id)` | Extensión de Spring Data para Kotlin: `Usuario?` en vez de `Optional` |

---

## 24. Controllers: los endpoints

### 24.1 `AuthController`

**Archivo:** [`controller/AuthController.kt`](src/main/kotlin/com/angel/kotlin/controller/AuthController.kt)

```kotlin
@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun registrar(@Valid @RequestBody request: RegisterRequest): AuthResponse =
        authService.registrar(request)

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse =
        authService.login(request)
}
```

### 24.2 `UsuarioController`

**Archivo:** [`controller/UsuarioController.kt`](src/main/kotlin/com/angel/kotlin/controller/UsuarioController.kt)

```kotlin
@RestController
@RequestMapping("/api/usuarios")
class UsuarioController(private val usuarioService: UsuarioService) {

    @GetMapping("/me")
    fun miPerfil(@AuthenticationPrincipal jwt: Jwt): UsuarioResponse =
        usuarioService.obtener(jwt.usuarioId())

    @GetMapping
    fun listar(): List<UsuarioResponse> = usuarioService.listar()

    @GetMapping("/{id}")
    fun obtener(@PathVariable id: Long, @AuthenticationPrincipal jwt: Jwt): UsuarioResponse {
        verificarDuenoOAdmin(id, jwt)
        return usuarioService.obtener(id)
    }

    @PutMapping("/{id}")
    fun actualizar(
        @PathVariable id: Long,
        @Valid @RequestBody request: UsuarioUpdateRequest,
        @AuthenticationPrincipal jwt: Jwt,
    ): UsuarioResponse {
        verificarDuenoOAdmin(id, jwt)
        return usuarioService.actualizar(id, request)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@PathVariable id: Long) = usuarioService.eliminar(id)

    private fun verificarDuenoOAdmin(id: Long, jwt: Jwt) {
        if (!jwt.esAdmin() && jwt.usuarioId() != id) {
            throw AccessDeniedException("No puedes acceder a otro usuario")
        }
    }
}
```

### 24.3 Las anotaciones

| Anotación | Para qué |
|---|---|
| `@RestController` | La clase atiende HTTP y lo que devuelve se convierte en JSON (con Jackson) |
| `@RequestMapping("/api/auth")` | Prefijo común de las rutas |
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` | Método HTTP y ruta |
| `@RequestBody` | El JSON del cuerpo se convierte en el DTO |
| `@Valid` | Ejecuta las validaciones del DTO. Si fallan → `MethodArgumentNotValidException` → 400 |
| `@PathVariable` | Toma un valor de la URL: `/api/usuarios/5` → `id = 5` |
| `@ResponseStatus(CREATED)` | Responde 201 en vez de 200 |
| `@ResponseStatus(NO_CONTENT)` | Responde 204 (sin cuerpo) |
| `@AuthenticationPrincipal jwt: Jwt` | Spring entrega el token validado del usuario que llama |

### 24.4 Decisiones de diseño

| Decisión | Por qué |
|---|---|
| El controller no tiene lógica | Solo valida, delega y responde. Las reglas están en el service |
| `/me` usa el **id** del token, no el email | Si el usuario cambia su email, el token sigue teniendo el email viejo. El id no cambia |
| `verificarDuenoOAdmin` | Un USER solo ve y edita **su propio** usuario. Sin esto, cualquiera con sesión podría editar a otros |
| `/me` antes que `/{id}` | Spring da prioridad a las rutas literales (`/me`) sobre las variables (`/{id}`) |

### 24.5 Tabla de endpoints

| Método | Ruta | Acceso | Cuerpo | Respuesta |
|---|---|---|---|---|
| POST | `/api/auth/register` | Público | `{nombre, email, password}` | 201 + `AuthResponse` |
| POST | `/api/auth/login` | Público | `{email, password}` | 200 + `AuthResponse` |
| GET | `/api/usuarios/me` | Con sesión | — | 200 + `UsuarioResponse` |
| GET | `/api/usuarios` | ADMIN | — | 200 + lista |
| GET | `/api/usuarios/{id}` | El mismo usuario o ADMIN | — | 200 + `UsuarioResponse` |
| PUT | `/api/usuarios/{id}` | El mismo usuario o ADMIN | `{nombre, email}` | 200 + `UsuarioResponse` |
| DELETE | `/api/usuarios/{id}` | ADMIN | — | 204 |

---

## 25. Datos iniciales: el admin

**Archivo:** [`config/AdminInicial.kt`](src/main/kotlin/com/angel/kotlin/config/AdminInicial.kt)

**El problema:** el registro siempre crea `USER`, por seguridad. Entonces, ¿cómo existe el primer ADMIN? Además, con `create-drop` la base se vacía en cada reinicio.

**La solución:** crear el admin automáticamente al arrancar, con los datos del `.env`.

```kotlin
@Component
class AdminInicial(
    private val usuarioRepository: UsuarioRepository,
    private val passwordEncoder: PasswordEncoder,
    @Value("\${app.admin.email}") private val adminEmail: String,
    @Value("\${app.admin.password}") private val adminPassword: String,
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun run(args: ApplicationArguments) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.info("Admin inicial no configurado (ADMIN_EMAIL / ADMIN_PASSWORD vacíos)")
            return
        }
        val email = adminEmail.trim().lowercase()
        if (usuarioRepository.existsByEmail(email)) return

        usuarioRepository.save(
            Usuario(
                nombre = "Administrador",
                email = email,
                password = requireNotNull(passwordEncoder.encode(adminPassword)),
                rol = Rol.ADMIN,
            )
        )
        log.info("Admin inicial creado: {}", email)
    }
}
```

**Configuración:**
```properties
# .env
ADMIN_EMAIL=admin@ejemplo.com
ADMIN_PASSWORD=una_clave_segura

# application.properties
app.admin.email=${ADMIN_EMAIL:}
app.admin.password=${ADMIN_PASSWORD:}
```

| Elemento | Qué hace |
|---|---|
| `@Component` | Spring crea la clase al arrancar |
| `ApplicationRunner` | Interfaz cuyo `run()` Spring ejecuta **una vez**, cuando la app ya arrancó |
| `override` | Implementa el método que exige la interfaz |
| `@Value("\${...}")` | Inyecta una propiedad. **En Kotlin el `$` se escapa con `\`**, porque si no Kotlin intenta interpolar el texto |
| `${ADMIN_EMAIL:}` | Si la variable no existe, queda vacía y la app arranca igual, sin crear el admin |

> ⚠️ **Error común:** usar `@Value("\${app.admin.email}")` sin definir la propiedad en `application.properties`. La app **no arranca**: *"Could not resolve placeholder"*.
>
> 💡 **No hace falta tocar la clase `main`:** `AdminInicial` está dentro de `com.angel.kotlin.config`, así que Spring la encuentra sola.

---

# Parte 7: Probar y mantener

## 26. Probar la API

### 26.1 Arrancar

```powershell
.\gradlew.bat bootRun
```

Espera a ver `Started KotlinApplication`. La API queda en `http://localhost:8080`. Se detiene con `Ctrl+C`.

> 💡 En VS Code, el botón ▶ / F5 dice *"No main class is found"*, porque la extensión de Java no entiende Kotlin. Usa `bootRun`.

### 26.2 Postman paso a paso

**1. Registro:** `POST http://localhost:8080/api/auth/register` · *Body → raw → JSON*
```json
{ "nombre": "Juan Pérez", "email": "juan@test.com", "password": "clave12345" }
```

**2. Login:** `POST http://localhost:8080/api/auth/login`
```json
{ "email": "juan@test.com", "password": "clave12345" }
```

**3. Guardar el token automáticamente.** En *Scripts → Post-response* del registro y del login (las peticiones deben estar dentro de una colección):
```javascript
if (pm.response.code === 200 || pm.response.code === 201) {
    pm.collectionVariables.set("token", pm.response.json().token);
}
```

**4. Peticiones protegidas.** En *Authorization → Bearer Token* escribe `{{token}}`:
```
GET http://localhost:8080/api/usuarios/me
```

**5. Como admin.** Haz login con el `ADMIN_EMAIL` y el `ADMIN_PASSWORD` de tu `.env`.

### 26.3 Lista de pruebas

| # | Prueba | Esperado |
|---|---|---|
| 1 | Registro válido | 201 + token |
| 2 | Registro con un email repetido (incluso con otras mayúsculas) | 409 |
| 3 | Registro con datos inválidos | 400 + `errores` por campo |
| 4 | Registro sin el campo `email` | 400 |
| 5 | Login con una contraseña incorrecta | 401 |
| 6 | `GET /me` sin token | 401 |
| 7 | `GET /me` con un token falso | 401 |
| 8 | `GET /me` con token | 200 |
| 9 | Listar siendo USER | 403 |
| 10 | Ver o editar a otro usuario siendo USER | 403 |
| 11 | Editarme a mí mismo | 200 |
| 12 | Borrar siendo USER | 403 |
| 13 | Listar siendo ADMIN | 200 |
| 14 | Borrar siendo ADMIN | 204 |
| 15 | Ver un usuario borrado | 404 |

> 📝 **Ejercicio:** pega tu token en [jwt.io](https://jwt.io) y mira su contenido. Después cambia una letra del token y prueba `/me`: tiene que dar 401.

---

## 27. Solución de problemas

| Síntoma | Causa | Solución |
|---|---|---|
| El IDE marca errores, pero Gradle compila | Errores "fantasma" de la extensión de Kotlin (versión temprana) | Guardar (`Ctrl+K S`), después `Ctrl+Shift+P` → *Developer: Reload Window* |
| Errores en bucle: *"server crashed 5 times"* | Dos extensiones de Kotlin instaladas | Desinstalar `fwcd.kotlin` y dejar solo `JetBrains.kotlin-server` |
| Imports en rojo justo después de agregar una dependencia | La extensión todavía está reimportando Gradle | Esperar (Output → *Kotlin by JetBrains — Build*) |
| `Incremental compilation failed: Storage version updated` | Caché de compilación dañada | `.\gradlew.bat clean build` |
| `Compilation in Kotlin daemon has failed` o errores sin sentido | Varios daemons de Kotlin a la vez | `.\gradlew.bat --stop` y volver a compilar |
| `No main class is found` | La extensión de Java no entiende Kotlin | `.\gradlew.bat bootRun` |
| `Could not resolve placeholder 'app.x'` | Falta la propiedad en `application.properties` o en `.env` | Agregarla, o darle un valor por defecto `${X:}` |
| `'app.x' is an unknown property` (advertencia) | La extensión de Spring no conoce las propiedades propias | No es un error, funciona igual |
| `UnknownHostException` | Host mal escrito o base apagada | Revisar el `.env` y el estado del servicio |
| Las validaciones no funcionan | Falta `@field:` | `@field:NotBlank`, etc. |
| `Unresolved reference 'X'` | La clase no existe, o tiene el nombre mal escrito | Revisar el nombre exacto (ej: `CredencialesIvalidas` vs `CredencialesInvalidas`) |
| `None of the following candidates is applicable` | Llamas a una función que no existe o con otros parámetros | Revisar que esté declarada. **Corregir siempre el primer error** |
| Todo da 401 | Sin token o token vencido | Login de nuevo y enviar `Authorization: Bearer <token>` |
| Siempre 403 siendo admin | El token es de antes de cambiar el rol | Login de nuevo |

> 💡 **¿El error es real o del IDE?** `.\gradlew.bat compileKotlin`. Si dice `BUILD SUCCESSFUL`, tu código está bien.

---

## 28. Próximos pasos

- [ ] **Flyway:** migraciones SQL versionadas en vez de `ddl-auto`.
- [ ] **Perfiles** `dev` / `prod`: `application-dev.properties` y `application-prod.properties`.
- [ ] **Tests automáticos:** unitarios del service y de integración de los endpoints.
- [ ] **Swagger / OpenAPI:** documentación interactiva de la API.
- [ ] **CORS:** permitir que el front (React, Expo) llame a la API.
- [ ] **Cambio de contraseña** (pidiendo la actual) y **refresh token**.
- [ ] **Paginación** en `GET /api/usuarios`.
- [ ] **Nuevas entidades:** repetir las secciones 8 a 10 y 23 a 24 para cada una.

> 📝 **Ejercicio final:** agrega la entidad `Cultivo` (nombre, tipo, fecha de siembra) que pertenezca a un `Usuario` (`@ManyToOne`), con su CRUD completo. Cada usuario solo debe ver y editar sus propios cultivos.

---

## Anexo: Kotlin para este proyecto

| Kotlin | Significado | Ejemplo |
|---|---|---|
| `val` / `var` | Inmutable / mutable | `val email: String` |
| `Tipo?` | Puede ser null | `var id: Long? = null` |
| `?:` (Elvis) | "Si es null, usa esto" | `message ?: "Error"` |
| `?: throw` | "Si es null, lanza" | `findByEmail(e) ?: throw ...` |
| `as?` | Conversión segura (null si no se puede) | `claims["id"] as? Number` |
| `requireNotNull(x)` | Garantiza que no es null, o lanza un error | `requireNotNull(usuario.id)` |
| `error("msg")` | Lanza `IllegalStateException` | `?: error("Falta el id")` |
| `data class` | Clase de datos (`equals`, `toString`, `copy`) | DTOs |
| `class X : Y()` | Herencia | `: RuntimeException(message)` |
| `fun X.metodo()` | Función de extensión | `fun Usuario.toResponse()` |
| `fun f() = expr` | Función de una sola expresión | `fun listar() = repo.findAll()` |
| `"Hola $nombre"` / `"${a.b}"` | Interpolación de texto | `"Usuario con id $id"` |
| `"\${prop}"` | `$` literal (sin interpolar) | `@Value("\${app.admin.email}")` |
| `a to b` | Crea un par | `"email" to "inválido"` |
| `lista.map { it... }` | Transformar cada elemento (`it` = el elemento) | `.map { it.toResponse() }` |
| `.apply { }` | Configurar un objeto recién creado | `Converter().apply { ... }` |
| `X::class` | Referencia a una clase | `@ExceptionHandler(X::class)` |
| Parámetros con nombre | Pasar argumentos por nombre | `Usuario(nombre = "Ana", email = ...)` |
| Valores por defecto | El parámetro es opcional | `rol: Rol = Rol.USER` |
| `override` | Implementar un método de una interfaz o padre | `override fun run(...)` |
| `get() = ...` | Propiedad calculada | `val exp: Long get() = props.exp` |
