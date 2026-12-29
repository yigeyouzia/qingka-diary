package cn.kaluli.service.impl;

import cn.kaluli.dto.Diary;
import cn.kaluli.entity.CaloriePlan;
import cn.kaluli.mapper.CaloriePlanMapper;
import cn.kaluli.service.ICaloriePlanService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 在手动热量计划实体和 v1 协议之间转换数据。
 */
@Service
public class CaloriePlanServiceImpl extends ServiceImpl<CaloriePlanMapper, CaloriePlan> implements ICaloriePlanService {
    /**
     * 按生效日从早到晚读取计划，供页面回看历史目标。
     *
     * @return 包含可选身高和体重的计划列表
     */
    @Override
    public List<Diary.Plan> history() {
        return lambdaQuery().orderByAsc(CaloriePlan::getStartsOn).list().stream()
                .map(p -> new Diary.Plan(p.getStartsOn(), Diary.Goal.valueOf(p.getGoal()),
                        p.getTargetKcal(), p.getHeightCm(), p.getWeightKg()))
                .toList();
    }

    /**
     * 将网页计划转换为实体，保留空值以支持清除身高和体重。
     *
     * @param plan 已通过日期和数值校验的手动目标
     */
    @Override
    public void savePlan(Diary.Plan plan) {
        var row = new CaloriePlan();
        row.setStartsOn(plan.date());
        row.setTargetKcal(plan.target());
        row.setGoal(plan.goal().name());
        row.setHeightCm(plan.heightCm());
        row.setWeightKg(plan.weightKg());
        baseMapper.upsert(row);
    }
}
