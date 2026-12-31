package cn.kaluli.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * 每日签到记录。业务日期唯一，旧版导入的记录保留空签到时刻。
 */
@Getter
@Setter
@TableName("tb_check_in")
public class CheckIn {
    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 去重用的上海签到日期。 */
    private LocalDate recordedOn;

    /** 首次签到的 UTC 时刻，旧数据可能为空。 */
    private LocalDateTime checkedAt;
}
