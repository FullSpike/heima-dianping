package com.hmdp.service;

import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IBlogService extends IService<Blog> {

    /**
     *
     * 根据id查询探店博文
     * @param id
     * @return
     */
    Blog queryById(Long id);

    /**
    *ff分页查询探店博文
     * @param current
     * @return
     */
    List<Blog> pageQuery(Integer current);

    /**
     * 点赞探店博文
     * @param id
     */
    void like(Long id);

    /**
     * 获取blog点赞最早的五个用户
     * @param id
     * @return
     */
    List<UserDTO> queryTop5Like(Long id);
}
