# Seguridad con Spring Security y JWT

La aplicación autentica a los usuarios mediante JWT y autoriza las operaciones según el rol y la propiedad de los recursos. La configuración, el filtro y las comprobaciones están en el paquete [security](src/main/java/es/uvigo/mei/facturaaas/security).

## Componentes

| Componente | Responsabilidad |
| --- | --- |
| [SecurityConfig](src/main/java/es/uvigo/mei/facturaaas/security/SecurityConfig.java) | Configura la cadena de filtros, las rutas públicas, CORS y la seguridad de los métodos. |
| [AuthController](src/main/java/es/uvigo/mei/facturaaas/controller/AuthController.java) | Recibe las credenciales y devuelve el token y los datos del usuario. |
| [CustomUserDetailsService](src/main/java/es/uvigo/mei/facturaaas/security/CustomUserDetailsService.java) | Busca usuarios activos y adapta su contraseña y su rol a Spring Security. |
| [JwtTokenProvider](src/main/java/es/uvigo/mei/facturaaas/security/JwtTokenProvider.java) | Genera y valida los tokens firmados. |
| [JwtAuthenticationFilter](src/main/java/es/uvigo/mei/facturaaas/security/JwtAuthenticationFilter.java) | Extrae el token de cada petición y establece la autenticación. |
| [ResourceSecurityService](src/main/java/es/uvigo/mei/facturaaas/security/ResourceSecurityService.java) | Comprueba si el usuario puede acceder a los recursos solicitados. |

El proyecto incorpora Spring Security mediante `spring-boot-starter-security` y utiliza la biblioteca JJWT para crear y verificar los tokens. Las dependencias se declaran en [pom.xml](pom.xml).

## Configuración

`SecurityConfig` declara una cadena `SecurityFilterChain` con política de sesión `STATELESS`. Cada petición protegida debe aportar su token, sin depender de una sesión HTTP para mantener la autenticación.

La configuración permite el acceso sin autenticar a `/`, `/health`, `/api/auth/**`, `/actuator/**` y `/h2-console/**`. La disponibilidad de cada ruta depende de los controladores y del perfil activo. Las demás peticiones requieren autenticación.

También desactiva CSRF, configura CORS a partir de `cors.allowed-origins` y permite marcos del mismo origen para la consola H2. `@EnableMethodSecurity` activa las comprobaciones `@PreAuthorize` de los controladores. El codificador configurado para las contraseñas es BCrypt.

Las propiedades JWT se leen de [application.properties](src/main/resources/application.properties):

| Propiedad | Uso |
| --- | --- |
| `jwt.secret` | Clave utilizada para firmar y verificar los tokens. |
| `jwt.expiration` | Tiempo de validez en milisegundos. |

El archivo contiene valores de ejemplo compartidos también con el perfil de producción. **No se debe utilizar la clave incluida en el proyecto en producción.** Es necesario sustituirla por una clave aleatoria de al menos 256 bits y mantenerla fuera del código. Por ejemplo, para un entorno local:

```bash
export JWT_SECRET=$(openssl rand -hex 32)
export JWT_EXPIRATION=86400000
```

La misma clave debe mantenerse entre reinicios y compartirse de forma segura entre las instancias que deban aceptar los mismos tokens. Al cambiarla dejan de validarse los tokens firmados con la clave anterior. En producción, el inicializador también necesita la propiedad `admin.password`, que puede proporcionarse mediante `ADMIN_PASSWORD`.

## Autenticación

### Inicio de sesión

1. El cliente envía `login` y `password` a `POST /api/auth/login`.
2. `AuthController` delega la autenticación en `AuthenticationManager`.
3. `CustomUserDetailsService` busca al usuario por su login, comprueba que esté activo y proporciona su contraseña codificada y su rol. Spring Security verifica la contraseña con BCrypt.
4. Si las credenciales son válidas, `JwtTokenProvider` genera un token firmado con el login como sujeto y con fechas de emisión y caducidad.
5. El controlador devuelve el token, el tipo `Bearer` y los datos del usuario, y actualiza la fecha de último acceso.

El token no contiene los roles. Estos se consultan de nuevo al cargar el usuario en cada petición autenticada.

### Filtro JWT

`JwtAuthenticationFilter` extiende `OncePerRequestFilter` y se inserta antes de `UsernamePasswordAuthenticationFilter`.

1. Busca la cabecera `Authorization` con el prefijo `Bearer` seguido del token.
2. `JwtTokenProvider` verifica la firma y la validez temporal y extrae el login del sujeto.
3. `CustomUserDetailsService` vuelve a cargar el usuario activo y sus permisos.
4. El filtro construye un `UsernamePasswordAuthenticationToken` y lo guarda en `SecurityContextHolder`.
5. La petición continúa por la cadena de filtros y Spring Security aplica las reglas correspondientes.

Si no hay token válido o no se puede cargar al usuario, el filtro no establece una autenticación a partir del token y la cadena continúa. Una ruta protegida no puede accederse como usuario autenticado en esas condiciones. Los errores al establecer la autenticación se registran en el filtro.

## Autorización por rol y propiedad

La autenticación identifica al usuario. La autorización decide si puede ejecutar una operación concreta. Los controladores usan `@PreAuthorize` para aplicar estas reglas antes de invocar el método.

`CustomUserDetailsService` transforma el rol de la entidad en una autoridad con prefijo `ROLE_`. Por ejemplo, los métodos de [UsuarioController](src/main/java/es/uvigo/mei/facturaaas/controller/UsuarioController.java) requieren el rol `ADMINISTRADOR`. En [TipoIVAController](src/main/java/es/uvigo/mei/facturaaas/controller/TipoIVAController.java), la consulta de tipos activos admite `ADMINISTRADOR` o `USUARIO`, mientras que las demás operaciones requieren `ADMINISTRADOR`.

Los controladores de clientes, facturas, formas de pago y pagos usan el componente `resourceSecurity` en las expresiones de seguridad. Las anotaciones de método prevalecen sobre la anotación de clase, por lo que debe revisarse la expresión del método concreto.

| Método de `ResourceSecurityService` | Comprobación para un usuario no administrador |
| --- | --- |
| `canAccess` | Compara el identificador de usuario solicitado con el del usuario autenticado. |
| `canAccessCliente` | Comprueba el propietario del cliente. |
| `canAccessFactura` | Comprueba el propietario de la factura. |
| `canAccessFormaPago` | Comprueba el propietario de la forma de pago. |
| `canAccessPago` | Comprueba el propietario de la factura asociada al pago. |

Estas comprobaciones también permiten el acceso a un administrador. Para otros usuarios, consultan los repositorios y deniegan el acceso cuando el identificador es nulo, el recurso no existe o no pertenece al usuario autenticado.

Por ejemplo, al listar clientes, [ClienteController](src/main/java/es/uvigo/mei/facturaaas/controller/ClienteController.java) evalúa `@resourceSecurity.canAccess(#usuarioId)`. Al consultar un cliente concreto, evalúa `@resourceSecurity.canAccessCliente(#id)`. En las operaciones de creación, la comprobación correspondiente recibe el identificador de usuario del DTO.

Estas reglas se aplican a los parámetros y recursos que cada método comprueba explícitamente. No implican por sí solas una validación de propiedad de todas las referencias relacionadas incluidas en un DTO.

## Prueba en desarrollo

Con la aplicación iniciada y los usuarios de demostración disponibles, el script [peticiones_rest.sh](doc/peticiones_rest.sh) permite obtener un token y usarlo en las peticiones protegidas. La extracción del token requiere `jq`.

```bash
TOKEN_USER=$(bash doc/peticiones_rest.sh login_usuario | jq -er .token)
export TOKEN_USER
bash doc/peticiones_rest.sh clientes_listar
bash doc/peticiones_rest.sh errores_sin_token
```

Para operaciones de administración se puede obtener `TOKEN_ADMIN` con el ejemplo `login_admin`. La ayuda del script indica los ejemplos disponibles y las variables de identificadores. Hay más peticiones en [COMANDOS_CURL.md](doc/COMANDOS_CURL.md).

Los usuarios y contraseñas de demostración son solo para desarrollo. Antes de desplegar, se deben sustituir las credenciales y claves de ejemplo, utilizar HTTPS y revisar la configuración de CORS y las reglas de autorización. La implementación actual no incluye un mecanismo de revocación individual ni de renovación de tokens.
