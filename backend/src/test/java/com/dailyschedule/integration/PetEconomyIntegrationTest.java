package com.dailyschedule.integration;

import com.dailyschedule.application.pet.PetCompanion;
import com.dailyschedule.application.pet.PetRewards;
import com.dailyschedule.application.todo.TodoApplicationService;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetAccessoryRepository;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PetRepository;
import com.dailyschedule.domain.pet.PetReward;
import com.dailyschedule.domain.pet.PetRewardRepository;
import com.dailyschedule.domain.pet.PetSpecies;
import com.dailyschedule.domain.pet.PurchaseOutcome;
import com.dailyschedule.domain.pet.RewardOutcome;
import com.dailyschedule.domain.pet.RewardSource;
import com.dailyschedule.domain.task.Task;
import com.dailyschedule.domain.task.TaskRepository;
import com.dailyschedule.domain.task.TaskStatus;
import com.dailyschedule.domain.user.User;
import com.dailyschedule.infrastructure.scheduled.PetStatusScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PetEconomyIntegrationTest extends BackendIntegrationTestSupport {

    @Autowired
    private PetCompanion petCompanion;

    @Autowired
    private PetRewards petRewards;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private PetRewardRepository petRewardRepository;

    @Autowired
    private PetAccessoryRepository petAccessoryRepository;

    @Autowired
    private TodoApplicationService todoApplicationService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private PetStatusScheduler petStatusScheduler;

    @Test
    void tryClaim_enforcesUniqueIndexInH2() {
        User user = seedUser("pet_claim_u1");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "小橘");

        boolean first = petRewardRepository.tryClaim(
            PetReward.of(pet.getId(), RewardSource.EVENT_COMPLETED, "101", mutableClock.localNow())
        );
        boolean second = petRewardRepository.tryClaim(
            PetReward.of(pet.getId(), RewardSource.EVENT_COMPLETED, "101", mutableClock.localNow())
        );

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM pet_rewards WHERE pet_id = ?", Integer.class, pet.getId()
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    void grantReward_firstTime_insertsAndUpdatesPet() {
        User user = seedUser("pet_grant_u1");
        Pet adopted = petCompanion.adopt(user.getId(), PetSpecies.SHIBA_INU, "柴柴");

        RewardOutcome outcome = petRewards.onEventCompleted(user.getId(), 201L);

        assertThat(outcome).isInstanceOf(RewardOutcome.Granted.class);
        RewardOutcome.Granted granted = (RewardOutcome.Granted) outcome;
        assertThat(granted.coinChange()).isEqualTo(RewardSource.EVENT_COMPLETED.getCoinChange());
        assertThat(granted.newCoins()).isEqualTo(120);
        assertThat(granted.newExperience()).isEqualTo(30);

        Pet updated = petCompanion.getProfile(user.getId());
        assertThat(updated.getCoins()).isEqualTo(120);
        assertThat(updated.getExperience()).isEqualTo(30);
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM pet_rewards WHERE pet_id = ? AND ref_id = '201'",
            Integer.class, adopted.getId()
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    void grantReward_duplicateRefId_skipsWithoutRollbackOnly() {
        User user = seedUser("pet_dup_u1");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.SHIBA_INU, "团子");

        RewardOutcome[] outcomes = new RewardOutcome[2];
        transactionTemplate.executeWithoutResult(status -> {
            outcomes[0] = petRewards.grant(user.getId(), RewardSource.DAILY_CHECKIN, "2026-07-21");
            outcomes[1] = petRewards.grant(user.getId(), RewardSource.DAILY_CHECKIN, "2026-07-21");
            assertThat(status.isRollbackOnly()).isFalse();

            Task sideTask = new Task();
            sideTask.setUserId(user.getId());
            sideTask.setTitle("同事务后续写入");
            sideTask.applyDefaults(1);
            taskRepository.save(sideTask);
        });

        assertThat(outcomes[0]).isInstanceOf(RewardOutcome.Granted.class);
        assertThat(outcomes[1]).isEqualTo(
            new RewardOutcome.Skipped(RewardSource.DAILY_CHECKIN, RewardOutcome.SkipReason.ALREADY_GRANTED)
        );
        assertThat(petRepository.findById(pet.getId()).orElseThrow().getCoins()).isEqualTo(115);
        assertThat(taskRepository.findByUserId(user.getId(), null, null, null)).hasSize(1);
    }

    @Test
    void grantReward_noPet_returnsSkipped() {
        User user = seedUser("pet_none_u1");

        RewardOutcome outcome = petRewards.onEventCompleted(user.getId(), 999L);

        assertThat(outcome).isEqualTo(
            new RewardOutcome.Skipped(RewardSource.EVENT_COMPLETED, RewardOutcome.SkipReason.NO_PET)
        );
    }

    @Test
    void moveTask_intoDone_withoutSecurityContext_grantsReward() {
        User user = seedUser("pet_task_done");
        petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "阿花");

        Task task = new Task();
        task.setTitle("完成架构重构");
        Task saved = todoApplicationService.createTask(user.getId(), task);
        SecurityContextHolder.clearContext();

        Task moved = todoApplicationService.moveTask(user.getId(), saved.getId(), "DONE", 1);

        assertThat(moved.getStatus()).isEqualTo(TaskStatus.DONE);
        Pet profile = petCompanion.getProfile(user.getId());
        assertThat(profile.getCoins()).isEqualTo(110);
        assertThat(profile.getExperience()).isEqualTo(20);
    }

    @Test
    void moveTask_doneToDone_skipsReward() {
        User user = seedUser("pet_task_reorder");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "阿黄");

        Task task = new Task();
        task.setTitle("已完结任务");
        Task saved = todoApplicationService.createTask(user.getId(), task);
        todoApplicationService.moveTask(user.getId(), saved.getId(), "DONE", 1);

        todoApplicationService.moveTask(user.getId(), saved.getId(), "DONE", 2);

        assertThat(petCompanion.getProfile(user.getId()).getCoins()).isEqualTo(110);
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM pet_rewards WHERE pet_id = ?", Integer.class, pet.getId()
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    void moveTask_noPetUser_commitsTaskNormally() {
        User user = seedUser("pet_task_nopet");
        Task task = new Task();
        task.setTitle("无宠物任务");
        Task saved = todoApplicationService.createTask(user.getId(), task);

        Task moved = todoApplicationService.moveTask(user.getId(), saved.getId(), "DONE", 1);

        assertThat(moved.getStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(taskRepository.findByIdAndUserId(saved.getId(), user.getId()))
            .get().extracting(Task::getStatus).isEqualTo(TaskStatus.DONE);
    }

    @Test
    void tryClaim_firstReturnsTrue_secondReturnsFalse() {
        assertThat(petAccessoryRepository.findAllShopItems()).hasSizeGreaterThanOrEqualTo(17);

        User user = seedUser("pet_port_u1");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "卡皮");

        assertThat(petRewardRepository.tryClaim(
            PetReward.of(pet.getId(), RewardSource.TASK_COMPLETED, "t-1", mutableClock.localNow())
        )).isTrue();
        assertThat(petRewardRepository.tryClaim(
            PetReward.of(pet.getId(), RewardSource.TASK_COMPLETED, "t-1", mutableClock.localNow())
        )).isFalse();
    }

    @Test
    void companion_interactPurchaseAndUnequip_setsAccessoryNull() {
        User user = seedUser("pet_companion_u1");
        Pet pet = petCompanion.adopt(user.getId(), PetSpecies.ORANGE_CAT, "橘座");

        PetDelta playDelta = petCompanion.play(user.getId());
        assertThat(playDelta.hungerChange()).isEqualTo(-10);

        PetDelta feedDelta = petCompanion.feed(user.getId());
        assertThat(feedDelta.coinChange()).isEqualTo(-10);

        // id=7 为种子配饰「年兽皮肤」（price=80），当前金币 90 足够购买并装备
        PurchaseOutcome purchase = petCompanion.buy(user.getId(), 7L);
        assertThat(purchase.equippedAccessoryId()).isEqualTo(7L);
        assertThat(petCompanion.getProfile(user.getId()).getCurrentAccessory()).isEqualTo(7L);

        petCompanion.unequipAccessory(user.getId());

        assertThat(petCompanion.getProfile(user.getId()).getCurrentAccessory()).isNull();
        Long dbAccessory = jdbcTemplate.queryForObject(
            "SELECT current_accessory FROM pets WHERE id = ?", Long.class, pet.getId()
        );
        assertThat(dbAccessory).isNull();
    }

    @Test
    void companion_invalidFeedOrAccessoryQty_returns400() throws Exception {
        User user = seedUser("pet_badreq_u1");
        petCompanion.adopt(user.getId(), PetSpecies.SHIBA_INU, "旺财");

        mockMvc.perform(post("/api/v1/pets/me/interact")
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"type":"FEED","itemId":7}
                    """))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/shop/purchase")
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"itemId":7,"quantity":2}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void decayAll_updatesPetsOutsideSingleGlobalTx() {
        User u1 = seedUser("pet_decay_u1");
        User u2 = seedUser("pet_decay_u2");
        petCompanion.adopt(u1.getId(), PetSpecies.ORANGE_CAT, "猫一");
        petCompanion.adopt(u2.getId(), PetSpecies.SHIBA_INU, "犬二");

        mutableClock.advance(Duration.ofHours(2));
        petStatusScheduler.decayPets();

        Pet p1 = petCompanion.getProfile(u1.getId());
        Pet p2 = petCompanion.getProfile(u2.getId());
        assertThat(p1.getMood()).isEqualTo(98);
        assertThat(p1.getHunger()).isEqualTo(97);
        assertThat(p2.getMood()).isEqualTo(98);
        assertThat(p2.getHunger()).isEqualTo(97);
    }
}
