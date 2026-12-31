package cn.kaluli.service.impl;

import cn.kaluli.dto.Diary;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.entity.FoodItem;
import cn.kaluli.entity.Meal;
import cn.kaluli.mapper.MealMapper;
import cn.kaluli.service.IMealService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * 按业务 UUID 保存已确认的餐食，读写时区分首次估算与最终入账热量。
 */
@Service
public class MealServiceImpl extends ServiceImpl<MealMapper, Meal> implements IMealService {
    /** 手填餐食对应的来源编码。 */
    private static final int MANUAL = 1;
    /** 拍照识别后由用户确认的来源编码。 */
    private static final int PHOTO = 2;

    /**
     * 查询日记所需的字段，同一创建时刻用 UUID 确定顺序。
     *
     * @return 已确认的餐食与食物明细
     */
    @Override
    public List<MealDTO> entries() {
        return lambdaQuery()
                .select(Meal::getMealUuid, Meal::getMealDate, Meal::getMealType, Meal::getMealName,
                        Meal::getTotalCalories, Meal::getAiTotalCalories, Meal::getFoodItems)
                .orderByAsc(Meal::getCreateTime, Meal::getMealUuid)
                .list().stream().map(this::toDTO).toList();
    }

    /**
     * 转换餐次与外部 UUID，手填记录保持原有五字段响应。
     *
     * @param row 数据库中的餐食记录
     * @return 网页可以直接回填的餐食
     */
    private MealDTO toDTO(Meal row) {
        var meal = new MealDTO();
        meal.setId(UUID.fromString(row.getMealUuid()));
        meal.setDate(row.getMealDate());
        meal.setCategory(Diary.Category.fromCode(row.getMealType()));
        meal.setName(row.getMealName());
        meal.setKcal(row.getTotalCalories());
        if (row.getAiTotalCalories() != null) {
            meal.setAiTotalCalories(row.getAiTotalCalories());
            meal.setFoodItems(row.getFoodItems());
        }
        return meal;
    }

    /**
     * 按 UUID 原子保存用户确认的餐食，最终热量由用户决定，不根据明细重算。
     *
     * @param meal 已通过参数和业务日期校验的餐食数据
     */
    @Override
    public void saveConfirmed(MealDTO meal) {
        var row = new Meal();
        row.setMealUuid(meal.getId().toString());
        row.setMealName(meal.getName().strip());
        row.setMealType(meal.getCategory().getCode());
        row.setMealDate(meal.getDate());
        row.setTotalCalories(meal.getKcal());
        row.setAiTotalCalories(meal.getAiTotalCalories());
        row.setSource(meal.getAiTotalCalories() == null ? MANUAL : PHOTO);
        row.setFoodItems(meal.getFoodItems() == null ? List.of() : meal.getFoodItems().stream()
                .map(item -> new FoodItem(item.getName().strip(), item.getWeight(), item.getCalories()))
                .toList());
        baseMapper.upsertConfirmed(row);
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
