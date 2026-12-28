# Mov: campus bus tracker

Drivers share their location from a phone, students see their bus and an arrival estimate, and admins manage routes and people.

**Stack:** Java 17, Spring Boot 3.5, Spring Security with JWT, JPA, MySQL, Leaflet.

## Run it

You need JDK 17 or newer and MySQL.

```sql
CREATE DATABASE bus_transport;
```

Set the variables listed in [.env.example](.env.example). In PowerShell:

```powershell
$env:SPRING_DATASOURCE_PASSWORD = "your-mysql-password"
$env:ADMIN_EMAIL = "you@example.com"
$env:ADMIN_PASSWORD = "at-least-8-characters"
cd transport
.\mvnw.cmd spring-boot:run
```

Open http://localhost:8080/login.html and sign in as Admin. The two `ADMIN_` variables are only used while no admin exists.

## Who can do what

| | Student | Driver | Admin |
|---|:-:|:-:|:-:|
| Sign up without help | ✓ | | |
| Join a route, see that bus and its ETA | ✓ | | |
| Start a trip and move a bus, on the assigned route only | | ✓ | |
| Create routes, drivers and admins, and assign people | | | ✓ |

These rules are checked on the server and covered by tests.

## How the arrival time works

1. Distance to the destination uses the haversine formula, times 1.3 because roads bend.
2. Speed comes from recent GPS updates, smoothed. Jumps faster than 120 km/h are ignored.
3. A stopped bus is assumed to average 25 km/h.
4. If the last update is over 2 minutes old, students see "No live signal" instead of a guess.

The 1.3 and 25 km/h figures are reasonable assumptions, not measurements. Traffic and stops aren't modelled.

## Tests

```bash
cd transport
./mvnw test
```

They use an in-memory database, so MySQL isn't needed.

## Known limits

- Pages poll every 5 seconds. There is no push channel.
- There is no login rate limit or password reset.
- Tokens are kept in `localStorage` and last 8 hours. Changing a user's role doesn't cancel tokens they already have.
- **Upgrading from an older copy:** old accounts stored plain-text passwords and can't sign in. Recreate them.

More: [API](docs/API.md) · [Architecture](docs/ARCHITECTURE.md) · MIT licence
