# Email (SMTP) and social sign-in setup

## Email
Delivery order: SMTP (`EMAIL_HOST` set) -> Brevo (`BREVO_API_KEY`) -> console mode (development only).
- Blank `EMAIL_HOST` = console mode: verification/reset links are printed in the server log.
- Gmail SMTP: `EMAIL_HOST=smtp.gmail.com`, `EMAIL_PORT=587`, `EMAIL_SECURE=false`, `EMAIL_USER=<gmail>`, `EMAIL_PASS=<16-character App Password>` (needs 2-step verification). `EMAIL_SECURE=true` uses port 465.
- Production refuses to start without SMTP or Brevo, and without `EMAIL_FROM`.

## Google / Facebook / GitHub sign-in
1. Create OAuth credentials with the provider and register the redirect URI
   `<API_URL>/api/v1/auth/oauth/<google|facebook|github>/callback`.
2. Put the ID and secret in `.env` (both or neither). A provider's button appears only when configured.
3. Web: if the browser reaches the API through the web origin (Next.js rewrite), set `API_URL` to that origin.
4. Mobile: the phone browser must reach `API_URL`. Google requires a public HTTPS redirect URI, so Google on
   mobile needs a deployed server; plain LAN http works only for password sign-in.

Security: signed state + PKCE (Google) + browser-bound nonce cookie, single-use 2-minute exchange code, MFA still enforced,
existing accounts are linked only when the provider verifies the email (Facebook never links), new accounts without a
provider-verified email must use the emailed verification link first.
