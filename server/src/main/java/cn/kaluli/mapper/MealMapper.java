package cn.kaluli.mapper;

import cn.kaluli.entity.Meal;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 读写餐食表，外部业务 UUID 与数据库自增主键分开使用。
 */
public interface MealMapper extends BaseMapper<Meal> {
    /**
     * 按 UUID 新增或编辑手填摘要，更新时保留食物明细、来源和原估算。
     *
     * @param meal 已校验并转换餐次编码的餐食实体
     */
    void upsertManual(Meal meal);
}
