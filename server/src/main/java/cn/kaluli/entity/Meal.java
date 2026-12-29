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
    @TableId(type = IdType.AUTO)
    private Long id;
    private String mealUuid;
    private String mealName;
    private Integer mealType;
    private LocalDate mealDate;
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<FoodItem> foodItems;
    private Integer aiTotalCalories;
    private Integer totalCalories;
    private Integer source;
    private String imageUrl;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
