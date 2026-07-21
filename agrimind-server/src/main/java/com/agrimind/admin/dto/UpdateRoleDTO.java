package com.agrimind.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 修改角色请求
 *
 * @author AgriMind
 */
@Data
public class UpdateRoleDTO {

    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "^(user|admin|super_admin)$", message = "角色只能是 user / admin / super_admin")
    private String role;
}
