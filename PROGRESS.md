# IronFlow hardening: progress

## Part 1: DONE (files are on disk, do not redo)
- Backend: actuator health, graceful shutdown, no error leakage, soft-delete phone bug fixed (DB unique constraint removed, replaced by index), welcome webhook fires after commit with timeouts, paymentMode honored on create, constant-time API key check, rate limiter memory cleanup, GlobalExceptionHandler returns 400/404/405 instead of 500, H2 test profile + new MemberLifecycleTest, non-root Dockerfile, .env.example, mvn wrapper properties
- Frontend: local-timezone date helpers (src/utils/dates.js, tested under IST), shared constants, payment-mode selector, honest delete message, Dockerfile + nginx.conf (proxies /api), .env.example, README
- Root: docker-compose.yml (mysql+api+frontend+n8n), docker-compose.dev.yml, .env.example, .gitignore/.gitattributes/.editorconfig, README.md, GitHub Actions CI, Dependabot
- n8n workflow URL changed to http://api:8080 ; compose YAML/JSON validated

## Part 2: status
- DONE: frontend `npm ci`, `npm run lint`, `npm run build` all pass
- BLOCKED here: backend `./mvnw verify`. Maven Central is blocked by this sandbox's network policy (403), so Java is still uncompiled and untested. Run it on your machine or in CI (GitHub Actions workflow already does it)
- TODO (optional): Flyway migrations; switch reminder node to approved WhatsApp template; set real WhatsApp phoneNumberId; add maven-wrapper.jar if `./mvnw` complains (or use `mvn`)
