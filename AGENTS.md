# 轻卡日记开发约定

适用范围为当前仓库。用户的新要求优先。开始时先看 README.md、DELIVERY.md、docs/CONTINUITY.md 和工作区变更。保留他人的未完成改动。

## 项目范围

- 当前交付为中文饮食网站。签到是每日打卡，个人日记为单机共享。保持饮食摄入主线，不自动引入运动消耗或课程。
- 网页使用 Vue 3、TypeScript 和 Vite。Java 21、Spring Boot MVC、MyBatis-Plus 与 MySQL 提供本地接口。AgentScope Java 通过百炼兼容接口做单次图片识别。个性化目标推荐后置。
- 体验数据和个人数据分离。选择图片只在本地预览，只有用户明确点击识别才发送压缩图。结果只在弹窗展示，手填路径始终保留。禁止把示例结果显示成真实估计。

## Java 后端约束

- 重要类、接口和方法均写中文 Javadoc，放在注解之前，说明业务职责、关键边界和单位。每个形参用单独一行 `@param 参数名 中文说明`，参数名与签名一致。有返回值补 `@return`，重要异常补 `@throws`。方法改动时同步注释。

- 后端改动前读[分层与配置](docs/BACKEND.md)和[餐食表设计](docs/sql/README.md)。0.2.0 已迁至 MySQL。旧 H2 只供离线备份与迁移测试，不能回退为运行时数据源。
- 使用 MySQL + MyBatis-Plus。包结构参考 hmdp-java，沿用 cn.kaluli 下的 controller、service、service/impl、mapper、entity、dto、config 和按需创建的 utils。Controller 只调用 Service，跨表事务由 ServiceImpl 负责。
- 普通单表增删改查优先用 BaseMapper、IService 和 LambdaWrapper。所有自定义 SQL 必须落到 server/src/main/resources/mapper/ 下的同名 Mapper XML。禁止注解 SQL、Java 拼接 SQL 和绕过 XML 的原生 SQL 片段。
- Spring Boot 应用配置统一使用 application.yaml 和按需拆分的 application-{profile}.yaml。凭据从环境变量注入，禁止提交本机凭据或引入 application.properties。
- docs/sql/ 只放评审草案，正式迁移在 server/src/main/resources/db/migration/，用 Flyway 追加版本，勿修改已应用脚本。保留现有签到与手动目标。用户、账号和个性化推荐后置。
- 餐食采用单表 tb_meal，food_items 存 JSON 数组。当前识别不入库，手动保存只提交 v1 的餐食摘要。未来接入识别确认时保留 ai_total_calories 原值，用户可改 total_calories。统计只用确认后的最终值，明细之和不得覆盖总值。无需预置食物库。云端选型见 [部署评审](docs/CLOUD.md)。

## 关键文件与不变量

- web/src/App.vue 管理导航、模式和弹窗。组件在 web/src/components，日期、类型、聚合与示例在 diary.ts，个人模式 HTTP 调用和体验存储在 storage.ts。
- server/src/main/java/cn/kaluli 中 dto/Diary 是协议，controller/DiaryController 负责请求，service/impl/DiaryServiceImpl 校验业务日期并控制事务，utils/MealPhotoMessage 只接收已处理的 JPEG。变更协议同步 docs/API.md 和 TypeScript。
- 单次识别用 MealEstimateServiceImpl，禁止自动重试、自动记账和存储调用历史。服务端密钥及业务空间地址由环境变量注入，不得写入仓库。自动测试仅调用本地模拟服务，真实付费请求需用户授权。
- 使用上海业务日。签到按日期去重，今天未签从昨天倒数。计划按生效日查询。更新餐食复用原 UUID。汇总只含选中日期的条目，超出目标用正数表达。
- 不把数据库、照片、密钥或个人记录写入源码、截图、日志、测试样本和发布包。通过 scripts/test-mysql 创建一次性测试库，保护业务库和 server/data。数据库结构变动先准备迁移与回滚方案。
- 导航适配桌面和手机。新功能同时检查无数据、加载、错误、键盘操作与 320 像素宽屏幕。保留清晰焦点和减少动画偏好。

## 本地验证与交接

- 用 ./scripts/maven 选择 JDK 21，避免改全局 Java。首次或依赖变化后运行 npm --prefix web ci。
- 修改后运行 ./scripts/verify，覆盖 JAR 构建、Java HTTP 测试、前端规则、重启持久化与浏览器场景。变动页面时按 README 更新截图。变动核心逻辑时为边界补测试。
- 日常交付按功能分批提交 Git，更新交付记录、变更日志和后续待办，默认不打 ZIP。只有用户明确要求压缩包时才运行 `./scripts/release`，并核对压缩包内容。保留已有发布包。
- 提交前检查变更范围，保留其他人尚未完成的工作和暂存状态。没有用户授权时不推送、不发布公网、不发送给第三方。
