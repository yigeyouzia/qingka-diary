package cn.kaluli.dto;

import cn.kaluli.entity.FoodItem;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Data;

/**
 * 用户确认的餐食。手填和旧版编辑可省略估算与明细，保存后仍使用同一 UUID。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MealDTO {
    /** 前端创建的业务 UUID，用于新增、重试和编辑同一顿饭。 */
    @NotNull
    private UUID id;

    /** 上海业务日，允许补记历史餐食。 */
    @NotNull
    private LocalDate date;

    /** 早餐、午餐、晚餐或加餐。 */
    @NotNull
    private Diary.Category category;

    /** 用户确认后的整餐名称。 */
    @NotBlank
    @Size(max = 80)
    private String name;

    /** 最终计入当天摄入量的整餐千卡，独立于单项热量之和。 */
    @NotNull
    @Min(1)
    @Max(99999)
    private Integer kcal;

    /** 前端回传的首次 AI 估算，单位为千卡，纯手填时为空。 */
    @Min(1)
    @Max(99999)
    private Integer aiTotalCalories;

    /** 用户确认的食物明细，省略时保留数据库中的已有明细。 */
    @Size(min = 1, max = 20)
    private List<@NotNull @Valid FoodItem> foodItems;

    /**
     * 避免把缺少明细的估算或缺少估算的明细写为拍照记录。
     *
     * @return 估算和明细同时提供或同时省略时为真
     */
    @JsonIgnore
    @AssertTrue
    public boolean isEstimateComplete() {
        return (aiTotalCalories == null) == (foodItems == null);
    }
}
