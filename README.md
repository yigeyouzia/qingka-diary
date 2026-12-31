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
3. 核对整餐千卡、食物明细和用油提示。点击「填入名称和热量」，可修改名称、整餐热量和各项食物的名称、重量及热量，也可增删明细。未知的重量或单项热量可以留空。调整明细后请自行核对整餐热量。
4. 点击「保存记录」后，「我的日记」将确认明细、首次估算与最终整餐热量一起写入 MySQL。「体验用户」只写浏览器。取消不会产生记录。餐食不含照片、模型原文或识别历史。
5. 从「饮食记录」重新打开该餐，可编辑明细或点击「恢复估算」。修改后再次保存才会生效。每日统计只使用最终整餐热量。详见[保存流程](docs/MEAL_SAVE.md)和[编辑示例](docs/screenshots/meal-details.png)。

每个后端实例默认同时处理 **3 张图片**。可在 [application.yaml](server/src/main/resources/application.yaml) 调整 `kaluli.vision.max-concurrency`（正整数），也可在启动前设置环境变量。下例将本次启动限制为同时处理 1 张图。

```bash
KALULI_VISION_MAX_CONCURRENCY=1 ./scripts/run
```

修改源码中的 YAML 后需重新构建并重启。并发已满时立即返回 `429 VISION_BUSY`，可稍后重试或继续手填。识别请求之间只共用客户端和无状态组件，每次仅发送当前图片与提示词。详见[后端识别流程](docs/BACKEND.md#单次图片识别)。

服务端不缓存识别结果。保存沿用 `PUT /api/v1/meals`，失败后可以在原弹窗重试。首次估算由网页回传，仅供个人记账参考。详见[接口与示例](docs/API.md#确认餐食)。

### 手动测试本地照片

[MealVisionIT](server/src/test/java/cn/kaluli/agent/MealVisionIT.java) 直接注入网站的 `MealVisionAgent`，使用相同的 [V2 分段式提示词](server/src/main/java/cn/kaluli/agent/prompt/MealVisionPrompt.java) 和 JSON Schema。测试读取 `~/.config/kaluli/vision.env`，也可在 IDEA 的环境变量中配置密钥和接口地址。**每张通过校验的图片会向百炼发送一次请求，可能按张计费。** 请只放有权发送的非隐私图片。

把图片放进测试类旁边的 `server/src/test/java/cn/kaluli/agent/images/`。该目录已从 Git 和发布包排除，新克隆后按需创建。可将类顶部的 `IMAGE_DIR` 改为本机绝对路径，留空跳过测试。在 IDEA 中直接点击对应方法左侧的运行按钮，无需配置 VM 参数、启动网站或连接数据库。

| 测试方式 | 运行方法 | 选图规则 |
| --- | --- | --- |
| 单张 | `recognizeSingleImage()` | 修改 `SINGLE_IMAGE` 为目录中的文件名，默认 `1.jpg`。只处理指定文件，找不到时直接报错 |
| 批量 | `recognizeAllImages()` | 扫描目录下全部支持的图片，不受 `SINGLE_IMAGE` 影响。数字文件名按编号排序，其他文件按名称排在后面 |

本地测试支持 Java ImageIO 可读取的 JPG、JPEG、PNG 等格式，取首帧、清洗后统一发送 JPEG。文件不超过 4 MiB、1600 万像素，边长为 16 至 8192 像素。跳过点开头的文件、子目录和符号链接。批量测试逐张执行，JUnit 为每张图显示独立结果，控制台输出 JSON 和耗时。单张失败后继续下一张，不自动重试。运行整个类时，同一路径在这轮只处理一次，重复项显示为跳过。

也可从仓库根目录手动执行以下命令。项目 Maven 脚本会创建并清理临时 MySQL 库，且会清除进程内的模型凭据，因此该命令使用 `vision.env`。测试报告可能包含文件名和估算结果。

```bash
# 单图和批量二选一
./scripts/maven '-Dtest=MealVisionIT#recognizeSingleImage' test
./scripts/maven '-Dtest=MealVisionIT#recognizeAllImages' test
```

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
| `npm --prefix web run screenshots` | 从运行中的默认服务用独立体验会话更新 7 张截图 |
| `./scripts/release` | 仅在明确需要 ZIP 时手动执行，生成源码、文档与 JAR 的压缩包及 SHA-256 校验文件 |

日常开发使用 `./scripts/verify` 验证，默认保留工作区改动。用户明确授权本轮提交后才按功能分批提交，推送 GitHub 也需本轮明确授权。常规提交与推送不生成 ZIP。GitHub Actions 仅在手动触发验证时上传 JAR。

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
