package com.agrimind.farm.controller;

import com.agrimind.common.result.Result;
import com.agrimind.farm.dto.ReminderVO;
import com.agrimind.farm.service.ReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 农事提醒接口
 */
@Tag(name = "reminder", description = "农事提醒")
@RestController
@RequestMapping("/api/farm/reminders")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @Operation(summary = "当前用户所有在种作物的阶段与建议")
    @GetMapping
    public Result<List<ReminderVO>> list() {
        return Result.success(reminderService.listForCurrentUser());
    }
}
