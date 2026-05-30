package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.hmdp.entity.User;
import com.hmdp.mapper.BlogMapper;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IBlogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.SystemConstants;
import com.hmdp.utils.UserHolder;
import jodd.util.StringUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class BlogServiceImpl extends ServiceImpl<BlogMapper, Blog> implements IBlogService {

    @Resource
    private UserMapper userMapper;

    @Resource
    private BlogMapper blogMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 根据id查询探店博文
     * @param id
     * @return
     */
    @Override
    public Blog queryById(Long id) {
        // 根据id查询探店博文
        Blog blog = getById(id);

        // 查询用户
        this.queryUser(blog);

        // 查询点赞
        this.queryLike(blog);
        return blog;
    }

    /**
     * 分页查询探店博文
     * @param current
     * @return
     */
    @Override
    public List<Blog> pageQuery(Integer current) {
        // 根据用户查询
        Page<Blog> page =query()
                .orderByDesc("liked")
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        // 获取当前页数据
        List<Blog> records = page.getRecords();
        // 查询用户
        records.forEach(blog ->{
            this.queryUser(blog);
            this.queryLike(blog);
        });
        return records;
    }

    /**
     * 点赞探店博文
     * @param id
     */
    @Override
    public void like(Long id) {
        // 获取当前用户id
        Long userId = UserHolder.getUser().getId();

        // 再redis中查询是否点过赞
        Double score = stringRedisTemplate.opsForZSet()
                .score(RedisConstants.BLOG_LIKED_KEY + id, userId.toString());
        if(score == null){
            // 没有带赞
            boolean isSuccess = update().setSql("liked = liked + 1").eq("id", id).update();
            if(isSuccess){
                // 更改redis
                stringRedisTemplate.opsForZSet()
                        .add(RedisConstants.BLOG_LIKED_KEY+id ,userId.toString(),System.currentTimeMillis());
            }
        }else{
            // 取消点赞
            boolean isSuccess = update().setSql("liked = liked - 1").eq("id", id).update();
            if(isSuccess){
                // 更改redis
                stringRedisTemplate.opsForZSet()
                        .remove(RedisConstants.BLOG_LIKED_KEY+id ,userId.toString());
            }
        }
    }

    /**
     * 获取blog点赞最早的五个用户
     * @param id
     * @return
     */
    @Override
    public List<UserDTO> queryTop5Like(Long id) {
        // 从redis获取用户
        Set<String> idsStrList = stringRedisTemplate.opsForZSet()
                .range(RedisConstants.BLOG_LIKED_KEY + id, 0, 4);

        // 判断非空
        if(idsStrList == null || idsStrList.isEmpty()){
            return Collections.emptyList();
        }

        // 转换为long类型
        List<Long> ids = idsStrList.stream()
                .map(Long::valueOf)
                .toList();

        // 从数据库查询用户
        List<User> userList = userMapper.getByids(ids);

        // 转换为dto
        List<UserDTO> userDTOList = userList.stream()
                .map(user -> BeanUtil.copyProperties(user, UserDTO.class))
                .toList();

        return userDTOList;
    }








    private void queryLike(Blog blog) {
        // 获取当前用户id
        Long userId = UserHolder.getUser().getId();

        // 查询点赞
        Double score = stringRedisTemplate.opsForZSet()
                .score(RedisConstants.BLOG_LIKED_KEY+blog.getId() ,userId.toString());

        // 设置是否点赞
        blog.setIsLike(score != null);
    }

    private void queryUser(Blog blog) {
        Long userId = blog.getUserId();
        User user = userMapper.selectById(userId);
        blog.setName(user.getNickName());
        blog.setIcon(user.getIcon());
    }
}
