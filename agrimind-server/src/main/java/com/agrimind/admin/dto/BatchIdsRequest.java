package com.agrimind.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 批量操作请求体(通用): { ids: [...] }
 *
 * @author AgriMind
 */
@Data
public class BatchIdsRequest {

    @NotEmpty(message = "ids 不能为空")
    private List<Long> ids;
}
