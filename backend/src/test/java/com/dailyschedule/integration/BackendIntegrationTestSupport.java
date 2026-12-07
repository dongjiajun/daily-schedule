package com.dailyschedule.integration;

import com.dailyschedule.domain.user.PasswordHasher;
import com.dailyschedule.domain.user.User;
import com.dailyschedule.domain.user.UserRepository;
import com.dailyschedule.domain.user.WechatAuthPort;
import com.dailyschedule.infrastructure.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ConcurrentTaskExecutor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 单上下文 H2（MODE=MySQL）垂直切片集成测试基类：
 * 所有 *IntegrationTest 继承本类以共享同一 Spring ApplicationContext，
 * 仅对外部端口 WechatAuthPort 使用 @MockitoBean，并覆盖可确定步进的 Clock 与同步派发执行器。
 */
@SpringBootTest(properties = "spring.main.allow-bean-definition-overriding=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BackendIntegrationTestSupport.IntegrationTestConfig.class)
public abstract class BackendIntegrationTestSupport {

    protected static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    protected static final LocalDateTime BASE_NOW = LocalDateTime.of(2026, 7, 21, 10, 0, 0);

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected MutableClock mutableClock;

    @Autowired
    protected AsyncTaskExecutor reminderDispatchExecutor;

    @Autowired
    protected TransactionTemplate transactionTemplate;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected PasswordHasher passwordHasher;

    @Autowired
    protected JwtUtil jwtUtil;

    @MockitoBean
    protected WechatAuthPort wechatAuthPort;

    @BeforeEach
    void resetIntegrationState() {
        SecurityContextHolder.clearContext();
        mutableClock.setNow(BASE_NOW);
        cleanMutableTables();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /** 清理可变业务表（保留只读种子表 pet_accessories）。 */
    protected void cleanMutableTables() {
        jdbcTemplate.execute("DELETE FROM pet_interactions");
        jdbcTemplate.execute("DELETE FROM pet_rewards");
        jdbcTemplate.execute("DELETE FROM pets");
        jdbcTemplate.execute("DELETE FROM event_tag");
        jdbcTemplate.execute("DELETE FROM event");
        jdbcTemplate.execute("DELETE FROM task_tags");
        jdbcTemplate.execute("DELETE FROM tasks");
        jdbcTemplate.execute("DELETE FROM category");
        jdbcTemplate.execute("DELETE FROM tag");
        jdbcTemplate.execute("DELETE FROM `user`");
    }

    protected User seedUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setDisplayName(username);
        user.setPasswordHash(passwordHasher.hash("Password123!"));
        return userRepository.save(user);
    }

    protected String bearer(User user) {
        return "Bearer " + jwtUtil.generateAccessToken(user.getId(), user.getUsername());
    }

    @TestConfiguration
    public static class IntegrationTestConfig {

        @Bean
        @Primary
        public MutableClock mutableClock() {
            return new MutableClock(BASE_NOW.atZone(SHANGHAI).toInstant(), SHANGHAI);
        }

        @Bean(name = "reminderDispatchExecutor")
        @Primary
        public AsyncTaskExecutor reminderDispatchExecutor() {
            // 同步执行确保确定性且仍可验证调用链路是否处于非事务状态
            return new ConcurrentTaskExecutor(Runnable::run);
        }
    }

    public static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;
        private final ZoneId zone;

        public MutableClock(Instant initial, ZoneId zone) {
            this.current = new AtomicReference<>(initial);
            this.zone = zone;
        }

        public void setNow(LocalDateTime dateTime) {
            current.set(dateTime.atZone(zone).toInstant());
        }

        public void advance(Duration duration) {
            current.updateAndGet(inst -> inst.plus(duration));
        }

        public LocalDateTime localNow() {
            return LocalDateTime.ofInstant(current.get(), zone);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(current.get(), zone);
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
