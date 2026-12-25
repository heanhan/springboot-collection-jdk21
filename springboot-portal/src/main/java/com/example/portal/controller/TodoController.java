package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.dto.CompletionRequest;
import com.example.portal.model.dto.IdRequest;
import com.example.portal.model.dto.TodoRequest;
import com.example.portal.entity.PortalTodo;
import com.example.portal.service.TodoService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 我的待办接口：仅使用 GET 与 POST，写操作的主键随请求体提交。
 */
@RestController
@RequestMapping("/api/todos")
public class TodoController {

    @Resource
    private TodoService todoService;

    @GetMapping
    public ResultBody<List<PortalTodo>> todos(@RequestParam(required = false) Boolean completed) {
        return ResultBody.success(todoService.list(completed));
    }

    @PostMapping
    public ResultBody<PortalTodo> create(@Valid @RequestBody TodoRequest request) {
        return ResultBody.success(todoService.create(request));
    }

    @PostMapping("/update")
    public ResultBody<PortalTodo> update(@Valid @RequestBody TodoRequest request) {
        return ResultBody.success(todoService.update(request.getId(), request));
    }

    @PostMapping("/complete")
    public ResultBody<PortalTodo> complete(@Valid @RequestBody CompletionRequest request) {
        return ResultBody.success(todoService.complete(request.getId(), request));
    }

    @PostMapping("/delete")
    public ResultBody<Void> delete(@RequestBody IdRequest request) {
        todoService.delete(request.getId());
        return ResultBody.success();
    }
}
