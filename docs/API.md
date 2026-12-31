# 本机 API · v1

服务根路径为 `http://127.0.0.1:8080/api/v1`，仅为单机开发设计。0.2.0 以 MySQL 保存个人日记，保留 v1 响应结构。网页默认体验模式在浏览器内模拟同一数据结构，切换「我的日记」后才由这些接口保存。日期统一为上海时区的 YYYY-MM-DD。能量为整数千卡，身体参数最多一位小数。

## 已实现

| 方法 | 相对路径 | 请求 | 正常响应 |
| --- | --- | --- | --- |
| GET | /health | 无 | 服务状态、当前日期、识别能力开关 |
| GET | /diary | 无 | 全部 Diary |
| PUT | /check-ins/{date} | 无请求体，日期只能是今天 | Diary |
| PUT | /plans | 一个 Plan，日期只能是今天 | Diary |
| PUT | /meals | 一个 Meal，按客户端 UUID 新建或编辑，明细和估算可成对省略 | Diary |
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

`weight` 单位为克，`calories` 单位为千卡，未知数字用 null。整餐值必须是 1 到 99999 的整数。已知全部单项热量且合计与整餐估算不同时，网页提示核对。填表取整餐估算，可手动修改。识别不写库。填入后可调整名称、整餐热量和食物明细，点击保存才提交已确认的数据。

使用 AgentScope Java 直接调用百炼 `qwen3-vl-plus`，关闭思考、流式响应和自动重试。按[百炼结构化输出说明](https://help.aliyun.com/zh/model-studio/qwen-structured-output)使用支持图片的 Chat Completions JSON Schema 模式，再校验字段。详见[视觉理解](https://help.aliyun.com/zh/model-studio/vision)和[地域及接入域名](https://help.aliyun.com/zh/model-studio/regions)。

| 状态 | error | 行为 |
| --- | --- | --- |
| 400 / 413 / 415 | INVALID_IMAGE / IMAGE_TOO_LARGE / HTTP 媒体类型不符 | 拦截无效 JPEG、过大图片和错误类型 |
| 422 | NO_FOOD | 未辨认出食物，换图或手填 |
| 429 | VISION_BUSY | 当前后端实例已达并发上限（默认 3），本次请求未调用模型，稍后可手动重试 |
| 429 | VISION_LIMIT | 本次请求已发给模型，上游限流 |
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
- `kcal` 对应 `tb_meal.total_calories`。手填新建时 `food_items` 为空数组。编辑保留 UUID 和创建时间，省略识别字段时保留原估算、明细及来源。
- category 支持 breakfast、lunch、dinner、snack。name 非空白，最长 80 个 UTF-16 代码单元。餐食日期从 1900-01-01 到今天。新增使用新 UUID，重试和编辑保留原 UUID。
- 签到以日期去重。当天已签时从今天倒数，否则从昨天倒数，到第一个空日截止。餐食与签到独立。
- 同一天仅保留一个计划。查看某天时取日期小于等于它的最新一条，无目标时不显示剩余。总摄入只加总这一天的餐食。数据量增大后应换成日期范围查询和服务端聚合。

### 确认餐食

`PUT /api/v1/meals` 接收手填和拍照确认两种请求。手填继续使用上面的五个基础字段。拍照填入后同时提交 `aiTotalCalories` 和 `foodItems`，不要发送原图、模型说明、来源标记或内部主键。示例中，原估算为 620 千卡，统计取最终值 560。

```json
{
  "id": "29683d28-bd45-458a-8e21-800390e6661c",
  "date": "2024-02-29",
  "category": "lunch",
  "name": "鸡肉饭",
  "kcal": 560,
  "aiTotalCalories": 620,
  "foodItems": [
    {"name": "米饭", "weight": 125.5, "calories": null},
    {"name": "鸡肉", "weight": null, "calories": 390}
  ]
}
```

- `kcal` 为 1 至 99999 的整数。首次非空 `aiTotalCalories` 也须为此范围的整数，后续编辑保留首次值。服务端只校验首次回传值的格式与范围，不能核实其是否来自模型。
- 明细和估算同时提供或同时省略。提供时明细为 1 至 20 项，每项包含非空白名称（最多 80 个 UTF-16 代码单元）、克数和单项千卡。克数必须大于 0，单项热量可为 0，二者均允许小数、上限 99999，未知时为 `null`。错误请求返回 400，整餐不写入。
- 带明细的编辑替换数组，不按明细重算 `kcal`。相同 UUID 只保留一条餐食，可编辑字段采用最后一次成功写入的值。保存和重新查询日记都会返回已确认的明细及首次估算。详见[保存流程](MEAL_SAVE.md)。

### 只读检查

```bash
curl -fsS http://127.0.0.1:8080/api/v1/health
```

## 后续契约草案

以下计划推荐接口尚未实现。

| 候选接口 | 数据流 | 准入条件 |
| --- | --- | --- |
| POST /plan-estimates | 输入年龄、公式参数、身高、体重、活动等级与方向，返回建议范围、依据和版本。用户确认后才 PUT /plans | 适用范围与防护阈值经过复核，异常输入回手动模式 |
