# 轻量云部署选型

2026-12-29 评审。假设首批以中国大陆个人自用、小范围验证为主，保留 Java 21、Vue 和 MySQL，照片不长期保存。本轮只做选型，尚未开通资源、迁移数据或部署。

## 首选方案

**阿里云函数计算 FC Web 函数 + RDS MySQL 基础系列。** 应用按请求弹性运行，数据库常驻。两项均由云厂商管理底层服务器，自己维护应用版本、访问权限、数据备份和费用。现阶段无需购买 ECS、搭建 Kubernetes、单独部署前端、引入 Redis 或开通照片存储。

```text
浏览器 → HTTPS 域名和访问控制 → 一个 Web 函数（Java 21 镜像）
                               ├─ Spring Boot 同时提供 Vue 和 /api/v1
                               ├─ 同地域 VPC 内网 → 托管 MySQL
                               └─ 后续经用户同意 → AgentScope → 视觉模型 API
```

[现有构建](../server/pom.xml) 已把网页打进 JAR。后续可用含 Java 21 的自定义镜像托管整个应用，保持前后端同域。采用 [FC Web 函数](https://help.aliyun.com/zh/functioncompute/selection-of-method-to-create-functions) 和 [VPC 网络](https://help.aliyun.com/zh/functioncompute/configure-network-settings)，MySQL 仅允许应用内网访问。接入外部模型时单独检查函数出网和计费。微信端将来可复用 HTTPS 接口。

## 费用和首次访问

| 选择 | 低流量时的费用与体验 | 适合情况 |
| --- | --- | --- |
| 阿里云 RDS MySQL 基础系列 | [官方活动](https://www.aliyun.com/activity/database/bestoffers) 列出 2 核 2 GB、50 GB 云盘，活动价 99 元/年，折合 8.25 元/月。数据库保持运行。[基础系列](https://help.aliyun.com/zh/rds/apsaradb-rds-for-mysql/product-editions/) 为单节点，缺少高可用切换 | 符合优惠条件、能接受单节点中断风险的个人项目 |
| 阿里云 RDS MySQL Serverless | [官方示例与休眠规则](https://help.aliyun.com/zh/rds/apsaradb-rds-for-mysql/rds-mysql-serverless) 中，按杭州单节点 PL1、20 GB、30 天举例，存储约 20 × 0.0017 × 720 = 24.48 元/月，计算另计。自动暂停需开启，暂停后唤醒约 6 至 40 秒 | 有明显峰谷、需要弹性计算且能接受唤醒延迟。先按目标地域重算 |
| 腾讯云备选 | [云托管 CloudBase Run](https://docs.cloudbase.net/run/introduction) 运行同一镜像，通过 [VPC 内网](https://docs.cloudbase.net/run/deploy/networking/internal-link) 连接独立 [TDSQL-C MySQL Serverless](https://cloud.tencent.com/document/product/1003/115618)。开启自动暂停且满足空闲条件后，仍有存储费用，详见[计费说明](https://cloud.tencent.com/document/product/1003/81820) | 偏好腾讯云或已有腾讯云资源。确认地域、套餐、最小实例数与数据库连接池是否允许休眠 |

以上按评审时公开页面记录。购买前核对账号资格、地域、MySQL 版本、续费和备份规则。99 元仅为数据库年费。[FC 计费](https://help.aliyun.com/zh/functioncompute/product-change-description-on-optimizing-function-billing-mode) 还要考虑有用量时段的最低费用。另计域名、公网流量、日志、超额备份及后续模型调用。若没有优惠，用相同地域、访问时段、存储量估价后再选，不为测试提前包年。

腾讯云[产品公告](https://docs.cloudbase.net/changelog/announcement/mysql-database-disable)说明，2026-10-20 起 CloudBase 云数据库型环境停止新开 MySQL，存量实例不受影响。上述腾讯云方案使用独立购买的数据库。选型时区分应用托管和环境内置数据库。

当前[日记请求](../web/src/storage.ts) 等待上限为 8 秒。长时间空闲后，单是数据库唤醒就可能超过这个上限。首选先让数据库常驻，仍需实测 Java 冷启动。若首屏慢，先区分容器启动、建连与查询耗时，再考虑最低常驻实例和费用。页面超时后允许复用 UUID 安全重试，识别请求使用独立等待策略。

## 实施顺序与上线条件

1. **本地验证。** 本机已按[餐食单表方案](sql/README.md)和[后端约束](BACKEND.md)迁移至 MySQL，保留 v1。云端数据库连接、迁移和回退仍需单独验证。识别和保存可落在不同实例。前端回传的估算仅供个人记账参考。
2. **受限试用。** 优先用测试数据。个人自用时在入口限制仅本人访问，覆盖网页和全部 API，关闭可绕过入口的默认地址。现有日记无鉴权、所有访问者共用一份数据。向多用户开放前先实现身份认证、存量归属、读写隔离和越权测试。
3. **配置与网络。** 实施时再创建 `application-cloud.yaml`，按平台配置容器监听地址及端口，本机保留回环地址。数据库账号和模型密钥从服务端环境注入。限制实例上限及单实例连接池，确保两者乘积小于数据库连接限额并留出管理余量。若启用数据库休眠，检查空闲连接和定时探活是否阻止暂停。
4. **域名和数据保护。** 正式网页使用[自定义 HTTPS 域名](https://help.aliyun.com/zh/functioncompute/configure-custom-domain-names)，中国大陆地域先核对[备案与接入资源](https://help.aliyun.com/zh/icp-filing/basic-icp-service/user-guide/icp-filing-server-access-information-check)及 [FC 备案资源条件](https://help.aliyun.com/zh/functioncompute/resource-plans-fc)。上传照片前明确告知外部处理方和留存策略，征得用户同意。日志不记图片、身体数据、凭据或模型原文。
5. **上线演练。** 检查冷启动、连续请求、跨实例保存、重复提交、备份恢复和旧包回退。为模型和应用设置限流、预算告警与费用监控。需要故障自动切换时评估高可用数据库。
