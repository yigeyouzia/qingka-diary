package cn.kaluli.mapper;

import cn.kaluli.entity.CheckIn;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Param;

/**
 * 按业务日期读写签到表。
 */
public interface CheckInMapper extends BaseMapper<CheckIn> {
    /**
     * 按唯一日期写入签到，重复请求保留首次签到时间。
     *
     * @param day 上海业务日
     */
    void recordOnce(@Param("day") LocalDate day);
}
