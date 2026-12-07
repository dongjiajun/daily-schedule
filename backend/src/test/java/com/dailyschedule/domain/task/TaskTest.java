package com.dailyschedule.domain.task;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskTest {

    @Test
    @DisplayName("applyDefaults → 补齐默认 TODO/MEDIUM 与序号，且不覆盖已有枚举")
    void applyDefaults_setsMissingStatusPriorityAndSortOrder() {
        Task task = new Task();
        task.setTitle("写周报");
        task.applyDefaults(5);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getPriority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(task.getSortOrder()).isEqualTo(5);
        assertThat(task.isValid()).isTrue();

        Task preset = new Task();
        preset.setTitle("高优");
        preset.setStatus(TaskStatus.IN_PROGRESS);
        preset.setPriority(TaskPriority.URGENT);
        preset.applyDefaults(9);
        assertThat(preset.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(preset.getPriority()).isEqualTo(TaskPriority.URGENT);
        assertThat(preset.getSortOrder()).isEqualTo(9);
    }

    @Test
    @DisplayName("isValid 与枚举解析 → 空标题或未知枚举值处理")
    void isValidAndEnums_boundaries() {
        Task invalid = new Task();
        invalid.setTitle("   ");
        invalid.applyDefaults(1);
        assertThat(invalid.isValid()).isFalse();

        assertThat(TaskStatus.fromString(null)).isEqualTo(TaskStatus.TODO);
        assertThat(TaskPriority.fromString(null)).isEqualTo(TaskPriority.MEDIUM);
        assertThatThrownBy(() -> TaskStatus.fromString("INVALID"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
