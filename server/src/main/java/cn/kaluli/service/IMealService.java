package cn.kaluli.service;

import cn.kaluli.dto.MealDTO;
import cn.kaluli.entity.Meal;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;
import java.util.UUID;

/**
 * 管理按业务 UUID 标识的整餐记录。
 */
public interface IMealService extends IService<Meal> {
    /**
     * 查询餐食及已确认的明细。
     *
     * @return 按创建时间和 UUID 排序的餐食列表
     */
    List<MealDTO> entries();

    /**
     * 写入用户确认的餐食。拍照记录同时保存首次估算与食物明细。
     *
     * @param meal 用户确认的整餐数据
     */
    void saveConfirmed(MealDTO meal);

    /**
     * 按业务标识删除一顿饭。
     *
     * @param id 餐食 UUID
     */
    void deleteByUuid(UUID id);
}
