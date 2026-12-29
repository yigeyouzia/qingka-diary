package cn.kaluli.service.impl;

import cn.kaluli.entity.CheckIn;
import cn.kaluli.mapper.CheckInMapper;
import cn.kaluli.service.ICheckInService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 处理签到日期查询及首次签到时刻的保留。
 */
@Service
public class CheckInServiceImpl extends ServiceImpl<CheckInMapper, CheckIn> implements ICheckInService {
    /**
     * 只读取日期列，按业务日升序返回。
     *
     * @return 已签到日期列表
     */
    @Override
    public List<LocalDate> dates() {
        return lambdaQuery().select(CheckIn::getRecordedOn).orderByAsc(CheckIn::getRecordedOn)
                .list().stream().map(CheckIn::getRecordedOn).toList();
    }

    /**
     * 通过唯一索引和单条写入语句处理并发签到。
     *
     * @param day 已校验的上海业务日
     */
    @Override
    public void recordOnce(LocalDate day) {
        baseMapper.recordOnce(day);
    }
}
