package cn.kaluli.dto;

import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 单机日记快照。网页仅使用餐食业务 UUID，数据库主键保留在后端。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Diary {
    /** 已签到的上海业务日期。 */
    private List<LocalDate> checkIns;

    /** 按生效日期升序排列的手动目标。 */
    private List<PlanDTO> plans;

    /** 按创建时间及业务 UUID 排列的已确认餐食。 */
    private List<MealDTO> meals;

    /** 用户选择的目标方向，依次为减脂、维持和增肌。 */
    public enum Goal { lose, maintain, gain }

    /** 餐次名称沿用网页协议，持久化使用固定编码。 */
    @Getter
    public enum Category {
        breakfast(1), lunch(2), dinner(3), snack(4);

        /** 对应 tb_meal.meal_type，禁止使用枚举顺序推算。 */
        private final int code;

        /**
         * 关联餐次与数据库编码。
         *
         * @param code 餐次编码
         */
        Category(int code) { this.code = code; }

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
}
