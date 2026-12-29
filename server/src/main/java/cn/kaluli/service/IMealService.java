package cn.kaluli.service;

import cn.kaluli.dto.Diary;
import cn.kaluli.entity.Meal;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;
import java.util.UUID;

/**
 * 管理按业务 UUID 标识的整餐记录。
 */
public interface IMealService extends IService<Meal> {
    /**
     * 查询网页所需的餐食摘要。
     *
     * @return 按创建时间和 UUID 排序的餐食列表
     */
    List<Diary.Meal> entries();

    /**
     * 写入用户手填的名称、餐次、用餐日与最终热量。
     *
     * @param meal 用户确认的整餐摘要
     */
    void saveManual(Diary.Meal meal);

    /**
     * 按业务标识删除一顿饭。
     *
     * @param id 餐食 UUID
     */
    void deleteByUuid(UUID id);
}
