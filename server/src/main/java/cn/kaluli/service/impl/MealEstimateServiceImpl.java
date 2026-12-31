package cn.kaluli.service.impl;

import cn.kaluli.agent.MealVisionAgent;
import cn.kaluli.config.VisionProperties;
import cn.kaluli.dto.MealEstimate;
import cn.kaluli.service.EstimateException;
import cn.kaluli.service.IMealEstimateService;
import cn.kaluli.utils.MealImage;
import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

/**
 * 控制单实例的餐食识别并发，校验图片后交给共享 Agent，不开启数据库事务。
 */
@Service
public class MealEstimateServiceImpl implements IMealEstimateService {
    /** 缺少密钥时为空，不影响手填日记。 */
    @Autowired
    private Optional<MealVisionAgent> agent;

    /** 由 YAML 绑定的单实例配置。 */
    @Autowired
    private VisionProperties visionProperties;

    /** 当前实例可用的图片处理许可，包含解码和模型调用。 */
    private Semaphore slots;

    /**
     * 依赖注入完成后，按 YAML 中的单实例并发数创建识别许可。
     */
    @PostConstruct
    void init() {
        slots = new Semaphore(visionProperties.getMaxConcurrency());
    }

    /**
     * 仅报告配置状态，不向百炼发送探测请求。
     *
     * @return 图片识别 Agent 是否已初始化
     */
    @Override
    public boolean available() {
        return agent.isPresent();
    }

    /**
     * 在解码前申请许可，达到上限立即返回繁忙，成功或失败后均归还许可。
     *
     * @param image 客户端提交的 JPEG 数据流
     * @return 供前端展示和调整的餐食估算
     * @throws EstimateException 服务不可用、并发已满、图片无效或识别失败
     */
    @Override
    public MealEstimate estimate(InputStream image) {
        var vision = agent.orElseThrow(() -> new EstimateException(SERVICE_UNAVAILABLE, "VISION_DISABLED"));
        if (!slots.tryAcquire()) throw new EstimateException(TOO_MANY_REQUESTS, "VISION_BUSY");
        try {
            return vision.estimate(MealImage.sanitize(image));
        } finally {
            slots.release();
        }
    }
}
