package cn.kaluli.service;

import cn.kaluli.dto.MealEstimate;
import java.io.InputStream;

/**
 * 只负责一次图片估算，独立于日记读写和签到事务。
 */
public interface IMealEstimateService {
    /**
     * 检查本机是否已配置识别密钥，不调用模型。
     *
     * @return 可以发起识别请求时为真
     */
    boolean available();

    /**
     * 校验图片后调用一次视觉模型。
     *
     * @param image 用户主动提交的 JPEG 数据流
     * @return 供用户核对的临时结果
     */
    MealEstimate estimate(InputStream image);
}
