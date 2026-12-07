package com.dailyschedule.api.controller;

import com.dailyschedule.api.assembler.PetAssembler;
import com.dailyschedule.api.generated.api.PetsApi;
import com.dailyschedule.api.generated.api.ShopApi;
import com.dailyschedule.api.generated.dto.*;
import com.dailyschedule.application.pet.PetCompanion;
import com.dailyschedule.application.pet.PetRewards;
import com.dailyschedule.domain.pet.InteractionType;
import com.dailyschedule.domain.pet.Pet;
import com.dailyschedule.domain.pet.PetDelta;
import com.dailyschedule.domain.pet.PetSpecies;
import com.dailyschedule.domain.pet.PurchaseOutcome;
import com.dailyschedule.domain.pet.RewardOutcome;
import com.dailyschedule.domain.pet.RewardSource;
import com.dailyschedule.infrastructure.security.CurrentUserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PetController implements PetsApi, ShopApi {

    private static final Logger log = LoggerFactory.getLogger(PetController.class);

    private final PetCompanion petCompanion;
    private final PetRewards petRewards;
    private final CurrentUserService currentUserService;

    public PetController(PetCompanion petCompanion,
                         PetRewards petRewards,
                         CurrentUserService currentUserService) {
        this.petCompanion = petCompanion;
        this.petRewards = petRewards;
        this.currentUserService = currentUserService;
    }

    @Override
    @ResponseStatus(HttpStatus.CREATED)
    public PetProfile createPet(@Valid CreatePetRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("createPet: userId={} species={} name={}", userId, request.getSpecies(), request.getName());
        PetSpecies species = PetSpecies.valueOf(request.getSpecies().name());
        Pet pet = petCompanion.adopt(userId, species, request.getName());
        return PetAssembler.toPetProfile(pet);
    }

    @Override
    public PetProfile getMyPet() {
        Long userId = currentUserService.getCurrentUserId();
        log.info("getMyPet: userId={}", userId);
        return PetAssembler.toPetProfile(petCompanion.getProfile(userId));
    }

    @Override
    public PetProfile updatePet(@Valid UpdatePetRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("updatePet: userId={} name={}", userId, request.getName());
        return PetAssembler.toPetProfile(petCompanion.rename(userId, request.getName()));
    }

    @Override
    public InteractionResult interactWithPet(@Valid InteractRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("interactWithPet: userId={} type={} itemId={}", userId, request.getType(), request.getItemId());
        InteractionType type = InteractionType.valueOf(request.getType().name());
        PetDelta delta = switch (type) {
            case PLAY -> petCompanion.play(userId);
            case FEED -> request.getItemId() == null
                ? petCompanion.feed(userId)
                : petCompanion.feed(userId, request.getItemId());
        };
        return PetAssembler.toInteractionResultDto(delta);
    }

    @Override
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unequipAccessory() {
        Long userId = currentUserService.getCurrentUserId();
        log.info("unequipAccessory: userId={}", userId);
        petCompanion.unequipAccessory(userId);
    }

    @Override
    public RewardResult grantPetReward(@Valid GrantRewardRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("grantPetReward: userId={} source={} refId={}", userId, request.getSource(), request.getRefId());
        RewardSource source = RewardSource.valueOf(request.getSource().name());
        RewardOutcome outcome = petRewards.grant(userId, source, request.getRefId());
        return PetAssembler.toRewardResultDto(outcome);
    }

    @Override
    public List<ShopItem> getShopItems() {
        log.info("getShopItems");
        return petCompanion.listShopItems().stream()
            .map(PetAssembler::toShopItemDto)
            .toList();
    }

    @Override
    public PurchaseResult purchaseItem(@Valid PurchaseRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        log.info("purchaseItem: userId={} itemId={} quantity={}", userId, request.getItemId(), request.getQuantity());
        PurchaseOutcome outcome = request.getQuantity() == null
            ? petCompanion.buy(userId, request.getItemId())
            : petCompanion.buy(userId, request.getItemId(), request.getQuantity());
        return PetAssembler.toPurchaseResultDto(outcome);
    }
}
