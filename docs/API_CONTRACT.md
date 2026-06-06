# API Contract Notes

Reference source: `zm-dashboard` and the live OpenAPI spec.

- Base URL: `http://zoneminder.local:8080`
- Refresh body is `{ "token": "<refresh token>" }`, not `{ "refresh_token": ... }`.
- Access-token refresh should happen roughly 60 seconds before JWT `exp`.
- Retry one failed authenticated request after refresh when a 401 is received.
- Paginated responses use `items`, `total`, `per_page`, `current_page`, `last_page`.
- Many boolean fields are encoded as `0 | 1`.
- Media endpoints support Bearer headers and/or `?token=`, but native players should prefer headers.
- Generated clients must be wrapped because OpenAPI `oneOf` and auth response shapes need runtime validation.
