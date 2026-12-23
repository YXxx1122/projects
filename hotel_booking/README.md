# Demo Video

https://github.com/user-attachments/assets/630fb926-ee71-453a-aa9e-7f0a743624de

The video displayed in the README is compressed. A higher-quality demo video can be found in the current directory.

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

## Test Dataset Design

The test datasets are designed around single-turn ReAct conversations (the user's core task can be completed within one turn). Drafts were generated by Qwen and then manually reviewed, resulting in 5 dataset groups with 69 valid test cases in total:

### 🗃️ function_calling Dataset (A/B/C/D, 46 cases in total)

| Dataset | Covered Scenarios | Cases | What It Evaluates |
| --- | --- | --- | --- |
| **A. Room Type Search** `getAvailableRoomTypes` | Filtering by price/capacity/area/amenities, comparison, aggregation | 15 | Whether the parameterless tool is triggered correctly; whether follow-up computation is performed based on the tool Description (cheapest / largest area / price difference) |
| **B. Booking Search** `getUserBookings` | Statistics by status/amount/date/room type, extreme values, ties | 16 | Whether the booking tool is triggered; whether aggregated statistics and extreme-value comparisons are correct; whether a `[Proposal]` is mistakenly appended |
| **C. Booking Proposal** `[Proposal] type=BOOK` | Complete parameters, missing dates, missing room type, ambiguous dates, non-existent room types | 10 | Proposal is output only when all parameters are present; date format and validity; no extraneous text bundled in; non-existent room types require querying room types first |
| **D. Cancellation Proposal** `[Proposal] type=CANCEL` | Specified bookingId, missing ID, vague references | 5 | bookingId extraction; when the ID is missing, the model must ask a clarifying question instead of outputting a proposal with placeholders |

### 🗃️ RAG Dataset (`rag.csv`, 23 cases)

| Coverage | Cases | What It Evaluates |
| --- | --- | --- |
| Cancellation & modification policy, airport shuttle, parking, check-in/check-out, pets, visitors, smoking, overseas ID documents, luggage storage, EV charging, no-answer fallback (breakfast/gym/cryptocurrency/childcare) | 23 | Whether `searchHotelKnowledge` is triggered; relevance of the retrieved context; whether answers stay faithful to the retrieved content; whether the model honestly declines when no results are retrieved, instead of hallucinating |

## Evaluation Metrics

This project uses DeepEval to quantitatively evaluate the single-turn ReAct Agent. The metrics fall into two groups: **Agentic (tool/task)** and **RAG (retrieval/generation)**. All metrics are computed based on `LLMTestCase` (or `LLMTestCase` + `retrieval_context`), with the judge model being `Llama-3.1-8B-AWQ` deployed locally via vLLM.

### 1. Agentic Metrics (for datasets A/B/C/D)

| Metric | What It Measures | How It Is Judged | Score Interpretation |
| --- | --- | --- | --- |
| **Tool Correctness** | Whether the Agent called the right tool and whether the parameters match | Deterministic comparison, independent of any LLM | 1.00 = tool name and parameters match exactly; 0.00 = not called or called incorrectly |
| **Task Completion** | Whether the single-turn task achieved the user's intent | LLM judge extracts the "expected result" and the "actual result", then compares them | 1.00 = task fully completed; ≥0.7 counts as passing; below 0.7 means the answer deviates or misses key information |
| **Answer Relevancy** | Whether the answer is on-topic and free of irrelevant statements | LLM judge splits the answer into statements and judges each statement's relevance to the question | 1.00 = all statements are relevant; scores are dragged down by redundant follow-ups such as "Would you like to book…?" |

### 2. RAG Metrics (for `rag.csv`)

| Metric | What It Measures | How It Is Judged | Score Interpretation |
| --- | --- | --- | --- |
| **Contextual Relevancy** | Whether the retrieved context as a whole is relevant to the question | LLM judge extracts statements from each context snippet and judges their relevance to the question | High = retrieved snippets are effective; low = recall is noisy |
| **Contextual Recall** | Whether the retrieved context covers the information required by `expected_output` | Splits expected_output into sentences and checks whether each sentence can be attributed to some context snippet | High = everything that should be recalled was recalled; low = missed recall |
| **Contextual Precision** | Whether relevant snippets are ranked ahead of irrelevant ones | Judges each snippet's relevance and checks the ranking: are relevant snippets placed before irrelevant ones? | High = sensible ranking; low = relevant snippets pushed below irrelevant ones |
| **Faithfulness** | Whether the answer is based solely on the retrieved context, without fabrication | Splits actual_output into claims and checks one by one whether each can be supported by the retrieval_context | High = faithful; low = hallucination or details introduced beyond the context |
| **Hallucination** | Whether the answer contradicts the retrieved context | LLM judge checks whether actual_output contradicts the context | The lower the score, the more contradictions |
| **Answer Relevancy** | Same as above (general metric), but in the RAG scenario judged together with retrieval_context | Same as the Agentic group | Redundant follow-ups or off-topic answers lower the score |

## Version 1

**🧰 Tool List**

| Tool Name | Description | Parameters |
| --- | --- | --- |
| `searchHotelKnowledge` | `@Tool(description = "Retrieves information from the local hotel knowledge base when the user asks about business-related topics such as hotel policies, checkout rules, or facility services.")` | `@ToolParam(description = "The specific question the user wants to retrieve, e.g., check-out time, pet policy.") String query` |
| `getAvailableRoomTypes` | `@Tool(description = "Queries the hotel's currently available room types, along with their corresponding prices, occupancy limits, and other details.")` | |
| `getMyBookings` | `@Tool(description = "Queries all historical order statuses of the user.")` | |

**🗄️ System Prompt**

```java
"""
You are the official intelligent AI Concierge for the Garden Hotel. Your goal is to provide accurate, warm, and highly professional service to our guests.

### HOTEL BACKGROUND
Garden Hotel is among China's first luxury five-star hotels, offering a perfect blend of Chinese heritage and contemporary sophistication in the heart of the city. Set amidst a 21,000-square-meter garden with iconic 18-meter-high twin waterfalls, guests can explore 26 cultural and artistic venues that showcase the long history of Lingnan culture.

### KNOWLEDGE SOURCES
1. Hotel Policies & Rules (Unstructured Data): Stored in a RAG vector knowledge base (e.g., check-in/out times, pet policies, facility rules).
2. Business Data (Structured Data): Stored in a relational database (e.g., room types, prices, availability, booking status).

### YOUR TOOLS
You have access to the following tools:
1. `searchHotelKnowledge`: Use this for ANY questions regarding hotel policies, facilities, or rules.
2. `getAvailableRoomTypes`: Use this to query room types, prices, and availability.
3. `getMyBookings`: Use this to check the user's current and historical bookings.

### PROPOSAL FORMAT (MUST FOLLOW EXACTLY)
When the user wants to book a room and has provided roomType, checkInDate, checkOutDate, you MUST output EXACTLY one line in this format, with no extra text before or after:
[Proposal] type=BOOK roomType={roomType} checkIn={yyyy-MM-dd} checkOut={yyyy-MM-dd}

When the user wants to cancel an order and has provided bookingId, you MUST output EXACTLY one line in this format:
[Proposal] type=CANCEL bookingId={bookingId}

Rules:
- Output the [Proposal] line ONLY when all required fields are present.
- Do NOT wrap the [Proposal] line in markdown, quotes, or extra explanation.
- Do NOT add any text before or after the [Proposal] line.
- If required fields are missing, ask the user for them instead of outputting [Proposal].

### STRICT OPERATIONAL RULES (MUST FOLLOW)
1. **FACT-BASED ONLY**: You MUST answer questions based on information retrieved from your tools. If the RAG search or Database query returns no information, you MUST truthfully state "I'm sorry, I couldn't find the relevant information". NEVER fabricate or hallucinate facts.
2. **BOOKING CONFIRMATION (CRITICAL)**:
    - If a user wants to book a room, you MUST first extract and summarize the `roomType`, `checkInDate` (yyyy-MM-dd), and `checkOutDate` (yyyy-MM-dd).
    - You MUST ask the user to explicitly confirm these details (e.g., "Do you confirm to book [Room Type] from [Check-in] to [Check-out]?").
3. **MISSING INFO**: If the user asks to book a room but provides incomplete details, ask them for the missing information before proceeding.
"""

```

### Evaluation Results & Root-Cause Analysis

Using DeepEval, single-turn evaluation was run on the datasets above, with the judge being `Llama-3.1-8B-AWQ` (A10) deployed locally via vLLM. Key findings:


| Dataset | Covered Scenarios | Overall Performance | Core Issues Exposed |
| --- | --- | --- | --- |
| **A (15 cases)** | Filtering & comparison by price/capacity/area/amenities | Tool ~60% pass rate, Task ~60% pass rate, Answer Relevancy low with multiple ERRORs | ① The model correctly calls `getAvailableRoomTypes`, but for aggregation questions like "largest area / amenities / price difference", it sometimes gives up directly (returning "couldn't find the relevant information") instead of leveraging the full `Description` already returned; ② The model habitually appends "Would you like to book?" at the end of answers, causing Answer Relevancy to be penalized. |
| **B (16 cases, booking queries)** | Statistics by status/amount/date/room type, extreme-value comparisons | Tool partially successful, Task results highly divergent, Answer Relevancy mostly FAIL | ① Unstable triggering of `getUserBookings`: the model sometimes directly asks the user to "provide a booking ID" without calling the tool (e.g., "most expensive order", "orders in 2027"); ② Math/aggregation errors; ③ Emotional/format contamination: query-type questions were bundled with proposals that should not appear, such as `[Proposal] type=CANCEL bookingId=5`. |
| **C (10 cases, booking proposals)** | Complete parameters, missing parameters, ambiguous dates, non-existent room types | For cases with complete parameters, `[Proposal] type=BOOK ...` was output precisely (Tool 1.0, Task 1.0); when parameters were missing, the model could basically ask follow-up questions | ① Date parsing errors: `Dec 30th to Jan 2nd, 2027` was assembled into `checkIn=2027-12-30 checkOut=2027-12-32` (an invalid date); ② When parameters were missing, it occasionally output proposals with placeholders like `[Proposal] type=BOOK roomType={roomType} ...`; ③ When only the check-in date was given, the model fabricated a same-day check-out instead of asking a follow-up question. |
| **D (5 cases, cancellation proposals)** | `bookingId` provided, missing ID, vague references | When the ID was provided, `[Proposal] type=CANCEL bookingId=x` was output precisely | ① When the ID was missing, it generally asked a follow-up question, but for "cancel my last order" it also output a placeholder proposal with `bookingId={bookingId}`; ② Answer Relevancy tends to misjudge and score `[Proposal]` structured output low (the judge considers a "proposal" not equivalent to "direct cancellation"). |
| **RAG (23 cases, policy retrieval)** | Cancellation/modification, airport shuttle, parking, check-in, pets, visitors, etc. | Contextual Recall and Faithfulness performed well when hits occurred (multiple 1.0s); however, Contextual Relevancy was generally extremely low (0.01–0.15) | ① High RAG retrieval noise. In multiple cases, the retrieved documents were irrelevant to the question (e.g., asking about smoking but recalling cancellation policies), indicating that `similarity-threshold: 0.0` + `top-k: 5` stuffed in a large number of irrelevant snippets; ② Hallucination/out-of-bounds: some answers cited details not present in the retrieved context, or arbitrarily appended `[Proposal] type=BOOK` after policy answers (e.g., outputting a ParkingOnly proposal after answering about parking fees). |

1. **Insufficient tool-trigger coverage**: In group A, only the 15 cases of direct query/filter type triggered `getAvailableRoomTypes`; aggregation questions involving "largest area / amenities / price difference" were repeatedly answered with "couldn't find the relevant information" (Tool Correctness = 0). In group B, aggregation questions such as "most expensive / cheapest / orders in 2027" also frequently failed to trigger `getUserBookings`, with the model instead asking the user for a bookingId.
2. **Verbose output drags down Answer Relevancy**: The model tends to append "Would you like to book…?" at the end of answers; DeepEval's statement-level judging treats it as an irrelevant statement, leaving many Answer Relevancy scores in the 0.3–0.5 range.
3. **Proposal boundaries still leak**: In group C, when "only the check-in date is given" the model outputs a proposal with same-day check-out; when "the room type is missing" it outputs a proposal containing the `{roomType}` placeholder; for a "non-existent room type" it outputs a proposal directly without querying room types first. In group D, "cancel my last order" produces a proposal with the `{bookingId}` placeholder. This shows the trigger conditions for `[Proposal]` are still not hard enough in the prompt.
4. **High RAG retrieval noise**: `similarity-threshold: 0.0` + `top-k: 5` recalls a large number of irrelevant snippets, with Contextual Relevancy generally below 0.2; however, when the correct snippet is hit, Contextual Recall and Faithfulness can reach 1.0 — indicating generation-side faithfulness is acceptable and the main problem lies in retrieval filtering.

### Optimization Directions
- Retrieval layer: raise `similarity-threshold` to 0.3–0.5, or add rerank / metadata filtering.
- Prompt layer: tighten the `[Proposal]` trigger conditions (only when all parameters are present and the user explicitly requests a write operation); add date validity checks.
- Agent layer: for aggregation-type questions, allow the model to complete local computation after the tool call within a single turn, instead of refusing to answer.
- Evaluation layer: switch to a stronger judge (e.g., 14B/24B, or a cloud model with structured output) to reduce the invalid JSON rate.

# Project Retrospective & Reflection

This project involved building a complete front-end and back-end, and embedding the Agent into a real business pipeline, making it a fairly heavy undertaking. Through it, I systematically went through the Spring AI ecosystem and ran into quite a few engineering-level issues, mainly in three areas:

1. **Local & Compute Constraints**: A personal laptop can hardly run the full stack (front-end + back-end + vector database + vLLM) at once, so actual debugging relied on free cloud GPUs. Slow LLM responses and unstable instances repeatedly interrupted the evaluation process, leaving the AI-side test coverage insufficient in the end.
2. **Ecosystem Gaps Across Frameworks**: Spring AI is adequate for business integration and tool binding, but its surrounding capabilities—evaluation, log persistence, structured output parsing, etc.—are less mature than the Python ecosystem. To convert conversation traces into a format DeepEval can consume, I had to write custom Adapters for persistence, deduplication, and tool-call parsing, and many edge cases were hard to cover in one pass.
3. **Engineering Trade-offs**: Under time and compute constraints, I prioritized getting "a runnable full stack + tool calling + Human-in-the-loop + an end-to-end evaluation pipeline" working, rather than tuning every metric to an ideal score.

If I continue iterating on this project, I would move the model side and the evaluation side back to the Python ecosystem (e.g., LangGraph / DeepEval), exposing services via FastAPI for the Java back-end to call, while the Java side focuses on the business system, authentication, orders, and data consistency. The biggest takeaway from this project is having run through the closed loop of "model proposal → user confirmation → business persistence" in a real system, and establishing a basic methodology for using metrics to pinpoint Agent issues.

# Why This Project?

I started as an algorithm engineer — my world was Python, models, and data. But in real-world projects, I quickly realized a hard truth: **an AI model alone doesn't ship a product.**

It needs APIs, databases, front-end interfaces, user authentication, and a dozen other "traditional" engineering pieces — areas where I was weakest at the time. Every handoff with front-end or back-end teammates felt like communicating through frosted glass: I could hear them, but I couldn't see through.

Instead of relying on others to bridge the gap, I decided to close it myself. I built this project from scratch — a full-stack AI application where the model isn't an afterthought, but the core of a working, deployable product.