package com.shiguang.takeout.controller;

import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.dto.EmployeeSaveDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端账号创建接口
 *
 * 这就是管理端的「注册」入口：由已登录的管理员在后台新增一个员工账号。
 * 和用户端的自助注册不同 —— 管理端不允许自己注册自己，
 * 只能由已有管理员开通，这是权限上的基本要求。
 *
 * 这个接口需要令牌（不在 excludePathPatterns 里），
 * 所以它也顺带演示了「带令牌才能调用受保护接口」。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    /**
     * 新增员工账号
     * <p>
     * 请求体示例：
     * {
     * "username": "wangwu",
     * "password": "123456",
     * "name": "王五",
     * "phone": "13800000002",
     * "role": "EMPLOYEE"
     * }
     * <p>
     * 用 EmployeeSaveDTO 接参而非 Employee：前端无法传 id / status 等字段，
     * 防止越权提升角色或篡改已有账号。
     */
    @PostMapping("/employee")
    public Result<Void> save(@RequestBody EmployeeSaveDTO dto) {
        employeeService.save(dto);
        return Result.success("账号创建成功", null);
    }

    /**
     * 根据ID查询
     */
    @GetMapping("/employee/{id}")
    public Result<Employee> getById(
            @PathVariable("id") Long id) {
        return Result.success(employeeService.getById(id));
    }

    /**
     * @param name
     * @param status
     * @return
     */
    @GetMapping("/employees")
    public Result<List<Employee>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer status
    ) {
        List<Employee> data = employeeService.list(name, status);
        return Result.success(data);
    }

    /**
     * 批量停用员工
     */
    @PutMapping("/employees/disable")
    public Result<Void> batchDisable(@RequestBody List<Long> ids) {
        employeeService.batchDisable(ids);
        return Result.success();
    }

}
