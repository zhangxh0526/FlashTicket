# 面向对象分析与设计期末作业计划

## Goal

在一周内完成一个可运行、可部署到 GitHub 的小型系统，并同步产出可支撑课程报告的分析设计材料。系统需要能体现高并发、高安全、高可靠，以及面向对象分析与设计课程要求中的用例、领域模型、分层架构和分布式部署设计。

## Current Context

- 工作目录：`F:\面向对象`
- 当前文件：`题目.jpg`
- Git 状态：当前目录还不是 git 仓库
- 截止要求：图片中写明 6 月 17 日提交纸质报告，A4 不少于 20 页，双面打印，简装

## Phases

| Phase | Status | Output |
| --- | --- | --- |
| 1. 读取题目与课程要求 | complete | `findings.md` 中的题目转写与要求摘要 |
| 2. 系统选型与范围收敛 | complete | 2-3 个候选系统方案、推荐方案 |
| 3. 设计文档确认 | complete | `docs/superpowers/specs/2026-06-06-flashticket-design.md` |
| 4. 实现计划拆分 | complete | `docs/superpowers/plans/2026-06-07-flashticket-implementation.md` |
| 5. 系统开发 | complete | 可运行前后端、数据库、Redis 库存网关、订单超时释放、部署资产 |
| 6. 验证与压测 | complete | 后端 114 个测试通过、前端构建通过、健康检查和端到端 smoke flow 通过；Docker/k6 本机未安装 |
| 7. 报告素材整理 | complete | PlantUML 图表、报告大纲、演示截图 |
| 8. GitHub 与交付收尾 | in_progress | README、部署说明、截图已准备；尚未推送远程 GitHub |

## Working Decisions

- 先做选题和设计，不直接写代码。
- 系统应小而完整，避免一周内无法收口。
- 技术复杂度要服务于报告得分点：并发、安全、可靠、架构图、部署图、用例和领域类图。
- 已确认系统方向：高并发票务预约/抢票系统。

## Errors Encountered

| Error | Attempt | Resolution |
| --- | --- | --- |
| 当前目录不是 git 仓库 | `git status --short` | 后续选题确认后初始化仓库或创建 GitHub 仓库 |
| PowerShell 不接受 `&&` 串联 | 提交 Task 10 跟踪文档时使用单行串联命令 | 拆成独立 `git add` 和 `git commit` 命令 |
| 本地健康检查返回 503 | `/actuator/health` 在无 Redis/RabbitMQ 环境下返回 DOWN | 默认关闭 Rabbit/Redis health，`redis` profile 单独启用 Redis health，并补回归测试 |
| Python Playwright 未安装 | `python -c "import playwright"` | 改用 `@playwright/cli` 的 npx CLI 进行页面快照和截图 |
