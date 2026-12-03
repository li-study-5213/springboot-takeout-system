package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.mapper.UserMapper;
import com.shiguang.takeout.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户端登录：手机号 + 短信验证码
 *
 * 这个类是全篇最值得看的一段代码：注册和登录被合并成了同一个方法。
 *
 * 为什么可以合并？
 *   手机号 + 验证码的方式里，「能不能证明这个手机号是你的」这一步，
 *   登录和注册是完全一样的。既然已经验证过了，就没必要再让用户填一次表单。
 *
 * 流程：
 *   验证码对不对 → 按手机号查人 → 查不到就插入 → 签发令牌
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    /**
     * 验证码暂存：phone → code
     *
     * 用 ConcurrentHashMap 而不是 HashMap：多线程下 sendCode 和 login 可能并发操作同一手机号。
     * 真实项目用 Redis（支持过期、跨实例共享），这里用内存 Map 仅为教学演示。
     */
    private final ConcurrentHashMap<String, String> codeStore = new ConcurrentHashMap<>();

    /**
     * 发送验证码
     *
     * 生成 6 位随机数，存进内存，打印到控制台代替发短信。
     * 不再把验证码返回给前端 —— 前端只收到"已发送"，真正的验证码只能从手机短信（这里用控制台）看到。
     *
     * 真实项目还应该：
     *   1. 调用短信服务商接口发出去
     *   2. 给验证码设 5 分钟过期
     *   3. 做频率限制（同一手机号 60 秒一次、一天 10 次）
     */
    public void sendCode(String phone) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }
        // 6 位随机验证码，%06d 保证不足 6 位时前补 0（如 42 → 000042）
        String code = String.format("%06d", new Random().nextInt(1000000));
        codeStore.put(phone, code);
        // 打印到控制台代替发短信，方便教学时查看
        log.info("【验证码】手机号 {} 的验证码为 {}（请勿在生产环境打印）", phone, code);
    }

    /**
     * 登录 / 注册
     */
    public UserLoginVO login(UserLoginDTO dto) {
        // ① 校验验证码：从内存取出该手机号对应的验证码比对
        String savedCode = codeStore.get(dto.getPhone());
        if (savedCode == null || !savedCode.equals(dto.getCode())) {
            throw new BusinessException("验证码不正确");
        }
        // 验证码用完即删，防止同一个验证码被重复使用
        codeStore.remove(dto.getPhone());

        // ② 按手机号查人
        User user = userMapper.getByPhone(dto.getPhone());
        boolean isNew = false;

        // ③ 查不到 —— 这就是新用户，就地完成注册
        if (user == null) {
            user = new User();
            user.setPhone(dto.getPhone());
            // 昵称自动生成：食光用户 + 手机后四位，例如「食光用户1111」
            user.setName("食光用户" + dto.getPhone().substring(7));
            try {
                userMapper.insert(user);
                isNew = true;
            } catch (DuplicateKeyException e) {
                // 并发场景：两个相同手机号同时到达，都查到 user==null，都走 insert。
                // 第二个 insert 触发唯一索引 uk_user_phone 冲突。
                // 此时第一个请求已经插入成功，这里重新查一次走登录流程，
                // 而不是抛"该手机号已注册"让用户再调一次接口。
                user = userMapper.getByPhone(dto.getPhone());
                if (user == null) {
                    throw new BusinessException("注册失败，请重试");
                }
            }
        }

        // ④ 签发用户端令牌（用 user-secret，管理端接口验不过）
        String token = jwtUtil.createUserToken(user.getId());
        return new UserLoginVO(token, user.getId(), user.getPhone(), user.getName(), isNew);
    }

    public User getById(Long id) {
        return userMapper.getById(id);
    }
}
