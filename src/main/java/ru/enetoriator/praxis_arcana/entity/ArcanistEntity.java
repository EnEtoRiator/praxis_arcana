package ru.enetoriator.praxis_arcana.entity;

import mod.azure.azurelib.util.MoveAnalysis;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class ArcanistEntity extends PathfinderMob {

    public final ArcanistDispatcher dispatcher;
    public final MoveAnalysis moveAnalysis;

    private boolean wasMoving = false;
    private boolean clientAnimStarted = false;

    public ArcanistEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.dispatcher = new ArcanistDispatcher(this);
        this.moveAnalysis = new MoveAnalysis(this);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 0.55));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        this.moveAnalysis.update();

        if (this.level().isClientSide()) {
            if (!this.clientAnimStarted) {
                this.clientAnimStarted = true;
                this.dispatcher.idle();
            }
            return;
        }

        boolean isMoving = this.moveAnalysis.isMovingHorizontally()
                || this.getNavigation().isInProgress();
        if (isMoving != this.wasMoving) {
            this.wasMoving = isMoving;
            if (isMoving) {
                this.dispatcher.walk();
            } else {
                this.dispatcher.idle();
            }
        }
    }

    public void performCast() {
        if (!this.level().isClientSide()) {
            this.dispatcher.cast();
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (!this.level().isClientSide()) {
            this.getLookControl().setLookAt(player, 30.0F, 30.0F);
            this.dispatcher.interact();
            this.level().playSound(
                    null,
                    this.getX(), this.getY(), this.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.NEUTRAL,
                    0.8F,
                    0.95F
            );
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}