package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.mybatis.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.model.dto.UserDto;
import com.example.mybatis.model.vo.SelectUserVo;
import com.example.mybatis.model.vo.UpdateUserVo;
import com.example.mybatis.model.vo.UserVo;

import java.util.List;
import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * <p>该接口同时保留最初的 User CRUD 示例，并补充 MyBatis-Plus 常见学习场景：
 * Lambda 条件、分页、批量、自动填充、逻辑删除。</p>
 *
 * @author zhaojh
 * @since 2024-07-12
 */
public interface UserService extends IService<User> {

    /**
     * 添加用户
     * @param userVo vo
     * @return boolean
     */
    Boolean addUser(UserVo userVo);

    /**
     *
     * @param id
     * @return
     */
    UserDto findUserById(Long id);

    /**
     * 更新用户信息
     * @param vo 参数vo
     * @return boolean
     */
    Boolean updateUserInfo(UpdateUserVo vo);

    /**
     * 删除操作 通过用户id
     * @param id 用户id
     * @return
     */
    Boolean deleteUserById(Long id);

    /**
     * 查询用户列表 带有动态多条件查询
     * @param vo
     * @return
     */
    List<User> findAllUserList(SelectUserVo vo);

    /**
     * LambdaQueryWrapper 查询示例。
     *
     * <p>相比 QueryWrapper 的字符串列名，Lambda 写法能在编译期检查属性名，是实际项目更推荐的入门写法。</p>
     */
    List<User> listByLambda(String username, String className, Long minId);

    /**
     * 分页查询示例。
     */
    IPage<User> pageUsers(long current, long size, String username, String className);

    /**
     * XML 动态 SQL + 分页插件示例。
     */
    List<User> pageUsersByXml(long current, long size, String username, String className, List<Long> ids);

    /**
     * XML 聚合统计示例。
     */
    List<Map<String, Object>> countUsersByClass();

    /**
     * 批量保存示例。
     */
    Boolean saveBatchUsers(List<UserVo> userVoList);

    /**
     * UpdateWrapper 更新示例：只更新传入且非空的字段。
     */
    Boolean updateUserByWrapper(UpdateUserVo vo);

    /**
     * 自动填充验证：插入后重新查询 create_time / update_time。
     */
    User insertAndReload(UserVo userVo);

    /**
     * 逻辑删除验证：deleteById 后默认查不到，但数据库 deleted 应为 1。
     */
    Map<String, Object> logicDeleteDemo(Long id);
}
