package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.mybatis.entity.User;
import com.example.mybatis.mapper.UserMapper;
import com.example.mybatis.model.dto.UserDto;
import com.example.mybatis.model.vo.SelectUserVo;
import com.example.mybatis.model.vo.UpdateUserVo;
import com.example.mybatis.model.vo.UserVo;
import com.example.mybatis.service.UserService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * <p>
 * {@code ServiceImpl<UserMapper, User>} 是 MyBatis-Plus 提供的通用服务实现。继承后可以直接使用
 * {@code save/updateById/removeById/list/page/saveBatch} 等方法，不用每个业务表都重复写基础 CRUD。
 * </p>
 *
 * @author zhaojh
 * @since 2024-07-12
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Resource
    private UserMapper userMapper;

    /**
     * 添加用户
     *
     * <p>入门示例里保留原来的 {@code insertOrUpdate}。实际业务如果明确是“新增”，建议用 {@code insert}，
     * 这样语义更清楚，也能避免误把主键传进来后变成更新。</p>
     *
     * @param userVo vo
     * @return boolean
     */
    @Override
    public Boolean addUser(UserVo userVo) {
        User user = new User();
        BeanUtils.copyProperties(userVo, user);
        return userMapper.insertOrUpdate(user);
    }

    /**
     * 根据 id 查询用户，并做简单的敏感字段脱敏。
     *
     * @param id 用户 id
     * @return 用户 DTO
     */
    @Override
    public UserDto findUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            return null;
        }
        UserDto userDto = new UserDto();
        BeanUtils.copyProperties(user, userDto);
        userDto.setPhone("********");
        return userDto;
    }

    /**
     * 更新用户信息。
     *
     * <p>{@code updateById} 默认只更新非 null 字段，所以前端只传 id 和 email 时，不会把其他字段清空。
     * 如果需要把某个字段显式置空，需要使用 UpdateWrapper 的 set 方法。</p>
     *
     * @param vo 参数vo
     * @return boolean
     */
    @Override
    public Boolean updateUserInfo(UpdateUserVo vo) {
        User user = new User();
        BeanUtils.copyProperties(vo, user);
        return userMapper.updateById(user) > 0;
    }

    /**
     * 删除操作 通过用户id
     *
     * <p>因为全局配置了逻辑删除字段，这里的 {@code deleteById} 实际会执行：
     * {@code UPDATE user SET deleted = 1 WHERE id = ? AND deleted = 0}。</p>
     *
     * @param id 用户id
     * @return boolean
     */
    @Override
    public Boolean deleteUserById(Long id) {
        int i = userMapper.deleteById(id);
        return i > 0;
    }

    /**
     * 查询用户列表 带有动态多条件查询
     *
     * @param vo 查询条件
     * @return 用户列表
     */
    @Override
    public List<User> findAllUserList(SelectUserVo vo) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        //动态处理条件
        if (vo.getId() != null) {
            queryWrapper.eq("id", vo.getId());
        }
        if (StringUtils.hasText(vo.getUsername())) {
            queryWrapper.like("username", vo.getUsername());
        }
        if (StringUtils.hasText(vo.getPhone())) {
            //模糊查询 进行左匹配
            queryWrapper.likeLeft("phone", vo.getPhone());
        }
        if (StringUtils.hasText(vo.getClassName())) {
            queryWrapper.eq("class_name", vo.getClassName());
        }
        queryWrapper.orderByDesc("id");
        List<User> users = userMapper.selectList(queryWrapper);
        users.forEach(item -> {
            item.setPassword("*******");
        });
        return users;
    }

    @Override
    public List<User> listByLambda(String username, String className, Long minId) {
        // LambdaQueryWrapper 使用 User::getUsername 这样的方法引用，避免列名写错后运行期才发现。
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .like(StringUtils.hasText(username), User::getUsername, username)
                .eq(StringUtils.hasText(className), User::getClassName, className)
                .ge(minId != null, User::getId, minId)
                .orderByDesc(User::getId);
        List<User> users = userMapper.selectList(wrapper);
        users.forEach(item -> item.setPassword("*******"));
        return users;
    }

    @Override
    public IPage<User> pageUsers(long current, long size, String username, String className) {
        // Page 的第 1 个参数是当前页，第 2 个参数是每页条数。分页插件会自动执行 count 和 limit 两条 SQL。
        Page<User> page = new Page<>(current, size);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .like(StringUtils.hasText(username), User::getUsername, username)
                .eq(StringUtils.hasText(className), User::getClassName, className)
                .orderByDesc(User::getId);
        IPage<User> result = userMapper.selectPage(page, wrapper);
        result.getRecords().forEach(item -> item.setPassword("*******"));
        return result;
    }

    @Override
    public List<User> pageUsersByXml(long current, long size, String username, String className, List<Long> ids) {
        Page<User> page = new Page<>(current, size);
        userMapper.selectUsersByXml(page, username, className, ids);
        page.getRecords().forEach(item -> item.setPassword("*******"));
        return page.getRecords();
    }

    @Override
    public List<Map<String, Object>> countUsersByClass() {
        return userMapper.countUsersByClass();
    }

    @Override
    public Boolean saveBatchUsers(List<UserVo> userVoList) {
        if (userVoList == null || userVoList.isEmpty()) {
            return false;
        }
        List<User> users = new ArrayList<>();
        for (UserVo vo : userVoList) {
            User user = new User();
            BeanUtils.copyProperties(vo, user);
            users.add(user);
        }
        // saveBatch 来自 IService，默认每 1000 条提交一次，适合学习“服务层批量操作”。
        return saveBatch(users);
    }

    @Override
    public Boolean updateUserByWrapper(UpdateUserVo vo) {
        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(User::getId, vo.getId());
        if (StringUtils.hasText(vo.getUsername())) {
            wrapper.set(User::getUsername, vo.getUsername());
        }
        if (StringUtils.hasText(vo.getSex())) {
            wrapper.set(User::getSex, vo.getSex());
        }
        if (StringUtils.hasText(vo.getPassword())) {
            wrapper.set(User::getPassword, vo.getPassword());
        }
        if (StringUtils.hasText(vo.getPhone())) {
            wrapper.set(User::getPhone, vo.getPhone());
        }
        if (StringUtils.hasText(vo.getEmail())) {
            wrapper.set(User::getEmail, vo.getEmail());
        }
        if (StringUtils.hasText(vo.getClassName())) {
            wrapper.set(User::getClassName, vo.getClassName());
        }
        return userMapper.update(null, wrapper) > 0;
    }

    @Override
    public User insertAndReload(UserVo userVo) {
        User user = new User();
        BeanUtils.copyProperties(userVo, user);
        userMapper.insert(user);
        User reloaded = userMapper.selectById(user.getId());
        if (reloaded != null) {
            reloaded.setPassword("*******");
        }
        return reloaded;
    }

    @Override
    public Map<String, Object> logicDeleteDemo(Long id) {
        Map<String, Object> result = new LinkedHashMap<>();
        User before = userMapper.selectById(id);
        result.put("foundBeforeDelete", before != null);
        boolean deleted = userMapper.deleteById(id) > 0;
        User after = userMapper.selectById(id);
        User raw = userMapper.selectIgnoreLogicDelete(id);
        result.put("deleted", deleted);
        result.put("visibleAfterDelete", after != null);
        result.put("rawDeletedValue", raw == null ? null : raw.getDeleted());
        return result;
    }
}
