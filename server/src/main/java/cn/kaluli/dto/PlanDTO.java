package cn.kaluli.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 从指定业务日起生效的手动热量计划，历史目标按生效日期查询。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanDTO {
    /** 目标生效日，网页写入时必须是上海当天。 */
    @NotNull
    private LocalDate date;

    /** 用户选择的目标方向。 */
    @NotNull
    private Diary.Goal goal;

    /** 每日摄入目标，单位为千卡。 */
    @NotNull
    @Min(1)
    @Max(99999)
    private Integer target;

    /** 可选身高，单位为厘米。 */
    @Positive
    @Digits(integer = 3, fraction = 1)
    private BigDecimal heightCm;

    /** 可选体重，单位为千克。 */
    @Positive
    @Digits(integer = 3, fraction = 1)
    private BigDecimal weightKg;
}
