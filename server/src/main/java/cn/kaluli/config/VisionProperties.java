package cn.kaluli.config;

import jakarta.validation.constraints.Min;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * 绑定图片识别配置。密钥可为空，并发上限按后端实例生效。
 */
@Component
@ConfigurationProperties("kaluli.vision")
@Validated
@Getter
@Setter
public class VisionProperties {
    /** 百炼密钥，未配置时仍可手填餐食。 */
    private String apiKey;

    /** 模型服务的兼容接口地址。 */
    private String baseUrl;

    /** 用于识别图片的模型名称。 */
    private String model;

    /** 单次模型调用的等待上限，单位由 YAML 指定。 */
    private Duration timeout;

    /** 同时处理的图片数，包含图片解码、模型调用和结果校验。 */
    @Min(1)
    private int maxConcurrency;
}
