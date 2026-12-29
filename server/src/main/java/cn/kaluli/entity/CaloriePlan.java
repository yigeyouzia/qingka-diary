package cn.kaluli.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * 按生效日保存手动热量目标，供历史日期回看当时的计划。
 */
@Getter
@Setter
@TableName("tb_calorie_plan")
public class CaloriePlan {
    @TableId(type = IdType.AUTO)
    private Long id;
    private LocalDate startsOn;
    private Integer targetKcal;
    private String goal;
    private BigDecimal heightCm;
    private BigDecimal weightKg;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
