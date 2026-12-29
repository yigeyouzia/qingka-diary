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

CREATE TABLE tb_check_in (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recorded_on DATE NOT NULL COMMENT '上海业务日期',
    checked_at DATETIME(6) NULL COMMENT '真实签到时间，旧库无此信息',
    PRIMARY KEY (id),
    UNIQUE KEY uk_check_in_day (recorded_on)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='单机日记每日签到';

CREATE TABLE tb_calorie_plan (
    id BIGINT NOT NULL AUTO_INCREMENT,
    starts_on DATE NOT NULL COMMENT '上海业务生效日期',
    target_kcal INT NOT NULL COMMENT '手动填写的每日目标，千卡',
    goal VARCHAR(12) NOT NULL COMMENT '兼容 v1 方向',
    height_cm DECIMAL(5,1) NULL COMMENT '兼容 v1 选填身高',
    weight_kg DECIMAL(5,1) NULL COMMENT '兼容 v1 选填体重',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_calorie_plan_day (starts_on),
    CONSTRAINT ck_plan_target CHECK (target_kcal BETWEEN 1 AND 99999),
    CONSTRAINT ck_plan_goal CHECK (goal IN ('lose', 'maintain', 'gain')),
    CONSTRAINT ck_plan_height CHECK (height_cm IS NULL OR height_cm > 0),
    CONSTRAINT ck_plan_weight CHECK (weight_kg IS NULL OR weight_kg > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='v1 手动热量目标历史';
