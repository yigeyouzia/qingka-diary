# Java 后端开发约束

0.2.0 使用 Java 21、Spring Boot 4.2.1、MyBatis-Plus 3.5.19 和 MySQL 8。目录与职责参考 hmdp-java 的 Voucher 模块，保留轻卡日记的 [v1 接口](API.md)。本机启动和凭据详见 [README](../README.md)。

## 一、目录

```text
server/src/main/
├── java/cn/kaluli/
│   ├── KaluliApplication.java               启动类与上海业务时钟
│   ├── config/                             MybatisConfig、WebExceptionAdvice
│   ├── controller/                         DiaryController
│   ├── dto/                                Diary、Plan、Meal 请求与响应
│   ├── entity/                             CheckIn、CaloriePlan、Meal、FoodItem
│   ├── mapper/                             CheckInMapper、CaloriePlanMapper、MealMapper
│   ├── service/                            各模块接口与 IDiaryService
│   │   └── impl/                           分表服务与 DiaryServiceImpl
│   └── utils/                              MealPhotoMessage
└── resources/
    ├── application.yaml
    ├── mapper/                             与各 Mapper 接口同名的 XML
    └── db/migration/                       Flyway 版本化迁移
server/src/test/
├── java/cn/kaluli/                         接口、隔离库保护与 legacy 离线导入
└── resources/                              application-test.yaml、旧库映射和合成样本
```

## 二、调用与事务

重要类、接口和方法使用中文 Javadoc。注释放在注解前，写明关键业务条件。按签名逐个填写 `@param`，有返回值补 `@return`，需要调用方处理的异常用 `@throws` 说明。签到接口的示例如下。

```java
/**
 * 按唯一日期写入签到，重复请求保留首次签到时间。
 *
 * @param day 上海业务日
 */
void recordOnce(@Param("day") LocalDate day);
```

- [DiaryController](../server/src/main/java/cn/kaluli/controller/DiaryController.java) 保留六个端点，只做路由、入参校验、调用 Service 和返回 DTO。沿用 [Diary](../server/src/main/java/cn/kaluli/dto/Diary.java) 的嵌套记录类型，内部表主键不传给前端。
- [DiaryServiceImpl](../server/src/main/java/cn/kaluli/service/impl/DiaryServiceImpl.java) 负责业务日期和跨表事务。签到与修改计划限上海当天，餐食可补录。一次写入及其返回的三张表快照在同一可重复读事务内完成。后续模型请求放在写事务外。
- 单表服务使用 `IXxxService extends IService<Xxx>` 和 `XxxServiceImpl extends ServiceImpl<XxxMapper, Xxx>`。当前版本从 `com.baomidou.mybatisplus.spring.service` 引入服务接口。独立日记聚合服务没有对应数据表。
- 每张表有一个声明 `@TableName` 和 `@TableId` 的实体。餐食使用稳定的外部 UUID。餐次代码由 DTO 显式转换，禁止使用枚举顺序推导。JSON 列通过 Jackson3TypeHandler 映射到食物列表，子项是值对象。详见[单表设计](sql/README.md)。

[MealEstimateController](../server/src/main/java/cn/kaluli/controller/MealEstimateController.java) 独立于日记事务。[识别服务](../server/src/main/java/cn/kaluli/service/impl/MealEstimateServiceImpl.java) 用单个 AgentScope 模型调用处理一张图。图片在内存中检查并重编码，返回值同时受 [JSON Schema](../server/src/main/resources/meal-estimate.schema.json) 和 Java 校验约束。复用 Chat Completions 兼容协议，请求地址为阿里云百炼。无工具、会话记忆和自动重试。接口不调用任何 Mapper。

## 三、MyBatis-Plus 与 XML

普通读写优先用 BaseMapper、IService 和 LambdaWrapper。所有自定义业务 SQL 均放在 [resources/mapper](../server/src/main/resources/mapper)，包括分组统计、动态条件、显式锁和原子写入。无自定义语句时无需空 XML。

| 操作 | 实现方式 |
| --- | --- |
| 日记查询、按 UUID 删除餐食 | MyBatis-Plus 类型安全条件。按签到日、计划生效日以及餐食创建时间和 UUID 排序 |
| 签到 | CheckInMapper.xml 按唯一日期插入，重复请求不改首次签到时刻 |
| 更新手动目标 | CaloriePlanMapper.xml 按生效日插入或更新，允许清空身体参数 |
| 更新餐食 | MealMapper.xml 按 UUID 插入或更新，仅改名称、日期、餐次和最终热量。保留原创建时刻、JSON 明细、来源与原始估算 |
| 升级库结构 | 追加 [Flyway 迁移](../server/src/main/resources/db/migration)，禁止改动已应用版本。旧 H2 的只读映射和导入工具单独放在测试源码集中，运行包不带 H2 |

XML 的 namespace 等于接口全名，语句 id 等于方法名，不重载同名映射。多参数使用 `@Param`，值通过 `#{...}` 绑定。禁止注解 SQL、Java 拼 SQL、原生 SQL 片段和 `JdbcClient`。新查询显式列出字段。前端现按业务日期汇总 v1 的 kcal，未来如需服务端聚合，只累加 total_calories。

## 四、配置与验证

- [application.yaml](../server/src/main/resources/application.yaml) 统一管理本地地址、端口、MySQL 数据源、MyBatis-Plus、Flyway 和校验选项。应用配置只用 `.yaml`。凭据来自环境变量，不进仓库。应用只监听回环地址，关闭 multipart 表单上传。图片接口接收 JPEG 二进制请求体，禁用模型调试和 SQL 参数日志。
- 使用 MySQL 8.0.19 以上版本。业务日使用 DATE。连接会话采用 UTC，创建与修改时间使用 DATETIME(6)，与上海日历日期分别处理。
- 用 [测试入口](../scripts/test-mysql) 创建随机 MySQL 库。Java 用例在写入前检查库名，浏览器和重启测试各用独立库。运行 `./scripts/verify` 检查 XML 绑定、并发重试、JSON 读写、回滚和网页联调。
- 迁移、校验和回退步骤见[持续交付指南](CONTINUITY.md)。身份隔离、识别历史和云端部署后置。
