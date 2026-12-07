package com.dailyschedule.domain.event;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EventTest {

    private static final LocalDateTime T09 = LocalDateTime.of(2026, 5, 10, 9, 0);
    private static final LocalDateTime T10 = LocalDateTime.of(2026, 5, 10, 10, 0);
    private static final LocalDateTime T11 = LocalDateTime.of(2026, 5, 10, 11, 0);
    private static final LocalDateTime T12 = LocalDateTime.of(2026, 5, 10, 12, 0);

    @Test
    @DisplayName("hasConflictWith → 重叠与包含时段返回 true")
    void hasConflictWith_overlappingPlanned_returnsTrue() {
        Event candidate = planned(null, T09, T11);
        Event overlap = planned(1L, T10, T12);
        assertThat(candidate.hasConflictWith(List.of(overlap))).isTrue();
    }

    @Test
    @DisplayName("hasConflictWith → 完全包含时段返回 true")
    void hasConflictWith_containedPlanned_returnsTrue() {
        Event candidate = planned(null, T09, T12);
        Event inner = planned(2L, T10, T11);
        assertThat(candidate.hasConflictWith(List.of(inner))).isTrue();
    }

    @Test
    @DisplayName("hasConflictWith → 相邻时段返回 false")
    void hasConflictWith_adjacentPlanned_returnsFalse() {
        Event adjacent = planned(1L, T09, T10);
        Event candidate = planned(2L, T10, T11);
        assertThat(candidate.hasConflictWith(List.of(adjacent))).isFalse();
    }

    @Test
    @DisplayName("hasConflictWith → 同 ID 自身返回 false")
    void hasConflictWith_sameIdSelf_returnsFalse() {
        Event candidate = planned(2L, T10, T11);
        Event sameIdSelf = planned(2L, T10, T11);
        assertThat(candidate.hasConflictWith(List.of(sameIdSelf))).isFalse();
    }

    @Test
    @DisplayName("hasConflictWith → 覆盖 COMPLETED 事件返回 false")
    void hasConflictWith_completedEvent_returnsFalse() {
        Event candidate = planned(2L, T10, T11);
        Event completed = new Event("done", T10, T11);
        completed.setId(3L);
        completed.setStatus(EventStatus.COMPLETED);
        assertThat(candidate.hasConflictWith(List.of(completed))).isFalse();
    }

    @Test
    @DisplayName("hasConflictWith → 空列表返回 false")
    void hasConflictWith_emptyList_returnsFalse() {
        Event candidate = planned(2L, T10, T11);
        assertThat(candidate.hasConflictWith(List.of())).isFalse();
    }

    @Test
    @DisplayName("update → 缺省 tagIds (null) 保留既有标签，显式传空或新集合按语义替换")
    void update_tagIdsNullVsExplicitEmptyOrSet() {
        Event existing = planned(10L, T09, T10);
        existing.setTagIds(Set.of(1L, 2L));

        Event omitTags = new Event();
        omitTags.setTitle("新标题");
        assertThat(omitTags.getTagIds()).isNull();
        existing.update(omitTags);
        assertThat(existing.getTitle()).isEqualTo("新标题");
        assertThat(existing.getTagIds()).containsExactlyInAnyOrder(1L, 2L);

        Event clearTags = new Event();
        clearTags.setTagIds(Set.of());
        existing.update(clearTags);
        assertThat(existing.getTagIds()).isEmpty();

        Event replaceTags = new Event();
        replaceTags.setTagIds(Set.of(3L));
        existing.update(replaceTags);
        assertThat(existing.getTagIds()).containsExactly(3L);
    }

    private static Event planned(Long id, LocalDateTime start, LocalDateTime end) {
        Event e = new Event("会议", start, end);
        e.setId(id);
        e.setStatus(EventStatus.PLANNED);
        return e;
    }
}
