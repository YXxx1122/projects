# 1. Contents

[//]: # (need to be completed in near future)

# 2. Overview

This is just like a real hotel.

**Hotel administrators** can enter room information into the system, decide whether a given room is open for booking today, and take a room offline temporarily for maintenance.

**Guests**, meanwhile, can pick a suitable room type and place a booking, and if their plans change, cancel it themselves.

The two sides log in with different accounts and use different perspectives of the system, each handling its own side of the work without crossing into the other's.

## 2.1 Architecture

![](./imgs/system_framework.png)

The system adopts a front-end/back-end separated architecture: React handles the page interaction, Spring Boot handles the business logic and data storage, and the two communicate only through HTTP interfaces.

**(1) Overall Structure**

- **Front end**: A React single-page application, built with Vite. React Router handles page navigation, and axios is used to call back-end interfaces. The browser only holds the interface and the login credential; it never touches the business rules.
- **Back end**: A Spring Boot monolithic service that exposes REST interfaces to the outside. Once a request comes in, it passes through the chain "security filter → controller → service layer → data access layer" in order, and finally reads from and writes to MySQL.
- **Data**: The MySQL database stores business data such as rooms, orders, and users.

**(2) Involved Components**

- **Back End**

    | Components | Role |
    | --- | --- |
    | Java 25 | Application Runtime |
    | Spring Boot 4.1.1 | Application framework |
    | spring-boot-starter-webmvc | Provides REST interfaces, request routing, and JSON serialization |
    | spring-boot-starter-data-jpa | ORM and data access, hiding the details of SQL |
    | mysql-connector-j | MySQL driver, loaded at runtime |
    | spring-boot-starter-security | Login authentication and access control for interfaces |
    | jjwt (api / impl / jackson, 0.11.5) | Generates and verifies JWTs, used as a stateless login credential |
    | spring-boot-starter-validation | Validates request parameters and rejects invalid input |
    | jackson-databind | JSON serialization; both the request/response payloads and the JWT payload depend on it |
    | lombok | Generates getters and setters at compile time, cutting down on boilerplate |

- **Front End**

    | Components | Role |
    | --- | --- |
    | React 19 + React DOM | Page rendering and component-based development |
    | Vite 8 | Hot module replacement during development and production bundling |
    | react-router-dom 7 | Front-end routing; switches between the admin side and the user side |
    | axios | Issues HTTP requests in a unified way, allowing tokens and errors to be handled in one place |

- **Database**: MySQL 8.4.11

## 2.2 Project Characteristics

- **Business divided by role**: Administrators and users each follow their own independent flow, with two separate route sets on the front end and accounts stored in separate tables in the database, so the permission boundary runs all the way from the page down to the data layer.
- **Strict DTO isolation**: Interfaces only accept and return dedicated DTOs; entity objects never appear in request or response parameters, so the database structure is not exposed through the interfaces.
- **Overbooking prevention**: Allocation never trusts a read. Each candidate room is claimed with one conditional `UPDATE ... WHERE version = ?` against a `@Version` column, so the database decides which concurrent request wins; the request that loses simply moves on to the next free room instead of failing the booking.
- **JWT authentication**: A token serves as the credential and is validated on the server before access is granted; the token is deleted when the user logs out, which revokes it immediately, with expiry as a fallback.
- **Logging**: Key business points and exceptions are recorded, making it easy to diagnose problems and trace online behavior.
- **Layered exception handling**: Utility classes catch exceptions and return safe defaults so the flow can continue; the service layer throws as soon as a rule is violated; a global interceptor finally converts every exception into a standard response.

# 3. Database Schema Design

## 3.1 Entity-Relationship diagram

<img src="./imgs/E-R.png" alt="ER Diagram">

## 3.2 Table Field Details

### 3.2.1 `admins` (MySQL) / `Admin` (Java Class)

| Field Name (MySQL / Java) | Data Type (MySQL / Java) | Constraint | Description |
| --- | --- | --- | --- |
| `id` / `id` | BIGINT / Long | PK, Auto Increment | Unique identifier of the administrator |
| `user_name` / `userName` | VARCHAR / String | NOT NULL, UNIQUE | Login account (natural key, immutable) |
| `email` / `email` | VARCHAR / String | NOT NULL, UNIQUE | Contact email |
| `password` / `password` | VARCHAR / String | NOT NULL | Login password, hashed with BCrypt |

### 3.2.2 `users` (MySQL) / `User` (Java Class)

| Field Name (MySQL / Java) | Data Type (MySQL / Java) | Constraint | Description |
| --- | --- | --- | --- |
| `id` / `id` | BIGINT / Long | PK, Auto Increment | Unique user identifier |
| `user_name` / `userName` | VARCHAR / String | NOT NULL, UNIQUE | Login account (natural key, immutable) |
| `first_name` / `firstName` | VARCHAR / String | NULL | First name |
| `last_name` / `lastName` | VARCHAR / String | NULL | Last name |
| `email` / `email` | VARCHAR / String | NOT NULL, UNIQUE | Contact email |
| `password` / `password` | VARCHAR / String | NOT NULL | Login password, hashed with BCrypt |

### 3.2.3 `room_types` (MySQL) / `RoomType` (Java Class)

| Field Name (MySQL / Java) | Data Type (MySQL / Java) | Constraint | Description |
| --- | --- | --- | --- |
| `id` / `id` | BIGINT / Long | PK, Auto Increment | Unique identifier of the room type |
| `room_type` / `roomType` | VARCHAR / String | NOT NULL, UNIQUE | Room type name (e.g. Single, Suite) |
| `price` / `price` | DECIMAL / BigDecimal | NOT NULL | Base price per night |
| `description`/ `description` | VARCHAR / String | NULL | Description of the room type |
| `photo` / `photo` | LONGBLOB / Blob | NULL | Room type photo (stored as binary) |
| `total_guests` / `totalGuests` | INT / Integer | NOT NULL | Maximum number of guests |
| `is_available` / `isAvailable` | BIT(1) / Boolean | NOT NULL, Default 0 | Whether it is listed for booking (soft-delete flag) |

### 3.2.4 `rooms` (MySQL) / `Room` (Java Class)

| Field Name (MySQL / Java) | Data Type (MySQL / Java) | Constraint | Description |
| --- | --- | --- | --- |
| `id` / `id` | BIGINT / Long | PK, Auto Increment | Unique identifier of the room |
| `room_num` / `roomNum` | VARCHAR / String | NOT NULL, UNIQUE | Physical room number (e.g. 101, 202) |
| `room_type_id` / `roomType` | BIGINT / Long | FK, NOT NULL | ID of the room type it belongs to |
| `is_available` / `isAvailable` | BIT(1) / Boolean | NOT NULL, Default 0 | Whether it is listed for booking (soft-delete flag) |
| `version` / `version` | INT / Integer | NOT NULL, Default 0 | Optimistic-lock version. Advanced by every successful claim; managed by JPA through `@Version` and never assigned by application code |

### 3.2.5 `bookings` (MySQL) / `Booking` (Java Class)

| Field Name (MySQL / Java) | Data Type (MySQL / Java) | Constraint | Description |
| --- | --- | --- | --- |
| `booking_id` / `bookingId` | BIGINT / Long | PK, Auto Increment | Unique identifier of the booking |
| `user_id` / `user` | BIGINT / Long | FK, NOT NULL | The user who placed the booking |
| `room_id` / `room` | BIGINT / Long | FK, NOT NULL | The physical room assigned |
| `check_in_date` / `checkInDate` | DATE / LocalDate | NOT NULL | Check-in date |
| `check_out_date` / `checkOutDate` | DATE / LocalDate | NOT NULL | Check-out date |
| `total_price` / `totalPrice` | DECIMAL / BigDecimal | NOT NULL | Total price of the booking |
| `status` / `status` | ENUM / BookingStatus | NOT NULL | Booking status (PENDING / CHECKED_IN / COMPLETED / CANCELLED) |
| `room_type_snapshot` / `roomTypeSnapshot` | VARCHAR / String | NOT NULL | Data snapshot: room type name at the time of booking |
| `room_price_snapshot` / `roomPriceSnapshot` | DECIMAL / BigDecimal | NOT NULL | Data snapshot: room type unit price at the time of booking |

### 3.2.6 Special Design Notes

**(1) Snapshot mechanism in the `Booking` table**

- **Design rationale**: To guarantee that historical transaction data stays immutable.
- **Business value**: When a room type's price changes (`RoomType.price`) in the future, a booking that relies on live lookups through foreign keys would show the wrong amount when a user reviews their history. To prevent this, the room type name and unit price are frozen as a redundant copy into `roomTypeSnapshot` and `roomPriceSnapshot` at the moment the booking is placed. This ensures that even if the physical room is deleted or the room type information is later modified, the historical booking still stands as an absolute financial record.

**(2) Soft-delete and safe-listing flow for rooms**

- **Design rationale**: To protect data integrity and to prevent configuration errors on the administrator's side (such as missing price or photo) from polluting what the front end displays.
- **Business value**: Both `RoomType` and `Room` use the `isAvailable` field to control soft-delete status, and the value defaults to `false` (draft state). A newly created room or room type is therefore invisible to guests; the administrator must finish configuring all details in the back office, verify them, and then manually set the flag to `true` (listed). This not only provides the soft-delete behavior that preserves historical booking information when a room is taken off the shelf, but also prevents dirty data from ever being exposed to users.

**(3) Row version on `rooms` for allocation**

- **Design rationale**: Guarantee that the same physical room is never assigned to two overlapping bookings when requests arrive concurrently.
- **Business value**: `rooms` carries a `version` column annotated with `@Version`. Allocation deliberately does not rely on JPA's dirty checking: a booking flow that only reads the room emits no `UPDATE`, so the version comparison would never execute and the "lock" would be decorative. The claim is instead written explicitly as `UPDATE rooms SET version = version + 1 WHERE id = ? AND version = ?`, which lets the row lock and the version predicate decide the winner inside one statement. The value is never assigned by application code — only `claimRoom()` advances it, and its type stays `Integer` so that a `NULL` from a legacy row can be normalised to `0` in the service layer.

# 4. Core Functions Description

## 4.1 Three classes of API

All endpoints fall into one of three classes according to the identity required to call them.

| API Class | Example Paths | Filter-chain Rule | Required Identity |
| --- | --- | --- | --- |
| Public | `/public/**` | `permitAll()` | None — no token required |
| User | `/user/**` | `/user/login`, `/user/register` are `permitAll()`; other paths require `authenticated()` plus `@PreAuthorize` | A valid JWT holding `ROLE_USER` |
| Admin | `/admin/**` | `/admin/login` is `permitAll()`; other paths require `authenticated()` plus `@PreAuthorize` | A valid JWT holding `ROLE_ADMIN` |

**Two layers work together:**
1. URL-level rules in `SecurityFilterChain` decide whether a request is authenticated at all
2. method-level `@PreAuthorize` (enabled by `@EnableMethodSecurity`) decides which role may execute it.
3. Public endpoints stop at the first layer; the other two must pass both.

## 4.2 Authentication and Authorization (JWT)

### 4.2.1 Login and token issuance

1. The client posts the account and password to `/user/login` or `/admin/login`. Both paths are `permitAll()`, so the JWT filter does not block them.
2. The matching `DaoAuthenticationProvider` (`userAuthProvider` or `adminAuthProvider`) calls its own `UserDetailsService` — `userDetailsService` queries the `users` table, `adminDetailsService` queries the `admins` table — and wraps the result into `UserDetails` or `AdminDetails`, which hard-code `ROLE_USER` and `ROLE_ADMIN` respectively.
3. The password is compared with `BCryptPasswordEncoder.matches()`, never by string equality.
4. On success, `JwtUtils.generateTokenForUser()` builds the token: `subject` = username, claim `roles` = the authority list, `issuedAt`, `expiration` = `auth.token.expirationInMils`, signed with **HS256** using the Base64-decoded secret from `auth.token.jwtSecret`.
5. The token is returned in the response body. The server keeps no session — `SessionCreationPolicy.STATELESS`, and CSRF is disabled because the credential travels in a header rather than a cookie.

### 4.2.2 Per-request verification

Every later request passes through `AuthTokenFilter`, a `OncePerRequestFilter` registered before `UsernamePasswordAuthenticationFilter`.

1. `parseJwt()` reads the `Authorization` header and accepts only the `Bearer ` prefix; anything else yields no token.
2. If no token exists, the filter simply continues the chain and lets the authorization rules decide — a public path is served, a protected path is rejected by `JwtAuthEntryPoint` with `401`.
3. If a token exists, `validateToken()` verifies the signature and the expiration date. Any failure is wrapped into a `JwtException`.
4. The filter then reads `subject` (username) and the `roles` claim, and chooses the corresponding service: `ROLE_ADMIN` → `AdminDetailsService`, otherwise `UserDetailsService`.
5. The account is reloaded from the database, so the authorities placed into `SecurityContextHolder` come from the stored record, not from the token payload. The `UsernamePasswordAuthenticationToken` is finally stored in the security context.
6. The chain continues. The request is now either served, or rejected by the role check with `403`.

### 4.2.3 Failure responses

| Situation | HTTP status | Body | Produced by |
| --- | --- | --- | --- |
| No token on a protected path | `401` | `{"error":"Unauthorized","message":"You may login and try again!"}` | `JwtAuthEntryPoint` |
| Invalid signature, malformed or expired token | `401` | `{"error":"Invalid or expired token"}` | `AuthTokenFilter` |
| Authenticated but the role is insufficient | `403` | — | `@PreAuthorize` |
| Unexpected error during authentication | `500` | `{"error":"Authentication failed"}` | `AuthTokenFilter` |

Every failure returns a uniform JSON body, so the front end never receives a raw Java stack trace.

## 4.3 Basic Business Functions

### 4.3.1 Public Functions

Base path: `/public`. These endpoints are permitted by the security filter chain and require no token.

| Method | Endpoint | Request Body | Response Body | Status | Description |
| --- | --- | --- | --- | --- | --- |
| `GET` | `/room_types` | — | Array of `PublicRoomTypeCheckResponse` | `200` | List all available room types for public display |

### 4.3.2 User Business Functions

Base path: `/user`.

1. These endpoints require a valid JWT carrying `ROLE_USER`.

    | Method | Endpoint | Request Body | Response Body | Status | Description |
    | --- | --- | --- | --- | --- | --- |
    | `GET` | `/my_bookings` | - | Array of `UserBookingCheckResponse` | `200` | List user's all history bookings |
    | `POST` | `/book_room` | `UserBookRoomRequest` | booking succeed message | `200` | Process the user booking request |
    | `PUT` | `/cancel_booking/{bookingId}` | - | cancel succeed message | `200` | Process the user cancel booking request |

2. `/register` is permitted by the security filter chain (`permitAll()`), so it is reachable without any token — registration happen before a JWT exists.

    | Method | Endpoint | Request Body | Response Body | Status | Description |
    | --- | --- | --- | --- | --- | --- |
    | `POST` | `/register` | `UserRegisterRequest` | registration succeed message | `200` | Process the user registration request |

**Design highlights:**

1. **Booking Flow (`/book_room`)**

    The booking operation runs inside a single transaction (`@Transactional(rollbackFor = Exception.class)`) and executes six steps.

   - **Resolve the user by proxy.** `userRepository.getReferenceById(userId)` returns a JPA reference instead of loading the full entity — the booking only needs the user's identifier, so no extra query is issued.
   - **Validate the dates.** Check-in must not fall in the past, and check-out must be later than check-in; both violations raise immediately.
   - **Resolve and verify the room type.** The room type is looked up by name; a missing record or a room type whose `isAvailable` is `false` is rejected before any allocation happens.
   - **Claim a physical room.** Candidates are the room type's own rooms whose `isAvailable` is `true`, minus every room already occupied within the requested window — fetched in **one** query to avoid an N+1 pattern. The candidates are then shuffled, and each one is claimed in turn with the conditional update described in highlight 3: the first room whose statement affects a row is reserved, while a room that affects zero rows was taken by a competing request and the loop simply moves on to the next candidate. Running out of candidates is the only failure case, and it means the room type really is sold out for those dates.
   - **Price the booking.** `totalPrice = room type unit price × nights`, where nights come from `ChronoUnit.DAYS` between the two dates.
   - **Freeze the snapshot and persist.** The booking is created with status `PENDING`, together with `roomTypeSnapshot` and `roomPriceSnapshot` captured at that moment, then saved.

2. **Cancellation Flow (`/cancel_booking/{bookingId}`)**

    Cancellation is guarded by three checks in sequence, all inside one transaction.

   - **Locate the booking.** `findById(bookingId)` either returns the record or fails with *booking not found*.
   - **Verify ownership (horizontal privilege check).** The booking's `user.id` is compared with the caller's `userId` extracted from the JWT; a mismatch is rejected before any state is touched.
   - **Verify the state machine.** A booking that is already `CANCELLED`, `CHECKED_IN` or `COMPLETED` cannot be cancelled again.
   - **Soft-delete.** The status is set to `CANCELLED` and persisted; the row is kept, so the record still serves as historical and financial evidence.

    Why the ownership check is necessary?
   
   - A valid JWT only proves *who the caller is* — it does not prove that the caller owns the booking named in the request. Since `bookingId` travels in the request and is an easily guessed sequential value, an authenticated user could otherwise submit a token issued to their own account together with somebody else's booking identifier and cancel a reservation that is not theirs.
   - This is a **horizontal privilege escalation** (IDOR / broken object-level authorization) pattern: the attacker never needs to steal credentials or forge a token — a legitimate token issued to their own account is enough, because the endpoint trusts the identity check performed by the filter and stops there.
   - The explicit `booking.user.id == caller.userId` comparison closes that gap: authentication answers *"is this a logged-in user?"*, and this check answers *"is this **that user's** resource?"*. The two questions must be answered separately, otherwise every authenticated user has implicit write access to every other user's data.

3. **Overbooking is prevented by the database, not by the application**

    ![](./imgs/overbooking.png)

    - **The read is never trusted.** The candidate list, the occupied-room query and the `version` values all come from a snapshot taken near the start of the transaction. By the time the booking is written another request may already hold that room, so the snapshot is treated as a hint rather than as a fact.
    - **One statement settles the race.** `RoomRepository.claimRoom()` issues `UPDATE rooms SET version = version + 1 WHERE id = :roomId AND version = :expectedVersion`. MySQL evaluates the predicate and the increment inside a single row lock, so of several concurrent statements on the same row exactly one can affect a row: `1` means the room now belongs to this booking, `0` means somebody was faster.
    - **A lost race is not an error.** Because the loser receives `0` instead of an exception, the transaction stays healthy and the loop continues with the next candidate. Nothing is marked rollback-only and the client does not have to retry, so a room type with five free rooms can serve five simultaneous guests instead of failing four of them.
    - **Shuffling removes the herd effect.** Candidates are shuffled before the loop; otherwise every concurrent request would start from the lowest room id and collide on the same first candidate, turning one free room into four avoidable failures.
    - **`@Version` alone would not have worked.** An earlier version relied on JPA's dirty checking to emit the `UPDATE`. It silently produces no statement when no field changed, and it surfaces a conflict only at commit time — outside the `try` block that was meant to catch it. Writing the conditional update explicitly makes the check observable at the exact moment it matters.
    - **The invariant holds under any interleaving.** `rooms.version` advances exactly once per successful claim, and two bookings whose date ranges overlap can never carry the same `room_id`.

### 4.3.3 Admin Business Functions

Base path: `/admin`. These endpoints require a valid JWT carrying `ROLE_ADMIN`.

| Method | Endpoint | Request Body | Response Body | Status | Description |
| --- | --- | --- | --- | --- | --- |
| `GET` | `/all_bookings` | - | Array of `AdminBookingCheckResponse` | `200` | Retrieve all bookings of the whole system |
| `GET` | `/all_room_types` | - | Array of `AdminRoomTypeCheckResponse` | `200` | List all room types, including disabled ones |
| `POST` | `/room_type/add` | `AdminRoomTypeAddRequest` (multipart) | plain text success message | `200` | Process the room type creation request |
| `POST` | `/room_type/update/{roomTypeId}` | `AdminRoomTypeUpdateRequest` (multipart) | plain text success message | `200` | Process the room type partial update request |
| `PUT` | `/room_type/enable/{roomTypeId}` | - | plain text success message | `200` | Make the room type available for booking |
| `PUT` | `/room_type/disable/{roomTypeId}` | - | plain text success message | `200` | Take the room type offline |
| `GET` | `/all_rooms` | - | Array of `AdminRoomCheckResponse` | `200` | List all physical rooms, including disabled ones |
| `POST` | `/room/add` | `AdminRoomAddRequest` (JSON) | plain text success message | `200` | Process the physical room creation request |
| `POST` | `/room/update/{roomId}` | `AdminRoomUpdateRequest` (JSON) | plain text success message | `200` | Process the physical room partial update request |
| `PUT` | `/room/enable/{roomId}` | - | plain text success message | `200` | Make the room available and enable its room type |
| `PUT` | `/room/disable/{roomId}` | - | plain text success message | `200` | Take the room offline |
| `PUT` | `/booking/check_in/{bookingId}` | - | plain text success message | `200` | Advance the booking status from PENDING to CHECKED_IN |
| `PUT` | `/booking/completed/{bookingId}` | - | plain text success message | `200` | Advance the booking status from CHECKED_IN to COMPLETED |

### 4.3.4 Auth Functions

| Method | Endpoint | Request Body | Response Body | Status | Description |
| --- | --- | --- | --- | --- | --- |
| `POST` | `/user/login` | `LoginRequest` | `JwtResponse` | `200` | Authenticate a guest account against the users table and issue a `ROLE_USER` token |
| `POST` | `/admin/login` | `LoginRequest` | `JwtResponse` | `200` | Authenticate a staff account against the admins table and issue a `ROLE_ADMIN` token |

1. `/user/login` requires a guest account and `/admin/login` requires a staff account. Each endpoint is bound to its own `DaoAuthenticationProvider`, so an account stored in `users` cannot log in through `/admin/login` and vice versa.
2. Invalid credentials return `401` with message `error: Username or password is incorrect`, or `error: Account or password is incorrect`; in both cases `token` is `null`.

![](./imgs/auth_controller.png)

**Design highlights:**

1. **Two identity channels, one issuer**  
   `SecurityConfig` declares two `DaoAuthenticationProvider` beans. `userAuthProvider` is qualified with `userDetailsService` and reads the `users` table; `adminAuthProvider` is qualified with `adminDetailsService` and reads the `admins` table. The authority is not stored in either table: `UserDetails` hard-codes `ROLE_USER` and `AdminDetails` hard-codes `ROLE_ADMIN`, so a single account can never hold both roles, no matter what it submits.  
   Both channels then converge on the same `JwtUtils.generateTokenForUser()`; `AuthController` only selects the provider and delegates token generation.
2. **The issuer is identity-agnostic**  
   `generateTokenForUser(Authentication authentication)` reads `authentication.getName()` for the subject and one role list from `authentication.getAuthorities()` for the `roles` claim. It never casts the principal to a concrete `UserDetails` type, which is exactly why one method can serve both tables; a cast to `UserDetails` would break the admin channel at runtime.  
   The token carries four parts: `subject` = username, a `roles` claim, `issuedAt`, and `expiration` (`auth.token.expirationInMils`), signed with HS256 using the Base64-decoded `auth.token.jwtSecret` and then returned to the client in the response body.
3. **The token is a pointer, not an authority**  
   This is the part worth reading carefully in the diagram. `AuthTokenFilter` decrypts the token to obtain two facts: **who the caller claims to be**, and **which table to look up**. The `roles` claim does exactly one job: `roles.contains("ROLE_ADMIN")` decides whether `AdminDetailsService` or `UserDetailsService` is called.  
   After that, the account is reloaded, `loadUserByUsername()` rebuilds the authority list from the stored row, and only those authorities are placed into `SecurityContextHolder`. Therefore permission is never read back from the claim. Renaming, role changes, or deleted records take effect on the next request, because the claim is only a hint and the database row is the single source of truth.
4. **Stateless by construction**  
   `SessionCreationPolicy.STATELESS` and `csrf().disable()` mean there is no server-side session and no cookie to protect against CSRF: the credential lives in the `Authorization: Bearer <token>` header, which the client has to attach on every request. `AuthTokenFilter` is registered with `addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)`, so verification happens before Spring Security's own authentication filter runs.
5. **Two enforcement layers, neither redundant**  
   `SecurityConfig` decides **whether a request is authenticated at all** (`/public/**`, `/user/login`, `/admin/login`, `/user/register` → `permitAll()`; everything else → `authenticated()`). `@EnableMethodSecurity` then enables `@PreAuthorize`, which decides **which role may execute the handler**. A request missing these layers fails at the first one with `401`; a request with a valid but insufficient role fails at the second one with `403`.
6. **Every failure returns JSON, never an HTML error page**  
   `JwtAuthEntryPoint` covers the "no token on a protected path" case with `401` and `{"error": "Unauthorized", "message": "You may log in and try again!"}`. `AuthTokenFilter` covers "invalid or expired token" with `401` and `{"error": "Invalid or expired token"}`, and sends every other unexpected failure down the `catch (Exception)` branch as `500` and `{"error": "Authentication failed"}`. The front end can therefore decode a single failure shape and never receives a raw stack trace.

# 5. AI 相关

I used the vLLM template on Tencent Cloud Studio to simulate a private deployment of Qwen2.5-7B-Instruct-AWQ, which comes with free A10 GPU compute. The deployment command is:

```bash
pip install modelscope

modelscope download --model Qwen/Qwen2.5-7B-Instruct-AWQ --local_dir ./models/Qwen2.5-7B-Instruct-AWQ

vllm serve ./models/Qwen2.5-7B-Instruct-AWQ --quantization awq --host 0.0.0.0 --port 8000 --trust-remote-code --dtype auto --max-model-len {8192/16384/32768} --gpu-memory-utilization {0.6/0.9} --enable-auto-tool-choice --tool-call-parser hermes

modelscope download --model Qwen/Qwen3-Embedding-0.6B --local_dir ./models/Qwen3-Embedding-0.6B

vllm serve ./models/Qwen3-Embedding-0.6B --host 0.0.0.0 --port 8001 --gpu-memory-utilization 0.15 --max-model-len 1024 --runner pooling --convert embed

modelscope download --model LLM-Research/Meta-Llama-3.1-8B-Instruct --local_dir ./models/Meta-Llama-3.1-8B-Instruct

vllm serve ./models/Meta-Llama-3.1-8B-Instruct --served-model-name llama-judge --host 0.0.0.0 --port 8002 --max-model-len 8192 --gpu-memory-utilization 0.90
```

# 6. 前端页面设计

# 7. Usage

# 8. Future Direction

删掉数据库重新建，写个sql文件最好。测试mysql乐观锁到底能不能用。重新写bookroom功能的readme

增加用户评论，用ai进行情感分析等等

规范化返回值状态，比如200、201等等，检查readme里面说的返回状态和返回值

# 9. DTOs

1. `PublicRoomTypeCheckResponse`

   | Field | Type | Description |
   | --- | --- | --- |
   | `roomType` | `String` | Room type name |
   | `price` | `BigDecimal` | Base price per night |
   | `description` | `String` | Description of the room type |
   | `photo` | `String` | Room photo as a Base64-encoded string |
   | `totalGuests` | `Integer` | Maximum number of guests |

2. `UserBookRoomRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `roomType` | `String` | `@NotBlank` | Room type name |
   | `checkInDate` | `LocalDate` | `@NotNull` `@FutureOrPresent` | Check-in date; must not be in the past |
   | `checkOutDate` | `LocalDate` | `@NotNull` `@FutureOrPresent` | Check-out date; must not be in the past |

3. `UserRegisterRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `userName` | String | `@NotBlank` | Login account, unique across `users` |
   | `firstName` | String | — | First name |
   | `lastName` | String | — | Last name |
   | `email` | String | `@NotBlank` | Contact email, unique across `users` |
   | `password` | String | `@NotBlank` | Raw password, hashed with BCrypt before storage |

4. `UserBookingCheckResponse`

   | Field | Type | Description |
   | --- | --- | --- |
   | `id` | `Long` | Unique identifier of the booking |
   | `checkInDate` | `LocalDate` | Check-in date, ISO-8601 (`yyyy-MM-dd`) |
   | `checkOutDate` | `LocalDate` | Check-out date, ISO-8601 (`yyyy-MM-dd`) |
   | `totalPrice` | `BigDecimal` | Total price frozen at the moment the booking was placed |
   | `status` | `BookingStatus` | Current booking status: `PENDING` / `CHECKED_IN` / `COMPLETED` / `CANCELLED` |
   | `roomTypeSnapshot` | `String` | Room type name recorded at booking time |
   | `roomPriceSnapshot` | `BigDecimal` | Room type unit price recorded at booking time |

5. `AdminRoomTypeAddRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `roomType` | `String` | `@NotBlank` | Room type name, unique across room_types |
   | `price` | `BigDecimal` | `@NotNull` | Unit price per night |
   | `description` | `String` | — | Room type description |
   | `photo` | `MultipartFile` | — | Room image uploaded as a file part, stored as LONGBLOB |
   | `totalGuests` | `Integer` | `@NotNull` | Maximum number of guests the room type holds |

6. `AdminRoomTypeUpdateRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `price` | `BigDecimal` | — | New unit price; applied only when not null |
   | `description` | `String` | — | New description; applied only when it contains text |
   | `photo` | `MultipartFile` | — | Replacement image; applied only when a non-empty file is sent |
   | `totalGuests` | `Integer` | —	| New guest capacity; applied only when not null |

7. `AdminRoomAddRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `roomNum` | `String` | `@NotBlank` | Physical room number, unique across rooms |
   | `roomType` | `String` | `@NotBlank` | Name of the existing room type this room belongs to |

8. `AdminRoomUpdateRequest`

   | Field | Type | Validation | Description |
   | --- | --- | --- | --- |
   | `roomNum` | `String` | — | New room number; applied only when non-blank, must stay unique |
   | `roomType` | `String` | — | Move the room to another existing room type; applied only when not null |

9. `AdminBookingCheckResponse`

   | Field | Type | Description |
   | --- | --- | --- |
   | `bookingId` | `Long` | Unique identifier of the booking |
   | `userName` | `String` | Login account of the guest who placed the booking |
   | `userLastName` | `String` | Last name of the guest |
   | `userEmail` | `String` | Contact email of the guest |
   | `roomDto` | `AdminRoomCheckResponse` | Nested physical room assigned to the booking |
   | `checkInDate` | `LocalDate` | Check-in date, ISO-8601 (yyyy-MM-dd) |
   | `checkOutDate` | `LocalDate` | Check-out date, ISO-8601 (yyyy-MM-dd) |
   | `totalPrice` | `BigDecimal` | Total price frozen at the moment the booking was placed |
   | `status` | `BookingStatus` | Current booking status: `PENDING` / `CHECKED_IN` / `COMPLETED` / `CANCELLED` |
   | `roomTypeSnapshot` | `String` | Room type name recorded at booking time |
   | `roomPriceSnapshot` | `BigDecimal` | Room type unit price recorded at booking time |

10. `AdminRoomCheckResponse`

   | Field | Type | Description |
   | --- | --- | --- |
   | `id` | `Long` | Unique identifier of the room |
   | `roomNum` | `String` | Physical room number |
   | `roomTypeDto` | `AdminRoomTypeCheckResponse` | Nested room type this room belongs to |
   | `isAvailable` | `Boolean` | Availability flag; false means the room is offline |

11. `AdminRoomTypeCheckResponse`

   | Field | Type | Description |
   | --- | --- | --- |
   | `id` | `Long` | Unique identifier of the room type |
   | `roomType` | `String` | Room type name |
   | `price` | `BigDecimal` | Unit price per night |
   | `description` | `String` | Room type description |
   | `photo` | `String` | Room image encoded as a Base64 string |
   | `totalGuests` | `Integer` | Maximum number of guests the room type holds |
   | `isAvailable` | `Boolean` | Availability flag; false means the room type is offline or still a draft |

12. `LoginRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `username` | `String` | `@NotBlank` | Login account; matched against user_name in `users` table or `admins` table |
    | `password` | `String` | `@NotBlank` | Raw password; compared inside `DaoAuthenticationProvider` through `BCryptPasswordEncoder.matches()`, never compared as plain strings |

13. `JwtResponse`

    | Field | Type | Description |
    | --- | --- | --- |
    | `message` | `String` | Login Successful on success; error: <reason> on failure |
    | `token` | `String` | The signed JWT, present on success and null on failure |
