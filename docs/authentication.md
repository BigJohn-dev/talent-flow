# Authentication tokens

The API is stateless and authenticates requests with a bearer JWT in the `Authorization: Bearer <token>` header.

## Issuing and lifetime

- `POST /api/v1/auth/login` and `POST /api/v1/auth/register` return an access token with `expiresIn` (seconds).
- Tokens are valid for `JWT_EXPIRATION_MINUTES` (default `120`). They are signed with `JWT_SECRET` (at least 32 bytes).
- Each token carries:
  - `sub`: the user's email
  - `jti`: a unique token id
  - `iat` / `exp`: issued-at and expiry times
  - `ver`: the user's token version
  - `orgId`: the user's organization, when they have one
- There is **no refresh token**. When a token expires, or is revoked, the client must log in again.

## Revocation

A token is rejected immediately, before its expiry, in these cases:

| Event | Effect |
| --- | --- |
| `POST /api/v1/auth/logout` | Only the token sent with the request is revoked. Its `jti` is added to the `revoked_tokens` collection until the token's own expiry, then purged by a TTL index. |
| Password reset (`POST /api/v1/auth/reset-password`) | **All** of the user's existing tokens are revoked. |
| Admin deactivation, or a status change away from `ACTIVE` | **All** of the user's existing tokens are revoked. |
| Seeded admin password update (`ADMIN_SEED_UPDATE_PASSWORD=true`) | **All** of that admin's existing tokens are revoked. |

Revoking all of a user's tokens works by incrementing `tokenVersion` on the user. `JwtAuthenticationFilter` rejects any token whose `ver` claim doesn't match the user's current version. It also rejects any token whose `jti` is in `revoked_tokens`.

Tokens issued before this mechanism existed have no `ver` claim and are treated as version `0`, so they keep working until they expire or the user's tokens are revoked.
