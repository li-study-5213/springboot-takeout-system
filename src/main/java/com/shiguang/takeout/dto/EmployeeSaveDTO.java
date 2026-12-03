package com.shiguang.takeout.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 新增员工账号参数
 *
 * 为什么不用 Employee 实体接参？
 *   Employee 里有 id、status、role 等字段。用实体接参，前端可以传 role=ADMIN
 *   把自己提升为超级管理员，或传 id 篡改已有账号。DTO 只暴露该暴露的字段，
 *   从源头堵死越权。
 */
@Data
public class EmployeeSaveDTO {

    @NotBlank(message = "请输入登录账号")
    private String username;

    /** 不填则使用默认密码 123456 */
    private String password;

    @NotBlank(message = "请输入姓名")
    private String name;

    private String phone;

    /** 不填默认 EMPLOYEE；只允许 EMPLOYEE，ADMIN 由初始化脚本产生 */
    private String role;
}