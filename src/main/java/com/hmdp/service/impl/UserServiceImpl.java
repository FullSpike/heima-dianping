package com.hmdp.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.constant.ExceptionConstant;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.exception.LoginException;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RegexUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private UserMapper userMapper;

    /**
     * 发送手机验证码
     *
     * @param phone
     * @param session
     */
    @Override
    public void sendCode(String phone, HttpSession session) {
        // 验证手机格式
        if(RegexUtils.isPhoneInvalid(phone)){
            throw new IllegalArgumentException("手机号格式错误");
        }

        // 生成验证码
        String code = RandomUtil.randomNumbers(6);

        log.info("发送验证码: {}", code);

        // 缓存验证码
        stringRedisTemplate.opsForValue().set(RedisConstants.LOGIN_CODE_KEY + phone, code, RedisConstants.LOGIN_CODE_TTL, TimeUnit.MINUTES);
    }

    /**
     * 登录
     *
     * @param loginForm
     * @param session
     */
    @Override
    public String login(LoginFormDTO loginForm, HttpSession session) {
        // 验证手机号格式
        if(RegexUtils.isPhoneInvalid(loginForm.getPhone())){
            throw new IllegalArgumentException(ExceptionConstant.PHONE_ERROR);
        }

        // 验证验证码
        String code = stringRedisTemplate.opsForValue().get(RedisConstants.LOGIN_CODE_KEY + loginForm.getPhone());
        if(!loginForm.getCode().equals(code)){
            throw new LoginException(ExceptionConstant.CODE_ERROR);
        }

        //查询用户
        User user = query().eq("phone", loginForm.getPhone()).one();
        if(user == null){
            user = createUser(loginForm);
        }

        //转换为dto
        UserDTO userDTO =new UserDTO();
        BeanUtils.copyProperties(user, userDTO);


        //生成token
        String token = UUID.randomUUID().toString();

        try {
            //缓存token
            ObjectMapper objectMapper = new ObjectMapper();
            String json = objectMapper.writeValueAsString(userDTO);

            stringRedisTemplate.opsForValue().set(RedisConstants.LOGIN_USER_KEY + token,
                    json,
                    RedisConstants.LOGIN_USER_TTL,
                    TimeUnit.SECONDS
            );
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        return token;
    }

    private User createUser(LoginFormDTO loginForm) {
        // 生成用户
        User user = new User();
        user.setPhone(loginForm.getPhone());
        user.setPassword(loginForm.getPassword());
        userMapper.insert(user);
        return user;
    }
}
