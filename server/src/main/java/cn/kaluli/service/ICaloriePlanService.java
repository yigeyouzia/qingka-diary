package cn.kaluli.service;

import cn.kaluli.dto.Diary;
import cn.kaluli.entity.CaloriePlan;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;

/**
 * 管理手动设定的每日摄入目标及其历史版本。
 */
public interface ICaloriePlanService extends IService<CaloriePlan> {
    /**
     * 查询手动目标历史。
     *
     * @return 按生效日升序排列的目标列表
     */
    List<Diary.Plan> history();

    /**
     * 同日调整替换原计划，保留此前的历史版本。
     *
     * @param plan 当天生效的目标
     */
    void savePlan(Diary.Plan plan);
}
