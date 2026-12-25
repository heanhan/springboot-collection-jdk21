package com.example.portal.service;

import com.example.portal.model.dto.CompletionRequest;
import com.example.portal.model.dto.TodoRequest;
import com.example.portal.entity.PortalTodo;

import java.util.List;

/**
 * 我的待办服务。
 */
public interface TodoService {

    List<PortalTodo> list(Boolean completed);

    PortalTodo create(TodoRequest request);

    PortalTodo update(Long id, TodoRequest request);

    PortalTodo complete(Long id, CompletionRequest request);

    void delete(Long id);

    long pendingCount();
}
