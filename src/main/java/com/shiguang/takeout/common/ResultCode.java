package com.shiguang.takeout.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务状态码枚举
 *
 * 集中管理登录接口的状态码与提示信息，避免魔法数字散落在代码各处。
 * 按教学 PPT 约定：
 *   200   账号密码正确，登录成功
 *   400   用户名为空
 *   4001  密码错误
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "登录成功"),
    USERNAME_EMPTY(400, "用户名为空"),
    PASSWORD_ERROR(4001, "密码错误");

    private final Integer code;
    private final String msg;
}