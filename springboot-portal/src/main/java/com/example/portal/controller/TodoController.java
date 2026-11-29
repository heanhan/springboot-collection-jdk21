package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.CompletionRequest;
import com.example.portal.dto.TodoRequest;
import com.example.portal.entity.PortalTodo;
import com.example.portal.service.TodoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @GetMapping
    public ResultBody<List<PortalTodo>> todos(@RequestParam(required = false) Boolean completed) {
        return ResultBody.success(todoService.list(completed));
    }

    @PostMapping
    public ResultBody<PortalTodo> create(@Valid @RequestBody TodoRequest request) {
        return ResultBody.success(todoService.create(request));
    }

    @PutMapping("/{id}")
    public ResultBody<PortalTodo> update(@PathVariable Long id,
                                         @Valid @RequestBody TodoRequest request) {
        return ResultBody.success(todoService.update(id, request));
    }

    @PostMapping("/{id}/complete")
    public ResultBody<PortalTodo> complete(@PathVariable Long id,
                                           @Valid @RequestBody CompletionRequest request) {
        return ResultBody.success(todoService.complete(id, request));
    }

    @DeleteMapping("/{id}")
    public ResultBody<Void> delete(@PathVariable Long id) {
        todoService.delete(id);
        return ResultBody.success();
    }
}
