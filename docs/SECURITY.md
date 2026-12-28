# Security

- Passwords are hashed with BCrypt and never returned by the API.
- Tokens are signed with HMAC and last 8 hours. The key comes from `JWT_SECRET`, or is random.
- Public sign-up can only create students.
- Drivers can only move the bus they're assigned to. Students can only see the route they joined.
- Login gives the same answer for a wrong password and an unknown email.
- Text typed by users is escaped before it is shown on the admin page.

## Not handled

- HTTPS. Put the app behind a proxy that provides it. Phones also require HTTPS before sharing location, except on `localhost`.
- Login rate limits, password reset and token revocation.
- Tokens sit in `localStorage`, so any script injection bug would expose them.
- Pages load Leaflet, Three.js and React from public CDNs.
