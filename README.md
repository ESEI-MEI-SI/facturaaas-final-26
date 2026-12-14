# FACTURAaaS Backend

Backend desarrollado en Spring Boot para la gestión de facturas del proyecto FACTURAaaS.

La especificación funcional de la herramienta se detalla en las [historias de usuario](doc/historias.md).

- API REST de FACTURAaaS sobre una arquitectura organizada en capas, con Spring Data y Spring Security.

## 1. Qué se ha añadido

- `repository`: acceso a las entidades mediante Spring Data JPA y consultas específicas.
- `service`: operaciones de negocio, transacciones y conversión entre entidades y DTO.
- `controller`: exposición de las operaciones mediante endpoints HTTP.
- `dto`: objetos de entrada y salida de la API, con sus reglas de validación.
- `exception`: tratamiento centralizado de excepciones.
- `security`: autenticación JWT y autorización por rol y propiedad de los recursos.
- [Ejemplos de peticiones con curl](doc/peticiones_rest.sh).

Las entidades siguen representando los datos persistidos. 
Los inicializadores preparan datos de ejemplo en desarrollo y un administrador en producción

**Detalles:** [README principal del proyecto `facturaaas-jpa`](https://github.com/ESEI-MEI-SI/facturaaas-jpa-26/blob/main/README.md).

## 2. Estructura de capas

```text
Petición HTTP
    -> controller -> service -> repository -> base de datos
Respuesta HTTP <- DTO <- service
```

1. **Controlador**: recibe la petición, extrae parámetros o el cuerpo JSON y devuelve una respuesta HTTP. Con `@Valid` solicita la validación de los DTO de entrada.
2. **Servicio**: coordina las operaciones, aplica la lógica de negocio y trabaja con entidades y repositorios. Por ejemplo, `FacturaService` calcula totales y genera pagos.
3. **Repositorio**: encapsula el acceso a la base de datos. Las interfaces extienden `JpaRepository` y pueden declarar consultas adicionales, como la búsqueda de clientes por usuario y patrón.

Por ejemplo, `GET /api/clientes?usuarioId=2` llega a `ClienteController`, que solicita los clientes a `ClienteService`. El servicio consulta `ClienteRepository` y transforma las entidades en `ClienteDTO` para la respuesta.

## 3. Decisiones de diseño

### DTO y validación

Los DTO definen los datos intercambiados con la API sin exponer directamente las entidades JPA. Esto permite adaptar las respuestas, evitar devolver campos como la contraseña del usuario y validar la entrada con anotaciones como `@NotBlank` y `@NotNull`. La conversión entre entidades y DTO se realiza en los servicios.

### Excepciones centralizadas

`GlobalExceptionHandler`, mediante `@RestControllerAdvice`, traduce excepciones a respuestas HTTP desde un único lugar. Los errores de validación devuelven un `400` con los mensajes por campo. Actualmente, las excepciones generales de tipo `RuntimeException` también devuelven `400`, incluso cuando se usan para indicar que no se encuentra una entidad; otras excepciones contempladas tienen respuestas específicas.

### Seguridad

La API utiliza JWT, contraseñas codificadas con BCrypt y comprobaciones de roles y propiedad. El inicio, `/health` y `/api/auth/login` son públicos. El resto de endpoints de la API requieren autenticación. Las propiedades JWT incluyen valores de ejemplo que deben sustituirse por una configuración segura para producción. Los detalles están en [README_security.md](README_security.md).

### Inyección con `@Autowired` en campos

Se utiliza `@Autowired` directamente en campos de controladores y servicios para mantener el ejemplo didáctico y centrarse en la separación de capas. Como contrapartida, las dependencias son menos explícitas y las pruebas aisladas pueden resultar más difíciles. En una aplicación de producción suele preferirse la inyección por constructor, que permite declarar dependencias obligatorias y facilita las pruebas.

## 4. Endpoints disponibles

| Recurso | Operaciones |
| --- | --- |
| `/api/auth/login` | Obtener un token JWT. |
| `/api/usuarios` | Listar, consultar por ID, crear, actualizar y eliminar. |
| `/api/perfil` | Consultar (`GET`) y actualizar (`PUT`) el perfil propio. |
| `/api/datos-facturacion` | Consultar (`GET`) y crear o sustituir (`PUT`) los datos de facturación propios. |
| `/api/clientes` | Listar o buscar por usuario, consultar por ID, crear y actualizar. |
| `/api/formas-pago` | Listar por usuario, filtrar activas, consultar por ID, crear, actualizar y eliminar. |
| `/api/tipos-iva` | Listar, listar activos, consultar por ID, crear, actualizar y eliminar. |
| `/api/facturas` | Listar por usuario y opcionalmente cliente, consultar por ID, crear, actualizar y generar pagos. |
| `/api/pagos` | Listar por usuario y opcionalmente cliente, consultar por ID y actualizar el estado. |
| `/health` | Consultar el estado básico de la aplicación en desarrollo. |

Los endpoints de perfil y datos de facturación requieren el rol `USUARIO` y
utilizan la identidad del token, sin enviar un ID en la ruta. Al actualizar el
perfil, nombre y email son obligatorios; la contraseña solo cambia si se envía
junto con su confirmación. La consulta de datos de facturación devuelve `404`
si aún no existen. Su `PUT` crea o sustituye el registro completo: los campos
omitidos se borran. Consulta los campos, validaciones y respuestas en la
[guía de la API REST](doc/API_REST_SPA.md).

## 5. Prueba manual de la API

Con la aplicación iniciada en el perfil de desarrollo, se pueden obtener los tokens de los usuarios de demostración y ejecutar los ejemplos (requiere `jq`):

```bash
bash doc/peticiones_rest.sh
TOKEN_ADMIN=$(bash doc/peticiones_rest.sh login_admin | jq -er '.token') && export TOKEN_ADMIN
TOKEN_USER=$(bash doc/peticiones_rest.sh login_usuario | jq -er '.token') && export TOKEN_USER
bash doc/peticiones_rest.sh usuarios_listar
bash doc/peticiones_rest.sh perfil_obtener
bash doc/peticiones_rest.sh datos_facturacion_obtener
bash doc/peticiones_rest.sh clientes_listar
bash doc/peticiones_rest.sh facturas_listar
```

Para modificar estos datos se pueden ejecutar `perfil_actualizar` y
`datos_facturacion_guardar`; este último sustituye los datos anteriores.
El script contiene ejemplos de peticiones y permite ajustar la URL y los identificadores mediante variables de entorno. Los identificadores predeterminados corresponden a los datos esperados en una base H2 nueva. Los pagos deben generarse antes de consultar un pago concreto; los ejemplos de escritura modifican los datos. Consulta también los [comandos curl](doc/COMANDOS_CURL.md).