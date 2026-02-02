# Boring but solid

Backend chat that’s easy to build, easy to deploy, and easy for React + Flutter to integrate.

## 0) Goal and rules (must-haves)

* Private 1:1 conversations (start simple; rooms/group chat can be later).
* **Only the 2 participants** can see/send messages in their conversation.
* **Admin can retrieve full text conversation** (for support/compliance).
* **Either participant can end a conversation permanently**:

  * Once ended: no more messages can ever be sent
  * Not re-openable (irreversible)
* Secure by default:

  * Strong auth, strict authorization checks, audit logs, rate limiting basics, safe storage.

---

## 1) Tech stack decisions (keep it simple)

* Spring Boot starters:

  * `spring-boot-starter-websocket` (STOMP)
  * `spring-boot-starter-security`
  * `spring-boot-starter-web` (REST)
  * `spring-boot-starter-data-jpa`
* DB: PostgreSQL
* Migrations: Flyway
* Docker + Docker Compose for local and deployment
* Redis Pub/Sub
* broker relay

---

## 2) Core data model (DB tables)

### Users (usually already exists)

* `users`: id, username/email/phone, status, created_at, etc.

### Conversations

* `conversations`

  * `id` (UUID)
  * `participant_a_id` (FK users)
  * `participant_b_id` (FK users)
  * `status` ENUM: `OPEN`, `CLOSED`
  * `closed_by_user_id` (nullable FK users)
  * `closed_at` (nullable)
  * `created_at`
* Unique constraint to avoid duplicates:

  * Have a computed “pair key”.

### Messages

* `messages`

  * `id` (UUID)
  * `conversation_id` (FK)
  * `sender_id` (FK users)
  * `body` (TEXT) — full text stored (admin needs it)
  * `sent_at` (timestamp)
  * `sequence` (bigint) increasing per conversation (helps ordering)
  * `client_message_id` (string, optional) for idempotency (avoid duplicates on retry)
* Indexes:

  * `(conversation_id, sequence)`
  * `(conversation_id, sent_at)`

### Audit log (security requirement)

* `audit_log`

  * who did what, when, ip/user-agent, action type (LOGIN, SEND_MESSAGE, CLOSE_CONVERSATION, ADMIN_EXPORT, etc.)
  * store minimal but useful data

---

## 3) Security design (non-negotiable)

### Authentication

* JWT access token (short-lived, e.g., 10–20 minutes)
* Refresh token (rotating, stored server-side or in DB; revoke on logout)
* Password hashing with BCrypt/Argon2 (BCrypt is fine and common)

### Authorization (the most important part)

* Every read/write to conversation/messages must enforce:

  * requester is either participant A or B
  * OR requester has `ROLE_ADMIN` (admin endpoints only)
* No “security by client”. Server must check everything.

### Transport security

* TLS in production (terminate at ingress/load balancer or directly in app)
* CORS allow only the known client origins
* WebSocket handshake must validate JWT (either:

  * token in `Authorization` header (preferred), or
  * token as query param only if absolutely needed—less ideal)

### Abuse controls

* Rate limit send message endpoint (even basic: per user per minute)
* Message max length (e.g., 2,000 or 5,000 chars)
* Reject empty messages, normalize whitespace

### Privacy / leakage prevention

* Never allow “list all conversations” for normal users.
* Conversation IDs should be UUIDs.
* Logs must not print message bodies.

---

## 4) API contract (REST) — keep clients happy

### Conversation endpoints

* `POST /api/conversations`

  * create or return existing conversation with another user
* `GET /api/conversations`

  * list current user’s conversations (id, other party, status, last message preview, last timestamp)
* `GET /api/conversations/{id}`

  * conversation metadata (verify participant)
* `POST /api/conversations/{id}/close`

  * close permanently (verify participant, status must be OPEN)
  * store `closed_by_user_id`, `closed_at`
  * return updated conversation

### Message endpoints

* `GET /api/conversations/{id}/messages?afterSequence=&limit=`

  * paginate chat history
* (Optional) `GET /api/conversations/{id}/messages/latest`

  * last N messages for faster initial load

### Admin endpoints (ROLE_ADMIN only)

* `GET /api/admin/conversations?userId=&status=&dateFrom=&dateTo=`
* `GET /api/admin/conversations/{id}/messages`
* `GET /api/admin/conversations/{id}/export`

  * returns full transcript (JSON or text)
* All admin access must write to `audit_log`.

**Deliverable:** publish OpenAPI (Swagger) so React/Flutter can generate clients easily.

---

## 5) WebSocket/STOMP contract (real-time messaging)

### WebSocket endpoint

* `/ws` (SockJS optional; only if you need fallback support)

### STOMP destinations

* Client sends messages to:

  * `/app/chat.send` (payload includes conversationId, body, clientMessageId)
* Server broadcasts to conversation topic:

  * `/topic/conversation.{conversationId}`

### Server-side checks when sending

On `/app/chat.send`:

* Validate JWT user
* Validate conversation exists
* Validate user is participant
* Validate conversation is `OPEN`
* Persist message
* Broadcast message event to `/topic/conversation.{id}`

### Message event payload (keep it stable)

* messageId, conversationId, senderId, body, sentAt, sequence

### Closing conversation over WS (optional)

* `/app/chat.close` → broadcast to `/topic/conversation.{id}` a `CONVERSATION_CLOSED` event

---

## 6) “End conversation for good” behavior (define clearly)

When a participant closes:

* Conversation `status = CLOSED`
* Set `closed_by_user_id` and `closed_at`
* Reject all future sends with a clear error code:

  * REST: `409 CONFLICT` with message “Conversation closed”
  * WS: STOMP error frame / app-level error event
* Conversation cannot be reopened (no endpoint to reopen).

(If product later wants “delete chat”, treat it separately; don’t mix it with “close”.)

---

## 7) Admin viewing requirements

Admin can:

* Search conversations by user, date range, status
* Open a conversation and read the full transcript
* Export transcript (JSON or text)

Security constraints:

* Admin endpoints protected by `ROLE_ADMIN`
* Each admin transcript view/export writes an audit record:

  * adminId, conversationId, action, timestamp

---

## 8) Testing checklist (must ship with tests)

### Unit tests

* authorization checks (participant vs non-participant)
* closing logic (OPEN → CLOSED only, no reopen)
* idempotent send with `clientMessageId` (optional but nice)

### Integration tests

* “User A cannot read User B’s other conversation”
* “After close, sending is rejected”
* “Admin can export transcript”
* WebSocket test: connect with JWT, send message, receive broadcast

### Security tests (basic)

* invalid JWT rejected on REST + WS
* CORS blocked for unknown origins

---

## 9) Deployment (easy mode)

### Deliverables

* Dockerfile for Spring Boot app
* docker-compose for local:

  * app + postgres (+ optional adminer/pgadmin)
* Configuration via environment variables:

  * DB URL/user/pass
  * JWT secret / keypair
  * CORS allowed origins
  * log level

### Observability

* `/actuator/health` and `/actuator/info` public
* other actuator endpoints secured to admin only
* structured logs (JSON if possible)

---

## 10) Client integration notes (what React/Flutter will need)

* REST:

  * login → receive access + refresh tokens
  * list conversations, fetch history, close conversation
* WebSocket:

  * connect to `/ws` using access token
  * subscribe to `/topic/conversation.{id}`
  * send to `/app/chat.send`

---

## 11) Optional enhancements (do NOT block MVP)

* Typing indicators / presence
* Read receipts
* Attachments (requires object storage)
* Multi-device session management
* Multi-instance scaling with Redis / broker relay
* Content moderation / keyword flags (admin-only visibility)

---

## Definition of Done (for MVP)

* Users can create/find a 1:1 conversation, send/receive messages in real time, load history.
* Users can **only** access their own conversations/messages.
* Alert on new messages
* Either participant can **permanently close** the conversation; no new messages afterward.
* Admin can view/export full transcripts.
* OpenAPI is published; Docker deploy works.
