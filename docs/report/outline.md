# 面向对象分析与设计课程大作业报告大纲

题目建议：FlashTicket 高并发票务预约系统的面向对象分析与设计

本文件是报告写作脚手架，不是最终报告全文。建议按本大纲扩展到 20 页以上，并把代码截图、运行截图、测试结果、压测输出和 UML 图插入到对应章节。

## 0. 建议页数分配

| 章节 | 建议页数 | 写作重点 |
| --- | ---: | --- |
| 封面、摘要、目录 | 1-2 | 项目名称、作者信息、关键词、报告结构 |
| AI 与 Agent 开发讨论 | 3-4 | 软件开发影响、开发者新技能、Agent 流程与困难 |
| 系统 Vision 与需求建模 | 3-4 | 背景、范围、角色、用例图、关键用例 |
| FURPS+、词汇表、业务规则 | 3-4 | 质量属性、统一术语、约束规则 |
| 领域建模与架构设计 | 4-5 | 领域类图、分层架构、组件图、部署图 |
| 系统实现与验证 | 4-5 | 关键代码、Docker、测试、k6 压测、健康检查 |
| 总结与交付说明 | 1-2 | 经验、问题、未来扩展、GitHub 提交说明 |

## 1. 目录建议

1. AI 对软件开发的影响
2. AI 时代软件开发人员的新知识与新技能
3. 基于 Agent 的软件开发流程、技术栈与困难
4. FlashTicket 系统 Vision
5. 需求建模与用例图
6. 关键用例：用户抢票下单
7. FURPS+ 补充性规格
8. 词汇表
9. 业务规则
10. 部分领域类图
11. 分层架构设计
12. 组件图与部署图
13. 系统实现与核心代码说明
14. 测试、压测与可靠性验证
15. GitHub 交付说明
16. 总结与展望

## 2. 必备图表、截图与证据清单

- 用例图：插入 `docs/diagrams/use-case.puml` 渲染结果。
- 部分领域类图：插入 `docs/diagrams/domain-class.puml` 渲染结果。
- 组件图：插入 `docs/diagrams/component.puml` 渲染结果。
- 部署图：插入 `docs/diagrams/deployment.puml` 渲染结果。
- 前端截图：登录/注册页、票务查询页、抢票结果、订单列表、模拟支付、后台创建车次。
- API 证据：注册/登录、查询车次、提交预约、支付订单、健康检查的请求和响应截图。
- 测试证据：后端 `mvnw.cmd test` 结果、前端 `npm run build` 结果。
- 压测证据：`tests/k6/reserve-ticket.js` 运行输出，重点展示 100 VUs、成功/售罄/冲突比例、无超卖说明。当前实现不声明已具备限流；若后续接入网关限流，再补充 429 证据。
- 部署证据：Docker Compose 启动截图、容器列表、`http://localhost:8088` 页面和 `/actuator/health` 健康检查。
- GitHub 证据：仓库地址、README、提交历史、目录结构截图。

## 3. AI 对软件开发的影响

- 正向影响：
  - 需求澄清、方案比较、代码生成、单元测试补全、文档整理的效率提升。
  - Agent 可以连续执行“读代码、修改、测试、提交”的闭环，减少重复劳动。
  - 对课程项目而言，AI 能帮助快速补齐 UML 图、FURPS+、业务规则、README 和测试脚本。
- 风险与限制：
  - AI 容易产生不存在的接口、过度设计或与实际代码不一致的文档。
  - 复杂并发、事务边界、安全配置仍需要人工审查和验证。
  - 不能把 AI 输出直接当作事实，必须用测试、运行结果和代码审查校验。
- 本项目中的体现：
  - 通过 Agent 分解任务、生成实现计划、逐步完成后端、前端、部署、压测和报告材料。
  - 每一项关键功能均通过测试或人工检查约束，避免只停留在“看起来可用”。

## 4. AI 时代软件开发人员的新知识与新技能

- 需求表达能力：能把模糊目标转成可验证的任务、接口、数据模型和验收标准。
- 架构判断能力：能判断 AI 方案是否过度复杂，是否符合高内聚、低耦合和可扩展原则。
- Prompt 与 Agent 协作能力：能给出上下文、约束、文件路径、提交要求和验证标准。
- 代码审查能力：能检查事务、幂等、权限、错误处理、测试覆盖和安全配置。
- 测试与验证能力：能用单元测试、接口测试、构建、Docker、k6 压测验证系统行为。
- 安全意识：密钥不能硬编码到公开仓库，JWT、RBAC、密码哈希、输入校验不能省略。
- 文档能力：能让报告、README、UML 图和代码保持一致。

## 5. 基于 Agent 的软件开发流程、技术栈与困难

### 5.1 开发流程

1. 读取课程题目，转写报告要求。
2. 对比候选系统，选择高并发票务预约系统。
3. 编写系统设计规格和实现计划。
4. 按任务逐步实现：后端脚手架、通用层、领域模型、认证、票务、预约、Redis、订单支付、前端、部署压测、报告素材。
5. 每个任务完成后运行测试或构建，记录进度和审查结果。
6. 最后整理 UML 图、报告大纲、README 和 GitHub 交付材料。

### 5.2 技术栈

- 后端：Java、Spring Boot、Spring Web、Spring Security、JWT、Spring Data JPA、Flyway。
- 数据库：PostgreSQL，用于用户、车次、库存、预约、订单、支付和审计日志。
- 缓存/高并发库存：Redis，`redis` profile 下使用 Lua 脚本原子扣减热点库存。
- 前端：Vue 3、Vite、TypeScript。
- 部署：Docker Compose、Nginx 反向代理。
- 压测：k6，模拟热点车次 100 VUs 并发预约。
- 建模：PlantUML，用于用例图、领域类图、组件图和部署图。

### 5.3 遇到的困难与处理

- 并发库存一致性：默认 profile 使用数据库原子更新，部署 profile 使用 Redis Lua，统一通过 `InventoryGateway` 隔离实现差异。
- 幂等与重复提交：预约表使用 `(user_id, trip_id, idempotency_key)` 唯一约束，服务层对相同幂等键做本地锁和重复恢复。
- 支付与过期取消竞争：支付时检查订单状态和过期时间，过期任务取消订单后释放库存，释放失败时恢复为可重试状态。
- 部署密钥：PostgreSQL 密码和 JWT 密钥通过环境变量注入，不写死在 Compose 文件中。
- 文档一致性：报告图表只描述已实现的模块，不引入未实现的消息队列或复杂微服务。

## 6. FlashTicket 系统 Vision

FlashTicket 是一个面向热门车票预约场景的高并发票务预约子系统，参考 12306 抢票流程，但范围收敛为注册登录、票务查询、抢票预约、无超卖库存扣减、订单创建、模拟支付、超时取消释放库存和后台车次维护。

系统目标：

- 在高并发请求下保证库存不超卖。
- 用户能完成从注册、登录、查询、抢票到支付的闭环。
- 管理员能维护票务资源。
- 后端服务无状态，支持通过多实例扩展吞吐。
- 通过 Redis、PostgreSQL、Docker Compose、Nginx 和 k6 体现分布式部署、高吞吐、高并发和低延迟设计。

## 7. 需求建模与用例图

### 7.1 参与者

- 游客：未登录用户，可以注册、登录、查询公开票务信息。
- 注册用户：可以查询票务、提交抢票预约、查看订单、模拟支付。
- 管理员：继承注册用户能力，并可维护票务资源。

### 7.2 主要用例

- 注册
- 登录
- 查询票务
- 提交抢票预约
- 库存原子锁定
- 生成待支付订单
- 查看订单
- 模拟支付
- 维护票务资源

健康检查 `/actuator/health` 是公开运维探针，k6 压测是交付验证证据，二者不作为管理员产品用例建模。

### 7.3 用例图插入位置

在本节插入 `docs/diagrams/use-case.puml` 的渲染图。图中应突出关键用户流程：登录 -> 查询票务 -> 提交抢票预约 -> 库存锁定 -> 生成待支付订单 -> 模拟支付。

## 8. 关键用例：用户抢票下单

| 项目 | 内容 |
| --- | --- |
| 用例名称 | 用户抢票下单 |
| 主参与者 | 注册用户 |
| 相关参与者 | 票务目录模块、预约模块、库存网关、订单模块、支付模块、PostgreSQL、Redis |
| 前置条件 | 用户已注册并登录；目标车次存在；票务处于可售状态 |
| 后置条件 | 成功时生成待支付订单并锁定 1 张库存；失败时不创建订单且不扣减库存 |

### 8.1 正常流程

1. 用户打开票务查询页面。
2. 系统返回可售车次列表和余票信息。
3. 用户选择目标车次并点击抢票。
4. 前端生成幂等键，携带 JWT 向 `POST /api/reservations` 提交请求。
5. 后端通过 Spring Security 校验 JWT 和用户状态。
6. 预约服务检查车次是否存在，并检查幂等键是否已有预约。
7. 预约服务调用 `InventoryGateway.tryReserve(tripId, 1)`。
8. 默认 profile 下数据库执行原子库存扣减；`redis` profile 下 Redis Lua 脚本检查库存并原子 `DECRBY`。
9. 库存锁定成功后，系统保存 `Reservation`。
10. 订单服务创建 `PENDING_PAYMENT` 状态的 `TicketOrder`。
11. 系统向前端返回预约编号、订单号和预约状态。
12. 用户进入订单页面，点击模拟支付。
13. 支付服务检查订单归属、状态和过期时间。
14. 系统将订单标记为 `PAID`，写入 `Payment` 流水。
15. 用户在订单列表中看到已支付订单。

### 8.2 备选流程

| 编号 | 场景 | 系统处理 |
| --- | --- | --- |
| A1 | 用户未登录或 JWT 无效 | 返回 401，不执行库存扣减 |
| A2 | 普通用户访问后台维护接口 | 返回 403 |
| A3 | 目标车次不存在 | 返回参数错误，不创建预约 |
| A4 | 库存不足 | `InventoryGateway.tryReserve` 返回 false，系统返回售罄错误 |
| A5 | 用户重复点击抢票 | 根据幂等键返回已有预约/订单，避免重复扣库存 |
| A6 | 预约已扣库存但保存订单失败 | 捕获异常并调用 `InventoryGateway.release` 释放库存 |
| A7 | 订单超时未支付 | `OrderExpiryJob` 取消待支付订单并释放库存 |
| A8 | 用户重复支付 | 若订单已支付，直接返回已支付状态，保持支付幂等 |
| A9 | 支付时订单已取消或已过期 | 返回错误，不生成支付流水 |

## 9. FURPS+ 补充性规格

| 类别 | 规格说明 | 本项目证据 |
| --- | --- | --- |
| Functionality 功能性 | 支持注册登录、JWT/RBAC、票务查询、抢票预约、订单、模拟支付、后台车次维护 | 后端 Controller、前端页面、接口测试 |
| Usability 易用性 | 用户可在前端完成登录、查询、抢票、支付；后台页面可创建车次 | Vue 页面截图 |
| Reliability 可靠性 | 库存扣减失败不创建订单；订单超时取消并释放库存；支付幂等 | `ReservationService`、`OrderExpiryJob`、`PaymentService` 测试 |
| Performance 性能 | Redis Lua 原子扣减热点库存；后端无状态可横向扩展；k6 模拟并发预约 | k6 压测脚本和结果 |
| Security 安全性 | BCrypt 密码哈希、JWT、RBAC、禁用 session、管理接口鉴权 | `SecurityConfig`、Auth 测试 |
| Supportability 可支持性 | README 提供启动、测试、压测、Docker Compose 说明 | README、Compose 文件 |
| Implementation 实现约束 | Java Spring Boot + Vue 3 + PostgreSQL + Redis + Nginx + Docker Compose | 项目目录和依赖文件 |
| Interface 接口约束 | REST API，统一 `/api` 前缀，Nginx 代理前后端 | Controller 和 Nginx 配置 |
| Operations 运维约束 | 健康检查 `/actuator/health`；环境变量注入密钥 | application.yml、docker-compose.yml |
| Packaging 交付约束 | GitHub 仓库包含源代码、迁移脚本、压测脚本、报告素材 | Git 提交和目录截图 |

## 10. 词汇表

| 术语 | 定义 |
| --- | --- |
| FlashTicket | 本课程项目实现的高并发票务预约系统 |
| 游客 | 未登录用户，只能注册、登录和查询公开票务 |
| 注册用户 | 已登录普通用户，可抢票、查看订单和支付 |
| 管理员 | 拥有 `ADMIN` 角色，可维护票务资源 |
| Trip | 车次或票务资源，包含车次号、出发到达站、发到时间和销售状态 |
| Station | 站点，包含站点编码和名称 |
| TicketInventory | 车次库存，包含总库存、可用库存和版本号 |
| Reservation | 抢票预约记录，表示用户已锁定一张票的临时状态 |
| Idempotency Key | 幂等键，用于识别重复提交，避免重复扣库存和重复建单 |
| TicketOrder | 订单，维护待支付、已支付、已取消等状态 |
| Payment | 支付流水，本项目为模拟支付 |
| InventoryGateway | 库存网关接口，隔离数据库库存扣减和 Redis Lua 扣减 |
| Redis Lua | Redis 端执行的 Lua 脚本，保证库存检查和扣减原子完成 |
| k6 | 压测工具，用于模拟大量虚拟用户并发抢票 |
| RBAC | Role-Based Access Control，基于角色的权限控制 |

## 11. 业务规则

| 编号 | 规则 | 说明 |
| --- | --- | --- |
| BR-01 | 未登录用户不能提交抢票预约 | `/api/reservations` 需要 JWT |
| BR-02 | 普通用户不能维护票务资源 | `/api/admin/**` 需要 `ADMIN` 角色 |
| BR-03 | 每次抢票预约默认锁定 1 张票 | 当前系统范围不做多乘客、多座位选择 |
| BR-04 | 库存扣减必须原子完成 | 防止高并发下超卖 |
| BR-05 | 同一用户、同一车次、同一幂等键只能生成一个预约 | 数据库唯一约束保证 |
| BR-06 | 一个预约最多对应一个订单 | `ticket_order.reservation_id` 唯一 |
| BR-07 | 待支付订单超时后必须取消 | 定时任务扫描过期订单 |
| BR-08 | 订单取消后必须释放库存 | 释放失败时恢复为可重试状态 |
| BR-09 | 已取消订单不能支付 | 支付服务检查状态 |
| BR-10 | 已支付订单重复支付应保持幂等 | 返回已支付订单，不重复生成支付流水 |
| BR-11 | 车次号和站点编码不能重复 | 数据库唯一约束保证 |
| BR-12 | 密码必须哈希存储 | 使用 BCrypt，不保存明文密码 |

## 12. 部分领域类图

在本节插入 `docs/diagrams/domain-class.puml` 的渲染图。

写作要点：

- `User`、`Role` 表示身份与权限。
- `Station`、`Trip`、`TicketInventory` 表示票务资源和库存。
- `Reservation` 使用幂等键表达抢票请求锁定结果。
- `TicketOrder` 封装订单状态和 `markPaid`、`cancelIfExpired` 等领域行为。
- `Payment` 保存支付流水，保证订单支付记录可追溯。
- `InventoryGateway` 是关键抽象，使业务层不依赖具体库存实现。
- `DatabaseInventoryGateway` 适合默认本地运行，使用数据库原子更新。
- `RedisInventoryGateway` 适合高并发部署，使用 Redis Lua 降低热点数据库写冲突。

## 13. 分层架构设计

### 13.1 分层结构

- 表现层：Vue 3 前端页面，负责用户交互、表单提交和状态展示。
- 反向代理层：Nginx 统一暴露 `http://localhost:8088`，服务前端静态资源并转发 `/api`。
- 接口层：Spring MVC Controller，负责 REST API、参数校验和认证入口。
- 应用层：Service 编排业务流程，如抢票预约、支付、过期取消。
- 领域层：实体和值对象表达核心业务状态与不变量，如订单状态迁移。
- 基础设施层：Repository、PostgreSQL、Redis、Flyway、Docker Compose。
- 测试与压测层：JUnit、Spring Boot Test、k6。

### 13.2 高内聚、低耦合与适应性

- 高内聚：认证、票务、预约、订单、支付、后台维护按业务能力分包，每个模块职责集中。
- 低耦合：预约服务依赖 `InventoryGateway` 接口，而不是直接依赖 Redis 或数据库实现。
- 可替换性：默认 profile 使用数据库库存网关，`redis` profile 使用 Redis 库存网关，应用层代码不需要修改。
- 可扩展性：后端不保存 session，增加 API 实例不会破坏登录态；共享状态由 PostgreSQL 和 Redis 承担。
- 可测试性：库存网关、订单、支付、认证等模块均有独立测试。

## 14. 组件图与部署图

### 14.1 组件图说明

在本节插入 `docs/diagrams/component.puml` 的渲染图。

说明重点：

- 前端、Nginx、后端模块、Redis、PostgreSQL 和 k6 的关系。
- 后端内部模块包括 Auth、Ticket Catalog、Reservation、Order、Payment、Admin、Common/Security。
- `Reservation Module` 通过 `InventoryGateway` 调用数据库原子扣减或 Redis Lua 扣减。
- `OrderExpiryJob` 定时取消超时订单并释放库存。
- k6 从系统入口发起压力请求，验证高并发预约行为。

### 14.2 部署图说明

在本节插入 `docs/diagrams/deployment.puml` 的渲染图。

说明重点：

- Browser 和 k6 都通过宿主机 `8088` 访问 Nginx 前端容器。
- Nginx 在容器内监听 `80`，转发 `/api/*` 和 `/actuator/health` 到后端 `8080`。
- 后端 Spring Boot API 无状态，可按副本数横向扩展。
- Redis 容器监听 `6379`，存放热点车次库存并执行 Lua 原子扣减。
- PostgreSQL 容器监听 `5432`，持久化所有核心业务记录。
- Docker 网络隔离内部组件，只对外暴露统一入口。

## 15. 系统实现与核心代码说明

建议按模块各选 1-2 张代码截图，不要大段粘贴代码。

- 认证与权限：
  - `AuthController`：注册、登录接口。
  - `JwtService`：生成和验证 JWT。
  - `SecurityConfig`：无状态会话、公开接口、管理员接口和普通 API 鉴权规则。
- 票务查询与后台维护：
  - `TicketController`：公开车次查询。
  - `TicketAdminController`：管理员创建车次和库存。
  - `TicketService`：车次、站点和库存组合查询。
- 抢票预约：
  - `ReservationController`：提交预约入口。
  - `ReservationService`：用户校验、幂等键、库存锁定、预约保存、订单创建。
  - `InventoryGateway`：库存扣减抽象。
- 库存实现：
  - `DatabaseInventoryGateway`：默认数据库原子更新，适合本地和测试。
  - `RedisInventoryGateway`：Redis Lua 原子扣减，适合部署和压测。
- 订单与支付：
  - `TicketOrder`：订单状态和领域方法。
  - `OrderService`：订单创建、查询、过期取消。
  - `PaymentService`：模拟支付、重复支付幂等。
  - `OrderExpiryJob`：定时扫描超时订单并释放库存。
- 部署与压测：
  - `infra/docker-compose.yml`：PostgreSQL、Redis、backend、frontend。
  - `infra/nginx.conf`：前端静态资源和 API 代理。
  - `tests/k6/reserve-ticket.js`：并发预约压测。

## 16. 测试、压测与可靠性验证

### 16.1 单元与集成测试

写作时补入实际运行截图和测试数量。

- 后端测试命令：在 `backend` 目录运行 `.\mvnw.cmd test`。
- 前端构建命令：在 `frontend` 目录运行 `npm run build`。
- 已覆盖方向：
  - Auth/JWT/Security 测试。
  - 票务创建和查询测试。
  - 数据库库存网关、Redis 库存网关测试。
  - 预约幂等、无超卖和订单创建测试。
  - 订单支付、过期取消和释放库存测试。

### 16.2 并发压测

- 启动 Docker Compose 后设置 `BASE_URL=http://localhost:8088` 和用户 JWT。
- 使用 k6 运行 `tests/k6/reserve-ticket.js`。
- 脚本用 100 个虚拟用户持续提交预约请求。
- 当前高并发控制来自 Redis Lua 或数据库原子库存扣减、幂等键、数据库唯一约束和 JWT 鉴权；系统当前未内置 rate limiter。
- 期望结果：
  - 系统在库存有限时只允许有限数量成功预约。
  - 其余请求返回售罄或冲突等可解释状态。
  - 不出现库存为负数或订单数超过库存的超卖情况。
  - 429/rate limiting 可作为未来网关扩展启用后再验证。

### 16.3 高可靠性说明

- 订单创建失败时释放库存，避免库存被永久占用。
- 定时任务取消过期待支付订单并释放库存。
- 支付接口检查订单状态和过期时间，避免取消后支付。
- 释放库存失败时恢复订单状态以便下次重试。
- PostgreSQL 唯一约束兜底防重复预约、重复订单和重复支付流水。

## 17. GitHub 交付说明

- README 应包含：
  - 项目简介。
  - 本地后端测试命令。
  - 本地前端构建命令。
  - Docker Compose 启动命令和环境变量。
  - k6 压测命令。
  - 演示流程。
- 仓库目录建议截图：
  - `backend/`
  - `frontend/`
  - `infra/`
  - `tests/k6/`
  - `docs/diagrams/`
  - `docs/report/`
- 提交说明：
  - 不提交真实密钥、数据库密码和个人敏感信息。
  - 使用环境变量配置 `POSTGRES_PASSWORD` 和 `FLASHTICKET_JWT_SECRET`。
  - 最终报告中注明 GitHub 仓库地址、主要提交记录和运行环境。

## 18. 总结与展望

- 总结本项目完成的 OOAD 内容：用例建模、领域建模、FURPS+、业务规则、分层架构、组件图、部署图。
- 总结高并发设计：无状态后端、Redis Lua、数据库唯一约束、幂等键、超时释放、k6 压测。
- 总结 Agent 辅助开发经验：适合分解任务、补齐测试和文档，但必须由人进行架构判断和结果验证。
- 未来扩展：
  - 增加真实支付渠道。
  - 增加限流中间件或网关级限流。
  - 增加候补队列和异步通知。
  - 增加 Prometheus/Grafana 监控。
  - 将后台管理、订单、支付拆分为更独立的服务。
  - 支持多乘客、座席选择、退票和改签。
