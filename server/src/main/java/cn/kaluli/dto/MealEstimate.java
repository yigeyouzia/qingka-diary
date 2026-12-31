package cn.kaluli.dto;

import cn.kaluli.entity.FoodItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/**
 * 视觉模型当次返回的餐食估算。仅供弹窗核对，不包含照片、日记 ID 或入账字段。
 */
@Data
public class MealEstimate {
    /** 模型建议的整餐名称。 */
    @NotBlank
    @Size(max = 80)
    private String mealName;

    /** 模型独立估算的整餐热量，单位为千卡。 */
    @NotNull
    @Min(1)
    @Max(99999)
    private Integer aiTotalCalories;

    /** 模型辨认出的食物明细，空数组表示没有可识别食物。 */
    @NotEmpty
    @Size(max = 20)
    private List<@NotNull @Valid FoodItem> foodItems;

    /** 需要用户核对的份量、用油等提示，只展示在识别结果中。 */
    @NotNull
    @Size(max = 200)
    private String note;
}
