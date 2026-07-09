package com.agrimind.farm.controller;

import com.agrimind.admin.dto.BatchIdsRequest;
import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.result.Result;
import com.agrimind.farm.dto.RecordDTO;
import com.agrimind.farm.dto.RecordQueryDTO;
import com.agrimind.farm.dto.RecordVO;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.service.RecordService;
import com.agrimind.log.aspect.OperationLog;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 种植记录接口
 *
 * @author AgriMind
 */
@Tag(name = "record", description = "种植记录")
@RestController
@RequiredArgsConstructor
public class RecordController {

    private final RecordService recordService;

    @Operation(summary = "种植记录分页查询")
    @GetMapping("/api/records")
    public Result<IPage<RecordVO>> pageGlobal(RecordQueryDTO query) {
        return Result.success(recordService.pageGlobal(query));
    }

    @Operation(summary = "农场下种植记录分页")
    @GetMapping("/api/farms/{farmId}/records")
    public Result<IPage<RecordVO>> pageByFarm(@PathVariable Long farmId, RecordQueryDTO query) {
        query.setFarmId(farmId);
        return Result.success(recordService.pageByFarm(farmId, query));
    }

    @Operation(summary = "新增种植记录")
    @OperationLog("新增种植记录")
    @PostMapping("/api/farms/{farmId}/records")
    public Result<PlantingRecord> create(@PathVariable Long farmId, @Valid @RequestBody RecordDTO dto) {
        return Result.success("新增成功", recordService.create(farmId, dto));
    }

    @Operation(summary = "种植记录详情")
    @GetMapping("/api/records/{id}")
    public Result<RecordVO> get(@PathVariable Long id) {
        return Result.success(recordService.get(id));
    }

    @Operation(summary = "更新种植记录")
    @OperationLog("修改种植记录")
    @PutMapping("/api/records/{id}")
    public Result<PlantingRecord> update(@PathVariable Long id, @Valid @RequestBody RecordDTO dto) {
        return Result.success("更新成功", recordService.update(id, dto));
    }

    @Operation(summary = "删除种植记录")
    @OperationLog("删除种植记录")
    @DeleteMapping("/api/records/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        recordService.delete(id);
        return Result.success("删除成功", null);
    }

    @Operation(summary = "批量删除我的种植记录")
    @OperationLog("批量删除我的种植记录")
    @PostMapping("/api/records/batch-delete")
    public Result<BatchOperationResult> batchDeleteRecords(@RequestBody @Valid BatchIdsRequest req) {
        return Result.success(recordService.batchDeleteRecords(req.getIds()));
    }
}
