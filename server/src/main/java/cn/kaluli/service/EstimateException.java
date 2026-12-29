package cn.kaluli.service;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 识别流程只向网页返回固定错误码，不携带图片、密钥和第三方响应。
 */
@Getter
public class EstimateException extends RuntimeException {
    private final HttpStatus status;

    /**
     * 构造可安全返回给客户端的失败结果。
     *
     * @param status 对应的 HTTP 状态
     * @param code 网页用于展示提示的稳定错误码
     */
    public EstimateException(HttpStatus status, String code) {
        super(code);
        this.status = status;
    }
}
