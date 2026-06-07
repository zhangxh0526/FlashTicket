# Progress

## 2026-06-06

- 读取项目约束：后续 shell 命令需要使用 `rtk` 前缀。
- 检查工作目录：当前目录只有 `题目.jpg`，不是 git 仓库。
- 查看题目图片并转写作业要求。
- 初始化本次作业规划文件：`task_plan.md`、`findings.md`、`progress.md`。
- 梳理 3 个候选系统：高并发票务预约/抢票系统、电商秒杀下单系统、共享单车租借系统。
- 初步推荐高并发票务预约/抢票系统，原因是最适合体现高并发、安全、可靠和分布式设计。
- 用户确认采用高并发票务预约/抢票系统方向。
- 用户确认系统设计通过。
- 写入正式设计规格文档：`docs/superpowers/specs/2026-06-06-flashticket-design.md`。
- 添加 `.gitignore`，避免后续公开仓库时提交题目图片中的个人联系电话和常见构建产物。
- 用户要求继续，进入实现计划阶段。
- 创建实现分支：`feature/flashticket-system`。
- 写入实现计划：`docs/superpowers/plans/2026-06-07-flashticket-implementation.md`。
- 完成实现计划自检，修正测试依赖和订单 getter/Repository 方法说明。
- 用户选择使用项目内 `.worktrees/` 作为隔离工作区目录。
- 创建隔离工作区：`.worktrees/flashticket-implementation`，分支 `feature/flashticket-implementation`。
- Task 1 Backend Scaffold 完成：生成 Spring Boot 后端脚手架并通过 baseline test。
- Task 1 规格审查通过。
- Task 1 质量审查发现 `backend/mvnw` 可执行位问题，已修复为 `100755`。
- Task 1 质量复查通过，最新实现提交为 `1305b3a`。
- Task 2 Backend Common Layer 完成：添加 `ApiResponse`、`ErrorCode`、`TimeProvider`、`GlobalExceptionHandler` 和 `CommonLayerTest`。
- Task 2 规格审查通过。
- Task 2 质量审查通过；仅记录测试层面 Minor，不阻断后续开发。
- Task 3 初次规格审查发现 schema 字段长度/default 不完全匹配，已通过后续提交修复。
- Task 3 质量审查发现订单唯一约束和 `TicketOrder.markPaid` 领域不变量问题；计划已修正为由后续 `OrderService` 约束活跃待支付订单，schema 保留历史订单。
- Task 3 按质量审查修复订单 schema、`TicketOrder.markPaid`、状态字段长度和订单领域测试。
- Task 3 最终规格复审通过，质量复审通过；后端测试 16 个通过。
- Task 4 Authentication and RBAC 完成：注册/登录、BCrypt、JWT、RBAC、AuthController、AuthService、SecurityConfig 和安全测试。
- Task 4 质量审查发现默认 JWT 密钥、actuator 暴露、重复注册竞态和登录状态码问题，已通过后续提交修复。
- Task 4 最终规格复审通过，质量复审通过；后端测试 40 个通过。
- Task 5 初次规格审查通过。
- Task 5 质量审查发现票数校验、重复车次冲突语义和列表 N+1 查询问题；决定按更严格质量口径修复。
- Task 5 按质量审查完成返修：票数 `@NotNull @Min(1)`、重复车次 409、列表批量查询。
- Task 5 最终规格复审通过，质量复审通过；后端测试 52 个通过。
- Task 6 初次规格审查通过。
- Task 6 质量审查发现默认内存库存未同步数据库库存，以及同一幂等键并发可能错误返回售罄；计划修正为默认使用数据库原子库存网关，内存网关保留为测试工具。
