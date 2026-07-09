package com.agrimind.farm.service;

import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.common.security.UserContext;
import com.agrimind.farm.dto.FarmDTO;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.farm.mapper.FarmMapper;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 农场服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FarmService {

    private final FarmMapper farmMapper;
    private final CropMapper cropMapper;
    private final PlantingRecordMapper recordMapper;

    /**
     * 列表(当前用户,支持关键词搜索)
     */
    public List<Farm> list(String keyword) {
        Long userId = UserContext.getUserId();
        LambdaQueryWrapper<Farm> qw = new LambdaQueryWrapper<Farm>()
                .eq(Farm::getUserId, userId)
                .orderByDesc(Farm::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(Farm::getName, kw)
                        .or()
                        .like(Farm::getAddress, kw));
        }
        return farmMapper.selectList(qw);
    }

    public Farm get(Long id) {
        Farm farm = farmMapper.selectById(id);
        checkOwner(farm, id);
        return farm;
    }

    @Transactional
    public Farm create(FarmDTO dto) {
        Long userId = UserContext.getUserId();
        // 用户范围内名称唯一
        Long count = farmMapper.selectCount(
                new LambdaQueryWrapper<Farm>()
                        .eq(Farm::getUserId, userId)
                        .eq(Farm::getName, dto.getName()));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "农场名称已存在");
        }
        Farm farm = new Farm();
        farm.setUserId(userId);
        farm.setName(dto.getName());
        farm.setAddress(dto.getAddress());
        farm.setArea(dto.getArea());
        farm.setLongitude(dto.getLongitude());
        farm.setLatitude(dto.getLatitude());
        farm.setDescription(dto.getDescription());
        farm.setImageUrl(dto.getImageUrl());
        farmMapper.insert(farm);
        log.info("[新增农场] id={}, userId={}, name={}", farm.getId(), userId, farm.getName());
        return farm;
    }

    @Transactional
    public Farm update(Long id, FarmDTO dto) {
        Farm farm = get(id);
        // 名称唯一性(排除自身)
        Long count = farmMapper.selectCount(
                new LambdaQueryWrapper<Farm>()
                        .eq(Farm::getUserId, farm.getUserId())
                        .eq(Farm::getName, dto.getName())
                        .ne(Farm::getId, id));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "农场名称已存在");
        }
        farm.setName(dto.getName());
        farm.setAddress(dto.getAddress());
        farm.setArea(dto.getArea());
        farm.setLongitude(dto.getLongitude());
        farm.setLatitude(dto.getLatitude());
        farm.setDescription(dto.getDescription());
        farm.setImageUrl(dto.getImageUrl());
        farmMapper.updateById(farm);
        return farm;
    }

    /**
     * 删除农场(禁止删除: 有作物或种植记录引用时)
     */
    @Transactional
    public void delete(Long id) {
        Farm farm = get(id);
        // 检查作物引用
        Long cropCount = cropMapper.selectCount(
                new LambdaQueryWrapper<Crop>().eq(Crop::getFarmId, id));
        if (cropCount != null && cropCount > 0) {
            throw new BusinessException(ResultCode.FARM_HAS_CROPS);
        }
        // 检查种植记录引用
        Long recordCount = recordMapper.selectCount(
                new LambdaQueryWrapper<PlantingRecord>().eq(PlantingRecord::getFarmId, id));
        if (recordCount != null && recordCount > 0) {
            throw new BusinessException(ResultCode.FARM_HAS_RECORDS);
        }
        farmMapper.deleteById(id);
        log.info("[删除农场] id={}, userId={}", id, farm.getUserId());
    }

    /**
     * 批量删除我的农场
     * <p>
     * 规则:
     * <ul>
     *   <li>非当前用户农场 → 跳过并报告</li>
     *   <li>有作物/记录引用 → 跳过并报告</li>
     *   <li>单条失败不阻塞整体,失败明细返回</li>
     * </ul>
     */
    @Transactional
    public BatchOperationResult batchDeleteFarms(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;
        Long userId = UserContext.getUserId();

        for (Long id : ids) {
            if (id == null) continue;
            Farm f = farmMapper.selectById(id);
            if (f == null) {
                result.addFailure(id, "农场不存在");
                continue;
            }
            if (!f.getUserId().equals(userId)) {
                result.addFailure(id, "无权操作该农场");
                continue;
            }
            // 检查作物引用(与单删一致)
            Long cropCount = cropMapper.selectCount(
                    new LambdaQueryWrapper<Crop>().eq(Crop::getFarmId, id));
            if (cropCount != null && cropCount > 0) {
                result.addFailure(id, "存在关联作物,请先删除作物");
                continue;
            }
            // 检查种植记录引用(与单删一致)
            Long recCount = recordMapper.selectCount(
                    new LambdaQueryWrapper<PlantingRecord>().eq(PlantingRecord::getFarmId, id));
            if (recCount != null && recCount > 0) {
                result.addFailure(id, "存在关联种植记录,请先删除种植记录");
                continue;
            }
            try {
                farmMapper.deleteById(id);
                result.addSuccess();
                log.info("[批量删除我的农场] id={}, userId={}", id, userId);
            } catch (Exception e) {
                log.error("[批量删除我的农场失败] id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }

    /**
     * 校验当前用户对农场的归属权
     */
    public void checkOwner(Farm farm, Long id) {
        if (farm == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "农场不存在: " + id);
        }
        Long current = UserContext.getUserId();
        if (!farm.getUserId().equals(current)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该农场");
        }
    }
}
