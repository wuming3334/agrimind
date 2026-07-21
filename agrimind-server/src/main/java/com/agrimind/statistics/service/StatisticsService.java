package com.agrimind.statistics.service;

import com.agrimind.common.security.UserContext;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.mapper.FarmMapper;
import com.agrimind.common.exception.BusinessException;
import com.agrimind.common.result.ResultCode;
import com.agrimind.statistics.mapper.StatisticsMapper;
import com.agrimind.statistics.vo.AreaStatVO;
import com.agrimind.statistics.vo.YieldStatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 统计服务
 *
 * @author AgriMind
 */
@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final StatisticsMapper statisticsMapper;
    private final FarmMapper farmMapper;

    /**
     * 产量统计
     *
     * @param farmId 可空, 不指定则统计当前用户所有农场
     */
    public List<YieldStatVO> yield(Long farmId) {
        Long userId = UserContext.getUserId();
        checkFarmIfProvided(farmId);
        return statisticsMapper.yieldByCrop(userId, farmId);
    }

    /**
     * 面积统计
     */
    public List<AreaStatVO> area(Long farmId) {
        Long userId = UserContext.getUserId();
        checkFarmIfProvided(farmId);
        return statisticsMapper.areaByCrop(userId, farmId);
    }

    /**
     * 若指定 farmId, 校验归属
     */
    private void checkFarmIfProvided(Long farmId) {
        if (farmId == null) return;
        Farm farm = farmMapper.selectById(farmId);
        if (farm == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "农场不存在: " + farmId);
        }
        if (!farm.getUserId().equals(UserContext.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该农场");
        }
    }
}
