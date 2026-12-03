package com.shiguang.takeout.mapper;

import com.shiguang.takeout.entity.User;
import org.apache.ibatis.annotations.Param;

/**
 * 用户数据访问
 */
public interface UserMapper {

    /**
     * 按手机号查用户 —— 这是「注册即登录」的关键一步。
     * 返回 null 说明是新用户，接着走 insert；返回对象说明是老用户，直接签发令牌。
     */
    User getByPhone(@Param("phone") String phone);

    /** 按 id 查（拦截器解析出 id 后，取当前登录人信息） */
    User getById(@Param("id") Long id);

    /** 插入新用户。useGeneratedKeys 会把自增主键回填到对象的 id 上 */
    int insert(User user);
}
