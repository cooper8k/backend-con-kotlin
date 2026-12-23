# Curso práctico: Backend con Kotlin + Spring Boot

Guía paso a paso para construir una API REST con **registro, inicio de sesión (JWT) y CRUD de usuarios**, usando Kotlin, Spring Boot 4 y PostgreSQL.

Cada lección explica **qué** se construye, **por qué** y **cómo**, e incluye los errores comunes y un ejercicio. El código completo y comentado está en `src/main/kotlin/com/angel/kotlin/`.

---

## Índice

0. [Antes de programar](#lección-0--antes-de-programar)
1. [Preparar el proyecto](#lección-1--preparar-el-proyecto)
2. [Conectar la base de datos](#lección-2--conectar-la-base-de-datos)
3. [Arquitectura por capas](#lección-3--arquitectura-por-capas)
4. [Model: la entidad](#lección-4--model-la-entidad)
5. [Repository: acceso a datos](#lección-5--repository-acceso-a-datos)
6. [DTOs: lo que entra y sale de la API](#lección-6--dtos-lo-que-entra-y-sale-de-la-api)
7. [Manejo global de errores](#lección-7--manejo-global-de-errores)
8. [Seguridad: BCrypt y JWT](#lección-8--seguridad-bcrypt-y-jwt)
9. [Services: la lógica de negocio](#lección-9--services-la-lógica-de-negocio)
10. [Controllers: los endpoints](#lección-10--controllers-los-endpoints)
11. [Datos iniciales: el admin](#lección-11--datos-iniciales-el-admin)
12. [Probar la API](#lección-12--probar-la-api)
13. [Solución de problemas](#lección-13--solución-de-problemas)
14. [Próximos pasos](#lección-14--próximos-pasos)

---

## Requisitos

| Herramienta | Versión usada |
|---|---|
| JDK | 21 o superior (probado con 25) |
| Kotlin | 2.4 (lo trae Gradle) |
| Spring Boot | 4.2 |
| Base de datos | PostgreSQL (en este proyecto: Aiven, en la nube) |
| Editor | VS Code + extensión **Kotlin by JetBrains**, o IntelliJ IDEA |
| Cliente HTTP | Postman, Insomnia o REST Client |

---

## Lección 0 — Antes de programar

**Objetivo:** saber qué vas a construir antes de escribir una línea.

El error más común es abrir el editor y empezar a crear clases. Primero responde, aunque sea en papel:

1. **¿Qué hace el sistema?** En una o dos frases.
   *Ejemplo: "Una API donde los usuarios se registran, inician sesión y gestionan su perfil; un admin gestiona a todos."*
2. **¿Qué entidades hay y cómo se relacionan?**
   *Ejemplo: `Usuario` (por ahora es la única).*
3. **¿Qué endpoints necesitas?** Una tabla de método, ruta, quién y qué.
4. **¿Qué roles existen y qué puede hacer cada uno?**
   *Ejemplo: `USER` gestiona su propio perfil; `ADMIN` gestiona a todos.*

> 📝 **Ejercicio:** escribe la tabla de endpoints de este proyecto antes de ver la [Lección 10](#lección-10--controllers-los-endpoints). Después compárala.

---

## Lección 1 — Preparar el proyecto

**Objetivo:** tener un proyecto que compila, con las dependencias correctas.

### 1.1 Crear el proyecto

En [start.spring.io](https://start.spring.io) elige:
- **Project:** Gradle (Kotlin DSL) · **Language:** Kotlin
- **Dependencias:** Spring Web, Spring Data JPA, Validation, Spring Security, el driver de tu base (PostgreSQL Driver) y DevTools.

### 1.2 Dependencias clave en `build.gradle.kts`

```kotlin
implementation("org.springframework.boot:spring-boot-starter-webmvc")        // API REST
implementation("org.springframework.boot:spring-boot-starter-data-jpa")      // base de datos con JPA/Hibernate
implementation("org.springframework.boot:spring-boot-starter-validation")    // @NotBlank, @Email...
implementation("org.springframework.boot:spring-boot-starter-security")      // seguridad
implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server") // JWT
runtimeOnly("org.postgresql:postgresql")                                     // driver de PostgreSQL
```

### 1.3 Plugin `allOpen` para JPA

Kotlin hace las clases `final` por defecto, y Hibernate necesita poder extender las entidades. Por eso se agrega:

```kotlin
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}
```

### 1.4 Control de versiones

Ejecuta `git init` **desde el primer minuto** y revisa que `.gitignore` incluya `.env`. Haz un commit por cada lección terminada.

---

## Lección 2 — Conectar la base de datos

**Objetivo:** que la app se conecte a la base sin poner contraseñas en el código.

### 2.1 Secretos en `.env`

Las credenciales **nunca** van en el código ni en git. Se guardan en un archivo `.env` en la raíz del proyecto, que está en `.gitignore`:

```properties
DB_HOST=tu-host
DB_PORT=5432
DB_NAME=tu_base
DB_USER=tu_usuario
DB_PASSWORD=tu_contraseña
```

Además se sube un `.env.example` **sin valores**, para que otros sepan qué variables necesitan.

### 2.2 Leer el `.env` desde Spring

Spring Boot no lee `.env` por sí solo. En `application.properties`:

```properties
spring.config.import=optional:file:.env[.properties]

spring.datasource.url=jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}?sslmode=require
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASSWORD}
```

- `${VARIABLE}` se reemplaza por el valor de la variable.
- `${VARIABLE:valor}` usa `valor` si la variable no existe.

### 2.3 ¿Quién crea las tablas?

```properties
spring.jpa.hibernate.ddl-auto=create-drop
```

| Valor | Qué hace | Cuándo usarlo |
|---|---|---|
| `create-drop` | Crea las tablas al arrancar y las **borra al apagar** | Aprender o experimentar |
| `update` | Crea o modifica tablas sin borrar datos | Desarrollo |
| `validate` / `none` | No toca nada | Producción (con Flyway) |

### 2.4 Verificar

```powershell
.\gradlew.bat test
```

Si dice `BUILD SUCCESSFUL`, la app arrancó y se conectó a la base.

> ⚠️ **Error común:** `UnknownHostException`. El host está mal escrito o el servicio de la base está apagado.

---

## Lección 3 — Arquitectura por capas

**Objetivo:** entender cómo se organiza el código y por qué.

```
com.angel.kotlin
├── KotlinApplication.kt   → punto de entrada (main)
├── config/       → configuración general y datos iniciales
├── controller/   → endpoints REST
├── dto/          → objetos de entrada/salida de la API
├── exception/    → excepciones propias + manejador global
├── model/        → entidades JPA (tablas)
├── repository/   → acceso a la base de datos
├── security/     → BCrypt, JWT y reglas de acceso
└── service/      → lógica de negocio
```

### El recorrido de una petición

```
Cliente ──► Controller ──► Service ──► Repository ──► Base de datos
            (recibe y       (reglas de   (consultas)
             valida DTO)     negocio)
Cliente ◄── Controller ◄── Service  (convierte la entidad en DTO de respuesta)
```

**Regla de oro:** cada capa solo habla con la siguiente. El controller **no** usa el repository directamente, y el repository **no** tiene lógica.

### Orden de construcción

Se construye **desde la base de datos hacia afuera**, porque cada capa usa la anterior:

`model → repository → dto → exception → security → service → controller`

> 💡 `@SpringBootApplication` escanea automáticamente todos los subpaquetes de `com.angel.kotlin`. No hace falta registrar nada en la clase `main`.

---

## Lección 4 — Model: la entidad

**Archivos:** [`model/Usuario.kt`](src/main/kotlin/com/angel/kotlin/model/Usuario.kt), [`model/Rol.kt`](src/main/kotlin/com/angel/kotlin/model/Rol.kt)

Una **entidad** es una clase que representa una tabla: cada objeto es una fila.

```kotlin
@Entity
@Table(name = "usuarios")
class Usuario(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(nullable = false, unique = true, length = 150)
    var email: String,

    @Enumerated(EnumType.STRING)
    var rol: Rol = Rol.USER,
    // ...
)
```

| Anotación | Para qué |
|---|---|
| `@Entity` | La clase es una tabla |
| `@Table(name = ...)` | Nombre de la tabla |
| `@Id` + `@GeneratedValue(IDENTITY)` | Clave primaria autogenerada |
| `@Column(nullable, unique, length)` | Restricciones de la columna |
| `@Enumerated(EnumType.STRING)` | Guarda el enum como texto (`"ADMIN"`), no como número |
| `@CreationTimestamp` / `@UpdateTimestamp` | Fechas que Hibernate llena solo |

### Conceptos de Kotlin

- **`Long?`**: el `?` indica que puede ser `null`. El id es null hasta que se guarda.
- **Valores por defecto** (`= Rol.USER`): si no se pasa el valor al crear el objeto, toma ese.
- **`class` y no `data class`**: el `equals`/`hashCode` automático de `data class` causa problemas con Hibernate.

> ⚠️ **Error común:** no usar `EnumType.STRING`. Si guardas el enum como número y después cambias el orden del enum, los datos quedan mal.

---

## Lección 5 — Repository: acceso a datos

**Archivo:** [`repository/UsuarioRepository.kt`](src/main/kotlin/com/angel/kotlin/repository/UsuarioRepository.kt)

```kotlin
interface UsuarioRepository : JpaRepository<Usuario, Long> {
    fun findByEmail(email: String): Usuario?
    fun existsByEmail(email: String): Boolean
}
```

- Es una **interfaz**: Spring genera la implementación al arrancar.
- `JpaRepository<Entidad, TipoDelId>` trae gratis `save`, `findById`, `findAll`, `deleteById`, `existsById`, `count`, etc.
- **Consultas por nombre de método:** Spring lee el nombre y arma el SQL.
  - `findByEmail` → `SELECT ... WHERE email = ?`
  - `existsByEmail` → `SELECT 1 ... WHERE email = ? LIMIT 1`
  - `findByNombreContaining` → `WHERE nombre LIKE %?%`
- **`Usuario?`** devuelve `null` si no existe. Es más cómodo en Kotlin que `Optional`.
- En Kotlin usa **`findByIdOrNull(id)`** en lugar de `findById(id)`.

> 📝 **Ejercicio:** agrega un método que liste solo los usuarios activos (pista: `findBy` + `Activo` + `True`).

---

## Lección 6 — DTOs: lo que entra y sale de la API

**Archivos:** [`dto/AuthDtos.kt`](src/main/kotlin/com/angel/kotlin/dto/AuthDtos.kt), [`dto/UsuarioDtos.kt`](src/main/kotlin/com/angel/kotlin/dto/UsuarioDtos.kt)

**¿Por qué no devolver la entidad directamente?**
- **Seguridad:** la respuesta nunca debe incluir la `password`, y el cliente no debe poder enviar `rol` o `id`.
- **Validación:** las reglas de entrada se definen en el DTO.
- **Independencia:** puedes cambiar la tabla sin romper la API.

```kotlin
data class RegisterRequest(
    @field:NotBlank(message = "El email es obligatorio")
    @field:Email(message = "El email no es válido")
    val email: String,
    // ...
)
```

### ¿Qué significa `@field:`?

Una propiedad de Kotlin declarada en el constructor genera tres cosas: un **parámetro**, un **campo** y un **getter**. `@field:` indica que la anotación va en el **campo**, que es donde la busca el validador.

> ⚠️ **Error común (muy típico en Kotlin):** escribir `@NotBlank` sin `@field:`. Compila y funciona, pero **la validación se ignora sin avisar**.

### Validaciones más usadas

| Anotación | Rechaza |
|---|---|
| `@NotNull` | `null` |
| `@NotEmpty` | `null`, `""` |
| `@NotBlank` | `null`, `""`, `"   "` (la mejor para textos) |
| `@Email` | Textos sin formato de email |
| `@Size(min, max)` | Largo fuera de rango |

### Convertir la entidad en DTO: funciones de extensión

```kotlin
fun Usuario.toResponse() = UsuarioResponse(
    id = requireNotNull(id),
    nombre = nombre,
    email = email,
    // sin password
)
```

Una **función de extensión** "agrega" un método a una clase sin modificarla, y después se usa como `usuario.toResponse()`. Reemplaza librerías como MapStruct.

---

## Lección 7 — Manejo global de errores

**Archivos:** [`exception/`](src/main/kotlin/com/angel/kotlin/exception/)

**Objetivo:** que todos los errores tengan el código HTTP correcto y el **mismo formato JSON**.

### 7.1 Excepciones propias

```kotlin
class RecursoNoEncontradoException(message: String) : RuntimeException(message) // 404
class ConflictoException(message: String) : RuntimeException(message)           // 409
class CredencialesInvalidasException(
    message: String = "Email o contraseña incorrectos",
) : RuntimeException(message)                                                    // 401
```

Heredan de `RuntimeException` porque `@Transactional` solo hace rollback automático con ese tipo de excepción.

### 7.2 Formato único

```json
{
  "timestamp": "2026-12-18T02:40:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Hay campos con errores",
  "path": "/api/auth/register",
  "errores": { "email": "El email no es válido" }
}
```

### 7.3 `@RestControllerAdvice`

Una clase que atrapa las excepciones de **toda** la app y las convierte en respuestas:

```kotlin
@RestControllerAdvice
class GlobalExceptionHandler {
    @ExceptionHandler(RecursoNoEncontradoException::class)
    fun handleNoEncontrado(ex: RecursoNoEncontradoException, request: HttpServletRequest) =
        build(HttpStatus.NOT_FOUND, ex.message, request)
    // ...
}
```

| Excepción | Código | Cuándo |
|---|---|---|
| `MethodArgumentNotValidException` | 400 | Falla un `@Valid` |
| `HttpMessageNotReadableException` | 400 | JSON mal formado o le falta un campo obligatorio |
| `CredencialesInvalidasException` / `AuthenticationException` | 401 | No autenticado |
| `AccessDeniedException` | 403 | Autenticado, pero sin permiso |
| `RecursoNoEncontradoException` | 404 | No existe |
| `ConflictoException` | 409 | Duplicado |
| `Exception` | 500 | Cualquier otro error (se registra en el log) |

> 💡 Spring elige siempre el handler **más específico**. El de `Exception` solo atrapa lo que ningún otro atiende.
>
> 🔒 Nunca devuelvas al cliente el detalle de un error 500, como el stacktrace o un SQL. Regístralo en el log y responde con un mensaje genérico.

---

## Lección 8 — Seguridad: BCrypt y JWT

**Archivos:** [`security/`](src/main/kotlin/com/angel/kotlin/security/)

### 8.1 Contraseñas con BCrypt

- **Nunca** se guarda la contraseña en texto plano.
- `passwordEncoder.encode("clave")` genera un hash como `$2a$10$N9qo8...`.
- `passwordEncoder.matches("clave", hash)` lo verifica en el login.
- BCrypt **no se puede descifrar**: solo se compara.
- Solo usa los primeros 72 bytes, por eso la validación pone `max = 72`.

### 8.2 ¿Cómo funciona JWT?

```
1. POST /api/auth/login {email, password} ──► el servidor verifica y devuelve un TOKEN firmado
2. El cliente guarda el token
3. En cada petición envía:  Authorization: Bearer <token>
4. Spring verifica la firma y la expiración ──► si es válido, deja pasar
```

- El servidor **no guarda sesiones** (*stateless*): todo va dentro del token.
- El token está **firmado, no cifrado**. Cualquiera puede leer su contenido (por ejemplo en jwt.io), así que **nunca pongas datos sensibles en él**.
- Dentro del token guardamos: `sub` (email), `id`, `rol`, `iat` (creado) y `exp` (vence).

### 8.3 La clave secreta

Se firma con HS256, que exige una clave de **al menos 32 bytes**. Va en el `.env`:

```properties
JWT_SECRET=una_clave_aleatoria_larga
JWT_EXPIRACION_SEGUNDOS=3600
```

Para generar una clave segura en PowerShell:

```powershell
$b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

Las propiedades se leen con `@ConfigurationProperties(prefix = "app.jwt")` en [`JwtProperties.kt`](src/main/kotlin/com/angel/kotlin/security/JwtProperties.kt).

### 8.4 `SecurityConfig`: las reglas de acceso

```kotlin
http {
    csrf { disable() }                                        // no aplica con JWT en header
    sessionManagement { sessionCreationPolicy = STATELESS }   // sin sesiones
    authorizeHttpRequests {
        authorize("/api/auth/**", permitAll)                  // registro y login: públicos
        authorize("/error", permitAll)
        authorize(HttpMethod.DELETE, "/api/usuarios/**", hasRole("ADMIN"))
        authorize(HttpMethod.GET, "/api/usuarios", hasRole("ADMIN"))
        authorize(anyRequest, authenticated)                  // todo lo demás: con token
    }
    oauth2ResourceServer { jwt { } }                          // valida el token en cada petición
}
```

> ⚠️ **El orden de las reglas importa:** gana la primera que coincide. `anyRequest` siempre va al final.

**401 o 403:**
- **401 Unauthorized:** *"no sé quién eres"*. No hay token, o es inválido o está vencido.
- **403 Forbidden:** *"sé quién eres, pero no tienes permiso"*.

Para que los 401/403 de seguridad tengan el mismo formato JSON, `SecurityConfig` los redirige al `GlobalExceptionHandler` con el `HandlerExceptionResolver`.

---

## Lección 9 — Services: la lógica de negocio

**Archivos:** [`service/AuthService.kt`](src/main/kotlin/com/angel/kotlin/service/AuthService.kt), [`service/UsuarioService.kt`](src/main/kotlin/com/angel/kotlin/service/UsuarioService.kt)

El service contiene **las reglas del negocio**. Ejemplo, el registro:

```kotlin
@Transactional
fun registrar(request: RegisterRequest): AuthResponse {
    val email = request.email.trim().lowercase()               // 1. normalizar
    if (usuarioRepository.existsByEmail(email))                // 2. regla: email único
        throw ConflictoException("El email ya está registrado")
    val usuario = usuarioRepository.save(Usuario(               // 3. guardar con la contraseña cifrada
        nombre = request.nombre.trim(),
        email = email,
        password = requireNotNull(passwordEncoder.encode(request.password)),
    ))
    return crearRespuesta(usuario)                             // 4. token + DTO
}
```

### Conceptos

| Concepto | Qué hace |
|---|---|
| `@Service` | Spring crea la instancia y la inyecta donde se necesite |
| Inyección por constructor | `class AuthService(private val repo: UsuarioRepository)`: Spring pasa las dependencias |
| `@Transactional` | Todo o nada: si algo falla, se deshace |
| `@Transactional(readOnly = true)` | Para métodos que solo leen |
| `?: throw ...` | "Si es null, lanza la excepción" |
| `.map { it.toResponse() }` | Transforma cada elemento de una lista |

> 🔒 **En el login**, usa **el mismo error** si el email no existe y si la contraseña está mal. Si no, un atacante puede averiguar qué emails están registrados.
>
> 💡 **Normaliza el email** (`trim().lowercase()`) para que `Juan@Mail.com` y `juan@mail.com` sean el mismo usuario.

---

## Lección 10 — Controllers: los endpoints

**Archivos:** [`controller/`](src/main/kotlin/com/angel/kotlin/controller/)

El controller **solo** recibe, valida, delega al service y responde. No contiene lógica.

```kotlin
@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun registrar(@Valid @RequestBody request: RegisterRequest): AuthResponse =
        authService.registrar(request)
}
```

| Anotación | Para qué |
|---|---|
| `@RestController` | La clase atiende HTTP y responde JSON |
| `@RequestMapping("/ruta")` | Prefijo común de las rutas |
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` | Método HTTP + ruta |
| `@RequestBody` | El JSON del cuerpo se convierte en el DTO |
| `@Valid` | Ejecuta las validaciones del DTO |
| `@PathVariable` | Toma un valor de la URL (`/{id}`) |
| `@ResponseStatus` | Código de respuesta (201, 204...) |
| `@AuthenticationPrincipal jwt: Jwt` | El token del usuario que hace la petición |

### Endpoints de este proyecto

| Método | Ruta | Acceso | Respuesta |
|---|---|---|---|
| POST | `/api/auth/register` | Público | 201 + token |
| POST | `/api/auth/login` | Público | 200 + token |
| GET | `/api/usuarios/me` | Con sesión | 200, mi perfil |
| GET | `/api/usuarios` | ADMIN | 200, lista |
| GET | `/api/usuarios/{id}` | El mismo usuario o ADMIN | 200 |
| PUT | `/api/usuarios/{id}` | El mismo usuario o ADMIN | 200 |
| DELETE | `/api/usuarios/{id}` | ADMIN | 204 |

La regla "el mismo usuario o ADMIN" se revisa en el controller comparando `id` con el claim `id` del token (ver [`JwtExtensions.kt`](src/main/kotlin/com/angel/kotlin/service/JwtExtensions.kt)).

---

## Lección 11 — Datos iniciales: el admin

**Archivo:** [`config/AdminInicial.kt`](src/main/kotlin/com/angel/kotlin/config/AdminInicial.kt)

**Problema:** el registro siempre crea `USER`, así que nadie podría ser `ADMIN`.

**Solución:** un `ApplicationRunner`, que Spring ejecuta una vez al arrancar, crea el admin si no existe:

```properties
# .env
ADMIN_EMAIL=admin@ejemplo.com
ADMIN_PASSWORD=una_clave_segura

# application.properties
app.admin.email=${ADMIN_EMAIL:}
app.admin.password=${ADMIN_PASSWORD:}
```

> ⚠️ **En Kotlin, `@Value` necesita escapar el `$`:** `@Value("\${app.admin.email}")`. Sin la barra, Kotlin intenta interpolar el texto como una variable.

---

## Lección 12 — Probar la API

### 12.1 Arrancar

```powershell
.\gradlew.bat bootRun
```

La API queda en `http://localhost:8080`. Se detiene con `Ctrl+C`.

### 12.2 Probar en Postman

**Registro:** `POST http://localhost:8080/api/auth/register` · Body → raw → JSON

```json
{ "nombre": "Juan Pérez", "email": "juan@test.com", "password": "clave12345" }
```

**Login:** `POST http://localhost:8080/api/auth/login`

```json
{ "email": "juan@test.com", "password": "clave12345" }
```

**Guardar el token automáticamente:** en *Scripts → Post-response* del registro y del login:

```javascript
if (pm.response.code === 200 || pm.response.code === 201) {
    pm.collectionVariables.set("token", pm.response.json().token);
}
```

**Peticiones protegidas:** en *Authorization → Bearer Token* escribe `{{token}}`.

### 12.3 Lista de pruebas

| Prueba | Esperado |
|---|---|
| Registro válido | 201 |
| Registro con un email repetido | 409 |
| Registro con datos inválidos | 400 con `errores` |
| Login con contraseña incorrecta | 401 |
| `GET /me` sin token | 401 |
| `GET /me` con token | 200 |
| Listar siendo USER | 403 |
| Ver o editar a otro usuario siendo USER | 403 |
| Listar o borrar siendo ADMIN | 200 / 204 |
| Ver un usuario borrado | 404 |

---

## Lección 13 — Solución de problemas

| Síntoma | Causa | Solución |
|---|---|---|
| El IDE marca errores, pero Gradle compila | Errores "fantasma" de la extensión de Kotlin (versión temprana) | Guardar, después `Ctrl+Shift+P` → *Developer: Reload Window*. Gradle es la referencia real |
| `Incremental compilation failed: Storage version updated` | Caché de compilación dañada | `.\gradlew.bat clean build` |
| `Compilation in Kotlin daemon has failed` / errores raros | Varios daemons de Kotlin a la vez | `.\gradlew.bat --stop` y compilar de nuevo |
| `No main class is found` en VS Code | La extensión de Java no entiende Kotlin | Ejecutar con `.\gradlew.bat bootRun` |
| `Could not resolve placeholder 'app.x'` | Falta la propiedad en `application.properties` o en `.env` | Agregarla, o darle un valor por defecto `${X:}` |
| `UnknownHostException` al conectar | Host mal escrito o la base está apagada | Revisar el `.env` y el estado del servicio |
| Las validaciones no funcionan | Falta `@field:` | `@field:NotBlank`, etc. |
| `None of the following candidates is applicable` | Llamas a una función que no existe (o con otros parámetros) | Revisa que la función esté declarada. Corrige **el primer** error de la lista |
| Todas las peticiones dan 401 | Falta el token, o expiró | Hacer login de nuevo y enviar `Authorization: Bearer <token>` |

> 💡 **Para verificar si un error es real:** `.\gradlew.bat compileKotlin`. Si dice `BUILD SUCCESSFUL`, tu código está bien.

---

## Lección 14 — Próximos pasos

Lo que le falta a este proyecto para estar listo para producción:

- [ ] **git**: control de versiones y un commit por funcionalidad.
- [ ] **Flyway**: migraciones SQL versionadas en vez de `ddl-auto`.
- [ ] **Perfiles** `dev` / `prod`: configuración distinta por entorno.
- [ ] **Tests automáticos**: unitarios del service y de integración de los endpoints.
- [ ] **Swagger / OpenAPI**: documentación interactiva de la API.
- [ ] **CORS**: permitir que el front (React, Expo) llame a la API.
- [ ] **Cambio de contraseña** y **refresh token**.
- [ ] **Paginación** en `GET /api/usuarios`.
- [ ] **Nuevas entidades**: repetir las lecciones 4 a 10 para cada una.

> 📝 **Ejercicio final:** agrega la entidad `Cultivo` (nombre, tipo, fecha de siembra) que pertenezca a un `Usuario`, con su CRUD completo. Cada usuario solo debe ver sus propios cultivos.
