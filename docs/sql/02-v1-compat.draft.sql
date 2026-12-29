-- 轻卡日记 · MySQL 8.0.43 讨论稿 02 · 只承接现有 v1 功能
-- 全部 DDL 均为注释。此处单列两张兼容表，避免只迁餐食却让签到、旧目标与历史查询失效。
-- 范围限于单机共享日记。没有账号、user_id、个人档案、体重轨迹、个性化算法或推荐结果表。
-- H2 的 meals 迁移见 01-food-meal.draft.sql 和本目录 README.md。

-- 2. 签到。一个上海业务日最多一次，重复签到仍返回成功。连续天数按日期推导。
-- 旧 check_ins 只记录日期，没有历史打卡时刻。迁入时保留 NULL，不能把迁移时刻当打卡时刻。
/*
CREATE TABLE tb_check_in (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recorded_on DATE NOT NULL COMMENT '上海业务日期',
    checked_at DATETIME(6) NULL COMMENT '真实签到时间，旧库无此信息',
    PRIMARY KEY (id),
    UNIQUE KEY uk_check_in_day (recorded_on)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='单机日记每日签到';
*/

-- 3. 手动目标。只承接 plans 已有字段，保证 v1 读写和历史回看。没有新增个性化输入。
-- 同日只更新该日一条。回看某日取 starts_on 不晚于所选日期的最近一条，没有则显示未设置。
-- goal、height_cm、weight_kg 为旧接口已有字段，迁移保持原值与空值，不用于计算。
/*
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
*/

-- 待讨论
-- 1. 建议随主库切换一起承接旧接口，避免同一日记分散在 H2 和 MySQL 两套库中。
-- 2. 身体字段沿用原表 DECIMAL(5,1)，v1 新写入仍限制最多三位整数。迁移时异常值单独核对，
--    禁止截断、静默填零或丢弃。create_time 为写入新库的时间，生效日期只看 starts_on。
-- 3. 将来引入账号时需单独设计存量记录的归属和授权，再按归属改造两个日期唯一键及餐食索引。
--    当前不使用默认用户、占位用户 ID 或可空的用户唯一键。
