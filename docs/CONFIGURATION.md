# Configuration

Set these as environment variables. Spring Boot doesn't load `.env` files on its own.

| Variable | Default | Meaning |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/bus_transport` | Database address |
| `SPRING_DATASOURCE_USERNAME` | `root` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | none | Database password |
| `JWT_SECRET` | random each start | Signing key, 32 characters or more. Without it, everyone is signed out on restart |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | none | Creates the first admin if there isn't one |
| `DDL_AUTO` | `update` | Hibernate schema handling |
| `SERVER_PORT` | `8080` | Port |
