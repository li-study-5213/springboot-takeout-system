package com.shiguang.takeout.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 修改密码参数
 *
 * 为什么改密码要输原密码？
 *   防止「令牌被盗用后，攻击者直接改掉密码把号占为己有」。
 *   有了原密码这道关，攻击者拿到令牌也没法改密。
 */
@Data
public class PasswordDTO {

    @NotBlank(message = "请输入原密码")
    private String oldPassword;

    @NotBlank(message = "请输入新密码")
    private String newPassword;
}
