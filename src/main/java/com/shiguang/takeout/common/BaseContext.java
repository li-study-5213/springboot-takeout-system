package com.shiguang.takeout.common;

/**
 * 当前登录身份上下文（基于 ThreadLocal）
 *
 * 解决什么问题？
 *   Controller 拿到令牌、解析出用户 id 之后，Service 层也需要这个 id。
 *   如果没有它，就得把 id 作为参数一层层往下传：
 *       controller.save(id, dto) → service.save(id, dto) → mapper.save(id, ...)
 *   一旦漏传，就会出现「查到了别人的数据」这种越权问题。
 *
 * 用法：
 *   拦截器里  BaseContext.setCurrentId(7);
 *   业务层里  Long userId = BaseContext.getCurrentId();
 *   请求结束  BaseContext.clear();   ← 必须调用
 *
 * 为什么必须 clear？
 *   Tomcat 用线程池复用线程。线程处理完 A 用户的请求，会接着处理 B 用户的请求。
 *   不清理，B 的请求就会读到 A 的 id —— 这是最隐蔽的越权漏洞。
 */
public class BaseContext {

    private static final ThreadLocal<Long> CURRENT_ID = new ThreadLocal<>();

    public static void setCurrentId(Long id) {
        CURRENT_ID.set(id);
    }

    public static Long getCurrentId() {
        return CURRENT_ID.get();
    }

    public static void clear() {
        CURRENT_ID.remove();
    }
}
