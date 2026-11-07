# 项目介绍

<!-- 写完整个项目之后回来改 -->

项目定位：基于 Spring Boot 4.1.1 与 React 构建的前后端分离式酒店预订平台。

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
- 核心框架：Spring Boot 4.1.1, Spring Web (RESTful API)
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

# 核心数据库表设计

系统采用 MySQL 关系型数据库，整体设计遵循第三范式，并通过合理的冗余（如快照字段）提升查询性能与数据一致性。

## E-R 图

![](./imgs/E-R.png)

## 1. `admins` 管理员表
| 字段名 | 数据类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, Auto Increment | 管理员唯一标识 |
| `user_name` | VARCHAR | NOT NULL, UNIQUE | 登录账号（自然主键，不可变） |
| `email` | VARCHAR | NOT NULL, UNIQUE | 联系邮箱 |
| `password` | VARCHAR | NOT NULL | 登录密码（待接入BCrypt加密） |

## 2. `users` 用户表
| 字段名 | 数据类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, Auto Increment | 用户唯一标识 |
| `user_name` | VARCHAR | NOT NULL, UNIQUE | 登录账号（自然主键，不可变） |
| `first_name`| VARCHAR | NULL | 名 |
| `last_name` | VARCHAR | NULL | 姓 |
| `email` | VARCHAR | NOT NULL, UNIQUE | 邮箱 |
| `password` | VARCHAR | NOT NULL | 密码 |

## 3. `room_types` 房型表(数据字典)
| 字段名 | 数据类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, Auto Increment | 房型唯一标识 |
| `room_type` | VARCHAR | NOT NULL, UNIQUE | 房型名称（如 Single, Suite） |
| `price` | DECIMAL | NOT NULL | 基础单价 |
| `description`| VARCHAR | NULL | 房型描述 |
| `photo` | LONGBLOB | NULL | 房型图片（二进制存储） |
| `total_guests`| INT | NOT NULL | 最大容纳人数 |
| `is_available`| BIT(1) | NOT NULL, Default 0 | 是否上架（软删除标志，默认草稿）|

## 4. `rooms` 物理房间表
| 字段名 | 数据类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | BIGINT | PK, Auto Increment | 房间唯一标识 |
| `room_num` | VARCHAR | NOT NULL, UNIQUE | 物理房间号（如 101, 202）|
| `room_type_id`| BIGINT | FK, NOT NULL | 关联所属的房型 ID |
| `is_available`| BIT(1) | NOT NULL, Default 0 | 是否上架（软删除标志）|

## 5. `bookings` 订单主表
| 字段名 | 数据类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `booking_id` | BIGINT | PK, Auto Increment | 订单唯一标识 |
| `user_id` | BIGINT | FK, NOT NULL | 关联下单用户 |
| `room_id` | BIGINT | FK, NOT NULL | 关联分配的物理房间 |
| `check_in_date`| DATE | NOT NULL | 入住日期 |
| `check_out_date`| DATE | NOT NULL | 退房日期 |
| `total_price`| DECIMAL | NOT NULL | 订单总价 |
| `status` | ENUM | NOT NULL | 订单状态（PENDING / CHECKED_IN / COMPLETED / CANCELLED）|
| `room_type_snapshot`| VARCHAR | NOT NULL | **数据快照**：下单时的房型名称 |
| `room_price_snapshot`| DECIMAL | NOT NULL | **数据快照**：下单时的房型单价 |

## 6. 设计说明

（1） Booking 表的快照机制

- 设计动机：保障历史交易数据的不可变性。
- 业务价值：由于房型价格 `RoomType.price` 在未来可能会发生调整，若订单仅依赖外键实时查询，会导致用户查看历史订单时金额错乱。因此，在下单瞬间，将当时的房型名称与单价冗余冻结至 `roomTypeSnapshot` 和 `roomPriceSnapshot` 中。这确保了即便物理房间被删除或房型信息被修改，历史订单依然能作为绝对的财务凭证。

（2） 客房域的软删除机制与安全上架流

- 设计动机：保护数据完整性，且防止管理员因配置错误（如漏填价格/图片）导致前台展示混乱。
- 业务价值：`RoomType` 和 `Room` 均通过 `isAvailable` 字段控制软删除状态，且默认为 `false`（草稿状态）。新建房间或房型时，前台不可见；管理员需在后台完成所有信息配置并检查无误后，手动将其置为 `true`（上架）。这不仅实现了下架时的“软删除”以保留历史订单信息，还预防了将脏数据暴露给用户。

---

# 分角色接口流程

## 一、 公共模块(Public)

面向所有未登录的游客或已登录用户，提供基础数据展示。该模块**无需任何身份鉴权**，旨在提供高可用、脱敏的房型数据。

### 1.1 获取所有可用房型

**1. 接口作用/描述**

获取当前系统中所有已上架（`is_available = true`）的房型列表。系统会自动将数据库中的二进制大对象（Blob）图片转换为 Base64 编码字符串一并返回。

**2. 请求方式**

`GET`

**3. 请求路径**

`/public/room_types`

**4. 请求参数**

- 无请求参数。
- 无请求体（Body）。

**5. 响应结果**

- **成功响应 (`200 OK`)**

  返回一个 JSON 数组，数组元素为 `PublicRoomTypeCheckResponse` 对象。

  ```json
  [
    {
      "roomType": "Double",
      "price": 200.00,
      "description": "A spacious room with two beds.",
      "photo": "iVBORw0KGgoAAAANSUhEUgAA...",
      "totalGuests": 2
    }
  ]

- **失败响应**

  `500 Internal Server Error`：如果数据库连接失败或发生不可预知的系统异常，将由全局异常拦截器返回统一的错误 JSON 格式。

**6. 数据结构定义(DTO)**

- **`PublicRoomTypeCheckResponse`(响应出参对象)**

  用于向前端隔离暴露 Entity，仅提供展示所需的必要字段。

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `roomType` | String | 是 | 房型名称（如 Single, Double） |
  | `price` | BigDecimal | 是 | 每晚基础价格 |
  | `description` | String | 否 | 房型营销描述文本 |
  | `photo` | String | 否 | 图片的 Base64 编码字符串。若数据库无图或解析失败，该字段为 null |
  | `totalGuests` | Integer | 是 | 房型最大容纳人数 |

## 二、 普通用户模块(User)

面向已登录的注册用户，提供房间预订与订单管理功能。该模块的所有接口均需进行身份验证（测试阶段通过路径参数 `currentUserName` 模拟 JWT 解析）。

### 2.1 预订房间

**1. 接口作用/描述**

用户提交预订请求。系统会自动校验日期合法性、房型状态，并执行**智能排房算法**分配具体的物理房间。同时，系统会冻结当前价格生成**快照**存入订单，并开启事务确保数据一致性。

**2. 请求方式**

`POST`

**3. 请求路径**

`/user/book_room/{currentUserName}`

**4. 请求参数**

- **路径参数**：

  | 参数名 | 类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `currentUserName` | String | 是 | 当前登录用户的账号 |

- **请求体 - Form Data 或 JSON**：
  参考下方 `UserBookRoomRequest` 数据结构定义。

**5. 响应结果**

- **成功响应(`200 OK`)**
  
  ```text
  booking processed successfully

- **失败响应(`400 Bad Request` / `500 Internal Server Error`)**

  - 日期非法（如退房早于入住）：抛出异常 `"Check-out date must be after check-in date."`
  - 房型不存在或已下架：抛出异常 `"Room type not exists."`
  - 房间已订满：抛出异常 `"Sorry, all rooms of this type are occupied for the selected dates."`

**6. 数据结构定义(DTO)**

- **`UserBookRoomRequest`(入参对象)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `roomType` | String | 是 | 房型名称（如 Single, Double） |
  | `checkInDate` | LocalDate | 是 | 入住日期（格式：YYYY-MM-DD） |
  | `checkOutDate` | LocalDate | 是 | 退房日期（格式：YYYY-MM-DD） |

**7. 核心业务逻辑解析与时序图**

排房与快照机制：系统先通过 SQL 一次性查出该时间段所有被占用的房间 ID，再结合 Stream API 在内存中做差集过滤，获取第一间空闲房间（防止 N+1 查询）。在生成订单时，冗余存下当时的房型名称和价格（Snapshot），避免未来改价导致历史账单错乱。

![](./imgs/user_book_room.png)

### 2.2 获取当前用户的所有订单

**1. 接口作用/描述**

查询当前登录用户名下的所有历史及待生效订单。系统利用订单表中的快照字段直接返回房型和价格信息，避免多表 JOIN，大幅提升查询性能。

**2. 请求方式**

`GET`

**3. 请求路径**

`/user/my_bookings/{currentUserName}`

**4. 请求参数**

- **路径参数**

  | 参数名 | 类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `currentUserName` | String | 是 | 当前登录用户的账号 |

**5. 响应结果**

- **成功响应 (`200 OK`)**

  返回一个 JSON 数组，数组元素为 `UserBookingCheckResponse` 对象。
  
  ```json
  [
    {
      "id": 1,
      "checkInDate": "2026-12-01",
      "checkOutDate": "2026-12-03",
      "totalPrice": 400.00,
      "status": "PENDING",
      "roomTypeSnapshot": "Double",
      "roomPriceSnapshot": 200.00
    }
  ]

**6. 数据结构定义(DTO)**

- **`UserBookingCheckResponse`(响应出参对象)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `id` | Long | 是 | 订单唯一标识 |
  | `checkInDate` | LocalDate | 是 | 入住日期 |
  | `checkOutDate` | LocalDate | 是 | 退房日期 |
  | `totalPrice` | BigDecimal | 是 | 订单总价 |
  | `status` | Enum | 是 | 订单状态（PENDING / CANCELLED 等） |
  | `roomTypeSnapshot` | String | 是 | 下单时的房型名称快照 |
  | `roomPriceSnapshot` | BigDecimal | 是 | 下单时的房型单价快照|

### 2.3 取消订单

**1. 接口作用/描述**

用户取消未入住的订单。系统会执行严格的防水平越权校验和状态机校验，校验通过后将订单状态软删除（置为 CANCELLED），保留数据作为财务凭证。

**2. 请求方式**

`PUT`

**3. 请求路径**

`/user/cancel_booking/{bookingId}/{currentUserName}`

**4. 请求参数**

- **路径参数**

  | 参数名 | 类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `bookingId` | Long | 是 | 要取消的订单 ID |
  | `currentUserName` | String | 是 | 当前操作人的账号 |

**5. 响应结果**

- **成功响应(`200 OK`)**

  ```text
  booking cancelled successfully

- **失败响应(`400 Bad Request`)**

  - 非法越权：抛出异常 `"You don't have permission to cancel this booking."`
  - 状态非法：抛出异常 `"This booking cannot be cancelled."`（已入住或已取消的不可再取消）

**6. 核心业务逻辑解析与时序图**

防越权与状态机：由于前端传入了 `bookingId`，系统必须从数据库查出该订单，并强制比对 `booking.user.id` 与当前登录用户的 `user.id`。如果不匹配，直接拒绝（防水平越权）。随后校验状态，最终修改状态为 `CANCELLED`。

![](./imgs/user_cancel_booking.png)

## 三、 管理员模块(Admin)

面向酒店后台管理人员，提供全局数据的查询、房型的 CRUD、物理房间管理及上下架功能。所有接口均需 Admin 权限（测试阶段通过路径参数 `currentUserName` 模拟身份）。

### 3.1 数据查询接口

#### 3.1.1 获取全站订单

- **接口描述**：查看全站所有用户的历史及当前订单。数据包含脱敏后的用户信息和嵌套的房间信息。
- **请求方式**：`GET`
- **请求路径**：`/admin/all_bookings/{currentUserName}`
- **响应结果**：返回 `List<AdminBookingDto>` JSON 数组。

#### 3.1.2 获取所有房型

- **接口描述**：获取系统中所有房型（包含已下架的草稿态房型），用于后台管理。
- **请求方式**：`GET`
- **请求路径**：`/admin/all_room_types/{currentUserName}`
- **响应结果**：返回 `List<AdminRoomTypeDto>` JSON 数组。

#### 3.1.3 获取所有物理房间

- **接口描述**：获取系统中所有的物理房间（包含已下架的）。
- **请求方式**：`GET`
- **请求路径**：`/admin/all_rooms/{currentUserName}`
- **响应结果**：返回 `List<AdminRoomDto>` JSON 数组。

### 3.2 房型管理接口

#### 3.2.1 新增房型

- **接口描述**：创建一个新的房型。图片使用 `form-data` 文件流上传。
- **请求方式**：`POST`
- **请求路径**：`/admin/room_type/add/{currentUserName}`
- **请求参数**：`AdminRoomTypeAddRequest` (Form-Data)
- **核心逻辑**：校验房型名称唯一性，调用 `Utils` 将 MultipartFile 转为 Blob 存入数据库。

#### 3.2.2 修改房型 (局部更新)

- **接口描述**：修改房型属性。**采用局部更新策略，只有传入的非空字段才会被覆盖**。
- **请求方式**：`POST`
- **请求路径**：`/admin/room_type/{roomTypeId}/update/{currentUserName}`
- **请求参数**：`AdminRoomTypeUpdateRequest` (Form-Data)
- **核心逻辑**：使用 `StringUtils.hasText()` 防止前端传空字符串覆盖原描述；只有上传了新图片才会覆盖原 Blob。

#### 3.2.3 上架 / 下架房型

- **接口描述**：改变房型的可见状态。
- **请求方式**：`PUT`
- **请求路径**：
  - 上架：`/admin/room_type/{roomTypeId}/enable/{currentUserName}`
  - 下架：`/admin/room_type/{roomTypeId}/disable/{currentUserName}`
- **核心逻辑**：**级联操作**。下架房型时，会自动遍历该房型下的所有物理房间并将其一并下架；上架时不作级联限制。

### 3.3 物理房间管理接口

#### 3.3.1 新增房间

- **接口描述**：在指定房型下新增一个物理房间。
- **请求方式**：`POST`
- **请求路径**：`/admin/room/add/{currentUserName}`
- **请求参数**：`AdminRoomAddRequest`
- **核心逻辑**：校验房间号唯一性；校验关联的房型是否存在。

#### 3.3.2 修改房间(局部更新)

- **接口描述**：修改物理房间的房号或所属房型。
- **请求方式**：`POST`
- **请求路径**：`/admin/room/{roomId}/update/{currentUserName}`
- **请求参数**：`AdminRoomUpdateRequest`
- **核心逻辑**：若修改了房号，需校验新房号是否与其他房间冲突。

#### 3.3.3 上架 / 下架房间

- **接口描述**：改变物理房间的可预订状态。
- **请求方式**：`PUT`
- **请求路径**：
  - 上架：`/admin/room/{roomId}/enable/{currentUserName}`
  - 下架：`/admin/room/{roomId}/disable/{currentUserName}`
- **核心逻辑**：**联动操作**。上架物理房间时，如果其关联的房型是下架状态，系统会自动将该房型也上架，防止出现“幽灵房间”。

### 3.4 数据结构定义(Admin DTOs)

- **`AdminBookingCheckResponse` (订单详情)**

  | 字段名 | 数据类型 | 说明 |
  | :--- | :--- | :--- |
  | `bookingId` | Long | 订单 ID |
  | `userName` | String | 下单用户的账号 |
  | `userLastName` | String | 用户姓氏（脱敏用） |
  | `userEmail` | String | 用户邮箱 |
  | `roomDto` | Object | 嵌套的房间信息 (`AdminRoomCheckResponse`) |
  | `checkInDate` / `checkOutDate` | LocalDate | 入住/退房日期 |
  | `totalPrice` | BigDecimal | 订单总价 |
  | `status` | Enum | 订单状态 |
  | `roomTypeSnapshot` | String | 快照：房型名 |
  | `roomPriceSnapshot`| BigDecimal | 快照：单价 |

- **`AdminRoomCheckResponse` (物理房间)**

  | 字段名 | 数据类型 | 说明 |
  | :--- | :--- | :--- |
  | `id` | Long | 房间 ID |
  | `roomNum` | String | 物理房间号 |
  | `roomTypeDto` | Object | 嵌套的房型信息 (`AdminRoomTypeCheckResponse`) |
  | `isAvailable` | Boolean | 是否上架 |

- **`AdminRoomTypeCheckResponse` (房型)**

  | 字段名 | 数据类型 | 说明 |
  | :--- | :--- | :--- |
  | `id` | Long | 房型 ID |
  | `roomType` | String | 房型名称 |
  | `price` | BigDecimal | 基础价格 |
  | `description` | String | 描述 |
  | `photo` | String | 房型图片（Base64 编码） |
  | `totalGuests` | Integer | 最大容纳人数 |
  | `isAvailable` | Boolean | 是否上架 |

- **`AdminRoomTypeAddRequest` (新增房型入参)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `roomType` | String | 是 | 房型名称（全局唯一） |
  | `price` | BigDecimal | 是 | 基础价格 |
  | `description` | String | 否 | 营销描述文本 |
  | `photo` | MultipartFile | 否 | 房型展示图片文件（form-data 上传） |
  | `totalGuests` | Integer | 是 | 最大容纳人数 |

- **`AdminRoomTypeUpdateRequest` (修改房型入参)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `price` | BigDecimal | 否 | 基础价格（不传则不更新） |
  | `description` | String | 否 | 营销描述文本（不传则不更新） |
  | `photo` | MultipartFile | 否 | 房型展示图片文件（不传则不更新原图） |
  | `totalGuests` | Integer | 否 | 最大容纳人数（不传则不更新） |

- **`AdminRoomAddRequest` (新增物理房间入参)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `roomNum` | String | 是 | 物理房间号（如 101，全局唯一） |
  | `roomType` | String | 是 | 关联的房型名称（必须已存在） |

- **`AdminRoomUpdateRequest` (修改物理房间入参)**

  | 字段名 | 数据类型 | 必填 | 说明 |
  | :--- | :--- | :--- | :--- |
  | `roomNum` | String | 否 | 新物理房间号（不传则不更新；传了需保证唯一） |
  | `roomType` | String | 否 | 修改关联的房型名称（不传则不更新） |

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
  - 在数据库中比对 `订单.user_id` 与 `当前用户.id`。若不一致，直接抛出（403 拒绝访问），从物理层面切断了越权操作的可能。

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
  - 针对业务异常，统一捕获并封装为友好的 JSON 格式（包含 code、message 等），返回 HTTP 4xx 状态码。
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
