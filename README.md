# Mibyll E-Commerce Platform

A full-stack, decoupled luxury e-commerce platform built with React, Spring Boot, Docker, MySQL, and Redis. The application features a custom localization system, secure JWT authentication with refresh token rotation, Cloudflare bot protection, dynamic shipping calculations, and a comprehensive admin dashboard.

## System Architecture & Services

- **Frontend Application**: React + Vite + TailwindCSS, served via an Nginx reverse proxy. Handles routing, state management, localization, and UI rendering (3000).
- **Backend Application**: Spring Boot REST API handling authentication (JWT/OAuth2), product catalog, order processing, and secure file uploads (8080).
- **Traffic Database**: Dedicated MySQL container for persisting users, products, orders, and site settings (3307).
- **Cache & Rate Limiter**: Dedicated Redis container used for distributed rate limiting (Bucket4j) on authentication endpoints (6379).
- **Docker Network**: Shared bridge network allowing containers to resolve each other by name.

## Prerequisites & Docker Network Setup

Before spinning up containers individually, ensure a shared Docker network named `internal` exists so the containers can resolve each other by name:
`docker network create internal`

## Configuration & Environment Setup

Below are the complete Docker run configurations for all services and infrastructure dependencies.

## 1. Databases & Cache

### online-shop-db
- Container Name: `online-shop-db`
- Image: `mysql:8.4` *(Note: LTS version)*
- Bind Ports: `3307:3306`
- Bind Mounts: `[PATH_TO_YOUR_PROJECT]\OnlineShopDB:/var/lib/mysql`
- Run Options: `--network internal`

### online-shop-redis
- Container Name: `online-shop-redis`
- Image: `redis:7-alpine`
- Run Options: `--network internal`

### Environment Variables (Database):
| Variable | Value |
| --- | --- |
| MYSQL_DATABASE | db |
| MYSQL_ROOT_PASSWORD | [SECURE_PASSWORD] |
| MYSQL_USER | root |
| MYSQL_PASSWORD | [SECURE_PASSWORD] |

---

## 2. Backend Application

- Container Name: `online-shop-backend`
- Dockerfile Path: `Dockerfile`
- Bind Ports: `8080:8080`
- Run Options: `--network internal`

### Environment Variables:
| Variable | Value |
| --- | --- |
| SPRING_DATASOURCE_URL | jdbc:mysql://online-shop-db:3306/db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true |
| SPRING_DATASOURCE_USERNAME | root|
| SPRING_DATASOURCE_PASSWORD | [SECURE_PASSWORD] |
| SPRING_DATA_REDIS_HOST | online-shop-redis |
| SPRING_DATA_REDIS_PORT | 6379 |
| APP_JWT_SECRET | [64_CHAR_RANDOM_STRING] |
| APP_JWT_ACCESS_EXPIRATION_MS | 900000 |
| APP_JWT_REFRESH_EXPIRATION_MS | 604800000 |
| APP_CORS_ALLOWED_ORIGINS | http://localhost:3000,https://mibyll.com |
| GOOGLE_CLIENT_ID | [GOOGLE_CLIENT_ID] |
| GOOGLE_CLIENT_SECRET | [GOOGLE_CLIENT_SECRET] |
| RESEND_API_KEY | [RESEND_API_KEY] |
| CLOUDFLARE_TURNSTILE_SECRET_KEY | [TURNSTILE_SECRET] |
| APP_ADMIN_EMAIL | admin@mibyll.com |
| APP_ADMIN_PASSWORD | [SECURE_ADMIN_PASSWORD] |

---

## 3. Frontend Application

- Container Name: `online-shop-frontend`
- Dockerfile Path: `Frontend/Dockerfile`
- Bind Ports: `80:8080`
- Run Options: `--network internal`

### Build Arguments (Passed at build time):
| Variable | Value |
| --- | --- |
| VITE_API_URL | /api |
| VITE_TURNSTILE_SITE_KEY | [TURNSTILE_SITE_KEY] |

## Local Development Execution Order

To avoid service connection retries or boot-up failures, initialize and run the containers in the following order:

- 1. Create shared network: `docker network create internal`
- 2. Database and Cache instances (`online-shop-db` & `online-shop-redis`)
- 3. Spring Boot Application (`online-shop-backend`)
- 4. React Application (`online-shop-frontend`)

---

## 4. API Documentation

The system exposes the following main REST endpoints:
*   `POST /api/auth/login`: Authenticates user and returns Access + Refresh Tokens.
*   `POST /api/auth/register`: Creates a new user (Requires Cloudflare Turnstile token).
*   `POST /api/auth/refresh`: Rotates the Refresh Token and issues a new Access Token.
*   `GET /api/products`: Retrieves paginated product catalog with filtering and sorting.
*   `POST /api/orders`: Places an order, calculates dynamic shipping, and clears the cart.
*   `GET /api/admin/dashboard`: Returns revenue, top products, and KPI metrics.
*   `PATCH /api/admin/orders/{id}/status`: Updates order state (triggers transactional emails).

---

## 5. Authentication & Security Architecture

*   **JWT Rotation:** Access tokens expire in 15 minutes. Refresh tokens expire in 7 days. Refresh tokens are securely hashed (SHA-256) in the database. Upon use, the old refresh token is revoked, and a new one is issued.
*   **Rate Limiting:** A Redis-backed Bucket4j filter protects `/auth/login`, `/auth/register`, and `/api/upload` from brute-force attacks (max 10 requests per minute per IP).
*   **Bot Protection:** Cloudflare Turnstile (Invisible mode) is integrated on the frontend and validated server-side during login and registration.
*   **OAuth2 Security:** Google OAuth automatically links accounts only if the email is verified, preventing account pre-hijacking attacks.

## 6. E-Commerce Business Logic & State Transitions

*   **Dynamic Shipping:** Calculated during checkout based on the Admin's configured location vs. the Customer's provided city/country. Rates are categorized as Local, Domestic, or International.
*   **Order State Machine:** Strict transitions: `PENDING -> CONFIRMED -> SHIPPED -> DELIVERED`. Orders can be `CANCELLED` (restoring stock) or `REFUNDED` (handled via admin approval).
*   **Refund Policy:** Customers can request refunds within 3 days of delivery. If rejected, they have a 2-day window to re-request.
*   **Inventory Control:** Uses JPA `@Version` optimistic locking during checkout to prevent race conditions and overselling.

## 7. Instructions for Demonstrating Main Scenarios

1.  **New User Onboarding:** Visit the site in an incognito window. The Zara-style location modal will appear. Select a country (prices convert via live API) and language.
2.  **Registration & Bot Protection:** Sign up. The invisible Cloudflare Turnstile widget will challenge the request in the background. If you block the script, registration will fail gracefully.
3.  **Checkout & Shipping:** Add a product to the cart. Proceed to checkout. Change the shipping country and watch the shipping cost recalculate in real-time based on the Admin's location.
4.  **Admin Management:** Log in with the bootstrapped admin account. Go to `Admin > Orders`. Change an order to `CONFIRMED`. Check the backend console logs to verify a transactional email was triggered via Resend.
5.  **Token Refresh:** Stay on the app for 15+ minutes. Click around. The Axios interceptor will silently use the refresh token to fetch a new access token without logging you out.

---

## 8. Assumptions / Questions / Requirement Issues

- **Test Mode Emails**: Since a custom domain was not immediately available, Resend is configured with `RESEND_TEST_MODE=true`. This routes all emails to a single test inbox while preserving the intended recipient in the email subject for verification.
- **CORS & Reverse Proxy**: The backend trusts the `X-Forwarded-*` headers passed by Nginx to correctly generate OAuth2 redirect URIs and resolve the real client IP for rate limiting.
- **Image Uploads**: User and admin uploads are restricted via server-side extension allowlisting (`.jpg`, `.png`, `.mp4`, etc.) and UUID renaming to prevent path traversal and RCE attacks.
- **Database Seeding**: The `DataSeeder` only creates the initial Admin account if the database is empty and `APP_ADMIN_EMAIL` is provided. No dummy products or customers are seeded in production.

## 9. Major Architectural Decisions

- **Decoupled Architecture**: The React frontend is strictly separated from the Spring Boot API, communicating exclusively via REST.
- **Event-Driven Emails**: Email notifications use Spring's `@TransactionalEventListener(phase = AFTER_COMMIT)`. This ensures emails are only sent if the database transaction (e.g., placing an order) successfully commits.
- **Security-First Dependencies**: Strict version pinning in `pom.xml` overrides vulnerable transitive dependencies (e.g., Jackson, Netty, Tomcat) to ensure the build passes security scans (Mend.io / Snyk).
- **Non-Root Docker Images**: Both the Nginx frontend and Spring Boot backend containers run as non-root users to minimize the blast radius of any container breakout.

## 10. AI / Tool Usage

- AI-assisted coding tools were used to audit the codebase for OWASP Top 10 vulnerabilities (IDOR, JWT misconfigurations, XSS), generate the Docker Compose/Render Blueprint files, and resolve complex dependency conflicts in the Maven build. All business logic and architectural decisions were reviewed, understood, and implemented by the developer.