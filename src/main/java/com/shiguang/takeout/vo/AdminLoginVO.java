package com.shiguang.takeout.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理端登录返回（VO = View Object，只负责返回给前端的数据）
 *
 * 注意这里没有 password 字段 —— 密码哈希也绝不能返回给前端。
 * 这是 VO 和 Entity 分开的第二个理由（第一个是防止前端篡改字段）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminLoginVO {

    /** JWT 令牌，前端存进 localStorage，之后每个请求带上 */
    private String token;

    private Long id;

    private String username;

    private String name;

    /** 前端据此决定显示哪些菜单 */
    private String role;
}
