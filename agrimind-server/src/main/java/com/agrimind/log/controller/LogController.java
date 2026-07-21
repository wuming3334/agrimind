package com.agrimind.log.controller;

import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.Result;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.UserContext;
import com.agrimind.log.aspect.OperationLog;
import com.agrimind.log.dto.LogImportResult;
import com.agrimind.log.dto.LogQuery;
import com.agrimind.log.service.OperationLogService;
import com.agrimind.log.vo.OperationLogVO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 操作日志管理接口
 * <p>
 * 列表/导出:admin 及以上
 * 批量删除/导入:仅 super_admin
 *
 * @author AgriMind
 */
@Tag(name = "log", description = "操作日志")
@RestController
@RequestMapping("/api/admin/logs")
@RequiredArgsConstructor
public class LogController {

    private final OperationLogService operationLogService;

    @Operation(summary = "分页查询操作日志")
    @GetMapping
    public Result<Page<OperationLogVO>> list(LogQuery query) {
        requireAdmin();
        return Result.success(operationLogService.page(query));
    }

    @Operation(summary = "枚举日志模块列表")
    @GetMapping("/modules")
    public Result<List<String>> listModules() {
        requireAdmin();
        return Result.success(operationLogService.listModules());
    }

    @Operation(summary = "导出日志为 Excel(管理员)")
    @GetMapping("/export")
    public void export(LogQuery query, HttpServletResponse response) throws IOException {
        requireAdmin();
        operationLogService.exportExcel(query, response);
    }

    @Operation(summary = "批量归档删除日志(超管)")
    @OperationLog("批量归档删除日志")
    @PostMapping("/batch-delete")
    public Result<BatchOperationResult> batchDelete(@RequestBody List<Long> ids) {
        requireSuperAdmin();
        return Result.success(operationLogService.batchDeleteAndArchive(ids));
    }

    @Operation(summary = "导入 Excel 恢复日志(超管,UPSERT)")
    @OperationLog("导入日志 Excel")
    @PostMapping("/import")
    public Result<LogImportResult> importExcel(@RequestParam("file") MultipartFile file) {
        requireSuperAdmin();
        return Result.success(operationLogService.importExcel(file));
    }

    /** 至少是 admin(运营 + 超管) */
    private void requireAdmin() {
        if (!UserContext.isAtLeastAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "需要管理员权限");
        }
    }

    /** 必须是 super_admin */
    private void requireSuperAdmin() {
        if (!UserContext.isSuperAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "需要超级管理员权限");
        }
    }
}
