package cn.kaluli.service;

import cn.kaluli.dto.Diary;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.dto.PlanDTO;
import java.time.LocalDate;
import java.util.UUID;

/**
 * 编排单机日记的签到、目标和餐食操作，统一返回完整日记。
 */
public interface IDiaryService {
    /**
     * 确定业务日期。
     *
     * @return 当前上海日期
     */
    LocalDate today();

    /**
     * 读取同一事务中的三类记录。
     *
     * @return 一致的日记快照
     */
    Diary read();

    /**
     * 为今天签到，同一天只保存一条记录。
     *
     * @param date 用户提交的业务日期
     * @return 签到后的日记快照
     */
    Diary checkIn(LocalDate date);

    /**
     * 保存从当天起生效的手动目标。
     *
     * @param plan 用户确认的目标及可选身体参数
     * @return 保存后的日记快照
     */
    Diary savePlan(PlanDTO plan);

    /**
     * 记录、补记或修改一顿饭。
     *
     * @param meal 用户确认的餐食数据
     * @return 保存后的日记快照
     */
    Diary saveMeal(MealDTO meal);

    /**
     * 按业务标识删除餐食，允许重复删除。
     *
     * @param id 餐食 UUID
     * @return 删除后的日记快照
     */
    Diary deleteMeal(UUID id);
}
