package com.example.portal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.exceptins.BizException;
import com.example.portal.model.dto.CompletionRequest;
import com.example.portal.model.dto.TodoRequest;
import com.example.portal.entity.PortalTodo;
import com.example.portal.mapper.PortalTodoMapper;
import com.example.portal.service.TodoService;
import com.example.oauth.security.starter.UserContextHolder;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TodoServiceImpl implements TodoService {

    @Resource
    private PortalTodoMapper todoMapper;

    @Override
    public List<PortalTodo> list(Boolean completed) {
        Long userId = UserContextHolder.getRequired().getUserId();
        return todoMapper.selectList(new LambdaQueryWrapper<PortalTodo>()
                .eq(PortalTodo::getUserId, userId)
                .eq(completed != null, PortalTodo::getCompleted, Boolean.TRUE.equals(completed) ? 1 : 0)
                .orderByAsc(PortalTodo::getCompleted)
                .orderByAsc(PortalTodo::getDueDate)
                .orderByDesc(PortalTodo::getCreateTime));
    }

    @Transactional
    @Override
    public PortalTodo create(TodoRequest request) {
        PortalTodo todo = new PortalTodo();
        todo.setUserId(UserContextHolder.getRequired().getUserId());
        apply(todo, request);
        todo.setCompleted(0);
        todoMapper.insert(todo);
        return todo;
    }

    @Transactional
    @Override
    public PortalTodo update(Long id, TodoRequest request) {
        PortalTodo todo = requireOwned(id);
        apply(todo, request);
        todoMapper.updateById(todo);
        return todo;
    }

    @Transactional
    @Override
    public PortalTodo complete(Long id, CompletionRequest request) {
        PortalTodo todo = requireOwned(id);
        todo.setCompleted(Boolean.TRUE.equals(request.getCompleted()) ? 1 : 0);
        todo.setCompletedTime(todo.getCompleted() == 1 ? LocalDateTime.now() : null);
        todoMapper.updateById(todo);
        return todo;
    }

    @Transactional
    @Override
    public void delete(Long id) {
        todoMapper.deleteById(requireOwned(id).getId());
    }

    @Override
    public long pendingCount() {
        Long count = todoMapper.selectCount(new LambdaQueryWrapper<PortalTodo>()
                .eq(PortalTodo::getUserId, UserContextHolder.getRequired().getUserId())
                .eq(PortalTodo::getCompleted, 0));
        return count == null ? 0 : count;
    }

    private PortalTodo requireOwned(Long id) {
        PortalTodo todo = todoMapper.selectById(id);
        if (todo == null || !todo.getUserId().equals(UserContextHolder.getRequired().getUserId())) {
            throw new BizException(404, "待办不存在");
        }
        return todo;
    }

    private void apply(PortalTodo todo, TodoRequest request) {
        todo.setTitle(request.getTitle().trim());
        todo.setDescription(request.getDescription());
        todo.setPriority(request.getPriority() == null ? "MEDIUM" : request.getPriority());
        todo.setDueDate(request.getDueDate());
    }
}
