package com.agrimind.farm.controller;

import com.agrimind.common.result.Result;
import com.agrimind.farm.dto.CropDTO;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.service.CropService;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 农作物接口
 *
 * @author AgriMind
 */
@Tag(name = "crop", description = "作物管理")
@RestController
@RequiredArgsConstructor
public class CropController {

    private final CropService cropService;

    @Operation(summary = "农场下作物列表")
    @GetMapping("/api/farms/{farmId}/crops")
    public Result<List<Crop>> listByFarm(@PathVariable Long farmId) {
        return Result.success(cropService.listByFarm(farmId));
    }

    @Operation(summary = "新增作物")
    @OperationLog("新增作物")
    @PostMapping("/api/farms/{farmId}/crops")
    public Result<Crop> create(@PathVariable Long farmId, @Valid @RequestBody CropDTO dto) {
        return Result.success("新增成功", cropService.create(farmId, dto));
    }

    @Operation(summary = "作物详情")
    @GetMapping("/api/crops/{id}")
    public Result<Crop> get(@PathVariable Long id) {
        return Result.success(cropService.get(id));
    }

    @Operation(summary = "更新作物")
    @OperationLog("修改作物")
    @PutMapping("/api/crops/{id}")
    public Result<Crop> update(@PathVariable Long id, @Valid @RequestBody CropDTO dto) {
        return Result.success("更新成功", cropService.update(id, dto));
    }

    @Operation(summary = "删除作物")
    @OperationLog("删除作物")
    @DeleteMapping("/api/crops/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        cropService.delete(id);
        return Result.success("删除成功", null);
    }
}
