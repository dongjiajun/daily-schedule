package com.dailyschedule.api.controller;

import com.dailyschedule.api.assembler.TodoAssembler;
import com.dailyschedule.api.generated.api.TasksApi;
import com.dailyschedule.api.generated.dto.CreateTaskRequest;
import com.dailyschedule.api.generated.dto.MoveTaskRequest;
import com.dailyschedule.api.generated.dto.TaskProfile;
import com.dailyschedule.api.generated.dto.UpdateTaskRequest;
import com.dailyschedule.application.todo.TodoApplicationService;
import com.dailyschedule.domain.task.Task;
import com.dailyschedule.infrastructure.security.CurrentUserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class TodoController implements TasksApi {

    private static final Logger log = LoggerFactory.getLogger(TodoController.class);

    private final TodoApplicationService todoAppService;
    private final CurrentUserService currentUserService;

    public TodoController(TodoApplicationService todoAppService, CurrentUserService currentUserService) {
        this.todoAppService = todoAppService;
        this.currentUserService = currentUserService;
    }

    @Override
    public List<TaskProfile> listTasks(String status, String priority, Long tagId) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("listTasks: userId={} status={} priority={} tagId={}", userId, status, priority, tagId);
        List<Task> tasks = todoAppService.listTasks(userId, status, priority, tagId);
        return tasks.stream()
            .map(TodoAssembler::toTaskProfile)
            .collect(Collectors.toList());
    }

    @Override
    @ResponseStatus(HttpStatus.CREATED)
    public TaskProfile createTask(@Valid CreateTaskRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("createTask: userId={} title={}", userId, request.getTitle());
        Task created = todoAppService.createTask(userId, TodoAssembler.toDomain(request));
        return TodoAssembler.toTaskProfile(created);
    }

    @Override
    public TaskProfile updateTask(Long id, @Valid UpdateTaskRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("updateTask: userId={} id={}", userId, id);
        Task updated = todoAppService.updateTask(userId, id, TodoAssembler.toDomain(request));
        return TodoAssembler.toTaskProfile(updated);
    }

    @Override
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(Long id) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("deleteTask: userId={} id={}", userId, id);
        todoAppService.deleteTask(userId, id);
    }

    @Override
    public TaskProfile moveTask(Long id, @Valid MoveTaskRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("moveTask: userId={} id={} status={}", userId, id, request.getStatus());
        int sortOrder = request.getSortOrder() != null ? request.getSortOrder() : 0;
        Task moved = todoAppService.moveTask(userId, id, request.getStatus().getValue(), sortOrder);
        return TodoAssembler.toTaskProfile(moved);
    }
}
