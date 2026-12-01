package ru.enetoriator.praxis_arcana.network;

import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.network.aspect.AspectNetworkModule;
import ru.enetoriator.praxis_arcana.network.gem.GemNetworkModule;
import ru.enetoriator.praxis_arcana.network.skill.SkillNetworkModule;

public final class ModNetworking {

    private ModNetworking() {}

    public static void initialize() {
        AspectNetworkModule.register();
        SkillNetworkModule.register();
        GemNetworkModule.register();
        PlayerNetworkSync.register();

        PraxisArcana.LOGGER.info("[ModNetworking] Сетевые модули Praxis Arcana зарегистрированы.");
    }
}