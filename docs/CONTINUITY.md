# 持续交付与接手指南

当前基线为 0.2.0，功能事实和证据见 [DELIVERY.md](../DELIVERY.md)。代码仓库为 [yigeyouzia/qingka-diary](https://github.com/yigeyouzia/qingka-diary)。应用运行在本机，云部署仅有选型文档。

## 1. 下一轮从哪里开始

2026-12-29 调整顺序，保留原任务编号。已完成 MySQL、后端分层、图片识别和确认保存。数据类和中文注释遵循[维护约定](../AGENTS.md#java-后端约束)。云端仅保留选型文档。用户和个性化功能排到饮食主线之后。

| 编号 | 建议顺序 | 开工输入和改动点 | 最小验收 |
| --- | --- | --- | --- |
| K00 | 已完成 | 按[表结构与迁移](sql/README.md)和[Java 约束](BACKEND.md)完成 MySQL、MyBatis-Plus、XML、YAML 与旧库导入 | 隔离 MySQL 测试、v1 兼容、重试与回退演练通过 |
| K01 | 餐食确认与编辑 | 已完成[保存与读回](MEAL_SAVE.md)。Vue 用户确认后通过 `PUT /meals` 提交首次估算、明细和最终热量。Java DTO、JSON 明细和离线工具统一使用普通类和标准访问方法 | 取消零写入，估算 620 改为 560 后只统计 560。刷新可读明细，旧版编辑保留明细，同 UUID 重试不重复新增 |
| K03 | 单次识别已完成 | [识别流程](BACKEND.md#单次图片识别)已拆分模型、Agent 与提示词，并发上限由 YAML 管理。下一步用获准样本评测份量和重复项 | 并发时图片与结果一一对应，满额拒绝，失败后可再申请。后续再评估资源占用、上游限额和是否需要线程池 |
| K04 | 线上准备 | 依据[云部署选型](CLOUD.md)先做受限验证。多人使用前完成认证、按用户隔离、存量归属、密钥管理、备份恢复、删除与日志治理 | 冷启动和超时重试通过，两账号越权读写被拒，备份能恢复，模型密钥和原图不入日志 |
| K02 | 个性化目标 | 在计划页补充年龄等必要参数，服务端新增独立预测服务。详见 PLAN 的公式和边界 | 参数不够则手动设定。展示计算依据，确认后才写计划，历史日期不回写 |
| K05 | 微信小程序 | 有 AppID 和 HTTPS 服务后，对照网页重用 API、类型和日期测试 | 同账号两端数据一致，拍摄与相册拒绝均能返回手动录入 |

具体技术依据、估时和评测设计见 [PLAN.md](PLAN.md)。自动化测试只用本地模拟上游。下一步由用户按[手动测试说明](../README.md#手动测试本地照片)选择指定单图或整批图片，评测 V2 的食物识别、熟重和整餐热量误差。默认 `images/` 目录仅用于本机，照片不得纳入版本控制。真实请求须另获授权，勿加入常规验证流程。取得对照数据后再考虑加入单个示例。

## 2. 每轮交付

1. 阅读 README、AGENTS、DELIVERY 和当前变更，明确这轮需求与验收条件。更新 API 时同步两端类型和测试。
2. 依赖变动后运行 `npm --prefix web ci`。本地快速验证用 `./scripts/verify`。Java、重启与浏览器测试由 scripts/test-mysql 分别创建一次性 MySQL 库。使用 npm 脚本运行网页测试，避免跳过隔离入口。
3. 有界面改动时先启动新包，再执行 `npm --prefix web run screenshots`。逐项查看桌面、手机、月历、选图、餐食明细、记录和计划。截图进程使用全新浏览器上下文，仅展示体验数据。
4. 更新 CHANGELOG、DELIVERY 和后续待办。版本升级时同步修改 `web/package.json`、`web/package-lock.json` 和 `server/pom.xml`。
5. 先汇报改动范围和验证结果，默认保留工作区变更及原有暂存内容。用户明确授权本轮提交后才按功能分批提交，排除凭据、个人记录、依赖和构建产物。仅在用户明确授权本轮推送后同步到指定仓库。提交与推送可一并授权。
6. 默认不生成 ZIP。仅当用户明确需要压缩包时执行 `./scripts/release`，核对内容与 SHA-256，在空目录解压，用其他端口和隔离库检查首页、健康端点和体验签到。

本地脚本不推送或上线。GitHub Actions 在推送、拉取请求和手动执行时验证，只有手动触发时才上传当次 JAR。

## 3. 数据、升级与回退

### 0.1.0 的 H2 离线导入

1. 先停止旧服务，确认没有进程打开 `server/data/kaluli.mv.db`。将文件与同版本 JAR 复制到仓库外的私有目录。保留原文件，下面只读取副本。体验数据继续保存在浏览器内。
2. 根据 [README](../README.md) 配置本机 MySQL，创建独立空库。将下面两个环境变量指向实际副本和已创建的目标库，先用隔离库演练。确保目标库在导入期间没有其他写入者。
3. 在项目根目录运行下面的命令。[离线工具](../server/src/test/java/cn/kaluli/legacy/LegacyImport.java) 只在这条显式命令下运行。H2 驱动和读取映射只在测试类路径中。

```bash
export KALULI_H2_BACKUP="/绝对路径/备份目录/kaluli.mv.db"
export KALULI_DB_NAME=kaluli
./scripts/maven test-compile exec:java -Dexec.classpathScope=test \
  -Dexec.mainClass=cn.kaluli.legacy.LegacyImport -Dexec.cleanupDaemonThreads=false
```

4. Flyway 先应用版本迁移。工具以 0.1.0 的默认空用户名和空密码只读打开 H2 副本，向空业务表写入并在同一事务中核对三类记录。业务日期保持不变，创建时刻转 UTC，旧签到时间留空。若目标已有记录，工具只比对，遇到差异退出。失败会回滚本次业务写入，已执行的 MySQL 建表不随之撤销。
5. 核对成功时看到 `H2 snapshot matches MySQL.`。保持同一个库名，启动新版本，确认历史日期、计划和当日合计。回退时停止服务，先备份 MySQL 再使用配套旧应用与旧 H2 副本。若新库已有写入，先核对并保存增量，切勿直接切回旧数据。

### 后续 MySQL 升级

- 默认库为 `kaluli`，同一台机器上的不同项目目录可能共用此库。开发副本务必单独建库并设置 `KALULI_DB_NAME`。旧 `KALULI_DB` 文件路径已停用。
- 升级前暂停写入，在仓库外用 `mysqldump --single-transaction` 备份业务表和 Flyway 历史表，使用交互式密码输入或安全凭据配置。验证能在独立库恢复，保存配套 JAR。禁止将备份随发布包分发。
- 正式改表在 [db/migration](../server/src/main/resources/db/migration) 添加新版本。回退前保存失败现场和新写入数据，将备份恢复到独立库并用匹配的旧包验证。

## 4. 常见问题

| 表现 | 检查方式 |
| --- | --- |
| 默认 java 仍是 8 | 运行 `./scripts/maven -v` 查看项目环境。IDE 同时设置项目 SDK 与 Maven Runner |
| 网页没有新改动 | `./scripts/run` 会复用原包，开发用 Vite，验收前先重建再重启 |
| 页面能看，切换我的日记报错 | 检查 /api/v1/health 与 Vite 代理端口，确认 Java 正在运行 |
| MySQL 连接失败 | 核对本地服务、3306 端口、目标库、凭据和权限，确认未使用旧 KALULI_DB。临时库测试另需 mysql 客户端和建库删库权限 |
| 识别返回 429 | `VISION_BUSY` 表示实例并发已满，检查 `kaluli.vision.max-concurrency`。若是 `VISION_LIMIT`，请检查模型服务配额 |
| 首次构建失败 | 检查 Maven Central 与 npm 网络、代理、JDK 和锁文件。代理仅在当前终端设置，无需改全局 Java |
| 浏览器测试启动失败 | 确认 18081 空闲，本机可启动 Chrome，或按 README 用 Playwright Chromium |

## 5. 后续交付记录模板

```markdown
# 交付版本与日期
## 本轮目的与已完成范围
## 启动入口、构件名称和校验方法
## 用户可复现的检查步骤与预期结果
## 测试命令、通过数量、环境和证据
## 数据格式、迁移、备份与回退
## 已知限制和未验证项
## 下一步、依赖与建议改动位置
```
