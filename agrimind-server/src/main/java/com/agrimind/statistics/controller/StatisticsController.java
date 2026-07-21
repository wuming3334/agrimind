package com.agrimind.statistics.controller;

import com.agrimind.common.result.Result;
import com.agrimind.statistics.service.StatisticsService;
import com.agrimind.statistics.vo.AreaStatVO;
import com.agrimind.statistics.vo.YieldStatVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据统计接口
 *
 * @author AgriMind
 */
@Tag(name = "statistics", description = "数据统计")
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(summary = "产量统计")
    @GetMapping("/yield")
    public Result<List<YieldStatVO>> yield(@RequestParam(required = false) Long farmId) {
        return Result.success(statisticsService.yield(farmId));
    }

    @Operation(summary = "面积统计")
    @GetMapping("/area")
    public Result<List<AreaStatVO>> area(@RequestParam(required = false) Long farmId) {
        return Result.success(statisticsService.area(farmId));
    }
}
