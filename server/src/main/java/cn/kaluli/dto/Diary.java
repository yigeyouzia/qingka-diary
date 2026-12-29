package cn.kaluli.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * 网页与 Java 之间的 v1 日记快照，字段名与前端类型保持一致。
 *
 * @param checkIns 已签到的上海业务日期
 * @param plans 按生效日期升序排列的手动目标
 * @param meals 按创建时间及业务 UUID 排序的餐食记录
 */
public record Diary(List<LocalDate> checkIns, List<Plan> plans, List<Meal> meals) {
    /**
     * 用户手动选择的目标方向，依次为减脂、维持和增肌。
     */
    public enum Goal { lose, maintain, gain }

    /**
     * 餐次名称沿用 v1 协议，持久化时使用固定编码，避免依赖枚举顺序。
     */
    public enum Category {
        breakfast(1), lunch(2), dinner(3), snack(4);

        private final int code;

        /**
         * 关联餐次与数据库编码。
         *
         * @param code 餐次编码
         */
        Category(int code) { this.code = code; }

        /**
         * 获取当前餐次的持久化编码。
         *
         * @return 写入 meal_type 的整数值
         */
        public int code() { return code; }

        /**
         * 根据数据库的固定编码还原网页餐次。
         *
         * @param value 数据库中的餐次编码
         * @return 对应的餐次枚举
         * @throws IllegalArgumentException 数据库中出现未定义的编码
         */
        public static Category fromCode(int value) {
            for (var category : values()) {
                if (category.code == value) return category;
            }
            throw new IllegalArgumentException("Unknown meal category");
        }
    }

    /**
     * 某一天起生效的手动目标。
     *
     * @param date 目标生效日
     * @param goal 目标方向
     * @param target 每日目标热量，单位为千卡
     * @param heightCm 可选身高，单位为厘米
     * @param weightKg 可选体重，单位为千克
     */
    public record Plan(
            @NotNull LocalDate date,
            @NotNull Goal goal,
            @Min(1) @Max(99999) int target,
            @Positive @Digits(integer = 3, fraction = 1) BigDecimal heightCm,
            @Positive @Digits(integer = 3, fraction = 1) BigDecimal weightKg) {}

    /**
     * 网页可读写的餐食摘要，编辑时复用原 UUID。
     *
     * @param id 餐食业务 UUID
     * @param date 用餐日期，允许补记
     * @param category 餐次
     * @param name 用户填写的餐食名称
     * @param kcal 最终入账的整餐千卡
     */
    public record Meal(
            @NotNull UUID id,
            @NotNull LocalDate date,
            @NotNull Category category,
            @NotBlank @Size(max = 80) String name,
            @Min(1) @Max(99999) int kcal) {}
}
