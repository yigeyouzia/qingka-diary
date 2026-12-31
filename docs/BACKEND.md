# Java 后端开发约束

0.2.0 使用 Java 21、Spring Boot 4.2.1、MyBatis-Plus 3.5.19 和 MySQL 8。目录与职责参考 hmdp-java 的 Voucher 模块，保留轻卡日记的 [v1 接口](API.md)。本机启动和凭据详见 [README](../README.md)。

## 一、目录

```text
server/src/main/
├── java/cn/kaluli/
│   ├── KaluliApplication.java               启动类与上海业务时钟
│   ├── agent/                              MealVisionAgent
│   │   └── prompt/                         MealVisionPrompt
│   ├── config/                             AgentScopeConfig、VisionProperties 等
│   ├── controller/                         DiaryController、MealEstimateController
│   ├── dto/                                Diary、MealDTO、PlanDTO、MealEstimate
│   ├── entity/                             CheckIn、CaloriePlan、Meal、FoodItem
│   ├── mapper/                             CheckInMapper、CaloriePlanMapper、MealMapper
│   ├── service/                            各模块接口、IDiaryService 与 IMealEstimateService
│   │   └── impl/                           分表服务、DiaryServiceImpl 与 MealEstimateServiceImpl
│   └── utils/                              MealImage、MealPhotoMessage
└── resources/
    ├── application.yaml
    ├── meal-estimate.schema.json           单次餐食估算的模型输出结构
    ├── mapper/                             与各 Mapper 接口同名的 XML
    └── db/migration/                       Flyway 版本化迁移
server/src/test/
├── java/cn/kaluli/                         接口、隔离库保护与 legacy 离线导入
└── resources/                              application-test.yaml、旧库映射和合成样本
```

## 二、调用与事务

生产、测试、离线工具和文档示例中的 Java 数据对象统一使用普通 `class`，禁止声明 Java `record`。参考 hmdp-java，将独立 DTO 单独分文件，使用私有字段、Lombok 和标准 getter/setter。类和业务字段均加中文注释，说明单位、来源和空值含义。包含密钥的配置类避免自动生成包含敏感值的 `toString()`。

重要类、接口和方法使用中文 Javadoc。注释放在注解前，写明关键业务条件。按签名逐个填写 `@param`，有返回值补 `@return`，需要调用方处理的异常用 `@throws` 说明。签到接口的示例如下。

```java
/**
 * 按唯一日期写入签到，重复请求保留首次签到时间。
 *
 * @param day 上海业务日
 */
void recordOnce(@Param("day") LocalDate day);
```

- [DiaryController](../server/src/main/java/cn/kaluli/controller/DiaryController.java) 保留六个端点，只做路由、入参校验、调用 Service 和返回 DTO。使用 [Diary](../server/src/main/java/cn/kaluli/dto/Diary.java) 返回日记快照，[MealDTO](../server/src/main/java/cn/kaluli/dto/MealDTO.java) 和 [PlanDTO](../server/src/main/java/cn/kaluli/dto/PlanDTO.java) 独立维护。内部表主键不传给前端。
- [DiaryServiceImpl](../server/src/main/java/cn/kaluli/service/impl/DiaryServiceImpl.java) 负责业务日期和跨表事务。签到与修改计划限上海当天，餐食可补录。一次写入及其返回的三张表快照在同一可重复读事务内完成。后续模型请求放在写事务外。
- 单表服务使用 `IXxxService extends IService<Xxx>` 和 `XxxServiceImpl extends ServiceImpl<XxxMapper, Xxx>`。当前版本从 `com.baomidou.mybatisplus.spring.service` 引入服务接口。独立日记聚合服务没有对应数据表。
- 每张表有一个声明 `@TableName` 和 `@TableId` 的实体。餐食使用稳定的外部 UUID。餐次代码由 DTO 显式转换，禁止使用枚举顺序推导。JSON 列通过 Jackson3TypeHandler 映射到食物列表，子项是值对象。详见[单表设计](sql/README.md)。

### 单次图片识别

[AgentScopeConfig](../server/src/main/java/cn/kaluli/config/AgentScopeConfig.java) 在密钥非空时创建共享的 HTTP 客户端、`mealVisionModel` 和 `mealVisionAgent` 三个 Spring Bean。缺少密钥时不创建这些 Bean，健康检查返回 `photoRecognition=false`，仍可手填。服务不探测上游。

1. [MealEstimateController](../server/src/main/java/cn/kaluli/controller/MealEstimateController.java) 将一张 JPEG 交给 [MealEstimateServiceImpl](../server/src/main/java/cn/kaluli/service/impl/MealEstimateServiceImpl.java)。服务在读图前用 `Semaphore.tryAcquire()` 申请许可。满额直接返回 `429 VISION_BUSY`，不排队、不发送图片。
2. 取得许可后，`MealImage` 在内存中检查并重编码图片。[MealVisionAgent](../server/src/main/java/cn/kaluli/agent/MealVisionAgent.java) 通过 `MealPhotoMessage` 将[独立提示词](../server/src/main/java/cn/kaluli/agent/prompt/MealVisionPrompt.java)和这张图封装成一条消息。图片、消息和回复均为方法局部变量。
3. Agent 通过 AgentScope `Model` 单次调用百炼的 Chat Completions 兼容接口，按 [JSON Schema](../server/src/main/resources/meal-estimate.schema.json) 约束输出并用 Java 校验结果。无工具、会话记忆或自动重试。没有数据库事务和 Mapper 调用。
4. 服务在 `finally` 中释放许可，包含图片无效、超时与响应解析失败等情况。当前由 MVC 请求线程等待结果，未引入业务线程池。

[VisionProperties](../server/src/main/java/cn/kaluli/config/VisionProperties.java) 绑定 `kaluli.vision`。其中 `max-concurrency` 默认 3，必须为正整数。上限只影响本实例同时处理的图片数，无法控制多实例总量、每分钟请求量或用户额度。提高上限前应检查图片解码内存、模型延迟与上游限额。

### 拍照后保存餐食

识别请求只返回 `MealEstimate`。结果在 Vue 组件内展示，取消即丢弃。识别服务不保留结果，不生成识别编号，也不依赖餐食 Mapper。HTTP 的 `Cache-Control: no-store` 继续防止浏览器缓存响应。

「我的日记」在用户点击保存后，沿用 `PUT /api/v1/meals` 及 `DiaryServiceImpl.saveMeal` 的日期检查和事务。手填与拍照均复用餐食 UUID。体验数据由浏览器管理。

[餐食保存](MEAL_SAVE.md)支持提交用户确认的明细、前端保留的首次估算和最终热量，使用一条 XML 写入语句完成新增或编辑。估算来自客户端，不能独立验证其来源。统计只使用最终热量。数据库无需改表。

### 多轮对话的上下文隔离（后续设计）

单次图片识别没有历史上下文，无需用户或会话 ID。若以后支持“刚才那份米饭只吃了一半”，可共用一个 AgentScope `ReActAgent`，按用户和这次餐食对话划分上下文。

- `userId` 从服务端认证身份取得。`sessionId` 指向一段对话，由服务端创建并在每次访问时核验归属。同一餐的追问沿用原会话，新餐开启新会话。
- 每次调用创建独立的 `RuntimeContext`。同一 Agent 实例内，框架按 `(userId, sessionId)` 管理 `AgentState`，同一组合的调用串行执行，不同组合可以并行。账号鉴权和日记数据的归属校验仍由业务层负责。
- 进程内的状态不会跨重启保留。后续确需持久化时，再评审 `AgentStateStore`、内容留存与清理策略。当前未启用这些能力。

以下仅示意未来多轮对话如何传入已校验的身份和会话，详见 [AgentScope Java 2.0.5 上下文文档](https://java.agentscope.io/v2.0.5/en/docs/building-blocks/context)。

```java
var context = RuntimeContext.builder()
        .userId(authenticatedUserId)
        .sessionId(verifiedSessionId)
        .build();
var reply = sharedReActAgent.call(userText, context).block();
```

## 三、MyBatis-Plus 与 XML

普通读写优先用 BaseMapper、IService 和 LambdaWrapper。所有自定义业务 SQL 均放在 [resources/mapper](../server/src/main/resources/mapper)，包括分组统计、动态条件、显式锁和原子写入。无自定义语句时无需空 XML。

| 操作 | 实现方式 |
| --- | --- |
| 日记查询、按 UUID 删除餐食 | MyBatis-Plus 类型安全条件。按签到日、计划生效日以及餐食创建时间和 UUID 排序 |
| 签到 | CheckInMapper.xml 按唯一日期插入，重复请求不改首次签到时刻 |
| 更新手动目标 | CaloriePlanMapper.xml 按生效日插入或更新，允许清空身体参数 |
| 更新餐食 | MealMapper.xml 按 UUID 插入或更新基础字段。提供估算和明细时写入 JSON，保留首次非空估算。旧版摘要编辑保留已有明细与来源 |
| 升级库结构 | 追加 [Flyway 迁移](../server/src/main/resources/db/migration)，禁止改动已应用版本。旧 H2 的只读映射和导入工具单独放在测试源码集中，运行包不带 H2 |

XML 的 namespace 等于接口全名，语句 id 等于方法名，不重载同名映射。多参数使用 `@Param`，值通过 `#{...}` 绑定。禁止注解 SQL、Java 拼 SQL、原生 SQL 片段和 `JdbcClient`。新查询显式列出字段。前端现按业务日期汇总 v1 的 kcal，未来如需服务端聚合，只累加 total_calories。

## 四、配置与验证

- [application.yaml](../server/src/main/resources/application.yaml) 统一管理本地地址、端口、MySQL 数据源、MyBatis-Plus、Flyway 和校验选项。应用配置只用 `.yaml`。凭据来自环境变量，不进仓库。应用只监听回环地址，关闭 multipart 表单上传。图片接口接收 JPEG 二进制请求体，禁用模型调试和 SQL 参数日志。
- 使用 MySQL 8.0.19 以上版本。业务日使用 DATE。连接会话采用 UTC，创建与修改时间使用 DATETIME(6)，与上海日历日期分别处理。
- 用 [测试入口](../scripts/test-mysql) 创建随机 MySQL 库。Java 用例在写入前检查库名，浏览器和重启测试各用独立库。运行 `./scripts/verify` 检查 XML 绑定、并发重试、JSON 读写、回滚和网页联调。
- 迁移、校验和回退步骤见[持续交付指南](CONTINUITY.md)。身份隔离、识别历史和云端部署后置。
