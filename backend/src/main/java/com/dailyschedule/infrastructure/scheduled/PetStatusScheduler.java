package com.dailyschedule.infrastructure.scheduled;

import com.dailyschedule.application.pet.PetCompanion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PetStatusScheduler {

    private static final Logger log = LoggerFactory.getLogger(PetStatusScheduler.class);

    private final PetCompanion petCompanion;

    public PetStatusScheduler(PetCompanion petCompanion) {
        this.petCompanion = petCompanion;
    }

    @Scheduled(fixedRateString = "${pet.decay.intervalMs:600000}")
    public void decayPets() {
        int updated = petCompanion.decayAll();
        if (updated > 0) {
            log.debug("Pet decay: {} pets updated", updated);
        }
    }
}
