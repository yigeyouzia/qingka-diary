package cn.kaluli.mapper;

import cn.kaluli.entity.CaloriePlan;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 读写按生效日保存的热量计划。
 */
public interface CaloriePlanMapper extends BaseMapper<CaloriePlan> {
    /**
     * 按生效日新增或替换目标，允许把可选的身体参数清空。
     *
     * @param plan 当天生效的手动计划
     */
    void upsert(CaloriePlan plan);
}
