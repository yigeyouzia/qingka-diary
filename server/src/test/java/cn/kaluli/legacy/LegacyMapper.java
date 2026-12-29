package cn.kaluli.legacy;

import cn.kaluli.dto.Diary;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 离线读取 0.1.0 的三张旧表，仅用于 H2 备份迁移。
 */
public interface LegacyMapper {
    /**
     * 带原始创建时间的旧版餐食。
     *
     * @param uuid 餐食的业务 UUID
     * @param day 用餐日期
     * @param category 餐次
     * @param name 餐食名称
     * @param kcal 整餐热量，单位为千卡
     * @param createdAt 含原时区偏移的创建时间
     */
    record Entry(String uuid, LocalDate day, Diary.Category category, String name, int kcal,
                 OffsetDateTime createdAt) {
        /**
         * 转换为 v1 餐食摘要，供导入前后逐项核对。
         *
         * @return 不含内部时间戳的餐食摘要
         */
        Diary.Meal summary() {
            return new Diary.Meal(UUID.fromString(uuid), day, category, name, kcal);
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
    List<Diary.Plan> plans();

    /**
     * 读取旧餐食的摘要及原始创建时刻。
     *
     * @return 按创建时间和 UUID 排序的餐食列表
     */
    List<Entry> meals();
}
