package com.agrimind.log.service;

import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.UserContext;
import com.agrimind.log.dto.LogImportResult;
import com.agrimind.log.dto.LogQuery;
import com.agrimind.log.entity.OperationLog;
import com.agrimind.log.entity.OperationLogArchive;
import com.agrimind.log.excel.LogExcelHandler;
import com.agrimind.log.mapper.OperationLogArchiveMapper;
import com.agrimind.log.mapper.OperationLogMapper;
import com.agrimind.log.vo.OperationLogVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 操作日志业务
 *
 * @author AgriMind
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogMapper mapper;
    private final OperationLogArchiveMapper archiveMapper;

    /** 分页查询 */
    public Page<OperationLogVO> page(LogQuery q) {
        Page<OperationLog> p = new Page<>(q.getPageNum(), q.getPageSize());
        Page<OperationLog> page = mapper.selectPage(p, buildQuery(q));
        List<OperationLogVO> records = page.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        Page<OperationLogVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    /** 枚举所有 module 名(去重) */
    public List<String> listModules() {
        return mapper.selectList(
                new LambdaQueryWrapper<OperationLog>()
                        .select(OperationLog::getModule)
                        .groupBy(OperationLog::getModule)
                        .orderByAsc(OperationLog::getModule)
        ).stream().map(OperationLog::getModule).distinct().collect(Collectors.toList());
    }

    private OperationLogVO toVO(OperationLog o) {
        OperationLogVO v = new OperationLogVO();
        v.setId(o.getId());
        v.setUserId(o.getUserId());
        v.setUsername(o.getUsername());
        v.setRole(o.getRole());
        v.setModule(o.getModule());
        v.setAction(o.getAction());
        v.setMethod(o.getMethod());
        v.setUrl(o.getUrl());
        v.setStatus(o.getStatus());
        v.setErrorMsg(o.getErrorMsg());
        v.setIp(o.getIp());
        v.setDuration(o.getDuration());
        v.setCreateTime(o.getCreateTime());
        return v;
    }

    /** 构造日志查询 wrapper(分页/导出共用) */
    private LambdaQueryWrapper<OperationLog> buildQuery(LogQuery q) {
        LambdaQueryWrapper<OperationLog> w = new LambdaQueryWrapper<>();
        if (q.getModule() != null && !q.getModule().isBlank()) w.like(OperationLog::getModule, q.getModule());
        if (q.getUsername() != null && !q.getUsername().isBlank()) w.like(OperationLog::getUsername, q.getUsername());
        if (q.getStatus() != null) w.eq(OperationLog::getStatus, q.getStatus());
        if (q.getStartTime() != null) w.ge(OperationLog::getCreateTime, q.getStartTime());
        if (q.getEndTime() != null) w.le(OperationLog::getCreateTime, q.getEndTime());
        w.orderByDesc(OperationLog::getCreateTime);
        return w;
    }

    // ============================================
    // 批量归档删除
    // ============================================

    /** 单次最多归档 500 条 */
    private static final int BATCH_DELETE_LIMIT = 500;

    /**
     * 批量归档后删除日志
     * <p>
     * 事务内:1) 写入归档表  2) 删除主表
     */
    @Transactional
    public BatchOperationResult batchDeleteAndArchive(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;
        if (ids.size() > BATCH_DELETE_LIMIT) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "单次最多操作 " + BATCH_DELETE_LIMIT + " 条");
        }
        Long operatorId = UserContext.getUserId();
        String operatorName = UserContext.getUsername();
        LocalDateTime now = LocalDateTime.now();

        for (Long id : ids) {
            if (id == null) continue;
            OperationLog log = mapper.selectById(id);
            if (log == null) {
                result.addFailure(id, "日志不存在");
                continue;
            }
            try {
                OperationLogArchive archive = new OperationLogArchive();
                archive.setId(log.getId());
                archive.setUserId(log.getUserId());
                archive.setUsername(log.getUsername());
                archive.setRole(log.getRole());
                archive.setModule(log.getModule());
                archive.setAction(log.getAction());
                archive.setMethod(log.getMethod());
                archive.setUrl(log.getUrl());
                archive.setStatus(log.getStatus());
                archive.setErrorMsg(log.getErrorMsg());
                archive.setIp(log.getIp());
                archive.setDuration(log.getDuration());
                archive.setCreateTime(log.getCreateTime());
                archive.setArchivedAt(now);
                archive.setArchivedBy(operatorId);
                archive.setArchivedByName(operatorName);
                archiveMapper.insert(archive);
                mapper.deleteById(id);
                result.addSuccess();
            } catch (Exception e) {
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }

    // ============================================
    // Excel 导出
    // ============================================

    /**
     * 导出 Excel(流式写入 HTTP 响应)
     */
    public void exportExcel(LogQuery q, HttpServletResponse response) throws IOException {
        LambdaQueryWrapper<OperationLog> w = buildQuery(q);
        // 导出无分页上限,最多导 50000 防 OOM
        w.last("LIMIT 50000");
        List<OperationLog> list = mapper.selectList(w);
        LogExcelHandler.export(list, response);
    }

    // ============================================
    // Excel 导入(UPSERT)
    // ============================================

    /** 导入限制 */
    private static final long IMPORT_MAX_SIZE = 5 * 1024 * 1024L; // 5MB
    private static final int IMPORT_MAX_ROWS = 2000;

    /**
     * 导入 Excel,基于主键 UPSERT
     */
    @Transactional
    public LogImportResult importExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件为空");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx")) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED, "仅支持 .xlsx 文件");
        }
        if (file.getSize() > IMPORT_MAX_SIZE) {
            throw new BusinessException(ResultCode.FILE_TOO_LARGE, "文件大小不能超过 5MB");
        }

        LogImportResult result = new LogImportResult();
        List<OperationLog> logs = LogExcelHandler.parseForImport(file, result);

        if (logs.size() > IMPORT_MAX_ROWS) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "行数不能超过 " + IMPORT_MAX_ROWS);
        }

        for (OperationLog log : logs) {
            try {
                if (log.getId() == null) {
                    mapper.insert(log);
                    result.setInserted(result.getInserted() + 1);
                } else {
                    OperationLog exist = mapper.selectById(log.getId());
                    if (exist == null) {
                        mapper.insert(log);
                        result.setInserted(result.getInserted() + 1);
                    } else {
                        // 更新所有字段
                        mapper.updateById(log);
                        result.setUpdated(result.getUpdated() + 1);
                    }
                }
            } catch (Exception e) {
                result.getFailed().add(new LogImportResult.FailedRow(null,
                        "ID=" + log.getId() + ": " + e.getMessage()));
            }
        }
        return result;
    }
}
