package com.shiguang.takeout.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户端用户（对应 user 表）
 *
 * 和 Employee 最大的不同：
 *   没有 password 字段。用户端走「手机号 + 验证码」登录，
 *   不需要密码，也就没有密码泄露的风险。
 *
 * 手机号上有唯一索引 uk_user_phone —— 这是并发注册的最后一道闸。
 */
@Data
public class User implements Serializable {

    private Long id;

    /** 手机号，唯一索引 */
    private String phone;

    /** 昵称，注册时自动生成「食光用户 + 手机后四位」 */
    private String name;

    private String avatar;

    private LocalDateTime createTime;
}
