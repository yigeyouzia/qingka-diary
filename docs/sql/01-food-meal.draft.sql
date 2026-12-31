-- 轻卡日记 · MySQL 8.0 · 方案一 · 每次确认的一顿饭对应一行
-- 本文件只供评审。DDL 放在普通注释内，未接入运行或迁移流程。
-- 饮食只用 tb_meal。签到和手动目标的旧接口兼容见 02-v1-compat.draft.sql。
-- 不建食物库、食物明细表、识别记录表或每日汇总表。
--
-- 例子（演示数据）。AI 给出整餐 620 千卡。用户确认前改为 560。
-- food_items = [{"name":"米饭","weight":150,"calories":180},{"name":"鸡肉","weight":200,"calories":390}]
-- ai_total_calories = 620，total_calories = 560，source = 2。
-- 明细之和 570 仅供参考。日统计计入 560，不重算、不覆盖用户修改。
/*
CREATE TABLE tb_meal (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    meal_uuid CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '外部 UUID，沿用 v1 Meal.id',
    meal_name VARCHAR(80) NOT NULL COMMENT '餐食名称，沿用 v1 长度限制',
    meal_type TINYINT NOT NULL COMMENT '1 早餐，2 午餐，3 晚餐，4 加餐',
    meal_date DATE NOT NULL COMMENT '上海业务日，可补记',
    food_items JSON NOT NULL COMMENT '食物数组，名称、重量（克）、热量（千卡）',
    ai_total_calories INT NULL COMMENT 'AI 原始整餐估算，纯手填时为空',
    total_calories INT NOT NULL COMMENT '最终入账千卡，默认采用 AI 整餐估算，允许人工修改',
    source TINYINT NOT NULL COMMENT '1 手填，2 AI 识别后确认，修改后保留来源',
    image_url VARCHAR(512) NULL COMMENT '可选预留，当前不保存照片或地址',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_meal_uuid (meal_uuid),
    KEY idx_meal_date_type (meal_date, meal_type),
    CONSTRAINT ck_meal_name CHECK (CHAR_LENGTH(TRIM(meal_name)) > 0),
    CONSTRAINT ck_meal_type CHECK (meal_type IN (1, 2, 3, 4)),
    CONSTRAINT ck_meal_date CHECK (meal_date >= '1900-01-01'),
    CONSTRAINT ck_meal_items CHECK (JSON_TYPE(food_items) = 'ARRAY'),
    CONSTRAINT ck_meal_total CHECK (total_calories BETWEEN 1 AND 99999),
    CONSTRAINT ck_meal_source CHECK (
        (source = 1 AND ai_total_calories IS NULL) OR
        (source = 2 AND ai_total_calories IS NOT NULL AND ai_total_calories BETWEEN 1 AND 99999)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='已确认餐食与整餐热量';
*/

-- 保存规则
-- 1. AI 返回整餐总值和食物数组。未经用户确认，不入账。服务端校验类型、范围和数组结构，无法核实首次回传的估算来源。
-- 2. 有人工输入则使用人工总值，否则用 AI 整餐估算。只改名称、重量或单项热量时提示复核，不自动重算。
-- 3. 保留首次非空估算供对照和恢复。同 UUID 重试不新增行，可编辑字段以最后一次成功写入为准。
-- 4. 手填和旧 H2 数据允许 food_items = []。未知单项重量、热量写 JSON null，不填假值。
-- 5. 当天可多次记录相同餐次。更新复用 UUID。日、周、餐次统计只汇总 total_calories。
-- 6. 后续自定义查询放 MealMapper.xml。以下仅示意日统计，不注册为运行时 SQL。
-- SELECT COALESCE(SUM(total_calories), 0) FROM tb_meal WHERE meal_date = #{mealDate};
