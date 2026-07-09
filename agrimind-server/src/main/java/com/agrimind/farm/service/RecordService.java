package com.agrimind.farm.service;

import java.util.List;

import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.farm.dto.RecordDTO;
import com.agrimind.farm.dto.RecordQueryDTO;
import com.agrimind.farm.dto.RecordVO;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.common.security.UserContext;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 种植记录服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordService {

    private final PlantingRecordMapper recordMapper;
    private final CropMapper cropMapper;
    private final FarmService farmService;

    /**
     * 分页查询某农场的种植记录
     */
    public IPage<RecordVO> pageByFarm(Long farmId, RecordQueryDTO query) {
        farmService.get(farmId); // 校验归属
        Page<RecordVO> page = new Page<>(query.getPage(), query.getSize());
        return recordMapper.selectPageWithCrop(page, UserContext.getUserId(), farmId, query.getCropId(),
                query.getKeyword(), query.getStartDate(), query.getEndDate(), query.getStatus());
    }

    /**
     * 全局分页查询(当前用户的所有农场记录, 可按 farmId 筛选)
     * 对应 GET /api/records
     * SQL 已通过 JOIN farm 强制按 user_id 过滤, 防止越权
     */
    public IPage<RecordVO> pageGlobal(RecordQueryDTO query) {
        if (query.getFarmId() != null) {
            farmService.get(query.getFarmId()); // 校验归属
        }
        Page<RecordVO> page = new Page<>(query.getPage(), query.getSize());
        return recordMapper.selectPageWithCrop(page, UserContext.getUserId(), query.getFarmId(), query.getCropId(),
                query.getKeyword(), query.getStartDate(), query.getEndDate(), query.getStatus());
    }

    public RecordVO get(Long id) {
        PlantingRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "种植记录不存在: " + id);
        }
        // 通过 farm 校验归属
        Farm farm = farmService.get(record.getFarmId());
        RecordVO vo = toVO(record);
        vo.setFarmName(farm.getName());
        return vo;
    }

    @Transactional
    public PlantingRecord create(Long farmId, RecordDTO dto) {
        farmService.get(farmId);
        // 校验作物归属
        Crop crop = cropMapper.selectById(dto.getCropId());
        if (crop == null || !crop.getFarmId().equals(farmId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "作物不属于该农场");
        }
        PlantingRecord record = new PlantingRecord();
        record.setFarmId(farmId);
        record.setCropId(dto.getCropId());
        record.setPlantingDate(dto.getPlantingDate());
        record.setPlantingArea(dto.getPlantingArea());
        record.setExpectedYield(dto.getExpectedYield());
        record.setActualYield(dto.getActualYield());
        record.setImages(dto.getImages());
        record.setNotes(dto.getNotes());
        recordMapper.insert(record);
        log.info("[新增种植记录] id={}, farmId={}, cropId={}", record.getId(), farmId, dto.getCropId());
        return record;
    }

    @Transactional
    public PlantingRecord update(Long id, RecordDTO dto) {
        PlantingRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "种植记录不存在: " + id);
        }
        farmService.get(record.getFarmId());
        // 校验作物归属
        Crop crop = cropMapper.selectById(dto.getCropId());
        if (crop == null || !crop.getFarmId().equals(record.getFarmId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "作物不属于该农场");
        }
        record.setCropId(dto.getCropId());
        record.setPlantingDate(dto.getPlantingDate());
        record.setPlantingArea(dto.getPlantingArea());
        record.setExpectedYield(dto.getExpectedYield());
        record.setActualYield(dto.getActualYield());
        if (dto.getImages() != null) record.setImages(dto.getImages());
        if (dto.getNotes() != null) record.setNotes(dto.getNotes());
        recordMapper.updateById(record);
        return record;
    }

    @Transactional
    public void delete(Long id) {
        PlantingRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "种植记录不存在: " + id);
        }
        farmService.get(record.getFarmId());
        recordMapper.deleteById(id);
        log.info("[删除种植记录] id={}", id);
    }

    /**
     * 批量删除我的种植记录
     * <p>
     * 规则:
     * <ul>
     *   <li>非当前用户农场下的记录 → 跳过并报告</li>
     *   <li>单条失败不阻塞整体,失败明细返回</li>
     * </ul>
     * <p>
     * farmService.get() 内部已做归属校验,BusinessException 被 try-catch 吞掉,不会逃逸方法体
     */
    @Transactional
    public BatchOperationResult batchDeleteRecords(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;
        Long userId = UserContext.getUserId();

        for (Long id : ids) {
            if (id == null) continue;
            PlantingRecord r = recordMapper.selectById(id);
            if (r == null) {
                result.addFailure(id, "种植记录不存在");
                continue;
            }
            try {
                farmService.get(r.getFarmId()); // 归属校验: 越权时抛 FORBIDDEN
                recordMapper.deleteById(id);
                result.addSuccess();
                log.info("[批量删除我的种植记录] id={}, userId={}", id, userId);
            } catch (BusinessException be) {
                result.addFailure(id, be.getMessage());
            } catch (Exception e) {
                log.error("[批量删除我的种植记录失败] id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }

    private RecordVO toVO(PlantingRecord r) {
        RecordVO vo = new RecordVO();
        vo.setId(r.getId());
        vo.setFarmId(r.getFarmId());
        vo.setCropId(r.getCropId());
        // 查询作物名
        Crop crop = cropMapper.selectById(r.getCropId());
        vo.setCropName(crop != null ? crop.getName() : null);
        vo.setPlantingDate(r.getPlantingDate());
        vo.setPlantingArea(r.getPlantingArea());
        vo.setExpectedYield(r.getExpectedYield());
        vo.setActualYield(r.getActualYield());
        vo.setImages(r.getImages());
        vo.setNotes(r.getNotes());
        vo.setCreateTime(r.getCreateTime());
        return vo;
    }
}
