package ru.enetoriator.praxis_arcana.client;

import ru.enetoriator.praxis_arcana.client.network.AspectClientNetwork;
import ru.enetoriator.praxis_arcana.client.network.GemClientNetwork;
import ru.enetoriator.praxis_arcana.client.network.SkillClientNetwork;

public final class ClientNetworking {

    private ClientNetworking() {}

    public static void initialize() {
        AspectClientNetwork.register();
        SkillClientNetwork.register();
        GemClientNetwork.register();
    }
}