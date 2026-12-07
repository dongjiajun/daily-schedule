package com.dailyschedule.application.todo;

import com.dailyschedule.application.pet.PetRewards;
import com.dailyschedule.domain.exception.ResourceNotFoundException;
import com.dailyschedule.domain.task.Task;
import com.dailyschedule.domain.task.TaskPriority;
import com.dailyschedule.domain.task.TaskRepository;
import com.dailyschedule.domain.task.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class TodoApplicationService {

    private final TaskRepository taskRepository;
    private final PetRewards petRewards;

    public TodoApplicationService(TaskRepository taskRepository, PetRewards petRewards) {
        this.taskRepository = taskRepository;
        this.petRewards = petRewards;
    }

    @Transactional(readOnly = true)
    public List<Task> listTasks(Long userId, String status, String priority, Long tagId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        TaskStatus taskStatus = status != null ? TaskStatus.fromString(status) : null;
        TaskPriority taskPriority = priority != null ? TaskPriority.fromString(priority) : null;
        return taskRepository.findByUserId(userId, taskStatus, taskPriority, tagId);
    }

    @Transactional
    public Task createTask(Long userId, Task task) {
        Objects.requireNonNull(userId, "userId 不能为空");
        task.setUserId(userId);

        if (task.getTitle() == null || task.getTitle().isBlank()) {
            throw new IllegalArgumentException("任务标题不能为空");
        }

        TaskStatus targetStatus = task.getStatus() != null ? task.getStatus() : TaskStatus.TODO;
        int maxOrder = taskRepository.getMaxSortOrder(userId, targetStatus);
        task.applyDefaults(maxOrder + 1);

        if (!task.isValid()) {
            throw new IllegalArgumentException("任务数据不合法");
        }

        return taskRepository.save(task);
    }

    @Transactional
    public Task updateTask(Long userId, Long id, Task updates) {
        Task task = findOwnTask(id, userId);

        if (updates.getTitle() != null) {
            if (updates.getTitle().isBlank()) {
                throw new IllegalArgumentException("任务标题不能为空");
            }
            task.setTitle(updates.getTitle());
        }
        if (updates.getDescription() != null) {
            task.setDescription(updates.getDescription());
        }
        if (updates.getPriority() != null) {
            task.setPriority(updates.getPriority());
        }
        if (updates.getDueDate() != null) {
            task.setDueDate(updates.getDueDate());
        }
        // UpdateTaskRequest.tagIds 已配置 containerDefaultToNull=true，但 TodoAssembler 将 null 归一为空列表：
        // 空列表视为"未触及标签"（保留既有），显式非空列表为替换语义。
        if (updates.getTagIds() != null && !updates.getTagIds().isEmpty()) {
            task.setTagIds(updates.getTagIds());
        }

        return taskRepository.update(task);
    }

    @Transactional
    public void deleteTask(Long userId, Long id) {
        findOwnTask(id, userId);
        taskRepository.delete(id);
    }

    @Transactional
    public Task moveTask(Long userId, Long id, String status, int sortOrder) {
        Task task = findOwnTask(id, userId);
        TaskStatus previousStatus = task.getStatus();
        TaskStatus targetStatus = TaskStatus.fromString(status);
        taskRepository.updateStatus(id, targetStatus, sortOrder);
        task.setStatus(targetStatus);
        task.setSortOrder(sortOrder);

        if (targetStatus == TaskStatus.DONE && previousStatus != TaskStatus.DONE) {
            petRewards.onTaskCompleted(userId, id);
        }
        return task;
    }

    private Task findOwnTask(Long id, Long userId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        return taskRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new ResourceNotFoundException("任务不存在"));
    }
}
