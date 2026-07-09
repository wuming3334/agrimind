package com.agrimind.farm.controller;

import com.agrimind.admin.dto.BatchIdsRequest;
import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.result.Result;
import com.agrimind.farm.dto.FarmDTO;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.service.FarmService;
import com.agrimind.log.aspect.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 农场接口
 *
 * @author AgriMind
 */
@Tag(name = "farm", description = "农场管理")
@RestController
@RequestMapping("/api/farms")
@RequiredArgsConstructor
public class FarmController {

    private final FarmService farmService;

    @Operation(summary = "农场列表")
    @GetMapping
    public Result<List<Farm>> list(
            @RequestParam(required = false) String keyword) {
        return Result.success(farmService.list(keyword));
    }

    @Operation(summary = "农场详情")
    @GetMapping("/{id}")
    public Result<Farm> get(@PathVariable Long id) {
        return Result.success(farmService.get(id));
    }

    @Operation(summary = "新增农场")
    @OperationLog("新增农场")
    @PostMapping
    public Result<Farm> create(@Valid @RequestBody FarmDTO dto) {
        return Result.success("新增成功", farmService.create(dto));
    }

    @Operation(summary = "更新农场")
    @OperationLog("修改农场")
    @PutMapping("/{id}")
    public Result<Farm> update(@PathVariable Long id, @Valid @RequestBody FarmDTO dto) {
        return Result.success("更新成功", farmService.update(id, dto));
    }

    @Operation(summary = "删除农场")
    @OperationLog("删除农场")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        farmService.delete(id);
        return Result.success("删除成功", null);
    }

    @Operation(summary = "批量删除我的农场")
    @OperationLog("批量删除我的农场")
    @PostMapping("/batch-delete")
    public Result<BatchOperationResult> batchDeleteFarms(@RequestBody @Valid BatchIdsRequest req) {
        return Result.success(farmService.batchDeleteFarms(req.getIds()));
    }
}
