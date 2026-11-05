# 项目介绍

<!-- 写完整个项目之后回来改 -->

项目定位：基于 Spring Boot 3 与 React 构建的前后端分离式酒店预订平台。

现有核心功能：
- 公共浏览：查询所有上架的房型及详情（支持图片 Base64 渲染）。
- 用户预订：基于时间交集校验的智能排房，提交实名入住信息。
- 订单管理：查看个人历史订单，支持软状态（未入住）的取消操作。

---

# 总体架构设计

<!-- 写完整个项目之后回来改 -->

采用经典的前后端分离架构，通过 RESTful API 进行数据交互，严格使用 DTO（数据传输对象）隔离数据库实体，保障数据隐私。

1. 后端 (Backend)

- 核心语言：Java 17
- 核心框架：Spring Boot 3.x, Spring Web (RESTful API)
- 数据持久：Spring Data JPA, Hibernate (实现对象关系映射与防 N+1 优化)
- 数据库：MySQL 8.0 (设计快照机制与软删除逻辑)
- 辅助工具：Lombok (简化样板代码), SLF4J (统一日志监控)

2. 前端（Frontend）

- 核心框架：React 18, JavaScript (构建单页应用 SPA)
- 状态与通信：Axios (封装 HTTP 请求，预留 JWT Token 拦截)
- UI 呈现：极简黑白金风格 (响应式设计，保证跨端体验)

---

# 后端开发规范：异常与日志篇

<!-- 总感觉稍微也有点前后矛盾，回来再改 -->

**核心思想**：高内聚、低耦合。异常用于阻断错误，日志用于追溯溯源；底层注重容错兜底，上层注重业务校验，全局负责统一收口。

## 一、 异常处理机制(Exception Handling)

**分层原则**：工具类“吞”异常保运转，业务层“抛”异常防脏数据，拦截器“收”异常统一定义。

### 1. 工具类 (Utils) —— 必须 `try-catch` 并吞掉异常
- **规则**：工具类绝不能向外抛出受检异常（如 `SQLException`、`IOException`），必须自己在内部 `catch` 住。
- **动作**：在 `catch` 块中使用 `log.error` 记录异常堆栈，并返回一个**安全值（如 `null`、`false`、空集合）**。
- **目的**：实现**故障隔离**与**优雅降级**。例如图片解析失败，应返回 null，确保核心业务流程（如查询房型列表）不被单点脏数据阻断。
- **反例**：❌ 在 Utils 中直接 `throw new RuntimeException`，导致整个接口 500 崩溃。
- **示例**：
  ```java
  public static String blobToBase64(Blob blob) {
      try {
          // ... 正常业务逻辑
      } catch (SQLException e) {
          log.error("图片解析失败", e);
          return null; // ✅ 吞掉异常，返回安全值
      }
  }
  
### 2. Service 业务层 —— 发现违规，直接 `throw`
- **规则**：遇到“房型不存在”、“日期倒挂”、“越权操作”等业务违规，直接抛出 `RuntimeException` 或自定义异常。
- **动作**：严禁在 Service 层写 `try-catch` 去吞掉业务异常，也不需要在此层写 `log.error`（交由全局拦截器处理）。
- **目的**：让业务链条立刻中断，防止生成脏数据，并将错误信号向上传递。
- **示例**：
  ```java
  if (roomType == null) {
    // ✅ 直接抛，无需 try-catch 和 log
    throw new RoomNotFoundException("房型不存在"); 
  }

### 3. 全局异常拦截器 (`@RestControllerAdvice`) —— 统一打日志与响应
- **规则**：系统所有的异常，最终都要在这里被拦截并进行分类处理。
- 动作：
  1. 使用 `log.error` 打印完整的异常堆栈。
  2. 将异常翻译成标准的 `HTTP` 状态码（如 `400`、`403`、`500`）和前端友好的统一 JSON 格式。
- **目的**：保证前端收到的永远是格式统一的提示，杜绝暴露底层 Java 报错代码，提升系统安全性。

## 二、 日志记录机制 (Logging)

**分层原则**：只在关键节点记录，拒绝“日志污染”（绝不在每个方法开头写 `log.info("进入方法")`）。

### 1. INFO 日志 —— 记录核心业务轨迹
- **场景**：核心业务状态发生变化时（如：下单成功、修改房型价格、取消订单）。
- **规则**：必须使用 `{}` 占位符，并带上关键业务 ID（如 `bookingId`, `roomId`, `userName`）。
- **示例**：
  ```java
  log.info("管理员 {} 更新了房型 ID: {}, 新价格为: {}", userName, roomTypeId, price);

### 2. WARN 日志 —— 记录降级与隐患
- **场景**：系统发生了异常，但触发了降级策略，未影响主流程。
- **示例**：
  ```java
  if (base64Photo == null && roomType.getPhoto() != null) {
    log.warn("房型 ID: {} 的图片解析失败，已降级处理", roomType.getId());
  }

### 3. ERROR 日志 —— 记录事故与崩溃
- **场景**：系统崩溃、外部服务（Redis/DB/API）连接失败，或未知异常被全局拦截器捕获。
- **规则**：必须将异常对象 `e` 作为最后一个参数传入，以便日志系统打印完整的堆栈信息（Stack Trace）。
- **示例**：
  ```java
  // ✅ 传了 e，排查问题时能看到具体的行号和调用链
  log.error("系统发生未捕获的严重异常", e);

### 4. DEBUG 日志 —— 开发调试专属
- **场景**：开发阶段打印详细参数（如 SQL 参数、中间变量）。
- **规则**：生产环境需关闭该级别日志。

---

# 核心领域实体设计

- 酒店预定系统 E-R 图

![data relationship](./imgs/data_relationship.png)
<!-- 等写完Admin之后补上Admin的数据 -->

1. Booking 表的快照机制

- 设计动机：保障历史交易数据的不可变性。
- 业务价值：由于房型价格 `RoomType.price` 在未来可能会发生调整，若订单仅依赖外键实时查询，会导致用户查看历史订单时金额错乱。因此，在下单瞬间，将当时的房型名称与单价冗余冻结至 `roomTypeSnapshot` 和 `roomPriceSnapshot` 中。这确保了即便物理房间被删除或房型信息被修改，历史订单依然能作为绝对的财务凭证。

2. 客房域的软删除机制与安全上架流

- 设计动机：保护数据完整性，且防止管理员因配置错误（如漏填价格/图片）导致前台展示混乱。
- 业务价值：`RoomType` 和 `Room` 均通过 `isAvailable` 字段控制软删除状态，且默认为 `false`（草稿状态）。新建房间或房型时，前台不可见；管理员需在后台完成所有信息配置并检查无误后，手动将其置为 `true`（上架）。这不仅实现了下架时的“软删除”以保留历史订单信息，还预防了将脏数据暴露给用户。

---

# DTO 传输对象设置

为了保证系统的安全性与前后端解耦，本系统严禁直接暴露 JPA 实体类。所有对外接口的数据交互，均通过 DTO 进行严格的过滤与转换。

DTO 分类与职责划分：系统将 DTO 分为两大类，严格遵循职责单一原则。

1. Request DTO (入参对象)

用于接收前端传来的 JSON 数据，并结合 Jakarta Validation 进行严格的参数校验。

2. Response DTO (出参对象)

用于向前端返回数据，只保留前端渲染所需的字段。

3. Admin DTO （管理端对象）

<!-- Admin 功能后回来改 -->

![](./imgs/DTO1.png)

![](./imgs/DTO2.png)

---

# 后端分角色接口流程

## 所有人

- 接口模块： `/public`
- 鉴权要求：无

1. 查看酒店所有房型

- 接口模块： `/room_types`
- 接口流程：
![](./imgs/public_getRoomTypes.png)

## 注册用户

- 接口模块： `/user`
- 鉴权要求：需携带 JWT

1. 查看用户所有历史订单

- 接口模块： `/my_bookings`
- 接口流程：
![](./imgs/user_getMyBookings.png)

2. 预定房间

- 接口模块： `/book_room`
- 接口流程：
![](./imgs/user_bookRoom.png)

3. 取消订单

- 接口模块： `/cancel_booking/{bookingId}`
- 接口流程：
![](./imgs/user_cancelBooking.png)

4. 💡 核心设计

（1） 高性能排房算法

在 `bookRoom` （预定房间）中，面对“如何在一段时间内找出空闲物理房间”的复杂业务，摒弃了传统的“嵌套循环遍历”写法（易引发 N+1 查询灾难），采用了“ SQL 下推 + 内存级 O(n) 过滤”的极速排房算法：

**时间交集判定下推至数据库**：利用 SQL 层面的 `checkInDate < newCheckOut AND checkOutDate > newCheckIn` 逻辑，一次性精准查询出该时间段内所有已被占用的房间 ID 列表（`occupiedRoomIds`）。仅需 1 次数据库 I/O，性能极高。

**Stream 流式快速排房**：拿到冲突列表后，结合 Java 8 的 Stream API，在内存中将该房型下的所有上架物理房间与冲突列表进行比对，利用 `O(n)` 复杂度瞬间过滤并分配第一间空闲房间。

（2） 双层安全防线与数据脱敏

在 `cancelBooking`（取消订单）和 `getMyBookings`（查询订单）接口中，系统设计了严密的安全与隐私保护机制：

**防水平越权攻击**：在取消订单时，Service 层不仅校验订单是否存在，还会强制比对订单绑定的 `user_id` 与当前登录用户的 `user_id`。只有合法所有者才能操作，彻底杜绝黑客通过篡改 URL 中的 `bookingId` 来恶意取消他人订单。

**订单状态机拦截**：在将订单状态更新为 `CANCELLED` 之前，系统严格校验当前订单状态。若订单已入住（`CHECKED_IN`）或已完成（`COMPLETED`），则直接抛出业务异常拦截，保障财务与业务逻辑的严谨性。

## 管理员

<!-- 写完管理员功能后回来改 -->

- 接口模块： `/admin`
- 鉴权要求：需携带 JWT

1. 查看所有历史订单（任意状态）

- 接口模块： `/all_bookings`
- 接口流程：

2. 查看所有房型数据（包括已下架房型）

- 接口模块： `/all_room_types`
- 接口流程：

3. 查看所有房间数据（包括已下架房间）

- 接口模块： `/all_rooms`
- 接口流程：

4. 对房间和房型的CURD功能

## 注册、登录模块

<!-- 写完再加 -->

- 接口模块： `/auth`
- 鉴权要求：无

1. 用户登录

- 接口模块： `/user_login`
- 接口流程：

2. 用户注册

- 接口模块： `/user_register`
- 接口流程：

3. 管理员登录

- 接口模块： `/admin_login`
- 接口流程：

4. 管理员注册

无暴露接口，需要超级权限直接在数据库进行添加。

---

# 前端原型图

<!-- 前端弄好来补 -->

---

# 安全设计

<!-- 弄好再来补 -->

本系统在设计与开发过程中，充分考虑了企业级应用面临的安全威胁，从身份认证、权限控制、数据隔离、并发防刷四个维度构建了安全防线。

### 1. 身份认证与无状态鉴权 (Authentication & JWT)
- **场景痛点**：传统的 Session 机制在前后端分离架构下会导致服务器内存压力大，且跨域处理复杂。
- **解决方案**：系统采用 **Spring Security + JWT（JSON Web Token）** 实现无状态身份认证。
  - 客户端登录成功后，服务端签发包含用户角色（如 `ROLE_USER`）的 JWT Token。
  - 客户端后续请求将 Token 放入 HTTP Header（`Authorization: Bearer xxx`）中。
  - 自定义 `JwtAuthenticationFilter` 拦截请求，校验 Token 签名与有效期，解析身份信息并注入 Spring Security 上下文，彻底避免了 CSRF（跨站请求伪造）攻击。

### 2. 防水平越权攻击 (Anti-IDOR)
- **场景痛点**：普通用户 A 通过抓包或猜测，修改了请求 URL 中的 `bookingId`，试图查询或取消用户 B 的订单。
- **解决方案**：系统在 Service 层实现了严格的数据归属校验。
  - 取消订单或查询订单时，系统不信任前端传来的任何身份参数，而是直接从 JWT Token 中提取当前登录人的 `username`。
  - 在数据库中比对 `订单.user_id` 与 `当前用户.id`。若不一致，直接抛出 `UnauthorizedAccessException`（403 拒绝访问），从物理层面切断了越权操作的可能。

### 3. 业务防超卖与并发控制 (Concurrency Control)
- **场景痛点**：节假日抢房场景下，多个线程同时查询到某房间为空闲状态，随后同时发起预订，导致同一间房被重复售卖（超卖）。
- **解决方案（规划中）**：
  - **前置拦截**：引入 **Redis 分布式锁**。以 `roomTypeId + 日期` 为 Key 加锁，将并发请求串行化，确保同一时间段只有一个请求能进入排房逻辑。
  - **后置兜底**：在 `Room` 实体引入 `@Version` 字段，利用 JPA 的**乐观锁**机制，在最终执行 UPDATE 时校验版本号。若版本冲突，则回滚事务，彻底杜绝脏写。

### 4. 敏感数据脱敏与注入防护 (Data Masking & Injection Prevention)
- **场景痛点**：数据库被恶意拖库导致用户密码泄露；或前端恶意传参导致 SQL 注入。
- **解决方案**：
  - **全链路 DTO 隔离**：对外接口严禁暴露 Entity，隐藏 `password`、`isAvailable` 等内部字段。
  - **密码加密**：用户密码严禁明文入库，统一使用 **BCrypt** 强哈希算法进行加盐加密。即使数据库泄露，黑客也无法还原明文密码。
  - **SQL 注入防护**：系统全面采用 Spring Data JPA 的预编译机制（`PreparedStatement`），拒绝原生 SQL 字符串拼接，从根本上避免了 SQL 注入风险。

---

# 鲁棒性设计

为了防止局部业务异常导致整个系统崩溃，系统在异常处理、日志监控与数据容错层面进行了深度设计，确保核心链路的高可用性。

### 1. 全局异常拦截与统一响应 (Global Exception Handling)
- **场景痛点**：如果遇到空指针、参数错误或业务校验失败，系统默认会将 Java 堆栈直接吐给前端（HTTP 500），既暴露了代码结构，又严重影响用户体验。
- **解决方案**：系统基于 `@RestControllerAdvice` 实现了**全局异常处理机制**。
  - 针对业务异常（如 `DateInvalidException`、`RoomNotFoundException`），统一捕获并封装为友好的 JSON 格式（包含 code、message 等），返回 HTTP 4xx 状态码。
  - 针对系统级未知异常（如数据库宕机），在拦截后返回统一的“系统繁忙”提示，并在后台打印完整堆栈，做到“**前端友好，后端可查**”。

### 2. 优雅降级与故障隔离 (Graceful Degradation)
- **场景痛点**：在查询房型列表时，若数据库中某张图片的 `Blob` 数据损坏，常规的序列化会抛出 `SQLException`，导致整个房型列表接口瘫痪。
- **解决方案**：在 Service 层（`convertToPublicRoomTypeDto`）对图片读取进行了 **`try-catch` 保护**。
  - 一旦发现某张图片数据损坏，系统仅抛出 `log.error` 记录错误信息（附带房型 ID 方便排查）。
  - 接口会自动将损坏的图片字段**降级为 `null` 返回**。这种**故障隔离**机制确保了单张脏数据绝对不会影响整个列表的展示，保障了核心业务的连续性。

### 3. 全链路日志监控 (SLF4J Logging)
- **场景痛点**：线上环境发生异常时，如果没有明确的日志记录，排查问题如同大海捞针。
- **解决方案**：系统采用 Lombok 的 `@Slf4j` 注解进行统一日志管理。通过配置 `logback` 将日志按天切割写入文件，并在记录异常时使用 `{}` 占位符与异常对象结合（如 `log.error("报错信息: {}", e.getMessage(), e)`），既避免了字符串拼接的性能损耗，又完整保留了堆栈快照，为后续排查问题提供了可靠的数据支撑。

---

# 接口测试

1. admin addRoomType √
2. admin enableRoomType √
3. admin updateRoomType √
4. admin addRoom √
5. admin enableRoom √
6. admin disableRoom √
7. admin disableRoomType √
8. admin getAllRoomTypes √
9. admin getAllRooms √
10. admin updateRoom √
11. public getRoomTypes √
12. user bookRoom √
13. user getMyBookings √
14. admin getAllBookings √
15. user cancelBooking √

---

# 以后的扩展

缓存机制：你的查房接口每次都在查 MySQL。大厂里，房型这种“读多写少”的数据一定会放在 Redis 里，并考虑缓存穿透、雪崩的防范。

消息队列（MQ）：真实系统的“下单”、“发短信”、“发邮件”是解耦的，不会阻塞在主流程里。

AI Agent助手：
场景一：C 端“自然语言预订助手”（最容易落地，面试最加分）
痛点：用户订房需要自己点选日期、房型、填表单，交互繁琐。

Agent 赋能：用户直接说：“帮我订个明晚的豪华大床房，我叫张三。” Agent 自动提取实体，直接完成预订。

实现方式：

引入 Spring AI（或者直接用 LangChain4j）。
把现有的 PublicService.getRoomTypes 和 UserService.bookRoom 封装成大模型的 @Tool（工具）。
大模型接收到自然语言 -> 解析出参数 -> 自动调用你的 Java 方法。
🎯 场景二：B 端“管理员智能 BI 助理”（最硬核，体现架构能力）
痛点：老板想查上个月的营收，得让开发去写 SQL 跑报表。

Agent 赋能：管理员在后台问：“上个月哪种房型最赚钱？” Agent 自动生成 SQL 查询 MySQL 并整理成图表。

实现方式：

用 Spring AI 构建一个 Text-to-SQL Agent。
把数据库的表结构（Schema）通过 Prompt 喂给大模型。
大模型生成 SQL 后，你用 JdbcTemplate 执行并返回结果。
🎯 场景三：RAG“酒店政策客服”（最实用，防幻觉）
痛点：用户问“可以带宠物吗？”、“退订扣钱吗？”，你的 MySQL 里根本没存这些非结构化的政策文档。

Agent 赋能：自动检索酒店的 PDF 规章制度并回答。

实现方式：引入 Spring AI 的 VectorStore（向量数据库，如 Redis/Chroma），把政策文档切片存入，用户提问时进行 RAG（检索增强生成）。

AI算法能力：

🎯 场景一：退订预测模型 (Churn/Refund Prediction)
业务痛点：酒店最怕用户提前很久订房，到了入住前一天突然取消，导致房间空置（损失惨重）。如果能预测哪些订单极有可能被取消，就可以“超卖”稍微多一点，或者给这些用户发优惠券挽留。

算法设计：

这是一个典型的二分类问题（Tabular 分类）。

特征工程：提取订单的 提前预订天数、入住天数、用户历史取消率、房型单价 等。

模型：用 XGBoost / LightGBM 训练一个轻量级模型。

后端工程落地（亮点）：

模型用 Python 训练好后，无需用 Java 跑模型（太重）。

用 FastAPI 或 Flask 把模型包成一个独立的微服务接口 POST /predict_cancel。

在 Java 的 bookRoom 方法里，利用 RestTemplate 异步调用这个 Python 服务，获取“取消概率”，并存入订单表（或者用于后台看板）。

简历话术：“结合 AI 算法背景，基于 XGBoost 构建了订单退订概率预测模型，并将其封装为 Python 微服务。在 Java 端实现跨语言调用，为后台提供高风险的退订订单预警。”

🎯 场景二：智能语义房源匹配 (Semantic Search)
业务痛点：用户搜“找个安静适合办公的房间”，但你的数据库里只有 roomType="Single" 和 description="有书桌"，传统的 SQL LIKE 根本匹配不到语义。

算法设计：

使用 Sentence-BERT（如 text2vec） 将房型的描述文本转化为 向量（Embedding）。

计算用户 Query 向量与房型向量的余弦相似度。

后端工程落地（亮点）：

在 MySQL 里存房型信息，同时在 Redis（RediSearch） 或 Elasticsearch 里存房型的向量。

搜索时，在 Java 里计算或者直接让 Redis 做向量检索（KNN）。

简历话术：“引入向量检索技术，使用预训练语言模型将房型描述向量化，结合 Redis 向量数据库，实现了基于语义的模糊搜索，大幅提升了非结构化需求的匹配准确率。”

🎯 场景三：大模型 RAG 智能客服的“重排（Rerank）”（最契合 AI 背景）
业务痛点：如果你做了刚才说的 RAG 客服，把酒店政策文档切成了几十个片段。用户问一句“带宠物怎么收费”，普通向量检索可能召回 10 个片段，里面一半是废话，直接喂给大模型容易产生幻觉。

算法设计：

第一层：用 Embedding 向量初步召回 Top 20 个段落。

第二层（核心算法）：引入一个轻量级的 Cross-Encoder 模型（如 BGE-Reranker），让模型深度阅读用户问题和这 20 个段落，重新打分，选出 Top 3 真正相关的段落喂给大模型。

后端工程落地：在检索环节增加一个 Rerank 步骤，大幅降低大模型的 Token 消耗并提升回答准确率。

简历话术：“在 RAG 智能客服架构中，引入了 BGE-Reranker 重排算法。采用双路召回+重排机制，将召回的冗余上下文压缩了 70%，有效解决了大模型在长文本中的‘迷失’问题，提升了回答准确率。”


1. 基础架构：JWT 鉴权、DTO 隔离、全局异常、快照机制、软删除。
2. 高可用保障：Redis 缓存与分布式锁、故障降级、日志追踪。
3. 智能化赋能：Spring AI 自然语言预订、AI 算法微服务预测。
