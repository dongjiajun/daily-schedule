package com.dailyschedule.integration;

import com.dailyschedule.application.category.CategoryApplicationService;
import com.dailyschedule.application.event.EventApplicationService;
import com.dailyschedule.application.tag.TagApplicationService;
import com.dailyschedule.application.todo.TodoApplicationService;
import com.dailyschedule.domain.category.Category;
import com.dailyschedule.domain.category.CategoryRepository;
import com.dailyschedule.domain.event.Event;
import com.dailyschedule.domain.event.EventRepository;
import com.dailyschedule.domain.tag.Tag;
import com.dailyschedule.domain.tag.TagRepository;
import com.dailyschedule.domain.task.Task;
import com.dailyschedule.domain.task.TaskRepository;
import com.dailyschedule.domain.user.User;
import com.dailyschedule.infrastructure.security.JwtAuthFilter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MultiUserIsolationIntegrationTest extends BackendIntegrationTestSupport {

    @Autowired
    private EventApplicationService eventApplicationService;

    @Autowired
    private CategoryApplicationService categoryApplicationService;

    @Autowired
    private TagApplicationService tagApplicationService;

    @Autowired
    private TodoApplicationService todoApplicationService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TagRepository tagRepository;

    @Test
    void eventAccess_owner_returns200() throws Exception {
        User owner = seedUser("iso_owner");
        Event owned = createEvent(owner.getId(), "私有日程");

        mockMvc.perform(get("/api/v1/events/{id}", owned.getId())
                .header("Authorization", bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(owned.getId()))
            .andExpect(jsonPath("$.title").value("私有日程"));
    }

    @Test
    void eventAccess_otherUser_returns404() throws Exception {
        User owner = seedUser("iso_owner_2");
        User attacker = seedUser("iso_attacker_2");
        Event owned = createEvent(owner.getId(), "机密会议");

        mockMvc.perform(get("/api/v1/events/{id}", owned.getId())
                .header("Authorization", bearer(attacker)))
            .andExpect(status().isNotFound());
    }

    @Test
    void eventAccess_nonExistentId_returns404() throws Exception {
        User user = seedUser("iso_missing");

        mockMvc.perform(get("/api/v1/events/{id}", 999_999L)
                .header("Authorization", bearer(user)))
            .andExpect(status().isNotFound());
    }

    @Test
    void eventUpdateAndDelete_otherUser_returns404() throws Exception {
        User owner = seedUser("iso_mut_owner");
        User attacker = seedUser("iso_mut_attacker");
        Event owned = createEvent(owner.getId(), "不可越权修改");

        mockMvc.perform(put("/api/v1/events/{id}", owned.getId())
                .header("Authorization", bearer(attacker))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "篡改标题",
                      "startTime": "%s",
                      "endTime": "%s"
                    }
                    """.formatted(owned.getStartTime(), owned.getEndTime())))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/events/{id}", owned.getId())
                .header("Authorization", bearer(attacker)))
            .andExpect(status().isNotFound());

        assertThat(eventRepository.findById(owned.getId()))
            .get().extracting(Event::getTitle).isEqualTo("不可越权修改");
    }

    @Test
    void repository_rawFindById_remainsUnfiltered() {
        User owner = seedUser("iso_raw_owner");
        Event owned = createEvent(owner.getId(), "未过滤原始查询");

        assertThat(eventRepository.findById(owned.getId())).isPresent();
    }

    @Test
    void repositories_findByIdAndUserId_enforcesSqlTenantFilter() throws Exception {
        User u1 = seedUser("iso_repo_u1");
        User u2 = seedUser("iso_repo_u2");

        Event event = createEvent(u1.getId(), "u1事件");
        Category category = categoryApplicationService.create(cat(u1.getId(), "u1分类"));
        Tag tag = tagApplicationService.create(tag(u1.getId(), "u1标签"));
        Task task = todoApplicationService.createTask(u1.getId(), task(u1.getId(), "u1任务"));

        assertThat(eventRepository.findByIdAndUserId(event.getId(), u1.getId())).isPresent();
        assertThat(eventRepository.findByIdAndUserId(event.getId(), u2.getId())).isEmpty();

        assertThat(categoryRepository.findByIdAndUserId(category.getId(), u1.getId())).isPresent();
        assertThat(categoryRepository.findByIdAndUserId(category.getId(), u2.getId())).isEmpty();

        assertThat(tagRepository.findByIdAndUserId(tag.getId(), u1.getId())).isPresent();
        assertThat(tagRepository.findByIdAndUserId(tag.getId(), u2.getId())).isEmpty();

        assertThat(taskRepository.findByIdAndUserId(task.getId(), u1.getId())).isPresent();
        assertThat(taskRepository.findByIdAndUserId(task.getId(), u2.getId())).isEmpty();

        // 覆盖 Category / Tag / Task HTTP 跨用户隔离 404 及 SSE Cookie 鉴权
        mockMvc.perform(delete("/api/v1/categories/{id}", category.getId())
                .header("Authorization", bearer(u2)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/tags/{id}", tag.getId())
                .header("Authorization", bearer(u2)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/tasks/{id}", task.getId())
                .header("Authorization", bearer(u2)))
            .andExpect(status().isNotFound());

        String u1Token = jwtUtil.generateAccessToken(u1.getId(), u1.getUsername());
        mockMvc.perform(get("/api/v1/sse/notifications")
                .cookie(new Cookie(JwtAuthFilter.SSE_COOKIE, u1Token)))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/sse/notifications"))
            .andExpect(status().isUnauthorized());
    }

    private Event createEvent(Long userId, String title) {
        Event e = new Event(title, BASE_NOW.plusHours(1), BASE_NOW.plusHours(2));
        e.setUserId(userId);
        return eventApplicationService.create(e);
    }

    private static Category cat(Long userId, String name) {
        Category c = new Category(name, "#3b82f6");
        c.setUserId(userId);
        return c;
    }

    private static Tag tag(Long userId, String name) {
        Tag t = new Tag(name, "#10b981");
        t.setUserId(userId);
        return t;
    }

    private static Task task(Long userId, String title) {
        Task t = new Task();
        t.setUserId(userId);
        t.setTitle(title);
        return t;
    }
}
