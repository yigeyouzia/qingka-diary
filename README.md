# 轻卡日记

Vue 3 + TypeScript、Java 21 + Spring Boot、AgentScope Java。面向饮食记录的单机网页版，提供每日签到、按餐次记账和手动热量目标。使用本机 MySQL。图片识别按需配置百炼密钥，其他功能可离线使用。

[本次交付和验收](DELIVERY.md) · [调研与路线图](docs/PLAN.md) · [接口约定](docs/API.md) · [持续交付指南](docs/CONTINUITY.md) · [维护约定](AGENTS.md)

0.2.0 已迁移至 MySQL、MyBatis-Plus、Mapper XML 和 YAML。详见[后端规范](docs/BACKEND.md)、[餐食单表 JSON 设计](docs/sql/README.md)和[云端选型备忘](docs/CLOUD.md)。从 0.1.0 升级时先读[备份与导入](docs/CONTINUITY.md)。

![轻卡日记首页](docs/screenshots/today.png)

## 第一次打开

首次克隆后请先完成下方的新机器准备。确认 MySQL 运行中。macOS 上双击根目录的 **start.command**，浏览器会打开 [本机网站](http://127.0.0.1:8080/)。保留终端窗口，按 Control+C 结束本次启动的服务。如果已有同一服务在运行，双击只会打开浏览器。

也可从项目根目录运行下面的命令。

```bash
./scripts/run
```

脚本在包不存在时先构建。**改动源码后用 `./scripts/build` 重新打包，再启动。** 应用包在 `server/target/kaluli.jar`。只运行已有包需要 JDK 21，构建源码还需 Node.js 24、npm 和首次下载依赖的网络。Java 版本由项目脚本选择，不改系统默认 Java。端口占用时可用 `PORT=8090 ./scripts/run`，端口变化不影响 MySQL 中的记录。

### 新机器准备

1. 安装 JDK 21 和 MySQL 8（8.0.19 及以上，使用行别名和 CHECK 约束）。创建独立空库 `CREATE DATABASE kaluli CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;`。应用启动时由 Flyway 建表，不执行 docs/sql 中的草案。
2. 设置环境变量 `KALULI_DB_USERNAME` 和 `KALULI_DB_PASSWORD`。也可在仓库外的 `~/.config/kaluli/mysql.env` 中分两行填写 `变量名=值`，无引号、无 export，权限设为 600。脚本优先取已有环境变量。IDE 或直接运行 JAR 需在进程环境中设置这两个变量。
3. 默认连接 `127.0.0.1:3306/kaluli`。按需用 `KALULI_DB_PORT`、`KALULI_DB_NAME` 切换本机端口与库名。开始前确认库名与备份。运行应用需有业务库读写及执行版本迁移的权限。
4. 构建和测试还需本机 `mysql` 命令、OpenSSL 和临时库的创建与删除权限。可给测试命令单独设置同名账号环境变量。测试库名随机，退出自动清理。

## 体验与个人数据

- 右上角 **体验用户** 是首次打开的默认入口。内含示例餐食和签到历史，数据在这个地址下的浏览器 localStorage。切换端口或浏览器会得到独立的体验数据。
- 点击头像 → **我的日记**，首次使用空库时从空白档案开始。个人数据保存到本机 MySQL 的 `kaluli` 库，重启可继续使用。它是单机共享空间，没有账号认证。仅在可信本机使用，避免开放到公网。
- 在「热量计划」中可选择减脂、维持、增肌，记录可选身高体重，手动填写每日千卡。示例值仅用于演示。新目标从今天生效，历史日期仍取当时的计划。
- 点击餐次右侧的加号新增，点「饮食记录」里的已有条目编辑或删除。可补记过去的餐食。签到只允许当天，按上海时区计算。
- 「拍照记录」支持本机预览、主动识别和手动填写。目标保持手动设置。

## 单次图片识别

使用 AgentScope Java 和阿里云百炼 `qwen3-vl-plus`。在启动 Java 的环境中设置 `DASHSCOPE_API_KEY`，按需设置北京地域业务空间的 `DASHSCOPE_BASE_URL`（以 `/compatible-mode/v1` 结尾）。本机脚本支持在 `~/.config/kaluli/vision.env` 分两行写入这两个变量，格式为 `变量名=值`，权限设为 600。直接运行 JAR 或在 IDE 启动时请设置进程环境变量。修改后重启。

1. 打开「拍照记录」，选择不超过 10 MiB 的 JPG、PNG 或 WebP。此时仅在本机预览。
2. 点击「识别这顿饭」后，网页将压缩图发给本机 Java，Java 重新编码后向百炼发一次请求，可能产生模型费用。模型处理与留存按提供方规则执行。
3. 核对整餐千卡、食物明细和用油提示。混合菜、份量和遮挡会影响估算。点击「填入名称和热量」后可以修改，关闭弹窗即放弃。
4. 只有另行点击「保存记录」才按现有手填方式保存名称、热量、日期和餐次。识别本身不保存照片、明细、原估算或调用历史。详见 [接口与示例](docs/API.md)。

## 开发方式

在项目根目录操作。Maven Wrapper 固定 3.9.11，优先走 `./scripts/maven`。macOS 通过 java_home 选择 JDK 21，其他环境使用 JAVA_HOME 或 PATH，也可用 KALULI_JAVA_HOME 指定。IDE 的项目 SDK 和 Maven Runner 均选 21。

```bash
# 首次从源代码安装或锁文件变化后
npm --prefix web ci

# 两个终端分别运行
./scripts/maven spring-boot:run
npm --prefix web run dev
```

开发页面在 [127.0.0.1:5173](http://127.0.0.1:5173/)，Vite 将 /api 请求代理到 8080。若应用包已在 8080 运行，可直接复用，修改 Java 代码前先关掉旧进程。开发时覆盖 PORT 需两端一致。测试统一通过项目脚本进入独立的 `kaluli_test_*` 库。

| 命令 | 结果 |
| --- | --- |
| `./scripts/maven test` | 运行 Java 接口、MySQL 与离线迁移测试，不依赖网页 |
| `./scripts/build` | 类型检查、编译 Vue、测试 Java、将网页资源放入可执行 JAR |
| `./scripts/verify` | 干净构建、日期和目标测试、重启持久化、Chrome 联调 |
| `npm --prefix web run screenshots` | 从运行中的默认服务用独立体验会话更新 6 张截图 |
| `./scripts/release` | 仅在明确需要 ZIP 时手动执行，生成源码、文档与 JAR 的压缩包及 SHA-256 校验文件 |

日常开发使用 `./scripts/verify` 验证，按功能分批提交到 Git。常规提交与推送不生成 ZIP。GitHub Actions 仅在手动触发验证时上传 JAR。

本地浏览器验证使用安装好的 Chrome。只有 Chromium 的环境可先在 web 目录执行 `npx playwright install chromium`，然后从项目根运行 `CI=1 ./scripts/verify`。完整检查会使用 18081 和临时随机端口，测试数据与日常数据库分开。

## 代码入口

| 位置 | 用途 |
| --- | --- |
| [App.vue](web/src/App.vue) · [组件](web/src/components) · [样式](web/src/style.css) | 哈希导航、弹窗、三页布局与响应式样式 |
| [diary.ts](web/src/diary.ts) · [storage.ts](web/src/storage.ts) | 日期、连续天数、有效目标、数据类型和两种存储 |
| [Java 源码](server/src/main/java/cn/kaluli) | 控制器、服务、MyBatis-Plus 和 AgentScope 图片识别 |
| [版本迁移](server/src/main/resources/db/migration/V1__diary.sql) · [Mapper XML](server/src/main/resources/mapper) · [YAML](server/src/main/resources/application.yaml) | 签到、计划、餐食与本机配置 |
| [测试](web/test) · [接口测试](server/src/test/java/cn/kaluli/ApiTest.java) | 前端、真实浏览器、持久化和后端用例 |
| [插画和提示词](docs/ART.md) · [变更日志](CHANGELOG.md) | 视觉资源来源及版本记录 |
