package cn.kaluli.service;

import cn.kaluli.entity.CheckIn;
import com.baomidou.mybatisplus.spring.service.IService;
import java.time.LocalDate;
import java.util.List;

/**
 * 管理按上海业务日去重的签到记录。
 */
public interface ICheckInService extends IService<CheckIn> {
    /**
     * 列出已签到日期，供网页计算连续天数。
     *
     * @return 升序排列的签到日期
     */
    List<LocalDate> dates();

    /**
     * 同一天多次提交只保留首次签到。
     *
     * @param day 已核验的上海业务日
     */
    void recordOnce(LocalDate day);
}
