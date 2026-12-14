# Web deployment

Build the executable jar with Java 21:

```text
./mvnw package
```

On Windows, use `mvnw.cmd package`. Set the following environment variables before starting the application:

| Variable | Required | Description |
| --- | --- | --- |
| `DB_URL` | Yes | PostgreSQL JDBC URL, for example `jdbc:postgresql://<host>:5432/<database>` |
| `DB_USERNAME` | Yes | PostgreSQL username |
| `DB_PASSWORD` | Yes | PostgreSQL password; keep it in the hosting provider's secret settings |
| `PORT` | No | HTTP port; defaults to `8080` and is usually supplied by the host |
| `SEED_DEMO` | No | Seed sample tickets and inventory for the first account; defaults to `false` |

Start the web application with:

```text
java -jar target/wattstheproblem-0.0.1-SNAPSHOT.jar --spring.profiles.active=web
```

For a local HTTP test, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to a local PostgreSQL database and `PORT=8080`, then open `http://localhost:8080`. Secure session cookies are enabled by default; local HTTP browsers will not send those cookies, so test login locally over HTTPS or explicitly override `server.servlet.session.cookie.secure=false` for local-only HTTP use.

For a hosting service, provision PostgreSQL, supply the database variables and any host-provided `PORT` through its environment/secret settings, build the jar with Java 21, and use the start command above. Terminate TLS at the hosting provider's HTTPS proxy; forwarded headers are enabled. The Docker image can be built with `docker build -t wattstheproblem .` after packaging and run with the same environment variables.