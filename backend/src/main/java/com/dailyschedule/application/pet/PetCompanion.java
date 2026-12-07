package com.dailyschedule.application.pet;

import com.dailyschedule.domain.pet.DecayPolicy;
import com.dailyschedule.domain.pet.InteractionType;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetAccessoryRepository;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PetDomainException;
import com.dailyschedule.domain.pet.PetInteraction;
import com.dailyschedule.domain.pet.PetInteractionRepository;
import com.dailyschedule.domain.pet.PetRepository;
import com.dailyschedule.domain.pet.PetSpecies;
import com.dailyschedule.domain.pet.PurchaseOutcome;
import com.dailyschedule.domain.pet.ShopItem;
import com.dailyschedule.domain.pet.ShopItemType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 宠物主人操作与定时衰减深模块（全入口显式接收 {@code userId}，零线程局部安全上下文依赖）。
 */
@Service
public class PetCompanion {

    private final PetRepository petRepository;
    private final PetAccessoryRepository accessoryRepository;
    private final PetInteractionRepository interactionRepository;
    private final DecayPolicy decayPolicy;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public PetCompanion(PetRepository petRepository,
                        PetAccessoryRepository accessoryRepository,
                        PetInteractionRepository interactionRepository,
                        DecayPolicy decayPolicy,
                        Clock clock,
                        TransactionTemplate transactionTemplate) {
        this.petRepository = petRepository;
        this.accessoryRepository = accessoryRepository;
        this.interactionRepository = interactionRepository;
        this.decayPolicy = decayPolicy;
        this.clock = clock;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional
    public Pet adopt(Long userId, PetSpecies species, String name) {
        Objects.requireNonNull(userId, "userId 不能为空");
        if (petRepository.findByUserId(userId).isPresent()) {
            throw new PetDomainException.AlreadyExists("已有宠物，不可重复创建");
        }
        Pet pet = Pet.adopt(userId, species, name, LocalDateTime.now(clock));
        return petRepository.save(pet);
    }

    @Transactional(readOnly = true)
    public Pet getProfile(Long userId) {
        return loadPet(userId);
    }

    @Transactional
    public Pet rename(Long userId, String name) {
        Pet pet = loadPet(userId);
        pet.rename(name);
        return petRepository.save(pet);
    }

    @Transactional
    public PetDelta play(Long userId) {
        Pet pet = loadPet(userId);
        PetDelta delta = pet.play(LocalDateTime.now(clock));
        interactionRepository.save(PetInteraction.of(pet.getId(), InteractionType.PLAY, delta));
        petRepository.save(pet);
        return delta;
    }

    @Transactional
    public PetDelta feed(Long userId) {
        return feedInternal(userId, null);
    }

    @Transactional
    public PetDelta feed(Long userId, Long foodItemId) {
        return feedInternal(userId, foodItemId);
    }

    @Transactional(readOnly = true)
    public List<ShopItem> listShopItems() {
        return accessoryRepository.findAllShopItems();
    }

    @Transactional
    public PurchaseOutcome buy(Long userId, Long itemId) {
        return buyInternal(userId, itemId, 1);
    }

    @Transactional
    public PurchaseOutcome buy(Long userId, Long itemId, int quantity) {
        return buyInternal(userId, itemId, quantity);
    }

    @Transactional
    public void unequipAccessory(Long userId) {
        Pet pet = loadPet(userId);
        petRepository.clearCurrentAccessory(pet.getId());
        pet.unequip();
    }

    /**
     * 非全局大事务逐只计算时间衰减并落库，避免全表长锁。
     */
    public int decayAll() {
        List<Pet> pets = petRepository.findAllForDecay();
        if (pets.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = 0;
        for (Pet pet : pets) {
            if (pet.applyDecay(decayPolicy, now)) {
                transactionTemplate.executeWithoutResult(status -> petRepository.save(pet));
                updated++;
            }
        }
        return updated;
    }

    private PetDelta feedInternal(Long userId, Long foodItemId) {
        Pet pet = loadPet(userId);
        ShopItem food = resolveFood(foodItemId);
        PetDelta delta = pet.feed(food, LocalDateTime.now(clock));
        interactionRepository.save(PetInteraction.of(pet.getId(), InteractionType.FEED, delta));
        petRepository.save(pet);
        return delta;
    }

    private PurchaseOutcome buyInternal(Long userId, Long itemId, int quantity) {
        Pet pet = loadPet(userId);
        ShopItem item = accessoryRepository.findById(itemId)
            .orElseThrow(() -> new PetDomainException.ItemNotFound("物品不存在: " + itemId));
        PurchaseOutcome outcome = pet.purchase(item, quantity, LocalDateTime.now(clock));
        petRepository.save(pet);
        return outcome;
    }

    private ShopItem resolveFood(Long foodItemId) {
        if (foodItemId == null) {
            return accessoryRepository.findAllShopItems().stream()
                .filter(i -> i.getItemType() == ShopItemType.FOOD)
                .findFirst()
                .orElseThrow(() -> new PetDomainException.NoFoodAvailable("商店中没有可用的食物"));
        }
        return accessoryRepository.findById(foodItemId)
            .orElseThrow(() -> new PetDomainException.ItemNotFound("物品不存在: " + foodItemId));
    }

    private Pet loadPet(Long userId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        return petRepository.findByUserId(userId)
            .orElseThrow(() -> new PetDomainException.NotFound("请先创建宠物"));
    }
}
