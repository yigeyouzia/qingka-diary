# 本机 API · v1

服务根路径为 `http://127.0.0.1:8080/api/v1`，仅为单机开发设计。0.2.0 以 MySQL 保存个人日记，保留 v1 响应结构。网页默认体验模式在浏览器内模拟同一数据结构，切换「我的日记」后才由这些接口保存。日期统一为上海时区的 YYYY-MM-DD。能量为整数千卡，身体参数最多一位小数。

## 已实现

| 方法 | 相对路径 | 请求 | 正常响应 |
| --- | --- | --- | --- |
| GET | /health | 无 | 服务状态、当前日期、识别能力开关 |
| GET | /diary | 无 | 全部 Diary |
| PUT | /check-ins/{date} | 无请求体，日期只能是今天 | Diary |
| PUT | /plans | 一个 Plan，日期只能是今天 | Diary |
| PUT | /meals | 一个 Meal，按客户端 UUID 新建或整体更新 | Diary |
| DELETE | /meals/{id} | UUID，不存在也返回成功 | Diary |
| POST | /meal-estimates | 单张 JPEG 二进制请求体 | 一次识别结果，不修改日记 |

以上成功响应均为 200。传入 JSON 时指定 `Content-Type: application/json`。日期与服务端今天冲突返回 409。日期、枚举、字段范围或 JSON 错误返回 400。`/health` 的 `photoRecognition` 只表示已配置模型客户端，探测本身不调用百炼。

### 单张餐食图片

用户选择图片后仅在浏览器预览。确认发送后，网页将 JPG、PNG 或 WebP 转为最长边 1600 像素的 JPEG。Java 读取至多 4 MiB 的有效请求体，在解码前检查图片边长和像素数量，重绘图片以移除原始元数据。服务端在内存中完成处理，禁止缓存响应，不写数据库。移除图片或关闭弹窗可以停止网页等待，已发往模型的请求仍可能计费。

已获图片使用授权且确认愿意调用模型时，可在终端单独请求一次。请使用非隐私样图。密钥只配置在 Java 服务端。

```bash
curl --fail-with-body -sS http://127.0.0.1:8080/api/v1/meal-estimates \
  -H 'Content-Type: image/jpeg' --data-binary @meal.jpg
```

成功响应示例为人工构造的协议样例。

```json
{
  "mealName": "鸡肉饭",
  "aiTotalCalories": 620,
  "foodItems": [
    {"name": "米饭", "weight": 150, "calories": 180},
    {"name": "鸡肉", "weight": null, "calories": 390}
  ],
  "note": "请确认酱料和用油量。"
}
```

`weight` 单位为克，`calories` 单位为千卡，未知数字用 null。整餐值必须是 1 到 99999 的整数。已知全部单项热量且合计与整餐估算不同时，网页提示核对。填表取整餐估算，可手动修改。手动保存仅提交 v1 的 Meal，不提交识别请求、草稿 ID 或原图。

使用 AgentScope Java 直接调用百炼 `qwen3-vl-plus`，关闭思考、流式响应和自动重试。按[百炼结构化输出说明](https://help.aliyun.com/zh/model-studio/qwen-structured-output)使用支持图片的 Chat Completions JSON Schema 模式，再校验字段。详见[视觉理解](https://help.aliyun.com/zh/model-studio/vision)和[地域及接入域名](https://help.aliyun.com/zh/model-studio/regions)。

| 状态 | error | 行为 |
| --- | --- | --- |
| 400 / 413 / 415 | INVALID_IMAGE / IMAGE_TOO_LARGE / HTTP 媒体类型不符 | 拦截无效 JPEG、过大图片和错误类型 |
| 422 | NO_FOOD | 未辨认出食物，换图或手填 |
| 429 | VISION_BUSY / VISION_LIMIT | 本机已有识别请求或上游限流 |
| 502 | VISION_AUTH / INVALID_ESTIMATE / VISION_UPSTREAM | 模型鉴权失败、输出不合规或上游异常 |
| 503 | VISION_DISABLED | 未配置密钥，仍可手填 |
| 504 | VISION_TIMEOUT | 服务端等待上限默认 35 秒，网页上限 45 秒 |

### Diary 示例

日期仅作示例。plans 和 meals 的元素分别是 Plan 和 Meal 请求体格式。

```json
{
  "checkIns": ["2026-12-28"],
  "plans": [
    {"date":"2026-12-28","goal":"maintain","target":1800,"heightCm":null,"weightKg":null}
  ],
  "meals": [
    {"id":"29683d28-bd45-458a-8e21-800390e6661c","date":"2026-12-28","category":"lunch","name":"鸡胸肉蔬菜饭","kcal":640}
  ]
}
```

- goal 支持 lose、maintain、gain。heightCm、weightKg 允许 null 或正数，最多三位整数、一位小数。target 与 kcal 取 1 至 99999 的整数。范围只用于数据校验，不能用来判断建议摄入量。
- `kcal` 对应 `tb_meal.total_calories`。手填新建时 `food_items` 为空数组。编辑仅更新名称、日期、餐次和最终热量，保留 UUID、创建时间、明细与来源。
- category 支持 breakfast、lunch、dinner、snack。name 非空白，最长 80 个 UTF-16 代码单元。餐食日期从 1900-01-01 到今天。新增使用新 UUID，重试和编辑保留原 UUID。
- 签到以日期去重。当天已签时从今天倒数，否则从昨天倒数，到第一个空日截止。餐食与签到独立。
- 同一天仅保留一个计划。查看某天时取日期小于等于它的最新一条，无目标时不显示剩余。总摄入只加总这一天的餐食。数据量增大后应换成日期范围查询和服务端聚合。

### 只读检查

```bash
curl -fsS http://127.0.0.1:8080/api/v1/health
```

## 后续契约草案

以下端点没有注册。实现后再修改版本能力标记和前端入口。

| 候选接口 | 数据流 | 准入条件 |
| --- | --- | --- |
| POST /plan-estimates | 输入年龄、公式参数、身高、体重、活动等级与方向，返回建议范围、依据和版本。用户确认后才 PUT /plans | 适用范围与防护阈值经过复核，异常输入回手动模式 |
| POST /meal-estimates/{id}/confirm | 提交草稿绑定的餐食 UUID、名称、业务日期、餐次、确认后的食物数组，可选填最终 `kcal`。省略则使用 AI 整餐估算 | 服务端核验草稿、原估算与 UUID。确认才入账，重复请求返回已有记录且不覆盖后续修改 |

每项含 `name`、`weight`（克）和 `calories`（千卡）。按[单表设计](sql/README.md)保留 AI 原估算，客户端不能改写。`kcal` 始终表示最终整餐热量，允许人工修改。编辑明细不自动更新总值。旧 v1 保存请求缺少新字段时保留已有的明细、来源与原估算。将来实施时再同步 Java 协议和前端类型。

确认接口需先设计可核验的草稿 ID 和权限边界。当前识别结果不包含草稿 ID。微信接入前新增认证、用户隔离和传输保护。
