package cn.kaluli.legacy;

import cn.kaluli.dto.Diary;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.dto.PlanDTO;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Data;

/**
 * 离线读取 0.1.0 的三张旧表，仅用于 H2 备份迁移。
 */
public interface LegacyMapper {
    /** H2 备份中带有原始创建时刻的餐食，仅用于离线导入。 */
    @Data
    class Entry {
        /** 旧库的餐食 UUID 字符串。 */
        private String uuid;

        /** 用餐的上海业务日。 */
        private LocalDate day;

        /** 原餐次。 */
        private Diary.Category category;

        /** 原餐食名称。 */
        private String name;

        /** 旧版已入账的整餐千卡。 */
        private int kcal;

        /** 含原时区偏移的创建时间。 */
        private OffsetDateTime createdAt;

        /**
         * 将旧版餐食映射为手填餐食，用于导入前后逐项核对。
         *
         * @return 保留同一 UUID 的餐食数据
         */
        MealDTO summary() {
            var meal = new MealDTO();
            meal.setId(UUID.fromString(uuid));
            meal.setDate(day);
            meal.setCategory(category);
            meal.setName(name);
            meal.setKcal(kcal);
            return meal;
        }
    }

    /**
     * 读取原签到日。
     *
     * @return 升序排列的日期列表
     */
    List<LocalDate> days();

    /**
     * 读取计划与可选的身体参数。
     *
     * @return 按生效日排列的计划列表
     */
    List<PlanDTO> plans();

    /**
     * 读取旧餐食的摘要及原始创建时刻。
     *
     * @return 按创建时间和 UUID 排序的餐食列表
     */
    List<Entry> meals();
}
