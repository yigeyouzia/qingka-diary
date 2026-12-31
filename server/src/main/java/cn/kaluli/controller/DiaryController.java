package cn.kaluli.controller;

import cn.kaluli.dto.Diary;
import cn.kaluli.dto.MealDTO;
import cn.kaluli.dto.PlanDTO;
import cn.kaluli.service.IDiaryService;
import cn.kaluli.service.IMealEstimateService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 提供 v1 日记接口，负责解析请求、校验输入并调用日记服务。
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DiaryController {
    private final IDiaryService diary;
    private final IMealEstimateService estimates;

    /**
     * 供本机启动程序和网页检查服务状态。
     *
     * @return 服务状态、上海业务日和照片识别能力开关
     */
    @GetMapping("/health")
    Map<String, Object> health() {
        return Map.of("status", "UP", "today", diary.today(), "photoRecognition", estimates.available());
    }

    /**
     * 读取当前单机日记，体验模式的数据由浏览器单独保存。
     *
     * @return 签到、计划和餐食记录
     */
    @GetMapping("/diary")
    Diary read() {
        return diary.read();
    }

    /**
     * 提交当天的签到请求。
     *
     * @param date 网页显示的上海业务日
     * @return 签到后的日记快照
     */
    @PutMapping("/check-ins/{date}")
    Diary checkIn(@PathVariable LocalDate date) {
        return diary.checkIn(date);
    }

    /**
     * 提交当天生效的手动热量目标。
     *
     * @param plan 目标方向、每日千卡和可选身体参数
     * @return 保存后的日记快照
     */
    @PutMapping("/plans")
    Diary savePlan(@Valid @RequestBody PlanDTO plan) {
        return diary.savePlan(plan);
    }

    /**
     * 保存手填或拍照确认的餐食，新建和修改使用相同的请求结构。
     *
     * @param meal 包含业务 UUID 的餐食记录
     * @return 保存后的日记快照
     */
    @PutMapping("/meals")
    Diary saveMeal(@Valid @RequestBody MealDTO meal) {
        return diary.saveMeal(meal);
    }

    /**
     * 根据业务 UUID 删除餐食，重复请求也可返回当前日记。
     *
     * @param id 网页持有的餐食 UUID
     * @return 删除后的日记快照
     */
    @DeleteMapping("/meals/{id}")
    Diary deleteMeal(@PathVariable UUID id) {
        return diary.deleteMeal(id);
    }
}
