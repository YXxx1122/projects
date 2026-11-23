# 1. Contents

[//]: # (need to be completed in near future)

# 2. Overview

This is just like a real hotel.

**Hotel administrators** can enter room information into the system, decide whether a given room is open for booking today, and take a room offline temporarily for maintenance.

**Guests**, meanwhile, can pick a suitable room type and place a booking, and if their plans change, cancel it themselves.

The two sides log in with different accounts and use different perspectives of the system, each handling its own side of the work without crossing into the other's.

## 2.1 Architecture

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
- **Overbooking prevention**: Concurrency is controlled with MySQL optimistic locking, so the same room cannot be sold twice.
- **JWT authentication**: A token serves as the credential and is validated on the server before access is granted; the token is deleted when the user logs out, which revokes it immediately, with expiry as a fallback.
- **Logging**: Key business points and exceptions are recorded, making it easy to diagnose problems and trace online behavior.
- **Layered exception handling**: Utility classes catch exceptions and return safe defaults so the flow can continue; the service layer throws as soon as a rule is violated; a global interceptor finally converts every exception into a standard response.

# 3. Database Schema Design

## 3.1 Entity-Relationship diagram

<img src="./imgs/E-R.png" width="400" height="400" alt="ER Diagram">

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
2. The matching `DaoAuthenticationProvider` (`userAuthProvider` or `adminAuthProvider`) calls its own `UserDetailsService` — `userDetailsService` queries the `users` table, `adminDetailsService` queries the `admins` table — and wraps the result into `HotelUserDetails` or `HotelAdminDetails`, which hard-code `ROLE_USER` and `ROLE_ADMIN` respectively.
3. The password is compared with `BCryptPasswordEncoder.matches()`, never by string equality.
4. On success, `JwtUtils.generateTokenForUser()` builds the token: `subject` = username, claim `roles` = the authority list, `issuedAt`, `expiration` = `auth.token.expirationInMils`, signed with **HS256** using the Base64-decoded secret from `auth.token.jwtSecret`.
5. The token is returned in the response body. The server keeps no session — `SessionCreationPolicy.STATELESS`, and CSRF is disabled because the credential travels in a header rather than a cookie.

### 4.2.2 Per-request verification

Every later request passes through `AuthTokenFilter`, a `OncePerRequestFilter` registered before `UsernamePasswordAuthenticationFilter`.

1. `parseJwt()` reads the `Authorization` header and accepts only the `Bearer ` prefix; anything else yields no token.
2. If no token exists, the filter simply continues the chain and lets the authorization rules decide — a public path is served, a protected path is rejected by `JwtAuthEntryPoint` with `401`.
3. If a token exists, `validateToken()` verifies the signature and the expiration date. Any failure is wrapped into a `JwtException`.
4. The filter then reads `subject` (username) and the `roles` claim, and chooses the corresponding service: `ROLE_ADMIN` → `HotelAdminDetailsService`, otherwise `HotelUserDetailsService`.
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

### 4.2.4 Authentication flow

<img src="./imgs/jwt-flow.png" width="860" alt="JWT Authentication Flow">


[//]: # (这一段JWT流程4.1-4.2还需要改进，回头看吧，以下是豆包给的建议)
[//]: # (## 写文档前必须处理的三件事)

[//]: # ()
[//]: # (这几处如果直接写进项目书而不先处理，评审时容易被追问或质疑：)

[//]: # ()
[//]: # (**1. 2.2 里「token 在 Redis 中留存，登出即删除」与这 8 个类对不上。** 这几个安全类里没有任何 Redis 调用，`JwtUtils` 只做纯 JWT 签发与校验。如果登出逻辑在别的 `LogoutController` 或 `TokenService` 里，那就没问题，把那个类也找出来核对；如果还没写，建议把 2.2 那句话暂时删掉或改成「登出由前端清除本地 token，服务端依靠过期时间自然失效」——否则文档描述的能力比代码多，是明显的减分项。)

[//]: # ()
[//]: # (**2. 非匿名接口的角色隔离完全依赖 `@PreAuthorize`。** `HotelConfig` 的 URL 规则只有 `anyRequest&#40;&#41;.authenticated&#40;&#41;`，没有 `hasRole` 之类的路径级约束。也就是说，只要某个 `/admin/**` 方法忘了加注解，普通用户拿着自己的合法 token 就能调通。这是这个设计里唯一的真实风险点，建议二选一：要么给 `/admin/**` 加 `.requestMatchers&#40;"/admin/**"&#41;.hasRole&#40;"ADMIN"&#41;` 做兜底，要么在文档里明确写「角色约束由方法级注解保证」，并说明你已逐个核对过。)

[//]: # ()
[//]: # (**3. 未知账号的 token 会返回 500 而不是 401。** `loadUserByUsername` 抛出的 `UsernameNotFoundException` 属于 `Exception`，会落到 `catch &#40;Exception e&#41;` 分支，返回 `{"error":"Authentication failed"}` + 500。语义上这更像 401/403。只需把 `UsernameNotFoundException` 挪到单独的 catch 里返回 401 即可，也可以在编译阶段就给出修正。)

[//]: # ()
[//]: # (顺带一个小优化：`validateToken` 内部已经解析了一遍，紧接着又调 `getUsernameFromToken` 和 `getRolesFromToken`，同一个 token 被解析了三次。改成解析一次、取出 `Claims` 再取值，性能和可读性都会更好。)

[//]: # ()
[//]: # (需要的话，我可以把这个 Mermaid 图渲染成 PNG 给你放进 `imgs`，方便打印或转 Word；或者你把 Controller 发我，我接着把接口文档那一节写完。)


## 4.3 Basic Business Functions

### 4.3.1 Public Functions

#### 4.3.1.1 Endpoints

Base path: `/public`. These endpoints are permitted by the security filter chain and require no token.

| Method | Endpoint | Request Body | Response Body | Status | Description |
| --- | --- | --- | --- | --- | --- |
| `GET` | `/room_types` | — | Array of `PublicRoomTypeCheckResponse` | `200` | List all available room types for public display |

#### 4.3.1.2 Response fields
    
1. `PublicRoomTypeCheckResponse`

    | Field | Type | Description |
    | --- | --- | --- |
    | `roomType` | `String` | Room type name |
    | `price` | `BigDecimal` | Base price per night |
    | `description` | `String` | Description of the room type |
    | `photo` | `String` | Room photo as a Base64-encoded string |
    | `totalGuests` | `Integer` | Maximum number of guests |

### 4.3.2 User Business Functions

#### 4.3.2.1 Endpoints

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

#### 4.3.2.2 Request fields

1. `UserBookRoomRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `roomType` | `String` | `@NotBlank` | Room type name |
    | `checkInDate` | `LocalDate` | `@NotNull` `@FutureOrPresent` | Check-in date; must not be in the past |
    | `checkOutDate` | `LocalDate` | `@NotNull` `@FutureOrPresent` | Check-out date; must not be in the past |

2. `UserRegisterRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `userName` | String | `@NotBlank` | Login account, unique across `users` |
    | `firstName` | String | — | First name |
    | `lastName` | String | — | Last name |
    | `email` | String | `@NotBlank` | Contact email, unique across `users` |
    | `password` | String | `@NotBlank` | Raw password, hashed with BCrypt before storage |

#### 4.3.2.3 Response fields

1. `UserBookingCheckResponse`

    | Field | Type | Description |
    | --- | --- | --- |
    | `id` | `Long` | Unique identifier of the booking |
    | `checkInDate` | `LocalDate` | Check-in date, ISO-8601 (`yyyy-MM-dd`) |
    | `checkOutDate` | `LocalDate` | Check-out date, ISO-8601 (`yyyy-MM-dd`) |
    | `totalPrice` | `BigDecimal` | Total price frozen at the moment the booking was placed |
    | `status` | `BookingStatus` | Current booking status: `PENDING` / `CHECKED_IN` / `COMPLETED` / `CANCELLED` |
    | `roomTypeSnapshot` | `String` | Room type name recorded at booking time |
    | `roomPriceSnapshot` | `BigDecimal` | Room type unit price recorded at booking time |

#### 4.3.2.4 Design highlights

1. **Booking Flow (`/book_room`)**

    The booking operation runs inside a single transaction (`@Transactional(rollbackFor = Exception.class)`) and executes six steps.

   - **Resolve the user by proxy.** `userRepository.getReferenceById(userId)` returns a JPA reference instead of loading the full entity — the booking only needs the user's identifier, so no extra query is issued.
   - **Validate the dates.** Check-in must not fall in the past, and check-out must be later than check-in; both violations raise immediately.
   - **Resolve and verify the room type.** The room type is looked up by name; a missing record or a room type whose `isAvailable` is `false` is rejected before any allocation happens.
   - **Assign a physical room.** Candidates are the room type's own rooms whose `isAvailable` is `true`; all rooms already occupied within the requested window are fetched in **one** query and removed from the candidate set; the first remaining room is assigned.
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

### 4.3.3 Admin Business Functions

#### 4.3.3.1 Endpoints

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

#### 4.3.3.2 Request fields

1. `AdminRoomTypeAddRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `roomType` | `String` | `@NotBlank` | Room type name, unique across room_types |
    | `price` | `BigDecimal` | `@NotNull` | Unit price per night |
    | `description` | `String` | — | Room type description |
    | `photo` | `MultipartFile` | — | Room image uploaded as a file part, stored as LONGBLOB |
    | `totalGuests` | `Integer` | `@NotNull` | Maximum number of guests the room type holds |

2. `AdminRoomTypeUpdateRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `price` | `BigDecimal` | — | New unit price; applied only when not null |
    | `description` | `String` | — | New description; applied only when it contains text |
    | `photo` | `MultipartFile` | — | Replacement image; applied only when a non-empty file is sent |
    | `totalGuests` | `Integer` | —	| New guest capacity; applied only when not null |

3. `AdminRoomAddRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `roomNum` | `String` | `@NotBlank` | Physical room number, unique across rooms |
    | `roomType` | `String` | `@NotBlank` | Name of the existing room type this room belongs to |

4. `AdminRoomUpdateRequest`

    | Field | Type | Validation | Description |
    | --- | --- | --- | --- |
    | `roomNum` | `String` | — | New room number; applied only when non-blank, must stay unique |
    | `roomType` | `String` | — | Move the room to another existing room type; applied only when not null |

#### 4.3.3.3 Response fields

1. `AdminBookingCheckResponse`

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

2. `AdminRoomCheckResponse`

    | Field | Type | Description |
    | --- | --- | --- |
    | `id` | `Long` | Unique identifier of the room |
    | `roomNum` | `String` | Physical room number |
    | `roomTypeDto` | `AdminRoomTypeCheckResponse` | Nested room type this room belongs to |
    | `isAvailable` | `Boolean` | Availability flag; false means the room is offline |

3. `AdminRoomTypeCheckResponse`

    | Field | Type | Description |
    | --- | --- | --- |
    | `id` | `Long` | Unique identifier of the room type |
    | `roomType` | `String` | Room type name |
    | `price` | `BigDecimal` | Unit price per night |
    | `description` | `String` | Room type description |
    | `photo` | `String` | Room image encoded as a Base64 string |
    | `totalGuests` | `Integer` | Maximum number of guests the room type holds |
    | `isAvailable` | `Boolean` | Availability flag; false means the room type is offline or still a draft |

### 4.3.4 Auth Functions

#### 4.3.4.1 Endpoints

# 5. AI 相关

# 6. 前端页面设计

# 7. Usage

# 8. Future Direction

增加用户评论，用ai进行情感分析等等

**3. `photo` 用 Base64 塞进 JSON，是个明确的性能坑。** 一张 300KB 的图片转成 Base64 约 400KB，房型列表返回 10 条就是 4MB 的 JSON，首屏会很慢，而且无法被浏览器缓存。常见解法有两种：

- 列表接口不返回 `photo`，改成 `photoUrl`，图片走独立接口 `/public/room_types/{id}/photo` 直接返回二进制，可缓存、可懒加载；
- 或者保留 Base64，但只在详情接口里返回，列表里给缩略图的 URL。

规范化返回值状态，比如200、201等等

把user login挪到authcontroller里面，然后在usercontroller前面加检查hasrole role_user