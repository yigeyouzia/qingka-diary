package cn.kaluli.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 餐食中的单项食物。识别和确认共用字段约束，确认后作为 food_items 数组元素保存。
 */
@Data
@NoArgsConstructor
public class FoodItem {
    /** 食物名称，去除两端空白后必须有内容。 */
    @NotBlank
    @Size(max = 80)
    private String name;

    /** 可食部分重量，单位为克，未知时为空。 */
    @Positive
    @Max(99999)
    private BigDecimal weight;

    /** 单项估算或用户调整后的热量，单位为千卡，未知时为空。 */
    @PositiveOrZero
    @Max(99999)
    private BigDecimal calories;

    /**
     * 通过构造参数读取 JSON，使识别端能区分字段缺失与明确返回空值。
     *
     * @param name 食物名称
     * @param weight 可食重量，单位为克
     * @param calories 单项热量，单位为千卡
     */
    @JsonCreator
    public FoodItem(@JsonProperty("name") String name,
                    @JsonProperty("weight") BigDecimal weight,
                    @JsonProperty("calories") BigDecimal calories) {
        this.name = name;
        this.weight = weight;
        this.calories = calories;
    }
}
