package com.shiguang.takeout.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 用户端登录参数（手机号 + 验证码）
 *
 * 手机号用正则做格式校验：^1[3-9]\d{9}$
 *   1        —— 以 1 开头
 *   [3-9]    —— 第二位是 3~9
 *   \d{9}    —— 后面正好 9 位数字
 *
 * 前端也会校验一次，但服务端必须独立校验：
 * 前端校验可以被绕过（Postman 直接发请求），服务端校验才是真正的门。
 */
@Data
public class UserLoginDTO {

    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "请输入验证码")
    private String code;
}
