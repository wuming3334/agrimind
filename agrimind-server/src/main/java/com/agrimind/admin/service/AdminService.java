package com.agrimind.admin.service;

import cn.hutool.crypto.digest.BCrypt;
import com.agrimind.admin.dto.FarmQuery;
import com.agrimind.admin.dto.RecordQuery;
import com.agrimind.admin.dto.UpdateRoleDTO;
import com.agrimind.admin.dto.UserQuery;
import com.agrimind.auth.dto.UserVO;
import com.agrimind.auth.entity.User;
import com.agrimind.auth.mapper.UserMapper;
import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.farm.mapper.FarmMapper;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理员服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final FarmMapper farmMapper;
    private final PlantingRecordMapper recordMapper;
    private final CropMapper cropMapper;

    /**
     * 用户分页条件查询(管理后台)
     *
     * @param q 查询条件
     * @return 分页结果
     */
    public Page<UserVO> listUsers(UserQuery q) {
        Page<User> page = new Page<>(
                q.getPageNum() == null ? 1L : q.getPageNum(),
                q.getPageSize() == null ? 20L : q.getPageSize());
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();

        // 关键字:模糊匹配 username/nickname,纯数字按 id 精确匹配
        if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
            String kw = q.getKeyword().trim();
            if (kw.matches("\\d+")) {
                w.eq(User::getId, Long.parseLong(kw));
            } else {
                w.and(w2 -> w2.like(User::getUsername, kw)
                        .or().like(User::getNickname, kw));
            }
        }
        // 角色精确
        if (q.getRole() != null && !q.getRole().isBlank()) {
            w.eq(User::getRole, q.getRole().trim());
        }
        // 创建时间范围
        if (q.getStartTime() != null) w.ge(User::getCreateTime, q.getStartTime());
        if (q.getEndTime() != null) w.le(User::getCreateTime, q.getEndTime());

        w.orderByDesc(User::getCreateTime);
        Page<User> userPage = userMapper.selectPage(page, w);
        // 转换为 UserVO
        Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream()
                .map(u -> new UserVO(u.getId(), u.getUsername(), u.getNickname(),
                        u.getPhone(), u.getAvatar(), u.getRole(), u.getCreateTime()))
                .toList());
        return voPage;
    }

    /**
     * 农场分页条件查询(管理后台)
     *
     * @param q 查询条件
     * @return 分页结果
     */
    public Page<Farm> listAllFarms(FarmQuery q) {
        Page<Farm> page = new Page<>(
                q.getPageNum() == null ? 1L : q.getPageNum(),
                q.getPageSize() == null ? 20L : q.getPageSize());
        LambdaQueryWrapper<Farm> w = new LambdaQueryWrapper<>();

        // 关键字:模糊匹配 name 或 address
        if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
            String kw = q.getKeyword().trim();
            w.and(w2 -> w2.like(Farm::getName, kw)
                    .or().like(Farm::getAddress, kw));
        }
        // 所属用户精确
        if (q.getUserId() != null) {
            w.eq(Farm::getUserId, q.getUserId());
        }
        // 面积范围
        if (q.getMinArea() != null) w.ge(Farm::getArea, q.getMinArea());
        if (q.getMaxArea() != null) w.le(Farm::getArea, q.getMaxArea());
        // 创建时间范围
        if (q.getStartTime() != null) w.ge(Farm::getCreateTime, q.getStartTime());
        if (q.getEndTime() != null) w.le(Farm::getCreateTime, q.getEndTime());

        w.orderByDesc(Farm::getCreateTime);
        return farmMapper.selectPage(page, w);
    }

    /**
     * 种植记录分页条件查询(管理后台)
     *
     * @param q 查询条件
     * @return 分页结果
     */
    public Page<PlantingRecord> listAllRecords(RecordQuery q) {
        Page<PlantingRecord> page = new Page<>(
                q.getPageNum() == null ? 1L : q.getPageNum(),
                q.getPageSize() == null ? 20L : q.getPageSize());
        LambdaQueryWrapper<PlantingRecord> w = new LambdaQueryWrapper<>();

        // 关键字:模糊匹配 notes
        if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
            w.like(PlantingRecord::getNotes, q.getKeyword().trim());
        }
        // 农场/作物精确
        if (q.getFarmId() != null) w.eq(PlantingRecord::getFarmId, q.getFarmId());
        if (q.getCropId() != null) w.eq(PlantingRecord::getCropId, q.getCropId());
        // 种植面积范围
        if (q.getMinPlantingArea() != null) w.ge(PlantingRecord::getPlantingArea, q.getMinPlantingArea());
        if (q.getMaxPlantingArea() != null) w.le(PlantingRecord::getPlantingArea, q.getMaxPlantingArea());
        // 种植日期范围
        if (q.getStartDate() != null) w.ge(PlantingRecord::getPlantingDate, q.getStartDate());
        if (q.getEndDate() != null) w.le(PlantingRecord::getPlantingDate, q.getEndDate());
        // 采收状态
        if (Boolean.TRUE.equals(q.getHarvested())) {
            w.isNotNull(PlantingRecord::getActualYield);
        } else if (Boolean.FALSE.equals(q.getHarvested())) {
            w.isNull(PlantingRecord::getActualYield);
        }

        w.orderByDesc(PlantingRecord::getCreateTime);
        return recordMapper.selectPage(page, w);
    }

    /** 修改用户角色 */
    @Transactional
    public void updateRole(Long userId, String role) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        // 不允许把最后一个 super_admin 降级
        if ("super_admin".equals(user.getRole()) && "user".equals(role)) {
            Long adminCount = userMapper.selectCount(
                    new LambdaQueryWrapper<User>().eq(User::getRole, "super_admin"));
            if (adminCount <= 1) {
                throw new BusinessException(ResultCode.FORBIDDEN, "系统至少保留一个超级管理员");
            }
        }
        user.setRole(role);
        userMapper.updateById(user);
        log.info("[Admin] 修改用户角色: userId={}, role={}", userId, role);
    }

    /** 删除用户(逻辑删除) */
    @Transactional
    public void deleteUser(Long userId, Long operatorId) {
        if (userId.equals(operatorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能删除自己");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        if ("super_admin".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能删除超级管理员");
        }
        userMapper.deleteById(userId);
        log.info("[Admin] 删除用户: userId={}, operator={}", userId, operatorId);
    }

    /**
     * 重置用户密码为默认密码 123456
     * <p>
     * 出于安全考虑, 不允许重置超级管理员(包括自己)的密码
     */
    @Transactional
    public void resetPassword(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXISTS);
        }
        if ("super_admin".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能重置超级管理员密码");
        }
        user.setPassword(BCrypt.hashpw(DEFAULT_PASSWORD));
        userMapper.updateById(user);
        log.info("[Admin] 重置用户密码为默认值: userId={}, username={}", userId, user.getUsername());
    }

    /** 默认重置密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    // ============================================
    // 批量操作
    // ============================================

    /**
     * 批量删除用户(超管)
     * <p>
     * 规则:
     * <ul>
     *   <li>剔除当前操作者</li>
     *   <li>剔除所有 super_admin(系统至少保留一个超管)</li>
     *   <li>用户不存在的跳过并报告</li>
     * </ul>
     */
    @Transactional
    public BatchOperationResult batchDeleteUsers(List<Long> ids, Long operatorId) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;

        for (Long id : ids) {
            if (id == null) continue;
            if (id.equals(operatorId)) {
                result.addFailure(id, "不能删除自己");
                continue;
            }
            User u = userMapper.selectById(id);
            if (u == null) {
                result.addFailure(id, "用户不存在");
                continue;
            }
            if ("super_admin".equals(u.getRole())) {
                result.addFailure(id, "不能删除超级管理员");
                continue;
            }
            try {
                userMapper.deleteById(id);
                result.addSuccess();
                log.info("[Admin] 批量删除用户: id={}, operator={}", id, operatorId);
            } catch (Exception e) {
                log.error("[Admin] 批量删除用户失败: id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }

    /**
     * 批量删除农场
     * <p>
     * 单条失败不阻塞整体,失败明细返回。
     * 有作物/记录的农场会被跳过并报告。
     */
    @Transactional
    public BatchOperationResult batchDeleteFarms(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;

        for (Long id : ids) {
            if (id == null) continue;
            Farm f = farmMapper.selectById(id);
            if (f == null) {
                result.addFailure(id, "农场不存在");
                continue;
            }
            // 检查作物引用
            Long cropCount = cropMapper.selectCount(
                    new LambdaQueryWrapper<Crop>().eq(Crop::getFarmId, id));
            if (cropCount != null && cropCount > 0) {
                result.addFailure(id, "存在关联作物,请先删除作物");
                continue;
            }
            // 检查记录引用
            Long recCount = recordMapper.selectCount(
                    new LambdaQueryWrapper<PlantingRecord>().eq(PlantingRecord::getFarmId, id));
            if (recCount != null && recCount > 0) {
                result.addFailure(id, "存在关联种植记录,请先删除种植记录");
                continue;
            }
            try {
                farmMapper.deleteById(id);
                result.addSuccess();
                log.info("[Admin] 批量删除农场: id={}", id);
            } catch (Exception e) {
                log.error("[Admin] 批量删除农场失败: id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }

    /**
     * 批量删除种植记录
     */
    @Transactional
    public BatchOperationResult batchDeleteRecords(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;

        for (Long id : ids) {
            if (id == null) continue;
            PlantingRecord r = recordMapper.selectById(id);
            if (r == null) {
                result.addFailure(id, "种植记录不存在");
                continue;
            }
            try {
                recordMapper.deleteById(id);
                result.addSuccess();
                log.info("[Admin] 批量删除种植记录: id={}", id);
            } catch (Exception e) {
                log.error("[Admin] 批量删除种植记录失败: id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }
}
