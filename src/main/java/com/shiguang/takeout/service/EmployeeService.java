package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.common.ResultCode;
import com.shiguang.takeout.dto.AdminLoginDTO;
import com.shiguang.takeout.dto.EmployeeSaveDTO;
import com.shiguang.takeout.dto.PasswordDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.mapper.EmployeeMapper;
import com.shiguang.takeout.vo.AdminLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理端账号业务：登录、新增账号、改密码
 */
@Service
@RequiredArgsConstructor
public class EmployeeService {

    /** 新增账号时的默认密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 登录失败最大次数，达到即锁定 */
    private static final int MAX_FAIL_COUNT = 5;
    /** 锁定时长：5 分钟（毫秒） */
    private static final long LOCK_DURATION = 5 * 60 * 1000L;

    private final EmployeeMapper employeeMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 登录失败记录：username → 失败信息
     *
     * 用 ConcurrentHashMap：多线程下多个请求可能同时登录同一账号。
     * 真实项目用 Redis（支持跨实例、自动过期），这里用内存 Map 仅为教学演示。
     */
    private final ConcurrentHashMap<String, LoginFailInfo> failMap = new ConcurrentHashMap<>();

    /**
     * 登录：四道关卡，缺一不可
     *
     * ⓪ 账号被锁定了吗（5 分钟内失败 5 次）
     * ① 账号存在吗
     * ② 密码对得上吗
     * ③ 账号被停用了吗
     * ④ 签发令牌
     *
     * 注意 ① 和 ② 的报错文案完全一样 —— 这是刻意的。
     * 如果 ① 提示「账号不存在」、② 提示「密码错误」，攻击者就能靠报错差异
     * 一个个试出哪些账号是真实存在的（这叫「账号枚举」）。
     */
    public Result<AdminLoginVO> login(AdminLoginDTO dto) {
        // ① 用户名为空 → code 400
        if (dto.getUsername() == null || dto.getUsername().trim().isEmpty()) {
            return Result.error(ResultCode.USERNAME_EMPTY.getCode(), ResultCode.USERNAME_EMPTY.getMsg());
        }
        String username = dto.getUsername().trim();

        // ⓪ 检查账号是否被锁定：5 分钟内连续失败 5 次则锁定
        LoginFailInfo failInfo = failMap.get(username);
        if (failInfo != null && failInfo.isLocked()) {
            throw new BusinessException("账号已锁定，请5分钟后再试");
        }

        Employee employee = employeeMapper.getByUsername(username);

        // ② 账号不存在或密码不正确 → code 4001
        //    两种情况返回同一文案，防止攻击者靠报错差异探测真实账号（账号枚举）
        if (employee == null
                || dto.getPassword() == null
                || !passwordEncoder.matches(dto.getPassword(), employee.getPassword())) {
            recordFail(username);
            return Result.error(ResultCode.PASSWORD_ERROR.getCode(), ResultCode.PASSWORD_ERROR.getMsg());
        }

        // ③ 校验状态：密码对了，但账号可能已被管理员停用
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BusinessException("该账号已被禁用，请联系管理员");
        }

        // 登录成功，清空失败记录
        failMap.remove(username);

        // ④ 签发令牌。用管理端密钥签名，用户端接口验不过
        String token = jwtUtil.createAdminToken(employee.getId(), employee.getUsername(), employee.getName());
        AdminLoginVO vo = new AdminLoginVO(token, employee.getId(), employee.getUsername(), employee.getName(), employee.getRole());
        // 校验全部通过 → code 200，携带 token
        return Result.success(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMsg(), vo);
    }

    /**
     * 记录一次登录失败。
     * 如果窗口已过期则重新计数；达到上限则抛锁定异常。
     */
    private void recordFail(String username) {
        long now = System.currentTimeMillis();
        LoginFailInfo info = failMap.compute(username, (k, v) -> {
            if (v == null || v.isExpired()) {
                return new LoginFailInfo(1, now);
            }
            return new LoginFailInfo(v.count + 1, v.firstFailTime);
        });
        if (info.count >= MAX_FAIL_COUNT) {
            throw new BusinessException("密码错误次数过多，账号已锁定，请5分钟后再试");
        }
    }

    /**
     * 登录失败信息：失败次数 + 首次失败时间
     *
     * 用首次失败时间定一个 5 分钟窗口，窗口内累计失败次数，
     * 窗口过期后重新计数。
     */
    private static class LoginFailInfo {
        final int count;
        final long firstFailTime;

        LoginFailInfo(int count, long firstFailTime) {
            this.count = count;
            this.firstFailTime = firstFailTime;
        }

        /** 距首次失败是否已超过 5 分钟 */
        boolean isExpired() {
            return System.currentTimeMillis() - firstFailTime > LOCK_DURATION;
        }

        /** 失败次数达到上限且窗口未过期 → 锁定 */
        boolean isLocked() {
            return count >= MAX_FAIL_COUNT && !isExpired();
        }
    }

    /** 查当前登录人。返回前把密码哈希抹掉，避免跟着响应泄露出去 */
    public Employee getById(Long id) {
        Employee e = employeeMapper.getById(id);
        if (e != null) {
            e.setPassword(null);
        }
        return e;
    }

    /**
     * 新增账号（管理端的「注册」）
     *
     * 三个关键动作：
     *   1. 查重 —— 应用层先挡一次
     *   2. encode —— 明文转哈希，绝不明文入库
     *   3. 兜底 —— 数据库唯一索引 uk_employee_username 挡住并发插入
     *
     * 用 DTO 接参：id / status 由服务端控制，前端传了也忽略，
     * role 只允许 EMPLOYEE（ADMIN 只能由初始化脚本产生）。
     */
    public void save(EmployeeSaveDTO dto) {
        String username = dto.getUsername().trim();
        if (!StringUtils.hasText(username)) {
            throw new BusinessException("请输入登录账号");
        }
        if (!StringUtils.hasText(dto.getName())) {
            throw new BusinessException("请输入姓名");
        }
        if (employeeMapper.countByUsername(username, null) > 0) {
            throw new BusinessException("账号已存在，请更换");
        }

        // 没填密码就用默认密码
        String raw = StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD;

        Employee employee = new Employee();
        employee.setUsername(username);
        // ★ 核心：明文 → BCrypt 哈希。同一个密码每次 encode 结果都不同（因为盐随机）
        employee.setPassword(passwordEncoder.encode(raw));
        employee.setName(dto.getName());
        employee.setPhone(dto.getPhone());
        // role 白名单：只允许 EMPLOYEE，防止前端传 ADMIN 越权
        employee.setRole("EMPLOYEE".equals(dto.getRole()) ? "EMPLOYEE" : "EMPLOYEE");
        // 新增账号一律启用，status 不接受前端传入
        employee.setStatus(1);

        employeeMapper.insert(employee);
    }

    /**
     * 修改密码
     *
     * 必须先验原密码，否则令牌被盗后攻击者可以直接改密占号。
     */
    public void changePassword(Long id, PasswordDTO dto) {
        Employee employee = employeeMapper.getById(id);
        if (employee == null) {
            throw new BusinessException("账号不存在");
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), employee.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (dto.getNewPassword().length() < 6) {
            throw new BusinessException("新密码至少 6 位");
        }

        Employee update = new Employee();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        employeeMapper.update(update);
    }

    /**
     * 条件查询员工列表：姓名模糊 + 状态筛选
     */
    public List<Employee> list(String name, Integer status) {
        return employeeMapper.list(name, status);
    }

    /**
     * 批量停用员工，status 设置为 0
     */
    public void batchDisable(List<Long> ids) {
        employeeMapper.batchUpdateStatus(ids, 0);
    }

}
