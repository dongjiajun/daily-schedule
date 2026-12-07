package com.dailyschedule.domain.notification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderWindowPolicyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 5, 10, 9, 0, 0);
    private final ReminderWindowPolicy policy = ReminderWindowPolicy.DEFAULT;

    @Test
    @DisplayName("前导 30s 与滞后 120s 补发窗口内触发")
    void isDue_insideLeadAndCatchUpGrace_returnsTrue() {
        Reminder lead = sampleReminder(NOW.plusSeconds(15), null);
        Reminder catchUp = sampleReminder(NOW.minusSeconds(90), null);

        assertThat(policy.isDue(lead, NOW)).isTrue();
        assertThat(policy.isDue(catchUp, NOW)).isTrue();
    }

    @Test
    @DisplayName("窗口外（未到前导或超出 120s 补发）与已提醒均跳过")
    void isDue_outsideWindow_returnsFalse() {
        Reminder tooEarly = sampleReminder(NOW.plusSeconds(45), null);
        Reminder tooLate = sampleReminder(NOW.minusSeconds(121), null);
        Reminder reminded = sampleReminder(NOW, NOW.plusSeconds(2));

        assertThat(policy.isDue(tooEarly, NOW)).isFalse();
        assertThat(policy.isDue(tooLate, NOW)).isFalse();
        assertThat(policy.isDue(reminded, NOW)).isFalse();
    }

    @Test
    @DisplayName("前导边界 +30s 与补发边界 -120s 精准命中")
    void isDue_exactLeadAndGraceBoundaries_returnsTrue() {
        Reminder atLeadEdge = sampleReminder(NOW.plusSeconds(30), null);
        Reminder atGraceEdge = sampleReminder(NOW.minusSeconds(120), null);
        Reminder oldReminderYesterday = sampleReminder(NOW, NOW.minusDays(1));

        assertThat(policy.isDue(atLeadEdge, NOW)).isTrue();
        assertThat(policy.isDue(atGraceEdge, NOW)).isTrue();
        assertThat(policy.isDue(oldReminderYesterday, NOW)).isTrue();
    }

    @Test
    @DisplayName("存在 scheduledAt 且 remindAt < scheduledAt 时，now > scheduledAt 停止触发")
    void isDue_pastScheduledAtWhenRemindBeforeStart_returnsFalse() {
        LocalDateTime scheduledAt = NOW; // 09:00:00
        LocalDateTime remindAt = scheduledAt.minusMinutes(1); // 08:59:00
        Reminder reminder = new Reminder(
            "EVENT",
            "43",
            1L,
            new ReminderPayload.EventReminderPayload(43L, "晨会", scheduledAt, 1, null),
            remindAt,
            null
        );

        assertThat(policy.isDue(reminder, scheduledAt)).isTrue();
        assertThat(policy.isDue(reminder, scheduledAt.plusSeconds(30))).isFalse();
    }

    @Test
    @DisplayName("reminderMinutes=0（remindAt == scheduledAt）在 120s 补发窗内仍可触发")
    void isDue_zeroReminderMinutesInsideGrace_returnsTrue() {
        LocalDateTime scheduledAt = NOW; // 09:00:00
        Reminder zeroOffset = new Reminder(
            "EVENT",
            "44",
            1L,
            new ReminderPayload.EventReminderPayload(44L, "准点提醒", scheduledAt, 0, null),
            scheduledAt,
            null
        );

        assertThat(policy.isDue(zeroOffset, scheduledAt.plusSeconds(60))).isTrue();
        assertThat(policy.isDue(zeroOffset, scheduledAt.plusSeconds(121))).isFalse();
    }

    private static Reminder sampleReminder(LocalDateTime remindAt, LocalDateTime lastRemindedAt) {
        return new Reminder(
            "EVENT",
            "42",
            1L,
            new ReminderPayload.EventReminderPayload(42L, "周会", remindAt.plusMinutes(15), 15, null),
            remindAt,
            lastRemindedAt
        );
    }
}
