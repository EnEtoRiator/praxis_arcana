package ru.enetoriator.praxis_arcana.entity;

import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;

public class ArcanistDispatcher {

    private static final AzCommand IDLE_CMD =
            AzCommand.create("base_controller", "idle", AzPlayBehaviors.LOOP);
    private static final AzCommand WALK_CMD =
            AzCommand.create("base_controller", "walk", AzPlayBehaviors.LOOP);
    private static final AzCommand INTERACT_CMD =
            AzCommand.create("action_controller", "interact", AzPlayBehaviors.PLAY_ONCE);
    private static final AzCommand CAST_CMD =
            AzCommand.create("action_controller", "cast", AzPlayBehaviors.PLAY_ONCE);

    private final ArcanistEntity entity;

    public ArcanistDispatcher(ArcanistEntity entity) {
        this.entity = entity;
    }

    public void idle() {
        IDLE_CMD.sendForEntity(this.entity);
    }

    public void walk() {
        WALK_CMD.sendForEntity(this.entity);
    }

    public void interact() {
        INTERACT_CMD.sendForEntity(this.entity);
    }

    public void cast() {
        CAST_CMD.sendForEntity(this.entity);
    }
}