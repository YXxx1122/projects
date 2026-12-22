# 项目演示

<video width="600" autoplay loop muted playsinline controls>
  <source src="./demo.mp4" type="video/mp4">
  您的浏览器不支持 video 标签。
</video>

# 项目演进路线

本项目的开发遵循了从底层基建到上层智能，再到核心调优的完整工程闭环：

**阶段 1**：全栈工程基建。基于 Spring Boot、React 与 MySQL，从零搭建了高可用的前后端分离业务系统，为后续 AI 能力的接入提供稳固的底层支撑。

**阶段 2**：AI Agent 与 RAG 架构落地。引入 Spring AI 框架，构建具备多轮对话与工具调用能力的智能 Agent，并深度集成 RAG（检索增强生成）系统，实现业务数据与大模型的高效交互。

**阶段 3**：算法评估与系统调优。回归算法核心，引入 DeepEval 等评估框架建立量化指标体系，针对 RAG 召回率、Agent 工具调用准确率等关键链路进行深度归因与性能调优。

# 阶段一

![](./imgs/phase1_arch.png)

**图：前后端分离架构与角色边界（React SPA → Spring Security Filter Chain → Controller → Service → JPA/MySQL）**

- **在后端开发上**，严格遵守经典的 MVC 分层架构（包含 Controller、Service、DTO 等），以保证系统的解耦和健壮性。
- **在前端方面**，主要掌握 React 的核心特性（如 Router、事件绑定和 Hooks 状态管理）。

**⭐ 亮点一：软删除和快照机制**

- **软删除与安全上架流**：`RoomType` 和 `Room` 均通过 `isAvailable` 字段控制上下架状态，默认初始为 `false`（草稿态）。新建房型或房间不会直接暴露给 C 端用户，必须由管理员完成价格、图片、容量等全部配置后手动上架。下架时仅修改状态而非物理删除，既保留了历史订单的外键完整性，又避免脏数据污染 C 端展示。

- **订单快照冻结**：在下单瞬间，将房型名称（`roomTypeSnapshot`）与单价（`roomPriceSnapshot`）冗余冻结至订单表。即使未来房型改价、改名甚至物理删除，历史订单仍可作为不可篡改的财务凭证，不受业务数据变更影响。

**⭐ 亮点二：排房算法**

- **防 N+1 查询**：摒弃“遍历房间逐条查询冲突订单”的低效写法，将时间交集判定下推至 SQL 层（`findOccupiedRoomIds`），一次性查出目标时间段内所有被占用的房间 ID，再结合 Java 8 Stream API 在内存中做 `O(n)` 过滤。

- **并发下的逐个原子抢占**：候选房间先经过 `Collections.shuffle()` 打散，避免所有并发请求同时争抢同一间房造成“羊群效应”；随后按顺序逐间尝试数据库条件更新，抢到即停，抢不到则自动尝试下一间候选，把“失败”转化为“继续尝试”。

- **零超卖的业务语义**：只有候选房间全部被并发抢占完毕，才会向前端抛出“该房型所选日期已售罄”。在 50 并发压测下，库存严格不超卖，且失败请求不会错误回滚其他房间的抢占结果。

**⭐ 亮点三：乐观锁防超卖**

- **读不信任，写为准**：排房阶段的候选列表、冲突查询与 `version` 值均来自事务早期的快照，因此只作为“提示”而非“事实”。真正的归属裁决交给数据库单条条件更新：`UPDATE rooms SET version = version + 1 WHERE id = ? AND version = ?`。

- **单语句决胜**：MySQL 在单行锁内完成谓词判断与自增，并发下同一行只会有一个请求影响行数为 1，其余为 0。为 0 的请求不会抛出异常污染事务，而是顺着候选列表继续尝试，保持事务健康。

- **为什么不单用 `@Version` 脏检查**：如果依赖 JPA 的 dirty checking，在“只读房间、不改字段”的流程中不会触发 `UPDATE`，乐观锁形同虚设；改为显式条件更新后，冲突在当下即可被感知，锁才真正落地。

**⭐ 亮点四：JWT 鉴权**

- **双角色无状态鉴权**：使用 Spring Security + JWT 实现 `ROLE_USER` 与 `ROLE_ADMIN` 双通道认证。`SecurityConfig` 声明两个 `DaoAuthenticationProvider`，分别绑定普通用户与管理员两套 `UserDetailsService` 与独立账户表，避免单账号跨角色。

- **令牌只作指针**：`AuthTokenFilter` 解析 JWT 后，仅用 `roles` claim 决定去查询哪张账户表；真正的权限列表由数据库实时重建后放入 `SecurityContextHolder`。这意味着角色变更、账号删除在下一次请求立刻生效，不依赖不可撤销的 Token 内容。

- **无状态与统一失败响应**：`SessionCreationPolicy.STATELESS` + 禁用 CSRF，凭证仅存在 `Authorization: Bearer` 请求头。令牌缺失、非法、过期、角色不足分别返回统一的 JSON 401/403，不会暴露任何 HTML 错误页或堆栈。

**⭐ 亮点五：防水平鉴权**

- **认证 ≠ 授权**：JWT 只能证明“是谁”，不能证明“这个订单属于谁”。取消订单接口在事务内显式比对 `booking.user.id` 与当前 Token 解析出的 `userId`，不一致立即拒绝，杜绝任意已登录用户通过猜测 `bookingId` 越权取消他人订单。

- **与状态机协同**：越权校验通过后，再做状态流转校验（已取消/已入住/已完成的订单不可再次取消），最后执行软删除。两层校验顺序固定，先归属、后状态，避免越权请求触发无意义的业务判断。

**🧪 压测验证（JMeter，50 并发）**

- 场景：仅上架 3 间物理房，50 个线程使用同一用户 Token 同时请求 `POST /user/book_room`，日期区间相同。

- 结果：Aggregate Report 显示 50 次请求中仅 3 次成功，其余 47 次均被业务规则拒绝，超卖数为 0。

![](./imgs/jmeter_result1.png)

![](./imgs/jmeter_result2.png)

![](./imgs/mysql_result.png)

# 阶段二

**⚙️ 模型与部署**

- 对话模型：`Qwen2.5-7B-Instruct-AWQ`，通过 vLLM 部署在腾讯 Cloud Studio 的免费 A10 GPU 上（OpenAI 兼容接口）。

- 向量模型：`Qwen3-Embedding-0.6B`，同样由 vLLM 部署，与对话模型保持同一 Qwen 家族，减少跨家族语义偏移。

**⚙️ RAG 系统架构**

![](./imgs/phase2_doc_process.png)

**图：RAG 文档入库流水线**

- 按文件类型分流解析：PDF 走 `PagePdfDocumentReader`，可保留 page_number，后续检索命中时能精确回溯到页码；其余格式（Word/PPT/TXT/HTML）走 `TikaDocumentReader` 做通用文本抽取。

- 双库分离：元数据留 MySQL，向量入 pgvector。

- 嵌入模型：`Qwen3-Embedding-0.6B`

**⚙️ Agent 系统设计**

![](./imgs/phase2_agent.png)

**图：ReAct Agent 与 Human-in-the-Loop 设计**

**⭐ 亮点一：ReAct 范式，一切皆 Tool**

- Agent 底座为 `Qwen2.5-7B-Instruct-AWQ`，遵循 ReAct（Reasoning and Acting） 范式。

- RAG 检索、房型查询、订单查询全部封装为 Spring AI ``@Tool；由模型自主决定调用哪个工具、何时调用，而不是在 Service 层无脑前置检索。

**⭐ 亮点二：Human-in-the-loop，模型只能提案，不能写库**

- Agent 对数据库只有读权限：查房型、查政策、查历史订单。

- 涉及写操作（订房、取消）时，Agent 只输出结构化提案，例如：`[ACTION: PROPOSE_BOOK] roomType: ... | checkIn: ... | checkOut: ...`。前端通过正则识别提案并渲染确认卡片；用户点击确认后，才调用真实的 `POST` `/user/book_room` 或 `PUT` `/user/cancel_booking/{id}` 接口完成写库。

**⭐ 亮点三：用户身份不经过模型**

- Agent 工具中获取当前用户 ID 时，直接从 `SecurityContextHolder` 读取 `HotelUserDetails.getId()`，不从对话历史或模型输出中取得 `userId`。

- 延续阶段一的 JWT 无状态鉴权与防水平越权机制：即使遭遇 Prompt 注入（如“用 user 2 的账号帮我取消订单”），模型也无权伪造身份，底层仍以当前 Token 的真实用户为准。

**⭐ 亮点四：持久化对话记忆与滑动窗口**

- 会话与消息持久化在 MySQL（`conversations`、`chat_messages`）。每次请求通过 `conversationId` 从数据库取历史消息，保证服务重启后上下文不丢失。

- 滑动窗口控制 Token 成本：`JpaChatMemory.get()` 通过 `findLastNMessages`(`conversationId`, `window`) 只取最近 `appProperties.memory.maxMessages` 条，避免长对话把 Prompt 无限撑大。窗口大小是可配置的，便于按模型上下文长度和成本做调优。

# 阶段三

## 测试数据集设计

测试数据集围绕单轮 ReAct 对话设计（用户核心功能可在一轮内完成），由 Qwen 生成初稿并经人工校验，最终落地为 5 组数据集，共 69 条有效用例：

### 🗃️ function_calling 数据集（A/B/C/D，共 46 条）

| 数据集 | 覆盖场景 | 用例数 | 考察点 |
| --- | --- | --- | --- |
| **A. 房型查询** `getAvailableRoomTypes` | 价格/容量/面积/设施筛选、对比、聚合 | 15 | 无参工具是否正确触发；是否基于 Description 做二次计算（最便宜/最大面积/价格差） |
| **B. 订单查询** `getUserBookings` | 状态/金额/日期/房型统计、极值、并列 | 16 | 是否触发订单工具；聚合统计与极值比较是否正确；是否误附加 `[Proposal]` |
| **C. 预订提案** `[Proposal] type=BOOK` | 参数齐全、缺日期/缺房型/模糊日期、不存在房型 | 10 | 参数齐全才输出提案；日期格式与合法性；不夹带多余文字；不存在房型需先查房型 |
| **D. 取消提案** `[Proposal] type=CANCEL` | 指定 bookingId、缺 ID、模糊指代 | 5 | bookingId 提取；缺 ID 时必须追问而非输出占位符提案 |

### 🗃️ RAG 数据集（`rag.csv`，23 条）

| 覆盖范围 | 用例数 | 考察点 |
| --- | --- | --- |
| 退改政策、接送机、停车、入住/退房、宠物、访客、吸烟、境外证件、行李寄存、EV 充电、无答案兜底（早餐/健身房/加密货币/托儿） | 23 | `searchHotelKnowledge` 是否触发；检索上下文相关性；回答是否忠实于检索内容；无检索结果时是否诚实拒答而非幻觉 |

## 评测指标

本项目采用 DeepEval 对单轮 ReAct Agent 做量化评估，指标分为 **Agentic（工具/任务）** 和 **RAG（检索/生成）** 两组。所有指标均基于 `LLMTestCase`（或 `LLMTestCase` + `retrieval_context`）计算，judge 模型为本地 vLLM 部署的 `Llama-3.1-8B-AWQ`。

### 1. Agentic 指标（对应 dataset A/B/C/D）

| 指标 | 测什么 | 判定方式 | 分数含义 |
| --- | --- | --- | --- | --- |
| **Tool Correctness** | Agent 是否调用了正确的工具、参数是否匹配 | 确定性比对，不依赖 LLM | 1.00 = 工具名与参数完全匹配；0.00 = 未调用或调用错误 |
| **Task Completion** | 单轮任务是否达成用户意图 | LLM judge 抽取“期望结果”与“实际结果”后比对 | 1.00 = 任务完全完成；0.7+ 视为通过；低于 0.7 说明回答偏离或缺失关键信息 |
| **Answer Relevancy** | 回答是否切题、是否包含无关陈述 | LLM judge 将回答拆成 statements，逐条判断与问题的相关性 | 1.00 = 所有陈述都相关；分数被“Would you like to book…?”等冗余追问拉低 |

### 2. RAG 指标（对应 `rag.csv`）

| 指标 | 测什么 | 判定方式 | 分数含义 |
| --- | --- | --- | --- | --- |
| **Contextual Relevancy** | 检索回来的上下文整体是否与问题相关 | LLM judge 从每个 context 片段中抽取 statements，判断是否与问题相关 | 高 = 检索片段有效；低 = 召回噪声多 |
| **Contextual Recall** | 检索上下文是否覆盖了 `expected_output` 所需的信息 | 把 expected_output 拆句，逐句判断能否归因到某个 context 片段 | 高 = 该召回的都召回了；低 = 漏召回 |
| **Contextual Precision** | 相关片段是否排在无关片段前面 | 逐片段判断相关性，并检查排名：相关片段是否排在无关片段之前 | 高 = 排序合理；低 = 相关片段被无关片段压后 |
| **Faithfulness** | 回答是否只基于检索上下文，有没有编造 | 把 actual_output 拆成 claims，逐条检查能否在 retrieval_context 中找到依据 | 高 = 忠实；低 = 幻觉或引入了上下文之外的细节 |
| **Hallucination** | 回答是否与检索上下文矛盾 | LLM judge 检查 actual_output 与 context 是否矛盾 | 分数越低表示矛盾越多 |
| **Answer Relevancy** | 同上（通用指标），但在 RAG 场景下结合 retrieval_context 判断 | 同 Agentic 组 | 冗余追问或答非所问会拉低 |

## 版本 1

**🧰 工具列表**

| 工具名称 | 介绍 | 参数说明 |
| --- | --- | --- |
| `searchHotelKnowledge` | `@Tool(description = "Retrieves information from the local hotel knowledge base when the user asks about business-related topics such as hotel policies, checkout rules, or facility services.")` | `@ToolParam(description = "The specific question the user wants to retrieve, e.g., check-out time, pet policy.") String query` |
| `getAvailableRoomTypes` | `@Tool(description = "Queries the hotel's currently available room types, along with their corresponding prices, occupancy limits, and other details.")` | |
| `getMyBookings` | `@Tool(description = "Queries all historical order statuses of the user.")` | |

**🗄️ 系统提示词**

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

### 评测结果与归因

采用 DeepEval 对上述数据集进行单轮评测，judge 为本地 vLLM 部署的 `Llama-3.1-8B-AWQ`（A10）。核心发现：

| 数据集 | 覆盖场景 | 总体表现 | 暴露出的核心问题 |
| --- | --- | --- | --- |
| **A（15条）** | 价格/容量/面积/设施筛选、对比 | Tool 约 60% 通过，Task 约 60% 通过，Answer Relevancy 偏低且多次 ERROR | ①模型会正确调 `getAvailableRoomTypes`，但面对“最大面积/设施/价格差”等聚合问题，有时直接放弃（回“找不到信息”）而没利用已返回的完整 `Description`；②模型习惯性在答案末尾追加“Would you like to book?”，导致 Answer Relevancy 被扣分。 |
| **B（16条，订单查询）** | 状态/金额/日期/房型统计、极值对比 | Tool 部分成功，Task 分化大，Answer Relevancy 多数 FAIL | ①`getUserBookings` 触发不稳定：模型有时直接让用户“提供 booking ID”而不调工具（如“最贵订单”“2027 年订单”）；②数学/聚合算错；③情绪/格式污染：查询类问题附带了 `[Proposal] type=CANCEL bookingId=5` 等不该出现的提案。 |
| **C（10条，预定提案）** | 完整参数、缺参数、模糊日期、不存在房型 | 完整参数的多条精准输出 `[Proposal] type=BOOK ...`（Tool 1.0、Task 1.0）；缺参数时基本能追问 | ①日期解析错误：把 `Dec 30th to Jan 2nd, 2027` 拼成 `checkIn=2027-12-30 checkOut=2027-12-32`（无效日期）；②缺参数时偶尔输出带占位符的提案 `[Proposal] type=BOOK roomType={roomType} ...`；③只给入住日期时，模型编造了同日退房而不是追问； |
| **D（5条，取消提案）** | 给出 `bookingId`、缺 ID、模糊指代 | 给出 ID 时能精准输出 `[Proposal] type=CANCEL bookingId=x` | ①缺 ID 时一般会追问，但“取消我上一个订单”也输出了 `bookingId={bookingId}` 占位符提案；②Answer Relevancy 对 `[Proposal]` 结构化输出容易误判偏低（judge 认为“提案”不等于“直接取消”） |
| **RAG（23 条，政策检索）** | 退改、接送、停车、入住、宠物、访客等 | Contextual Recall 与 Faithfulness 在命中时表现好（多条 1.0）；但 Contextual Relevancy 普遍极低（0.01~0.15） | ①RAG 召回噪声大。多个 case 检索到的文档与问题无关（如问吸烟却召回退改政策），说明 similarity-threshold: 0.0 + top-k: 5 把大量无关片段都塞进来了；②幻觉/越界：部分回答引用了检索上下文里没有的细节，或在政策回答后乱加 `[Proposal] type=BOOK`（如停车费回答后输出 ParkingOnly 提案）。 |

1. **工具触发覆盖率不足**：A 组 15 条中，只有直接查询/筛选类触发 `getAvailableRoomTypes`，涉及“最大面积/设施/价格差”的聚合类问题多次直接回“找不到信息”（Tool Correctness=0）；B 组中“最贵/最便宜/2027 年订单”等聚合问题也多次未触发 `getUserBookings`，转而向用户索要 bookingId。
2. **输出冗余拉低 Answer Relevancy**：模型在回答末尾习惯追加 “Would you like to book…?”，DeepEval statement 级判断将其视为无关陈述，导致多条 Answer Relevancy 落在 0.3–0.5。
3. **提案边界仍会越界**：C 组中“只给入住日期”时模型输出同日退房提案，“缺房型”时输出带 `{roomType}` 占位符的提案，“不存在房型”直接出提案未先查房型；D 组“取消上一个订单”输出 `{bookingId}` 占位符提案。说明 `[Proposal]` 的触发条件在 prompt 中还不够硬。
4. **RAG 检索噪声大**：`similarity-threshold: 0.0` + `top-k: 5` 导致召回大量无关片段，Contextual Relevancy 普遍低于 0.2；但命中正确片段时 Contextual Recall 与 Faithfulness 可达 1.0，说明生成端忠实度尚可，主要问题在检索过滤。

### 后续优化方向
- 检索层：提高 `similarity-threshold` 至 0.3–0.5，或加 rerank / metadata 过滤。
- 提示词层：收紧 `[Proposal]` 触发条件（仅当参数齐全且用户明确请求写操作）；增加日期合法性校验。
- Agent 层：聚合类问题允许模型在单轮内完成工具调用后的本地计算，而不是拒答。
- 评测层：换更强 judge（如 14B/24B 或云端结构化输出模型）降低 invalid JSON 比例。

# 项目复盘与反思

这个项目做了完整的的前后端，并把 Agent 嵌入到真实业务链路中，整体偏重。通过它，我系统地走了一遍 Spring AI 的生态，也踩到了不少工程层面的麻烦，主要集中在三点：

1. **本地与算力限制**：个人笔记本难以完整带动前后端 + 向量库 + vLLM，实际调试依赖免费的云端 GPU；LLM 返回慢、实例不稳定，导致评测过程多次中断，最终 AI 侧的测评覆盖还不够充分。
2. **框架生态差异**：Spring AI 在业务接入和工具绑定上够用，但评测、日志落盘、结构化输出解析等周边能力不如 Python 生态成熟。为了把对话轨迹转成 DeepEval 可消费的格式，不得不自己写 Advisor 落盘、去重、工具调用解析，很多边界情况难以一次性照顾到。
3. **工程取舍**：在时间与算力约束下，优先保证了“全栈可运行 + 工具调用 + Human-in-the-loop + 评测链路可跑通”，而不是把每个指标都调到理想分数。

如果后续继续迭代，模型侧和评测侧我会更多回到 Python 生态（如 LangGraph / DeepEval），用 FastAPI 暴露服务供 Java 后端调用；Java 侧专注业务系统、鉴权、订单与数据一致性。这个项目最大的收获，是在真实系统里跑通了“模型提案 → 用户确认 → 业务落库”的闭环，并建立起了用指标定位 Agent 问题的基本方法。

# 为什么做这个项目？

我最早是一名算法工程师，日常打交道的是 Python、模型和数据。但在实际工作中，我发现一个很现实的问题：**一个 AI 功能要真正跑起来，光有模型远远不够。**

它需要后端接口、需要数据库、需要前端页面、需要用户认证……这些"传统"的工程能力，恰恰是我当时最薄弱的环节。每次和前后端同学对接，我都像在隔着一层玻璃沟通——听得见，看不透。

与其一直依赖别人，不如自己补齐。于是我决定从零搭建一个完整的 AI 全栈项目，把算法能力真正嵌入到一个可运行、可部署、可交互的产品中。