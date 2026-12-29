package cn.kaluli.service.impl;

import cn.kaluli.dto.Diary;
import cn.kaluli.entity.Meal;
import cn.kaluli.mapper.MealMapper;
import cn.kaluli.service.IMealService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * 在餐食表与网页摘要之间转换 UUID、餐次编码和最终热量。
 */
@Service
public class MealServiceImpl extends ServiceImpl<MealMapper, Meal> implements IMealService {
    /**
     * 只查询 v1 所需的摘要字段，同一创建时刻用 UUID 确定顺序。
     *
     * @return 使用最终入账热量的餐食摘要列表
     */
    @Override
    public List<Diary.Meal> entries() {
        return lambdaQuery()
                .select(Meal::getMealUuid, Meal::getMealDate, Meal::getMealType,
                        Meal::getMealName, Meal::getTotalCalories)
                .orderByAsc(Meal::getCreateTime, Meal::getMealUuid).list().stream()
                .map(row -> new Diary.Meal(UUID.fromString(row.getMealUuid()), row.getMealDate(),
                        Diary.Category.fromCode(row.getMealType()), row.getMealName(), row.getTotalCalories()))
                .toList();
    }

    /**
     * 去除名称两端空白并按 UUID 原子写入，不根据明细重算总热量。
     *
     * @param meal 含用户确认热量的餐食摘要
     */
    @Override
    public void saveManual(Diary.Meal meal) {
        var row = new Meal();
        row.setMealUuid(meal.id().toString());
        row.setMealName(meal.name().strip());
        row.setMealType(meal.category().code());
        row.setMealDate(meal.date());
        row.setTotalCalories(meal.kcal());
        baseMapper.upsertManual(row);
    }

    /**
     * 通过 MyBatis-Plus 的类型安全条件匹配业务 UUID。
     *
     * @param id 待删除餐食的业务 UUID
     */
    @Override
    public void deleteByUuid(UUID id) {
        remove(Wrappers.<Meal>lambdaQuery().eq(Meal::getMealUuid, id.toString()));
    }
}
