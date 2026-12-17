package com.shiguang.takeout.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果
 *
 * 约定三个状态码，全项目通用：
 *   code = 1    成功
 *   code = 0    业务失败（参数错、密码错、账号禁用……），msg 里放给用户看的原因
 *   code = 401  未登录 / 登录已失效，前端据此跳回登录页
 *
 * 为什么要统一？前端只需要判断 code，不用为每个接口写一套错误处理。
 */
@Data
public class Result<T> implements Serializable {

    private Integer code;
    private String msg;
    private T data;

    public static <T> Result<T> success() {
        Result<T> r = new Result<>();
        r.code = 1;
        r.msg = "操作成功";
        return r;
    }

    public static <T> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.code = 1;
        r.msg = "操作成功";
        r.data = data;
        return r;
    }

    public static <T> Result<T> success(String msg, T data) {
        Result<T> r = new Result<>();
        r.code = 1;
        r.msg = msg;
        r.data = data;
        return r;
    }

    /**
     * 指定状态码的成功响应（用于自定义成功码，如 200）
     */
    public static <T> Result<T> success(Integer code, String msg, T data) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        r.data = data;
        return r;
    }

    public static <T> Result<T> error(String msg) {
        Result<T> r = new Result<>();
        r.code = 0;
        r.msg = msg;
        return r;
    }

    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }


}
