# 拍照后的餐食保存

识别、填入与保存分为三个动作。只有在「我的日记」点击「保存记录」才写入 MySQL。体验模式使用浏览器的本地存储。识别结果在弹窗里暂存，取消时丢弃。后端没有识别缓存，不写调用历史。

[查看体验数据的餐食编辑截图](screenshots/meal-details.png)

## 业务入口

1. [PhotoEstimate.vue](../web/src/components/PhotoEstimate.vue) 在用户主动识别后发送 JPEG，展示食物、整餐估算和待核对事项。识别响应不改变日记。
2. [MealEditor.vue](../web/src/components/MealEditor.vue) 点击填入后分别保留原估算与可编辑的总热量，复制明细供 [FoodDetails.vue](../web/src/components/FoodDetails.vue) 调整。移除照片会清空关联的估算和明细，用户仍可沿用表单名称和热量手填。删除或添加明细不会自动重算整餐。
3. [storage.ts](../web/src/storage.ts) 通过 `PUT /api/v1/meals` 提交用户确认的结构化字段。保存失败时保留输入，重试沿用同一个餐食 UUID。
4. [DiaryController](../server/src/main/java/cn/kaluli/controller/DiaryController.java) 校验 [MealDTO](../server/src/main/java/cn/kaluli/dto/MealDTO.java) 和 [FoodItem](../server/src/main/java/cn/kaluli/entity/FoodItem.java)。[DiaryServiceImpl](../server/src/main/java/cn/kaluli/service/impl/DiaryServiceImpl.java) 校验上海业务日，在同一事务中保存并返回日记。
5. [MealServiceImpl](../server/src/main/java/cn/kaluli/service/impl/MealServiceImpl.java) 转换业务 UUID、餐次及来源。[MealMapper.xml](../server/src/main/resources/mapper/MealMapper.xml) 使用唯一索引 `uk_meal_uuid` 新增或更新一顿饭，列表通过 `Jackson3TypeHandler` 读写。
6. `GET /api/v1/diary` 和保存接口均返回更新后的数据。重新打开记录可以修改明细或恢复最初估算。

## 保存请求

沿用 `POST /api/v1/meal-estimates` 展示识别结果。保存时提交 `PUT /api/v1/meals` 的 JSON。假设模型估算 620 千卡，用户把米饭改为 125.5 克，并把整餐改为 560 千卡。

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

| 参数 | [tb_meal](../server/src/main/resources/db/migration/V1__diary.sql) 字段 | 规则 |
| --- | --- | --- |
| `id` | `meal_uuid` | 沿用前端创建的餐食 UUID，编辑和重试复用 |
| `kcal` | `total_calories` | 必填，只统计 560，无需按明细重算 |
| `aiTotalCalories` | `ai_total_calories` | 首次回传的 620，用户修改最终值时保留它 |
| `foodItems` | `food_items` | 用户确认的食物明细。未知重量和单项热量可留空 |
| 后端推导 | `source` | 新增手填记为 1，带估算和明细记为 2 |

手填请求省略 `aiTotalCalories` 和 `foodItems`。服务端校验两项是否同时提交、结构及数值范围。**首次估算来自客户端，只适合个人日记参考，无法独立验证它与模型输出是否一致。** 保存时不传照片、提示词、模型原文或说明。现有表、唯一索引及 JSON 列已经满足要求，无需执行迁移。

## 编辑与重试

- 手填新建保存空数组，读取时仍返回五个基础字段。旧客户端编辑时省略两个扩展字段，原有估算、来源和明细继续保留。
- 提交完整明细时替换该餐的食物数组，首次非空估算通过 `COALESCE` 保留。恢复估算只改变可编辑的整餐热量，点击保存后生效。
- 同一 UUID 重试不会新增第二条记录。不同内容同时提交时，可编辑字段以最后一次成功写入为准。单机版没有并发编辑版本号。

## 如何复验

在仓库根目录运行下列命令。项目脚本创建并清理一次性 MySQL 库，自动化识别使用本地模拟响应。

```bash
./scripts/maven -Dtest=ApiTest,LegacyImportTest,MealEstimateTest test
./scripts/verify
```

| 验证入口 | 重点检查 |
| --- | --- |
| [Java HTTP](../server/src/test/java/cn/kaluli/ApiTest.java) | 首次估算、手动热量、部分字段更新、非法明细、同 UUID 重试 |
| [旧库导入](../server/src/test/java/cn/kaluli/legacy/LegacyImportTest.java) | Java 类和 XML 属性映射、原时区、重复导入、回滚 |
| [重启测试](../web/test/restart.test.ts) | Java 进程重启后手填与拍照餐食均能完整读回 |
| [浏览器](../web/test/diary.spec.ts) | 320 像素宽度、明细增删、取消、恢复估算、移除照片、保存响应丢失后重试 |
