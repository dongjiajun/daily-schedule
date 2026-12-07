package com.dailyschedule.infrastructure.config;

import com.dailyschedule.domain.pet.DecayPolicy;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 宠物领域策略配置装配（将 Spring 配置绑定隔离在基础设施层，保持 domain/pet 纯 Java）。
 */
@Configuration
@EnableConfigurationProperties(PetConfig.PetDecayProperties.class)
public class PetConfig {

    @ConfigurationProperties(prefix = "pet.decay")
    public record PetDecayProperties(
        @DefaultValue("1.0") double moodPerHour,
        @DefaultValue("1.5") double hungerPerHour
    ) {}

    @Bean
    public DecayPolicy decayPolicy(PetDecayProperties props) {
        return new DecayPolicy(props.moodPerHour(), props.hungerPerHour());
    }
}
