package com.agrimind.admin.controller;

import com.agrimind.admin.dto.BatchIdsRequest;
import com.agrimind.admin.dto.FarmQuery;
import com.agrimind.admin.dto.RecordQuery;
import com.agrimind.admin.dto.UpdateRoleDTO;
import com.agrimind.admin.dto.UserQuery;
import com.agrimind.admin.service.AdminService;
import com.agrimind.auth.dto.UserVO;
import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.Result;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.UserContext;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.log.aspect.OperationLog;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理后台接口
 * <p>
 * 列表查询、重置密码、批量删除农场/记录:admin 及以上
 * 修改角色、删除用户、批量删除用户:仅 super_admin
 *
 * @author AgriMind
 */
@Tag(name = "admin", description = "管理后台")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @Operation(summary = "用户分页条件查询(管理员)")
    @GetMapping("/users")
    public Result<Page<UserVO>> listUsers(UserQuery q) {
        requireAdmin();
        return Result.success(adminService.listUsers(q));
    }

    @Operation(summary = "农场分页条件查询(管理员)")
    @GetMapping("/farms")
    public Result<Page<Farm>> listAllFarms(FarmQuery q) {
        requireAdmin();
        return Result.success(adminService.listAllFarms(q));
    }

    @Operation(summary = "种植记录分页条件查询(管理员)")
    @GetMapping("/records")
    public Result<Page<PlantingRecord>> listAllRecords(RecordQuery q) {
        requireAdmin();
        return Result.success(adminService.listAllRecords(q));
    }

    @Operation(summary = "修改用户角色(超管)")
    @OperationLog("修改用户角色")
    @PutMapping("/users/{id}/role")
    public Result<Void> updateRole(@PathVariable Long id, @RequestBody UpdateRoleDTO dto) {
        requireSuperAdmin();
        adminService.updateRole(id, dto.getRole());
        return Result.success();
    }

    @Operation(summary = "删除用户(超管)")
    @OperationLog("删除用户")
    @DeleteMapping("/users/{id}")
    public Result<Void> deleteUser(@PathVariable Long id) {
        requireSuperAdmin();
        adminService.deleteUser(id, UserContext.getUserId());
        return Result.success();
    }

    @Operation(summary = "重置用户密码(管理员,不可重置超管)")
    @OperationLog("重置用户密码")
    @PutMapping("/users/{id}/password/reset")
    public Result<Void> resetPassword(@PathVariable Long id) {
        requireAdmin();
        adminService.resetPassword(id);
        return Result.success();
    }

    // ============================================
    // 批量操作
    // ============================================

    @Operation(summary = "批量删除用户(超管)")
    @OperationLog("批量删除用户")
    @PostMapping("/users/batch-delete")
    public Result<BatchOperationResult> batchDeleteUsers(@RequestBody @Valid BatchIdsRequest req) {
        requireSuperAdmin();
        return Result.success(adminService.batchDeleteUsers(req.getIds(), UserContext.getUserId()));
    }

    @Operation(summary = "批量删除农场(管理员)")
    @OperationLog("批量删除农场")
    @PostMapping("/farms/batch-delete")
    public Result<BatchOperationResult> batchDeleteFarms(@RequestBody @Valid BatchIdsRequest req) {
        requireAdmin();
        return Result.success(adminService.batchDeleteFarms(req.getIds()));
    }

    @Operation(summary = "批量删除种植记录(管理员)")
    @OperationLog("批量删除种植记录")
    @PostMapping("/records/batch-delete")
    public Result<BatchOperationResult> batchDeleteRecords(@RequestBody @Valid BatchIdsRequest req) {
        requireAdmin();
        return Result.success(adminService.batchDeleteRecords(req.getIds()));
    }

    /** 权限校验: 至少是 admin(运营 + 超管) */
    private void requireAdmin() {
        if (!UserContext.isAtLeastAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "需要管理员权限");
        }
    }

    /** 权限校验: 必须是 super_admin */
    private void requireSuperAdmin() {
        if (!UserContext.isSuperAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "需要超级管理员权限");
        }
    }
}
