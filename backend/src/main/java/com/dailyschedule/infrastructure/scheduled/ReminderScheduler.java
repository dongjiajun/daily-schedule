package com.dailyschedule.infrastructure.scheduled;

import com.dailyschedule.application.notification.ReminderDelivery;
import com.dailyschedule.domain.event.EventRepository;
import com.dailyschedule.domain.notification.Reminder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时触发日程提醒扫描，全流程委托 {@link ReminderDelivery} 处理窗口判定、异步隔离与安全标记。
 */
@Component
public class ReminderScheduler {

    private final EventRepository eventRepository;
    private final ReminderDelivery reminderDelivery;

    public ReminderScheduler(EventRepository eventRepository, ReminderDelivery reminderDelivery) {
        this.eventRepository = eventRepository;
        this.reminderDelivery = reminderDelivery;
    }

    @Scheduled(fixedDelay = 30_000)
    public void checkReminders() {
        reminderDelivery.deliverDue(
            window -> eventRepository.findUpcoming(window.from(), window.to()),
            e -> Reminder.forEvent(
                e.getId(), e.getUserId(), e.getTitle(),
                e.getStartTime(), e.getReminderMinutes(), e.getLastRemindedAt(), e.getLocation()
            ),
            (event, sentAt) -> eventRepository.markReminded(event.getId(), sentAt)
        );
    }
}
