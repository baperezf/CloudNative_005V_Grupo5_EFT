# usuarios-api

## 1. Descripción general y arquitectura

`usuarios-api` es una API REST para administrar usuarios. Está implementada con
Spring Boot 4.2.0 y Java 21; el proyecto compila para Java 21 y el entorno de
desarrollo comprobado usa Java 21.0.10.

El frontend `usuarios-frontend` (React + Vite) autentica a las personas con
Microsoft Entra ID y envía un access token como `Authorization: Bearer <token>`.
La API valida la firma y los claims del JWT (issuer, audience y tenant), y
requiere autenticación para `/api/v1/usuarios/**`.

Los datos se guardan mediante Spring Data JPA e Hibernate en AWS RDS MySQL:
instancia `database-2`, esquema `usuarios_db`, tabla `usuarios`. La entidad usa
un identificador `Long` autoincremental; `email` es único y los campos
`nombre`, `email`, `rol` y `activo` son obligatorios.

Después de una escritura en la base de datos, la API publica un evento en los
dos brokers:

- RabbitMQ: exchange durable `usuarios.eventos.exchange`, tipo `topic`,
  routing key `usuarios.evento` y cola durable `usuarios.eventos.auditoria`.
- Kafka: topic `usuarios.eventos`, con consumer group `usuarios-api`.

El `docker-compose.yml` configura la imagen `rabbitmq:3.13-management`, que no
fija el número de patch; la versión indicada para el entorno local es RabbitMQ
3.13.7. Kafka usa `apache/kafka:3.8.1`.

```text
+--------------------------------+        login / access token       +----------------------+
| Browser: usuarios-frontend     | <-------------------------------> | Microsoft Entra ID   |
| React + Vite, localhost:5173   |                                    +----------------------+
+---------------+----------------+
                | HTTP/API request in local dev:
                | Authorization: Bearer <JWT>
                v
+---------------+----------------+
| usuarios-api :8080              |
| SecurityFilterChain / JWT       |
| UsuarioController               |
|       -> UsuarioService         |
|          -> JPA / Hibernate     |
|          -> UsuarioEventoPublisher
+----------+---------------------+
           |                         |
           | JDBC                    | publish after successful repository write
           v                         v
+----------------------------+   +------------------------------+
| AWS RDS MySQL              |   | RabbitTemplate                |
| database-2                 |   | exchange: usuarios.eventos.exchange |
| schema: usuarios_db        |   +---------------+--------------+
| table: usuarios            |                   |
+----------------------------+                   v
                                      +------------------------------+
                                      | RabbitMQ topic exchange       |
                                      | -> durable queue              |
                                      |    RabbitUsuarioEventoConsumer|
                                      +------------------------------+

                         UsuarioEventoPublisher
                                    |
                                    v
                         +----------------------+
                         | KafkaTemplate        |
                         | topic: usuarios.eventos
                         +----------+-----------+
                                    |
                                    v
                         +----------------------+
                         | KafkaUsuarioEventoConsumer
                         | group: usuarios-api |
                         +----------------------+
```

La configuración local de CORS permite `http://localhost:5173`, los métodos
CRUD y `OPTIONS`, y las cabeceras `Authorization` y `Content-Type`.

## 2. Cómo funciona el flujo (end-to-end)

1. El usuario inicia sesión en el frontend con Microsoft Entra ID. El frontend
   obtiene un access token y lo adjunta como Bearer token a las solicitudes de
   la API.
2. Spring Security valida el JWT. La configuración actual espera:
   - `iss`: `https://sts.windows.net/3d34c60d-60a5-424c-807b-ded4f4d3324d/`
   - `aud`: `api://ca33f7d2-685b-4cb6-a493-23c00f097675`
   - `tid`: `3d34c60d-60a5-424c-807b-ded4f4d3324d`
   Las solicitudes `OPTIONS` de preflight están permitidas; las rutas de
   usuarios requieren autenticación.
3. `UsuarioController` recibe las peticiones de `/api/v1/usuarios` y delega
   las operaciones a `UsuarioService`.
4. `UsuarioService` usa `UsuarioRepository` (`JpaRepository<Usuario, Long>`)
   para guardar, actualizar o borrar la entidad `Usuario` en
   `usuarios_db.usuarios` mediante JPA/Hibernate.
5. Después de que la operación del repositorio termina, el servicio construye
   un `UsuarioEvento` con `id`, `nombre`, `email`, `rol`, `activo`,
   `tipoEvento` y `timestamp`. El tipo es `CREATED`, `UPDATED` o `DELETED`.
6. `UsuarioEventoPublisher` publica el evento secuencialmente en RabbitMQ y
   Kafka. Espera la confirmación de RabbitMQ y el resultado del envío de Kafka.
7. `RabbitUsuarioEventoConsumer` recibe el mensaje desde
   `usuarios.eventos.auditoria`, y `KafkaUsuarioEventoConsumer` consume el
   topic `usuarios.eventos`. Actualmente ambos listeners registran el tipo y
   el ID del usuario en el log; no realizan otra escritura de negocio.

La publicación es directa, no usa un outbox. Si falla un broker, la API
responde `503 Service Unavailable`; como la operación de base de datos puede
haber quedado confirmada antes del envío, puede haber entrega parcial si uno
de los brokers aceptó el mensaje y el otro falló.

## 3. Estructura del proyecto y variables de entorno

```text
cloud native ET/
├── usuarios-api/
│   ├── src/main/java/com/proyecto/usuarios_api/
│   │   ├── config/SecurityConfig.java
│   │   ├── controller/UsuarioController.java
│   │   ├── messaging/
│   │   │   ├── KafkaMessagingConfiguration.java
│   │   │   ├── KafkaUsuarioEventoConsumer.java
│   │   │   ├── RabbitMessagingConfiguration.java
│   │   │   ├── RabbitUsuarioEventoConsumer.java
│   │   │   ├── UsuarioEvento.java
│   │   │   └── UsuarioEventoPublisher.java
│   │   ├── model/Usuario.java
│   │   ├── repository/UsuarioRepository.java
│   │   └── service/UsuarioService.java
│   ├── src/main/resources/application.properties
│   ├── pom.xml
│   └── mvnw.cmd
├── usuarios-frontend/       # React + Vite + MSAL
└── infra-mensajeria/
    └── docker-compose.yml   # RabbitMQ y Kafka locales
```

Las variables principales son:

| Variable | Uso | Valor local/documentado |
| --- | --- | --- |
| `DB_URL` | URL JDBC de MySQL | `jdbc:mysql://database-2.c9a20c0gczca.us-east-1.rds.amazonaws.com:3306/usuarios_db?sslMode=VERIFY_IDENTITY&connectionTimeZone=UTC` |
| `DB_USERNAME` | Usuario de la base | `admin` |
| `DB_PASSWORD` | Contraseña de la base | `<usuario12345>` |
| `SPRING_RABBITMQ_HOST` | Host AMQP | `localhost` |
| `SPRING_RABBITMQ_PORT` | Puerto AMQP | `5672` |
| `SPRING_RABBITMQ_USERNAME` | Usuario local de RabbitMQ | `guest` |
| `SPRING_RABBITMQ_PASSWORD` | Contraseña local de RabbitMQ | `guest` |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Servidores Kafka | `localhost:9092` |

`application.properties` conserva defaults de desarrollo local: MySQL en
`localhost:3306` (usuario `root`, contraseña `root`), RabbitMQ en
`localhost:5672` y Kafka en `localhost:9092`. Para conectarse a RDS hay que
definir las tres variables `DB_*`; el valor de `DB_URL` debe apuntar al esquema
existente `usuarios_db`. La conexión RDS usa `sslMode=VERIFY_IDENTITY`.

El archivo `.env.example` contiene valores de ejemplo y placeholders, pero
Spring Boot no carga archivos `.env` automáticamente. Define las variables en
el entorno del proceso, en la configuración de ejecución del IDE o en un
gestor de secretos. No guardes contraseñas reales en Git; `.gitignore` excluye
`.env` y `.env.*`, excepto `.env.example`.

## 4. Comandos para levantar y operar el sistema

### Docker y mensajería

Desde Windows CMD, inicia los servicios del Compose:

```cmd
cd /d "C:\Users\basti\Desktop\cloud native ET\infra-mensajeria"
docker compose up -d
docker compose ps
docker compose logs -f rabbitmq kafka
```

RabbitMQ publica AMQP en `localhost:5672` y el panel de administración en
`http://localhost:15672` (usuario y contraseña locales: `guest` / `guest`).
Kafka publica en `localhost:9092`. Para detener los contenedores:

```cmd
docker compose down
```

### Arrancar `usuarios-api` en Windows CMD

El ejemplo usa el endpoint RDS documentado; sustitúyelo por el endpoint actual
de `database-2` si es diferente. Reemplaza `<usuario12345>` localmente y no
incluyas una contraseña real en este README:

```cmd
cd /d "C:\Users\basti\Desktop\cloud native ET\usuarios-api"
set "DB_URL=jdbc:mysql://database-2.c9a20c0gczca.us-east-1.rds.amazonaws.com:3306/usuarios_db?sslMode=VERIFY_IDENTITY&connectionTimeZone=UTC"
set "DB_USERNAME=admin"
set "DB_PASSWORD=<TU_PASSWORD>"
set "SPRING_RABBITMQ_HOST=localhost"
set "SPRING_RABBITMQ_PORT=5672"
set "SPRING_RABBITMQ_USERNAME=guest"
set "SPRING_RABBITMQ_PASSWORD=guest"
set "SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092"
.\mvnw.cmd spring-boot:run
```

El proceso debe completar el arranque en el puerto `8080`. Usa `Ctrl+C` para
detenerlo.

### Inspeccionar Kafka y RabbitMQ

Los scripts Kafka se ejecutan dentro del contenedor `kafka-local`. Para ver los
mensajes con un consumer group de inspección independiente:

```cmd
docker exec -it kafka-local /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic usuarios.eventos --group inspeccion-manual --from-beginning
```

Describe el topic:

```cmd
docker exec -it kafka-local /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic usuarios.eventos
```

Describe el consumer group de la API (aparece cuando el listener se conecta):

```cmd
docker exec -it kafka-local /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group usuarios-api
```

En RabbitMQ abre `http://localhost:15672`, inicia sesión con `guest` / `guest`
y revisa la cola `usuarios.eventos.auditoria` y sus consumidores. El listener
de la API consume los mensajes rápidamente; por eso la cantidad de mensajes
pendientes puede volver a cero. También puedes verificar el consumo en el log
del backend.

### Probar seguridad con Postman

1. Envía `GET http://localhost:8080/api/v1/usuarios` sin autenticación:
   debe responder `401 Unauthorized`.
2. En Postman, abre **Authorization**, selecciona **Bearer Token** y pega un
   access token válido de Microsoft Entra ID para esta API. Envía de nuevo el
   mismo GET: debe responder `200 OK` si la audiencia, issuer y tenant
   corresponden a la configuración indicada.

## 5. Evidencias de verificación

### Verificaciones ejecutadas

- El `pom.xml` declara Spring Boot 4.2.0 y Java 21; Maven Wrapper informa
  Maven 3.10.2 y Java 21.0.10.
- `.\mvnw.cmd clean "-Dtest=UsuarioServiceTest,RabbitTemplateAutoConfigurationTest,KafkaMessagingConfigurationTest" test`
  terminó correctamente: **6 pruebas, 0 fallos**. Verifica los beans
  `RabbitTemplate` y `KafkaTemplate` tipado, el listener factory de Kafka y
  la publicación de eventos CRUD en el servicio.

### Verificaciones pendientes en el entorno integrado

No se ejecutaron durante la preparación de este README: arranque completo de la
API en `8080`, conexión real a `usuarios_db` en AWS RDS, consumo de mensajes
reales en RabbitMQ/Kafka ni solicitudes en Postman. Las variables `DB_URL`,
`DB_USERNAME` y `DB_PASSWORD` no estaban definidas en el entorno de
verificación. Ejecuta los pasos anteriores con credenciales válidas para
registrar esas evidencias; no se deben presentar como pruebas realizadas hasta
completarlas.
