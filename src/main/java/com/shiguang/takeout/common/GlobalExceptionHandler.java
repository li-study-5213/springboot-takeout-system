package com.shiguang.takeout.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理
 *
 * 三种异常在这里被「翻译」成统一的 Result：
 *   1. BusinessException        —— 业务规则不满足（验证码错、密码错、账号禁用）
 *   2. 参数校验异常              —— @Valid 不通过（手机号格式不对、字段为空）
 *   3. DuplicateKeyException    —— 数据库唯一索引冲突（并发注册同一手机号）
 *
 * 注意第 3 条：这就是「数据库兜底」真正生效的地方。
 * 应用层查重没拦住，最终由唯一索引拦住，这里把异常转成一句人话。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：直接把消息返回给前端 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getMessage());
    }

    /** 参数校验失败：取出第一条校验消息，比如「手机号格式不正确」 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValid(Exception e) {
        String msg = "参数校验失败";
        if (e instanceof MethodArgumentNotValidException ex && ex.getBindingResult().getFieldError() != null) {
            msg = ex.getBindingResult().getFieldError().getDefaultMessage();
        } else if (e instanceof BindException ex && ex.getFieldError() != null) {
            msg = ex.getFieldError().getDefaultMessage();
        }
        return Result.error(msg);
    }

    /** 唯一索引冲突：并发注册同一手机号时，第二条 insert 会走到这里 */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突: {}", e.getMessage());
        return Result.error("该手机号已注册，请直接登录");
    }

    /** 兜底：任何没预料到的异常 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("系统异常", e);
        // 不把 e.getMessage() 返回给前端：可能包含 SQL 片段、表名、字段名等内部信息，
        // 泄露后有助于攻击者了解数据库结构。详细信息只写日志，前端只看固定文案。
        return Result.error("服务器开小差了，请稍后再试");
    }
}
