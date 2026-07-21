package com.agrimind.farm.service;

import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.farm.dto.CropDTO;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 农作物服务
 *
 * @author AgriMind
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CropService {

    private final CropMapper cropMapper;
    private final PlantingRecordMapper recordMapper;
    private final FarmService farmService;

    /**
     * 列出某农场下所有作物
     */
    public List<Crop> listByFarm(Long farmId) {
        farmService.get(farmId); // 校验归属
        return cropMapper.selectList(
                new LambdaQueryWrapper<Crop>()
                        .eq(Crop::getFarmId, farmId)
                        .orderByDesc(Crop::getCreateTime));
    }

    public Crop get(Long id) {
        Crop crop = cropMapper.selectById(id);
        if (crop == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "作物不存在: " + id);
        }
        // 通过 farm 校验归属
        farmService.get(crop.getFarmId());
        return crop;
    }

    @Transactional
    public Crop create(Long farmId, CropDTO dto) {
        farmService.get(farmId); // 校验归属
        // 农场范围内名称唯一
        Long count = cropMapper.selectCount(
                new LambdaQueryWrapper<Crop>()
                        .eq(Crop::getFarmId, farmId)
                        .eq(Crop::getName, dto.getName()));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该农场下已存在同名作物");
        }
        Crop crop = new Crop();
        crop.setFarmId(farmId);
        crop.setName(dto.getName());
        crop.setCategory(dto.getCategory());
        crop.setGrowthCycleDays(dto.getGrowthCycleDays());
        crop.setDescription(dto.getDescription());
        crop.setImage(dto.getImage());
        cropMapper.insert(crop);
        log.info("[新增作物] id={}, farmId={}, name={}", crop.getId(), farmId, crop.getName());
        return crop;
    }

    @Transactional
    public Crop update(Long id, CropDTO dto) {
        Crop crop = get(id);
        // 名称唯一性(排除自身,农场范围内)
        Long count = cropMapper.selectCount(
                new LambdaQueryWrapper<Crop>()
                        .eq(Crop::getFarmId, crop.getFarmId())
                        .eq(Crop::getName, dto.getName())
                        .ne(Crop::getId, id));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该农场下已存在同名作物");
        }
        crop.setName(dto.getName());
        crop.setCategory(dto.getCategory());
        crop.setGrowthCycleDays(dto.getGrowthCycleDays());
        crop.setDescription(dto.getDescription());
        if (dto.getImage() != null) crop.setImage(dto.getImage());
        cropMapper.updateById(crop);
        return crop;
    }

    /**
     * 删除作物(禁止删除: 有种植记录引用时)
     */
    @Transactional
    public void delete(Long id) {
        Crop crop = get(id);
        Long count = recordMapper.selectCount(
                new LambdaQueryWrapper<PlantingRecord>().eq(PlantingRecord::getCropId, id));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CROP_HAS_RECORDS);
        }
        cropMapper.deleteById(id);
        log.info("[删除作物] id={}, farmId={}", id, crop.getFarmId());
    }
}
