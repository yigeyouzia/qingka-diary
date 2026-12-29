package cn.kaluli.config;

import cn.kaluli.service.EstimateException;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 统一处理请求校验和数据库异常，避免把餐食、身体参数或 SQL 内容返回给客户端。
 */
@RestControllerAdvice
public class WebExceptionAdvice {
    /**
     * 识别失败时仅返回约定的错误码。
     *
     * @param failure 已过滤第三方响应的识别错误
     * @return 不缓存的错误响应
     */
    @ExceptionHandler(EstimateException.class)
    ResponseEntity<Map<String, String>> estimateFailure(EstimateException failure) {
        return ResponseEntity.status(failure.getStatus()).cacheControl(CacheControl.noStore())
                .body(Map.of("error", failure.getMessage()));
    }

    /**
     * 处理字段校验失败、无效日期和无法解析的请求体。
     *
     * @return 供网页识别的输入错误码
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidInput() {
        return Map.of("error", "INVALID_INPUT");
    }

    /**
     * 隐藏数据库异常中的业务参数。
     *
     * @return 供网页识别的日记访问错误码
     */
    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    Map<String, String> databaseError() {
        return Map.of("error", "DIARY_UNAVAILABLE");
    }
}
