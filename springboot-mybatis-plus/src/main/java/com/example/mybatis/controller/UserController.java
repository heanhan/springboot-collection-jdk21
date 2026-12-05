package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.enums.CommonEnum;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.User;
import com.example.mybatis.model.dto.UserDto;
import com.example.mybatis.model.vo.SelectUserVo;
import com.example.mybatis.model.vo.UpdateUserVo;
import com.example.mybatis.model.vo.UserVo;
import com.example.mybatis.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * <p>
 * 这个 Controller 保留最初的 {@code /user/*} 接口，避免破坏已有使用习惯；
 * 同时补充 MyBatis-Plus 基础能力入口，让新手可以从最简单的单表演示开始学习。
 * </p>
 *
 * @author zhaojh
 * @since 2024-07-12
 */

@Tag(name = "用户管理-入门")
@Validated
@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private UserService userService;

    @Operation(summary = "添加用户")
    @PostMapping("/addUser")
    public ResultBody<String> addUser(@RequestBody @Validated UserVo userVo) {
        Boolean flag = userService.addUser(userVo);
        if (flag) {
            return ResultBody.success();
        }
        return ResultBody.error("添加失败!");
    }

    @Operation(summary = "根据id查询用户")
    @GetMapping("/findUserById")
    public ResultBody<UserDto> findUserById(@NotNull(message = "参数 Id 不允许为空") Long id) {
        UserDto dto = userService.findUserById(id);
        return ResultBody.success(dto);
    }

    @Operation(summary = "QueryWrapper 动态条件查询")
    @PostMapping(value = "/findAllUserList")
    public ResultBody<Object> findAllUserList(@RequestBody SelectUserVo vo) {
        List<User> userList = userService.findAllUserList(vo);
        return ResultBody.success(userList);
    }

    @Operation(summary = "更新用户信息")
    @PostMapping(value = "/updateUserInfo")
    public ResultBody<Object> updateUserInfo(@RequestBody @Validated UpdateUserVo vo) {
        Boolean flag = userService.updateUserInfo(vo);
        if (flag) {
            return ResultBody.success();
        }
        return ResultBody.error(CommonEnum.ERROR_UPDATE);
    }

    @Operation(summary = "逻辑删除用户")
    @GetMapping(value = "/deleteUserById")
    public ResultBody<Void> deleteUserById(@NotNull(message = "删除参数id 不能为空") Long id) {
        Boolean flag = userService.deleteUserById(id);
        if (flag) {
            return ResultBody.success();
        }
        return ResultBody.error(CommonEnum.ERROR_DELETED);
    }

    @Operation(summary = "LambdaQueryWrapper 查询")
    @GetMapping("/listByLambda")
    public ResultBody<List<User>> listByLambda(@RequestParam(required = false) String username,
                                               @RequestParam(required = false) String className,
                                               @RequestParam(required = false) Long minId) {
        return ResultBody.success(userService.listByLambda(username, className, minId));
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public ResultBody<IPage<User>> page(@RequestParam(defaultValue = "1") long current,
                                        @RequestParam(defaultValue = "10") long size,
                                        @RequestParam(required = false) String username,
                                        @RequestParam(required = false) String className) {
        return ResultBody.success(userService.pageUsers(current, size, username, className));
    }

    @Operation(summary = "XML 动态 SQL 分页查询")
    @PostMapping("/xmlPage")
    public ResultBody<List<User>> xmlPage(@RequestParam(defaultValue = "1") long current,
                                          @RequestParam(defaultValue = "10") long size,
                                          @RequestBody SelectUserVo vo) {
        return ResultBody.success(userService.pageUsersByXml(current, size, vo.getUsername(), vo.getClassName(),
                vo.getId() == null ? List.of() : List.of(vo.getId())));
    }

    @Operation(summary = "XML 聚合统计")
    @GetMapping("/countByClass")
    public ResultBody<List<Map<String, Object>>> countByClass() {
        return ResultBody.success(userService.countUsersByClass());
    }

    @Operation(summary = "批量保存用户")
    @PostMapping("/saveBatch")
    public ResultBody<Boolean> saveBatch(@RequestBody @Validated List<UserVo> userVoList) {
        return ResultBody.success(userService.saveBatchUsers(userVoList));
    }

    @Operation(summary = "UpdateWrapper 精确更新")
    @PostMapping("/updateByWrapper")
    public ResultBody<Boolean> updateByWrapper(@RequestBody @Validated UpdateUserVo vo) {
        return ResultBody.success(userService.updateUserByWrapper(vo));
    }

    @Operation(summary = "自动填充验证：插入后重新查询")
    @PostMapping("/autoFillDemo")
    public ResultBody<User> autoFillDemo(@RequestBody @Validated UserVo userVo) {
        return ResultBody.success(userService.insertAndReload(userVo));
    }

    @Operation(summary = "逻辑删除验证：观察 deleted 字段")
    @GetMapping("/logicDeleteDemo")
    public ResultBody<Map<String, Object>> logicDeleteDemo(@RequestParam Long id) {
        return ResultBody.success(userService.logicDeleteDemo(id));
    }
}
