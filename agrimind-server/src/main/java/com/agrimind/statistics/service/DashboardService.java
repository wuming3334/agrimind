package com.agrimind.statistics.service;

import com.agrimind.ai.entity.ChatSession;
import com.agrimind.ai.mapper.ChatSessionMapper;
import com.agrimind.common.security.UserContext;
import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.farm.mapper.FarmMapper;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.agrimind.statistics.mapper.StatisticsMapper;
import com.agrimind.statistics.vo.DashboardSummaryVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 仪表盘聚合服务
 *
 * @author AgriMind
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final FarmMapper farmMapper;
    private final CropMapper cropMapper;
    private final PlantingRecordMapper recordMapper;
    private final ChatSessionMapper sessionMapper;
    private final StatisticsMapper statisticsMapper;

    public DashboardSummaryVO summary() {
        Long userId = UserContext.getUserId();
        String farmIdsSubSql = "SELECT id FROM farm WHERE user_id = " + userId + " AND deleted = 0";

        DashboardSummaryVO vo = new DashboardSummaryVO();
        // 农场数
        vo.setFarmCount(farmMapper.selectCount(
                new LambdaQueryWrapper<Farm>().eq(Farm::getUserId, userId)));
        // 作物数(通过 farm 关联 user_id)
        vo.setCropCount(cropMapper.selectCount(
                new LambdaQueryWrapper<Crop>().inSql(Crop::getFarmId, farmIdsSubSql)));
        // 种植记录数
        vo.setRecordCount(recordMapper.selectCount(
                new LambdaQueryWrapper<PlantingRecord>().inSql(PlantingRecord::getFarmId, farmIdsSubSql)));
        // 会话数
        vo.setSessionCount(sessionMapper.selectCount(
                new LambdaQueryWrapper<ChatSession>().eq(ChatSession::getUserId, userId)));
        // 近 6 月产量趋势
        vo.setYieldTrend(statisticsMapper.yieldTrend(userId, 6));
        // 产量 Top 5 作物
        vo.setYieldTop(statisticsMapper.yieldTop(userId, 5));
        // 最近 3 条对话
        List<ChatSession> recent = sessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getUserId, userId)
                        .orderByDesc(ChatSession::getUpdateTime)
                        .last("LIMIT 3"));
        vo.setRecentSessions(recent.stream().map(s -> {
            DashboardSummaryVO.RecentSessionVO r = new DashboardSummaryVO.RecentSessionVO();
            r.setId(s.getId());
            r.setTitle(s.getTitle());
            r.setUpdateTime(s.getUpdateTime());
            return r;
        }).toList());
        return vo;
    }
}
