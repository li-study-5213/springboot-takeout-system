package com.shiguang.takeout.controller;

import com.shiguang.takeout.common.BaseContext;
import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.dto.AdminLoginDTO;
import com.shiguang.takeout.dto.PasswordDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.service.EmployeeService;
import com.shiguang.takeout.vo.AdminLoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 管理端认证接口
 *
 * Controller 的职责很薄：
 *   收参数 → 调 service → 包成 Result 返回
 * 业务判断全部放在 service 里，这样以后做定时任务、消息处理也能复用同一套逻辑。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final EmployeeService employeeService;

    /**
     * 登录
     *
     * @Valid 触发 AdminLoginDTO 上的 @NotBlank 校验，
     *        不通过会抛异常，被 GlobalExceptionHandler 接住转成 Result.error。
     */
    @PostMapping("/login")
    public Result<AdminLoginVO> login(@RequestBody @Valid AdminLoginDTO dto) {
        return Result.success("登录成功", employeeService.login(dto));
    }

    /**
     * 退出登录
     *
     * 这里什么也不做 —— 这是 JWT 方案的一个特点：
     *   服务端不保存任何会话状态，所以「退出」只是前端把 localStorage 里的令牌删掉。
     *
     * 代价是：令牌在有效期内（7 天）依然能用。
     * 要做到「点了退出就立刻失效」，需要引入 Redis 黑名单或用户级版本号。
     * 这个接口保留下来，是为了让前端的调用语义完整，也方便以后接黑名单。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.success();
    }

    /**
     * 查当前登录人
     *
     * 注意：这个方法能执行，说明拦截器已经验签通过，
     *       并且把 id 写进了 BaseContext。
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        Employee employee = employeeService.getById(BaseContext.getCurrentId());
        // 拦截器验签通过只能证明令牌有效，不能保证账号仍存在（可能已被删除）。
        // 不判空会 NPE，被兜底异常处理器接住后返回"服务器开小差了"，难以定位。
        if (employee == null) {
            throw new BusinessException("账号不存在");
        }
        Map<String, Object> map = new HashMap<>();
        map.put("id", employee.getId());
        map.put("username", employee.getUsername());
        map.put("name", employee.getName());
        map.put("role", employee.getRole());
        map.put("phone", employee.getPhone());
        return Result.success(map);
    }

    /**
     * 修改密码
     *
     * 当前登录人 id 从 BaseContext 取，而不是从请求参数取 ——
     * 如果让前端传 id，用户就能改成别人的密码。
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody @Valid PasswordDTO dto) {
        employeeService.changePassword(BaseContext.getCurrentId(), dto);
        return Result.success("密码修改成功，请重新登录", null);
    }
}
