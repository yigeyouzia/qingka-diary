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
    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 计划生效的上海业务日。 */
    private LocalDate startsOn;

    /** 每日摄入目标，单位为千卡。 */
    private Integer targetKcal;

    /** 目标方向，取自网页约定的枚举名。 */
    private String goal;

    /** 可选身高，单位为厘米。 */
    private BigDecimal heightCm;

    /** 可选体重，单位为千克。 */
    private BigDecimal weightKg;

    /** 创建时刻，按 UTC 存储。 */
    private LocalDateTime createTime;

    /** 最后调整时刻，按 UTC 存储。 */
    private LocalDateTime updateTime;
}
