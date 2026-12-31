package cn.kaluli.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * 一条记录对应一顿饭。食物明细存入 JSON，统计只使用最终热量。
 */
@Getter
@Setter
@TableName(value = "tb_meal", autoResultMap = true)
public class Meal {
    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 网页生成的业务 UUID，同一餐食的重试和编辑共用。 */
    private String mealUuid;

    /** 用户确认后的餐食名称。 */
    private String mealName;

    /** 餐次编码，1 早餐、2 午餐、3 晚餐、4 加餐。 */
    private Integer mealType;

    /** 用餐的上海业务日。 */
    private LocalDate mealDate;

    /** 保存在 JSON 列中的食物明细，手填新记录为空数组。 */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<FoodItem> foodItems;

    /** 首次回传的 AI 估算，单位为千卡，手填时为空。 */
    private Integer aiTotalCalories;

    /** 最终计入摄入量的整餐千卡。 */
    private Integer totalCalories;

    /** 记录来源，1 为手填，2 为拍照识别后确认。 */
    private Integer source;

    /** 图片地址预留字段，当前不写入。 */
    private String imageUrl;

    /** 首次保存时刻，按 UTC 存储。 */
    private LocalDateTime createTime;

    /** 最后修改时刻，按 UTC 存储。 */
    private LocalDateTime updateTime;
}
