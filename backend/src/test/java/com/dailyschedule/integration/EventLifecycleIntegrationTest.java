package com.dailyschedule.integration;

import com.dailyschedule.application.event.EventApplicationService;
import com.dailyschedule.application.pet.PetCompanion;
import com.dailyschedule.domain.event.Event;
import com.dailyschedule.domain.event.EventRepository;
import com.dailyschedule.domain.event.EventStatus;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetSpecies;
import com.dailyschedule.domain.tag.Tag;
import com.dailyschedule.domain.tag.TagRepository;
import com.dailyschedule.domain.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventLifecycleIntegrationTest extends BackendIntegrationTestSupport {

    @Autowired
    private EventApplicationService eventApplicationService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private PetCompanion petCompanion;

    @Test
    void update_plannedToCompleted_grantsReward() {
        User user = seedUser("evt_complete_u1");
        petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "咪咪");
        Event event = createPlannedEvent(user.getId(), "周会", BASE_NOW.plusHours(1));

        Event patch = new Event();
        patch.setStatus(EventStatus.COMPLETED);
        Event updated = eventApplicationService.update(event.getId(), patch, user.getId());

        assertThat(updated.getStatus()).isEqualTo(EventStatus.COMPLETED);
        Pet profile = petCompanion.getProfile(user.getId());
        assertThat(profile.getCoins()).isEqualTo(120);
        assertThat(profile.getExperience()).isEqualTo(30);
    }

    @Test
    void update_recompleted_skipsDuplicateReward() {
        User user = seedUser("evt_recomplete_u1");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "招财");
        Event event = createPlannedEvent(user.getId(), "复盘会", BASE_NOW.plusHours(2));

        Event complete = new Event();
        complete.setStatus(EventStatus.COMPLETED);
        eventApplicationService.update(event.getId(), complete, user.getId());

        // COMPLETED -> COMPLETED 再次更新同样不触发奖励
        Event stayCompleted = new Event();
        stayCompleted.setTitle("复盘会-补充纪要");
        stayCompleted.setStatus(EventStatus.COMPLETED);
        eventApplicationService.update(event.getId(), stayCompleted, user.getId());
        assertThat(petCompanion.getProfile(user.getId()).getCoins()).isEqualTo(120);

        Event reopen = new Event();
        reopen.setStatus(EventStatus.PLANNED);
        eventApplicationService.update(event.getId(), reopen, user.getId());

        eventApplicationService.update(event.getId(), complete, user.getId());

        assertThat(petCompanion.getProfile(user.getId()).getCoins()).isEqualTo(120);
        Integer rewards = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM pet_rewards WHERE pet_id = ?", Integer.class, pet.getId()
        );
        assertThat(rewards).isEqualTo(1);
    }

    @Test
    void create_overlappingPlanned_returns400() throws Exception {
        User user = seedUser("evt_create_conflict");
        Event existing = createPlannedEvent(user.getId(), "已有会议", BASE_NOW.plusHours(1));

        mockMvc.perform(post("/api/v1/events")
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "重叠会议",
                      "startTime": "%s",
                      "endTime": "%s"
                    }
                    """.formatted(existing.getStartTime().plusMinutes(30), existing.getEndTime().plusMinutes(30))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void delete_planned_grantsCancellationPenalty() {
        User user = seedUser("evt_del_planned");
        petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "雪球");
        Event event = createPlannedEvent(user.getId(), "待取消日程", BASE_NOW.plusHours(3));

        eventApplicationService.delete(event.getId(), user.getId());

        assertThat(eventRepository.findById(event.getId())).isEmpty();
        assertThat(petCompanion.getProfile(user.getId()).getMood()).isEqualTo(90);
    }

    @Test
    void delete_completed_noPenalty() {
        User user = seedUser("evt_del_completed");
        petCompanion.adopt(user.getId(), PetSpecies.SHIBA_INU, "奶糖");
        Event event = createPlannedEvent(user.getId(), "已完成日程", BASE_NOW.plusHours(3));

        Event complete = new Event();
        complete.setStatus(EventStatus.COMPLETED);
        eventApplicationService.update(event.getId(), complete, user.getId());

        eventApplicationService.delete(event.getId(), user.getId());

        assertThat(petCompanion.getProfile(user.getId()).getMood()).isEqualTo(100);
        assertThat(petCompanion.getProfile(user.getId()).getCoins()).isEqualTo(120);
    }

    @Test
    void putEvent_overlappingTime_updatesWithoutConflictError() throws Exception {
        User user = seedUser("evt_put_overlap");
        Event first = createPlannedEvent(user.getId(), "时段A", BASE_NOW.plusHours(1));
        Event second = createPlannedEvent(user.getId(), "时段B", BASE_NOW.plusHours(3));

        mockMvc.perform(put("/api/v1/events/{id}", second.getId())
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "时段B",
                      "startTime": "%s",
                      "endTime": "%s"
                    }
                    """.formatted(first.getStartTime(), first.getEndTime())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.startTime").isNotEmpty());
    }

    @Test
    void putEvent_partialUpdate_preservesUntouchedFields() throws Exception {
        User user = seedUser("evt_put_partial");
        Event created = new Event("原标题", BASE_NOW.plusHours(1), BASE_NOW.plusHours(2));
        created.setUserId(user.getId());
        created.setDescription("原描述");
        created.setLocation("301 会议室");
        created.setColor("#3b82f6");
        created.setReminderMinutes(15);
        created = eventApplicationService.create(created);

        mockMvc.perform(put("/api/v1/events/{id}", created.getId())
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "新标题",
                      "startTime": "%s",
                      "endTime": "%s"
                    }
                    """.formatted(created.getStartTime(), created.getEndTime())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("新标题"))
            .andExpect(jsonPath("$.description").value("原描述"))
            .andExpect(jsonPath("$.location").value("301 会议室"))
            .andExpect(jsonPath("$.color").value("#3b82f6"))
            .andExpect(jsonPath("$.reminderMinutes").value(15));
    }

    @Test
    void putEvent_omittedTagIds_preservesExistingTagsInH2() throws Exception {
        User user = seedUser("evt_put_keep_tags");
        Tag t1 = tagRepository.save(tagOf(user.getId(), "深度工作", "#ef4444"));
        Tag t2 = tagRepository.save(tagOf(user.getId(), "重要", "#f59e0b"));

        Event created = new Event("带标签日程", BASE_NOW.plusHours(4), BASE_NOW.plusHours(5));
        created.setUserId(user.getId());
        created.setTagIds(Set.of(t1.getId(), t2.getId()));
        created = eventApplicationService.create(created);

        // JSON 显式省略 tagIds 字段，验证 OpenAPI 生成的 @Nullable tagIds 不抹除已有标签
        mockMvc.perform(put("/api/v1/events/{id}", created.getId())
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "只改标题不动标签",
                      "startTime": "%s",
                      "endTime": "%s"
                    }
                    """.formatted(created.getStartTime(), created.getEndTime())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("只改标题不动标签"))
            .andExpect(jsonPath("$.tags.length()").value(2));

        Integer tagCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM event_tag WHERE event_id = ?", Integer.class, created.getId()
        );
        assertThat(tagCount).isEqualTo(2);
    }

    @Test
    void putEvent_emptyOrNewTagIds_clearsOrReplacesTagsInH2() throws Exception {
        User user = seedUser("evt_put_replace_tags");
        Tag t1 = tagRepository.save(tagOf(user.getId(), "标签一", "#10b981"));
        Tag t2 = tagRepository.save(tagOf(user.getId(), "标签二", "#6366f1"));

        Event created = new Event("标签替换测试", BASE_NOW.plusHours(6), BASE_NOW.plusHours(7));
        created.setUserId(user.getId());
        created.setTagIds(Set.of(t1.getId()));
        created = eventApplicationService.create(created);

        // 显式替换为 t2
        mockMvc.perform(put("/api/v1/events/{id}", created.getId())
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "标签替换测试",
                      "startTime": "%s",
                      "endTime": "%s",
                      "tagIds": [%d]
                    }
                    """.formatted(created.getStartTime(), created.getEndTime(), t2.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tags.length()").value(1))
            .andExpect(jsonPath("$.tags[0].id").value(t2.getId()));

        // 显式传空数组清空
        mockMvc.perform(put("/api/v1/events/{id}", created.getId())
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "标签替换测试",
                      "startTime": "%s",
                      "endTime": "%s",
                      "tagIds": []
                    }
                    """.formatted(created.getStartTime(), created.getEndTime())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tags.length()").value(0));

        Integer tagCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM event_tag WHERE event_id = ?", Integer.class, created.getId()
        );
        assertThat(tagCount).isZero();
    }

    private Event createPlannedEvent(Long userId, String title, LocalDateTime start) {
        Event event = new Event(title, start, start.plusHours(1));
        event.setUserId(userId);
        return eventApplicationService.create(event);
    }

    private static Tag tagOf(Long userId, String name, String color) {
        Tag tag = new Tag(name, color);
        tag.setUserId(userId);
        return tag;
    }
}
