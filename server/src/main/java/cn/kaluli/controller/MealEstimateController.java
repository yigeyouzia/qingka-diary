package cn.kaluli.controller;

import cn.kaluli.dto.MealEstimate;
import cn.kaluli.service.IMealEstimateService;
import java.io.InputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/**
 * 接收一张餐食图，直接返回当次估算。禁止浏览器缓存响应。
 */
@RestController
@RequestMapping("/api/v1/meal-estimates")
@RequiredArgsConstructor
public class MealEstimateController {
    private final IMealEstimateService estimates;

    /**
     * 读取二进制请求体，不使用会产生临时文件的表单上传。
     *
     * @param image 已由客户端压缩的 JPEG 数据流
     * @return 菜名、明细、整餐热量和待确认事项
     */
    @PostMapping(consumes = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<MealEstimate> estimate(InputStream image) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(estimates.estimate(image));
    }
}
