package com.dailyschedule.application.event;

import com.dailyschedule.application.pet.PetRewards;
import com.dailyschedule.domain.event.Event;
import com.dailyschedule.domain.event.EventFilter;
import com.dailyschedule.domain.event.EventRepository;
import com.dailyschedule.domain.event.EventStatus;
import com.dailyschedule.domain.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EventApplicationService {

    private final EventRepository eventRepository;
    private final PetRewards petRewards;

    public EventApplicationService(EventRepository eventRepository, PetRewards petRewards) {
        this.eventRepository = eventRepository;
        this.petRewards = petRewards;
    }

    public PagedEvents listByRange(LocalDateTime start, LocalDateTime end, Long userId,
                                   EventFilter filter, int page, int size) {
        List<Event> events = eventRepository.findByRange(start, end, userId, filter, page, size);
        long total = eventRepository.countByRange(start, end, userId, filter);
        return new PagedEvents(events, total, page, size);
    }

    public Event getById(Long id, Long userId) {
        return eventRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new ResourceNotFoundException("日程不存在: " + id));
    }

    @Transactional
    public Event create(Event event) {
        if (!event.isValid()) {
            throw new IllegalArgumentException("日程数据不合法：标题和时间为必填");
        }
        List<Event> existing = eventRepository.findByRange(
            event.getStartTime().minusMinutes(1), event.getEndTime().plusMinutes(1),
            event.getUserId(), EventFilter.NONE, 1, 1000);
        if (event.hasConflictWith(existing)) {
            throw new IllegalArgumentException("该时段已有其他日程，请调整时间");
        }
        return eventRepository.save(event);
    }

    @Transactional
    public Event update(Long id, Event data, Long userId) {
        Event existing = getById(id, userId);
        EventStatus previousStatus = existing.getStatus();
        existing.update(data);
        if (!existing.isValid()) {
            throw new IllegalArgumentException("更新后日程数据不合法");
        }
        Event saved = eventRepository.save(existing);

        if (saved.getStatus() == EventStatus.COMPLETED && previousStatus != EventStatus.COMPLETED) {
            petRewards.onEventCompleted(userId, id);
        }
        return saved;
    }

    @Transactional
    public void delete(Long id, Long userId) {
        Event existing = getById(id, userId);
        eventRepository.delete(id);

        if (existing.getStatus() != EventStatus.COMPLETED) {
            petRewards.onEventCancelled(userId, id);
        }
    }

    public record PagedEvents(List<Event> events, long total, int page, int size) {}
}
