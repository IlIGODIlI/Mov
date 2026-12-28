# API

Send `Authorization: Bearer <token>` with everything except `/login` and `/register`. Errors use normal status codes and a JSON body with a `message`: 400 invalid input, 401 not signed in, 403 not allowed, 404 not found, 409 already exists.

## Public

| Method | Path | Body | Returns |
|---|---|---|---|
| POST | `/register` | `name`, `email`, `password` (8–72 characters) | The new user. Always a `STUDENT`, whatever else is sent |
| POST | `/login` | `email`, `password`, `role` | The token as plain text |

## Admin

| Method | Path | Body | Returns |
|---|---|---|---|
| POST | `/admin/createUser` | `name`, `email`, `password`, `role` | The new user |
| GET | `/admin/allUsers` | | `id`, `name`, `email`, `role` for everyone |
| POST | `/admin/createRoute` | `routeName` | The route, with a generated `routeCode` |
| GET | `/admin/allRoutes` | | All routes |
| PUT | `/admin/updateRoutePosition` | `routeCode`, `startLat`, `startLng`, `endLat`, `endLng` | A message |
| POST | `/admin/assignRoute` | `email`, `routeCode` | A message |
| GET | `/admin/allLocations` | | Last known position of every bus |

## Driver

Drivers can only act on the route assigned to them.

| Method | Path | Body | Returns |
|---|---|---|---|
| GET | `/driver/myRoute` | | `routeCode` |
| POST | `/driver/startTrip` | | A message. Ends any earlier trip |
| POST | `/driver/updateLocation` | `routeCode`, `latitude`, `longitude` | A message |
| POST | `/driver/endTrip` | | A message |

## Student

Students can only read the route they joined.

| Method | Path | Body | Returns |
|---|---|---|---|
| POST | `/student/joinRoute` | `routeCode` | A message. Joining another route replaces the first |
| GET | `/student/myRoute` | | The student's route |
| GET | `/student/busLocation/{routeCode}` | | Position, speed and time, or an empty body before the first update |
| GET | `/student/eta/{routeCode}` | | `minutes`, `distanceKm`, `stale`. `minutes` is null when there's no recent position |
| GET | `/student/routeDetails/{routeCode}` | | `studentCount`, `driverEmail`, start and end coordinates |
