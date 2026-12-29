package cn.kaluli.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * 单次识别的临时结果，不包含照片、日记 ID 或数据库字段。
 *
 * @param mealName 整餐的简短中文名称
 * @param aiTotalCalories 模型独立给出的整餐千卡，不按明细重算
 * @param foodItems 可见食物及其估算值
 * @param note 需要用户确认的份量、用油等信息
 */
public record MealEstimate(
        @NotBlank @Size(max = 80) String mealName,
        @NotNull @Min(1) @Max(99999) Integer aiTotalCalories,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid Item> foodItems,
        @NotNull @Size(max = 200) String note) {

    /**
     * 无法可靠判断的单项数字保留为空。
     *
     * @param name 食物名称
     * @param weight 估计可食重量，单位为克
     * @param calories 估计热量，单位为千卡
     */
    public record Item(
            @NotBlank @Size(max = 80) String name,
            @Positive @Max(99999) BigDecimal weight,
            @PositiveOrZero @Max(99999) BigDecimal calories) {}
}
