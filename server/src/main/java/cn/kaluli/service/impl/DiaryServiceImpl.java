package cn.kaluli.service.impl;

import cn.kaluli.dto.Diary;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.dto.PlanDTO;
import cn.kaluli.service.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 统一校验业务日期，在同一事务内完成写入与日记快照查询。
 */
@Service
@RequiredArgsConstructor
public class DiaryServiceImpl implements IDiaryService {
    private final ICheckInService checkIns;
    private final ICaloriePlanService plans;
    private final IMealService meals;
    private final Clock clock;

    /**
     * 按上海时间计算今天，避免受到数据库会话时区影响。
     *
     * @return 上海业务日
     */
    @Override
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /**
     * 以可重复读隔离级别查询同一时点的三类记录。
     *
     * @return 当前日记快照
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Diary read() {
        return snapshot();
    }

    /**
     * 确认提交日期仍为今天，再按业务日去重写入签到。
     *
     * @param date 网页提交的签到日期
     * @return 签到后的日记快照
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Diary checkIn(LocalDate date) {
        requireToday(date);
        checkIns.recordOnce(date);
        return snapshot();
    }

    /**
     * 只允许修改今天起生效的目标，保留此前的历史计划。
     *
     * @param plan 当天生效的手动计划
     * @return 更新后的日记快照
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Diary savePlan(PlanDTO plan) {
        requireToday(plan.getDate());
        plans.savePlan(plan);
        return snapshot();
    }

    /**
     * 允许补录自 1900 年起的历史餐食，拒绝未来日期。
     *
     * @param meal 已通过字段校验的餐食数据
     * @return 保存后的日记快照
     * @throws ResponseStatusException 用餐日期超出允许范围时返回 HTTP 400
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Diary saveMeal(MealDTO meal) {
        if (meal.getDate().isAfter(today()) || meal.getDate().isBefore(LocalDate.of(1900, 1, 1))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid meal date");
        }
        meals.saveConfirmed(meal);
        return snapshot();
    }

    /**
     * 删除指定餐食，记录不存在时仍返回当前日记。
     *
     * @param id 餐食 UUID
     * @return 删除后的日记快照
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Diary deleteMeal(UUID id) {
        meals.deleteByUuid(id);
        return snapshot();
    }

    /**
     * 使用调用方事务读取三张业务表，确保写入后能看到本次变更。
     *
     * @return 包含签到、计划和餐食的日记快照
     */
    private Diary snapshot() {
        return new Diary(checkIns.dates(), plans.history(), meals.entries());
    }

    /**
     * 阻止跨过上海午夜后仍用旧页面签到或修改计划。
     *
     * @param date 网页提交的业务日期
     * @throws ResponseStatusException 日期与今天不一致时返回 HTTP 409
     */
    private void requireToday(LocalDate date) {
        if (!date.equals(today())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Please refresh the business date");
        }
    }
}
