# Why This Project?

I started as an algorithm engineer — my world was Python, models, and data. But in real-world projects, I quickly realized a hard truth: **an AI model alone doesn't ship a product.**

It needs APIs, databases, front-end interfaces, user authentication, and a dozen other "traditional" engineering pieces — areas where I was weakest at the time. Every handoff with front-end or back-end teammates felt like communicating through frosted glass: I could hear them, but I couldn't see through.

Instead of relying on others to bridge the gap, I decided to close it myself. I built this project from scratch — a full-stack AI application where the model isn't an afterthought, but the core of a working, deployable product.

# Project Evolution

The development of this project follows a complete engineering lifecycle, from infrastructure setup to intelligent integration and core optimization:

**Phase 1**: Full-Stack Infrastructure. Built a robust, decoupled web application using Spring Boot, React, and MySQL, establishing a solid foundation for AI integration.

**Phase 2**: AI Agent & RAG Integration. Leveraged the Spring AI framework to develop an intelligent Agent with multi-turn conversation and tool-calling capabilities, deeply integrated with a Retrieval-Augmented Generation (RAG) system to bridge business data and LLMs.

**Phase 3**: Algorithm Evaluation & Tuning. Returned to the algorithmic core by implementing quantitative evaluation frameworks (e.g., DeepEval) to systematically analyze and optimize key metrics, such as RAG retrieval precision and Agent tool-calling accuracy.

# Phase 1

![](./imgs/phase1_arch.png)

**Figure: Front-end/Back-end Separated Architecture and Role Boundaries (React SPA → Spring Security Filter Chain → Controller → Service → JPA/MySQL)**

- **Backend Development**: Strictly adhered to the classic MVC layered architecture (including Controller, Service, DTO, etc.) to ensure system decoupling and robustness.
- **Frontend Development**: Proficient in core React features, including Router, event handling, and state management using Hooks.

**⭐ Highlight 1: Soft-delete and Snapshot Mechanism**

- **Soft-delete & Safe-listing Flow**: Both `RoomType` and `Room` use the `isAvailable` field to control their listing status, which defaults to `false` (draft state). Newly created room types or rooms are not exposed to end users until the administrator completes the full configuration of price, photo, capacity, etc., and manually lists them. Taking a room off the shelf only changes its status rather than physically deleting it, which preserves the referential integrity of historical bookings and prevents dirty data from polluting the user-facing display.

- **Order Snapshot Freezing**: At the moment of booking, the room type name (`roomTypeSnapshot`) and unit price (`roomPriceSnapshot`) are redundantly frozen into the booking table. Even if a room type is later repriced, renamed, or physically deleted, historical bookings still stand as immutable financial records unaffected by subsequent business data changes.

**⭐ Highlight 2: Room Allocation Algorithm**

- **N+1 Query Prevention**: Instead of the inefficient "loop over rooms and query conflicting bookings one by one" approach, the time-overlap check is pushed down to the SQL layer (`findOccupiedRoomIds`), fetching all occupied room IDs within the target period in a single query, and then filtering them in memory with Java 8 Stream API in `O(n)` complexity.

- **Per-room Atomic Claim under Concurrency**: Candidate rooms are first shuffled via `Collections.shuffle()` to avoid all concurrent requests contending for the same room (the "herd effect"); then each candidate is attempted in order via a conditional database update. The first successful claim stops the loop, while a failed claim automatically proceeds to the next candidate, turning "failure" into "try the next one".

- **Zero-Overbooking Business Semantics**: Only when all candidate rooms have been claimed by concurrent requests does the system throw "sold out for the selected dates" to the front end. Under a 50-concurrency stress test, inventory never oversells, and failed requests do not erroneously roll back other rooms' successful claims.

**⭐ Highlight 3: Optimistic Locking to Prevent Overbooking**

- **Do Not Trust the Read; the Write Decides**: The candidate list, occupied-room query, and `version` values used in allocation all come from an early snapshot within the transaction, so they serve as hints rather than facts. The real ownership arbitration is delegated to a single conditional update in the database: `UPDATE rooms SET version = version + 1 WHERE id = ? AND version = ?`.

- **Single-Statement Resolution**: MySQL performs the predicate check and the increment within a single row lock, so under concurrency exactly one request affects a row (rows = 1), while the others get 0. A request that gets 0 does not throw an exception to poison the transaction; it continues to the next candidate, keeping the transaction healthy.

- **Why JPA `@Version` dirty checking alone is insufficient**: If relying on JPA's dirty checking, a flow that only reads the room without modifying fields will not emit an `UPDATE`, rendering the optimistic lock useless. With an explicit conditional update, conflicts become observable immediately, and the lock truly takes effect.

**⭐ Highlight 4: JWT Authentication**

- **Dual-Role Stateless Authentication**: Spring Security + JWT is used to implement `ROLE_USER` and `ROLE_ADMIN` dual-channel authentication. `SecurityConfig` declares two `DaoAuthenticationProvider` beans, each bound to a separate `UserDetailsService` and separate account table for regular users and administrators, preventing cross-role access with a single account.

- **The Token is Only a Pointer**: After parsing the JWT, `AuthTokenFilter` uses the `roles` claim only to decide which account table to query; the actual authority list is rebuilt in real time from the database and placed into `SecurityContextHolder`. This means role changes and account deletions take effect on the very next request, rather than relying on irrevocable token contents.

- **Stateless & Uniform Error Responses**: `SessionCreationPolicy.STATELESS` + CSRF disabled, with credentials carried only in the `Authorization: Bearer` header. Missing, invalid, expired tokens and insufficient roles each return a uniform JSON 401/403, never exposing an HTML error page or stack trace.

**⭐ Highlight 5: Horizontal Privilege Escalation Prevention (Anti-IDOR)**

- **Authentication ≠ Authorization**: A JWT only proves "who you are", not "who owns this booking". The cancel-booking endpoint explicitly compares `booking.user.id` with the `userId` parsed from the current token within the transaction; any mismatch is rejected immediately, preventing any authenticated user from guessing a `bookingId` and cancelling someone else's booking.

- **Coordination with State Machine**: After the ownership check passes, the state transition check follows (a CANCELLED/CHECKED_IN/COMPLETED booking cannot be cancelled again), and finally the soft-delete is executed. The order of the two checks is fixed — ownership first, state second — avoiding meaningless business judgments triggered by unauthorized requests.

**🧪 Stress Test Validation (JMeter, 50 Concurrent Requests)**

- **Scenario:** Only 3 physical rooms are listed. 50 threads use the same user token to concurrently send `POST /user/book_room` requests for the same date range.

- **Result:** The Aggregate Report shows that only 3 of the 50 requests succeeded; the other 47 were rejected by business rules, with zero overbooking.

![](./imgs/jmeter_result1.png)

![](./imgs/jmeter_result2.png)

![](./imgs/mysql_result.png)

# Phase 2

**⚙️ RAG System Architecture**

![](./imgs/phase2_doc_process.png)

**Figure: RAG Document Ingestion Pipeline**

- Routing by file type: PDFs are processed via `PagePdfDocumentReader` to preserve page_number for precise page-level traceability during retrieval, while other formats (Word/PPT/TXT/HTML) are handled by `TikaDocumentReader` for generic text extraction.

- Dual-database architecture: Document metadata is stored in MySQL, while vector embeddings are persisted in pgvector.

- Embedding model: `Qwen3-Embedding-0.6B`

**⚙️ Agent System Design**

![](./imgs/phase2_agent.png)

**Figure：ReAct Agent & Human-in-the-Loop Design**

**⭐ Highlight 1: ReAct Paradigm & Tool-Centric Architecture**

- Engineered an autonomous Agent leveraging `Qwen2.5-7B-Instruct-AWQ`, strictly adhering to the ReAct (Reasoning and Acting) paradigm.

- Encapsulated RAG retrieval, inventory lookup, and order tracking as Spring AI `@Tools`, enabling dynamic, model-driven tool orchestration instead of rigid, unconditional pre-retrieval at the Service layer.

**⭐ Highlight 2: Human-in-the-Loop (HITL) Safety Mechanism**

- Enforced a strict read-only database access policy for the Agent (e.g., querying room types, policies, and historical orders).

- Implemented a "Propose-then-Confirm" workflow for write operations: the Agent outputs structured proposals (e.g., `[ACTION: PROPOSE_BOOK]`), which the frontend parses via regex to render interactive confirmation cards. Actual persistence (`POST` `/user/book_room`) occurs only upon explicit user consent.

**⭐ Highlight 3: Zero-Trust Identity Management**

- Bypassed the LLM entirely for identity resolution by extracting `HotelUserDetails.getId()` directly from the `SecurityContextHolder`, ensuring `userId` is never derived from conversation history or model output.

- Fortified the Phase 1 stateless JWT authentication and horizontal privilege escalation (BOLA/IDOR) defenses: the architecture is inherently immune to prompt injection attacks (e.g., "Use user 2's account to cancel my order"), as the underlying layer strictly enforces the authenticated user context from the JWT.

**⭐ Highlight 4: Persistent Conversational Memory & Sliding Window**

- Persistent Storage: Conversations and messages are durably stored in MySQL (`conversations`, `chat_messages`). For each request, historical messages are retrieved from the database via `conversationId`, ensuring context is preserved across service restarts and multi-instance deployments.

- Sliding Window for Token Optimization: `JpaChatMemory.get()` implements a sliding window mechanism using findLastNMessages(`conversationId`, `window`) to fetch only the most recent `appProperties.memory.maxMessages` entries. This prevents the prompt from growing indefinitely during long conversations, effectively controlling token costs. The window size is fully configurable, allowing for easy tuning based on model context limits and budget constraints.

# Phase 3

