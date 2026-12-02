# Gestión de usuarios — Cloud Native

Este repositorio contiene `usuarios-api`, una API REST con Spring Boot 4.2.0 y
Java 21 (el entorno verificado usa Java 21.0.10), y el frontend React/Vite
`usuarios-frontend`. El frontend inicia sesión con Microsoft Entra ID y envía
access tokens OAuth 2.0 como JWT Bearer. La API valida el token y persiste los
usuarios con Spring Data JPA en AWS RDS MySQL, instancia `database-2`, esquema
`usuarios_db`, tabla `usuarios`.

Después de una escritura de usuario, la API publica eventos de forma
asíncrona en RabbitMQ y Kafka. La infraestructura local se define en
[`infra-mensajeria/docker-compose.yml`](./infra-mensajeria/docker-compose.yml).

## 1. Arquitectura y topología

```text
 +-----------------------------+        Inicio de sesión / token         +----------------------+
 | Navegador                   | <--------------------------------------> | Microsoft Entra ID  |
 | usuarios-frontend           |                                          | OAuth 2.0 / MSAL    |
 | React + Vite :5173          |                                          +----------------------+
 +--------------+--------------+
                |
                | HTTP REST + Authorization: Bearer <JWT>
                v
 +--------------+-----------------------------------------+
 | usuarios-api :8080                                     |
 | SecurityConfig -> UsuarioController -> UsuarioService  |
 |                                     |                   |
 |                        +------------+-----------+       |
 |                        |                        |       |
 |                  UsuarioRepository     UsuarioEventoPublisher
 |                        |                  /             \
 +------------------------|-----------------/---------------\---+
                          | JDBC             |                |
                          v                  v                v
          +--------------------------+  +----------------+  +----------------+
          | AWS RDS MySQL            |  | RabbitMQ 3.13  |  | Kafka 3.8.1   |
          | database-2               |  | topic exchange |  | topic          |
          | usuarios_db.usuarios     |  | usuarios.      |  | usuarios.      |
          +--------------------------+  | eventos.       |  | eventos       |
                                        | exchange       |  +-------+--------+
                                        |       |        |          |
                                        |       v        |          v
                                        | usuarios.      |   KafkaUsuarioEvento
                                        | eventos.       |   Consumer
                                        | auditoria      |   (mismo API)
                                        |       |        |
                                        |       v        |
                                        | RabbitUsuarioEventoConsumer
                                        | (mismo API)    |
                                        +----------------+

 Infraestructura local: infra-mensajeria/docker-compose.yml
 DLQ / dead-letter exchange: no configurados
 Microservicio de administración de eventos: no presente
```

RabbitMQ usa el exchange durable de tipo `topic`
`usuarios.eventos.exchange`, routing key `usuarios.evento` y cola durable
`usuarios.eventos.auditoria`. Docker Compose selecciona la imagen
`rabbitmq:3.13-management` (línea 3.13, sin fijar el patch). Kafka usa
`apache/kafka:3.8.1`; el topic configurado es `usuarios.eventos`.

## 2. Componentes y flujo

### Capas y clases

- **API REST:** `UsuarioController` expone `/api/v1/usuarios` y delega en
  `UsuarioService`. Operaciones: `GET` colección y por ID, `POST`, `PUT` por
  ID y `DELETE` por ID. El alta responde `201 Created` y el borrado
  `204 No Content`.
- **Dominio y persistencia:** `Usuario` es la entidad JPA de `usuarios`, con
  `id`, `nombre`, `email`, `rol` y `activo`. `UsuarioRepository` extiende
  `JpaRepository<Usuario, Long>`. Hibernate tiene configurado
  `spring.jpa.hibernate.ddl-auto=update`.
- **Seguridad:** `SecurityConfig` protege `/api/v1/usuarios/**` y acepta
  access tokens Bearer. Valida issuer, audiencia `api://<API_CLIENT_ID>` y
  tenant `tid`; no comprueba roles ni scopes. `OPTIONS` para `/api/v1/**` está
  permitido para CORS desde `http://localhost:5173`.
- **Eventos:** `UsuarioEvento` representa los eventos `CREATED`, `UPDATED` y
  `DELETED`. `UsuarioEventoPublisher` envía cada evento a RabbitMQ y después
  a Kafka. RabbitMQ usa publisher confirms y mandatory returns; Kafka espera
  el resultado del envío. Ambos envíos tienen un timeout de 10 segundos.
- **Consumidores:** `RabbitUsuarioEventoConsumer` y
  `KafkaUsuarioEventoConsumer` están dentro de `usuarios-api`; actualmente
  solo escriben el tipo de evento y el ID del usuario en el log. No hay un
  microservicio consumidor de administración ni lógica adicional de negocio.
- **Frontend:** `usuarios-frontend` es una aplicación React/Vite que usa MSAL
  (`@azure/msal-browser` y `@azure/msal-react`) para login/logout, obtener
  tokens y ofrecer la gestión CRUD de usuarios.

### Flujo de extremo a extremo

1. El usuario inicia sesión con Microsoft Entra ID desde el frontend.
2. Antes de llamar a la API, MSAL intenta obtener el access token en silencio;
   si requiere interacción, abre el popup de autenticación.
3. El frontend llama a `/api/v1/usuarios` con
   `Authorization: Bearer <access_token>`. La API verifica firma, issuer,
   audiencia, expiración y tenant.
4. `UsuarioController` delega la petición en `UsuarioService`, que guarda,
   actualiza o elimina `Usuario` mediante `UsuarioRepository` y JPA/Hibernate
   en RDS.
5. Después de la operación del repositorio, el servicio construye un
   `UsuarioEvento` con los datos del usuario, tipo y timestamp, y lo envía a
   RabbitMQ y Kafka. Los consumidores del mismo backend reciben los eventos y
   registran su recepción.

La escritura en RDS y las dos publicaciones no forman una transacción
distribuida: no hay outbox configurado. Si un broker falla, la operación de
base de datos puede haber terminado y el evento podría haberse publicado solo
en el otro broker; la API responde `503 Service Unavailable` cuando no puede
confirmar una publicación.

## 3. Configuración y variables de entorno

Define las variables en el entorno del proceso. Spring Boot no carga
automáticamente archivos `.env`. No guardes contraseñas reales en Git.

### Backend

| Variable | Uso | Ejemplo seguro |
| --- | --- | --- |
| `DB_URL` | URL JDBC del esquema MySQL | `jdbc:mysql://<RDS_ENDPOINT>:3306/usuarios_db?sslMode=VERIFY_IDENTITY&connectionTimeZone=UTC` |
| `DB_USERNAME` | Usuario de MySQL | `<TU_USUARIO>` |
| `DB_PASSWORD` | Contraseña de MySQL | `<TU_PASSWORD>` |
| `SPRING_RABBITMQ_HOST` | Host AMQP | `localhost` |
| `SPRING_RABBITMQ_PORT` | Puerto AMQP | `5672` |
| `SPRING_RABBITMQ_USERNAME` | Usuario RabbitMQ local | `guest` |
| `SPRING_RABBITMQ_PASSWORD` | Contraseña RabbitMQ local | `guest` |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Servidores Kafka | `localhost:9092` |

Sin variables, `application.properties` usa MySQL `localhost:3306`,
esquema `usuarios_db`, usuario `root` y contraseña vacía; RabbitMQ
`localhost:5672` con `guest/guest`; Kafka `localhost:9092`. Para conectarse a
RDS, configura las tres variables `DB_*` y usa el endpoint real de
`database-2`. La conexión RDS de ejemplo verifica el certificado TLS mediante
`sslMode=VERIFY_IDENTITY`.

La configuración adicional actual está en
[`usuarios-api/src/main/resources/application.properties`](./usuarios-api/src/main/resources/application.properties):

- `server.port=8080`
- RabbitMQ: exchange `usuarios.eventos.exchange`, queue
  `usuarios.eventos.auditoria`, routing key `usuarios.evento`.
- Kafka: topic `usuarios.eventos`, consumer group `usuarios-api`,
  `auto-offset-reset=earliest` y confirmación de productor `acks=all`.
- JWT: issuer `https://sts.windows.net/<TENANT_ID>/`, claves en
  `https://login.microsoftonline.com/common/discovery/keys`, audiencia
  `api://<API_CLIENT_ID>` y tenant `<TENANT_ID>`. Estos valores están
  configurados en `application.properties`, no como variables de entorno.

### Frontend

El frontend requiere estas variables Vite, declaradas en
[`usuarios-frontend/.env.example`](./usuarios-frontend/.env.example):

| Variable | Uso | Ejemplo |
| --- | --- | --- |
| `VITE_ENTRA_CLIENT_ID` | ID de aplicación cliente | `<CLIENT_ID>` |
| `VITE_ENTRA_TENANT_ID` | Tenant de Microsoft Entra ID | `<TENANT_ID>` |
| `VITE_ENTRA_REDIRECT_URI` | URI de retorno de login | `http://localhost:5173` |
| `VITE_ENTRA_POPUP_REDIRECT_URI` | URI de retorno del popup | `http://localhost:5173/auth-popup.html` |
| `VITE_API_SCOPE` | Scope expuesto por la API | `api://<API_CLIENT_ID>/<SCOPE>` |
| `VITE_API_BASE_URL` | URL base de la API | `http://localhost:8080` |

Configura el registro de Entra ID con los redirect URIs y el scope que
correspondan a tu entorno. `VITE_*` se incorpora al bundle frontend, por lo
que no debe contener secretos.

## 4. Requisitos previos y ejecución

Requisitos: JDK 21, Docker con Docker Compose, Node.js/npm para ejecutar el
frontend y acceso a una instancia MySQL compatible. Para RDS, comprueba que la
red y los security groups permitan la conexión desde tu equipo.

### Levantar RabbitMQ y Kafka

Desde Windows CMD, desde la raíz del repositorio:

```cmd
cd /d "C:\Users\basti\Desktop\cloud native ET\infra-mensajeria"
docker compose up -d
docker compose ps
docker compose logs --tail=50 rabbitmq kafka
```

RabbitMQ publica AMQP en `localhost:5672` y el panel web en
[`http://localhost:15672`](http://localhost:15672) (usuario/contraseña local
`guest` / `guest`). Kafka publica en `localhost:9092`. Estos valores son para
desarrollo local, no para producción. Para detener la infraestructura:

```cmd
docker compose down
```

### Ejecutar `usuarios-api` en Windows CMD

Sustituye los placeholders por los datos de tu instancia RDS. No uses
credenciales reales en documentación ni las subas al repositorio.

```cmd
cd /d "C:\Users\basti\Desktop\cloud native ET\usuarios-api"
set "DB_URL=jdbc:mysql://<RDS_ENDPOINT>:3306/usuarios_db?sslMode=VERIFY_IDENTITY&connectionTimeZone=UTC"
set "DB_USERNAME=<TU_USUARIO>"
set "DB_PASSWORD=<TU_PASSWORD>"
set "SPRING_RABBITMQ_HOST=localhost"
set "SPRING_RABBITMQ_PORT=5672"
set "SPRING_RABBITMQ_USERNAME=guest"
set "SPRING_RABBITMQ_PASSWORD=guest"
set "SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092"
.\mvnw.cmd spring-boot:run
```

La API escucha en `http://localhost:8080`. Para detenerla, pulsa `Ctrl+C`.

### Ejecutar el frontend

Completa sus variables de entorno a partir del ejemplo y arranca Vite:

```cmd
cd /d "C:\Users\basti\Desktop\cloud native ET\usuarios-frontend"
npm install
npm run dev
```

Vite muestra la URL local, configurada para `http://localhost:5173`.

### Inspeccionar Kafka y RabbitMQ

Los siguientes comandos ejecutan los scripts de Kafka dentro del contenedor
`kafka-local`:

```cmd
docker exec -it kafka-local /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic usuarios.eventos --group inspeccion-manual --from-beginning
docker exec -it kafka-local /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic usuarios.eventos
docker exec -it kafka-local /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group usuarios-api
```

Para RabbitMQ, abre `http://localhost:15672`, inicia sesión con `guest/guest`
y revisa el exchange `usuarios.eventos.exchange` y la cola
`usuarios.eventos.auditoria`. Como el consumidor de la API procesa los
mensajes, la cola puede no mostrar mensajes pendientes por mucho tiempo.

### Probar el endpoint en Postman

1. Envía `GET http://localhost:8080/api/v1/usuarios` sin autorización; la
   configuración de seguridad debe responder `401 Unauthorized`.
2. En **Authorization**, elige **Bearer Token** y pega un access token válido
   emitido por Microsoft Entra ID para esta API. Repite el GET: con la
   configuración, token, base de datos y servicio disponibles debe responder
   `200 OK`.

## 5. Estado de implementación y verificaciones

### Implementado

- CRUD REST de usuarios, validación de campos y persistencia JPA/MySQL.
- Validación de JWT Bearer de Entra ID por issuer, audiencia y tenant; CORS
  para el frontend local.
- Publicador de eventos CRUD hacia RabbitMQ y Kafka, y consumidores que
  registran eventos.
- Compose local para RabbitMQ y Kafka.
- Frontend React/Vite con MSAL y operaciones de usuario autenticadas.

### Verificación actual y límites conocidos

- Verificados `Spring Boot 4.2.0`, configuración de compilación Java 21 y
  runtime Java 21.0.10.
- `.\mvnw.cmd '-Dtest=UsuarioServiceTest,RabbitTemplateAutoConfigurationTest,KafkaMessagingConfigurationTest' test`:
  **6 pruebas, 0 fallos** (lógica de servicio y configuración de Kafka y
  RabbitTemplate).
- La suite completa `.\mvnw.cmd test` ejecutó 11 pruebas: 6 pasaron y 5 de
  `UsuariosApiApplicationTests` no pudieron cargar el contexto porque la
  configuración por defecto intenta conectarse a MySQL como `root` sin
  contraseña y el servidor local rechazó el acceso. Por ello, en este entorno
  no se verificaron de extremo a extremo las rutas HTTP, CORS ni los
  validadores JWT mediante esas pruebas.
- No se ha verificado aquí la conexión a AWS RDS, la ejecución real de
  Docker Compose con brokers, el consumo de eventos en los servicios locales
  ni la prueba manual con Postman.
- No hay DLQ/dead-letter exchange, outbox ni servicio independiente de
  administración de eventos configurados en el workspace. Los consumidores
  actuales solo registran los eventos en logs.
