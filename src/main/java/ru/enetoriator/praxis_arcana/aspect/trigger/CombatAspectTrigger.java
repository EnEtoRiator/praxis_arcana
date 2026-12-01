package ru.enetoriator.praxis_arcana.aspect.trigger;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceManager;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceRule;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CombatAspectTrigger {

    private static final class PlayerCombatState {
        long lastCombatGrantTick = -1000L;
        long lastDefenseGrantTick = -1000L;
        long lastKillTick = -1000L;
        int killStreak = 0;
    }

    private static final Map<UUID, PlayerCombatState> COMBAT_STATES = new HashMap<>();

    private CombatAspectTrigger() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(CombatAspectTrigger::onEntityDamaged);
        ServerLivingEntityEvents.AFTER_DEATH.register(CombatAspectTrigger::onEntityDeath);
        UseEntityCallback.EVENT.register(CombatAspectTrigger::onUseEntity);
    }

    public static void clearPlayer(UUID playerId) {
        COMBAT_STATES.remove(playerId);
    }

    private static void onEntityDamaged(
            LivingEntity entity,
            DamageSource source,
            float baseDamageTaken,
            float damageTaken,
            boolean blocked
    ) {
        if (!(entity.level() instanceof ServerLevel serverLevel) || (damageTaken <= 0.5f && !blocked)) {
            return;
        }

        long now = serverLevel.getGameTime();

        // Атакующий игрок
        if (source.getEntity() instanceof ServerPlayer attacker && !attacker.isCreative()) {
            PlayerCombatState state = COMBAT_STATES.computeIfAbsent(attacker.getUUID(), id -> new PlayerCombatState());
            if (now - state.lastCombatGrantTick >= 40L) {
                RandomSource random = attacker.getRandom();
                boolean granted = false;

                if (damageTaken >= 4.0f && random.nextFloat() < 0.22f) {
                    ArcanaHelper.grantAspect(attacker, ModAspects.TELUM, 1, entity.position());
                    granted = true;
                }

                // Бой на грани гибели (не более 30% HP) -> Ira
                if (attacker.getHealth() <= attacker.getMaxHealth() * 0.30f && random.nextFloat() < 0.35f) {
                    ArcanaHelper.grantAspect(attacker, ModAspects.IRA, 1, attacker.position());
                    granted = true;
                }

                // Атака отравленной цели -> Venenum
                if (entity.hasEffect(MobEffects.POISON) && random.nextFloat() < 0.30f) {
                    ArcanaHelper.grantAspect(attacker, ModAspects.VENENUM, 1, entity.position());
                    granted = true;
                }

                if (granted) {
                    state.lastCombatGrantTick = now;
                }
            }
        }

        // Защищающийся игрок
        if (entity instanceof ServerPlayer defender && !defender.isCreative()) {
            PlayerCombatState state = COMBAT_STATES.computeIfAbsent(defender.getUUID(), id -> new PlayerCombatState());
            if (now - state.lastDefenseGrantTick >= 50L) {
                RandomSource random = defender.getRandom();
                boolean granted = false;

                if (blocked && random.nextFloat() < 0.45f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.TUTAMEN, 1, defender.position());
                    granted = true;
                } else if (defender.getArmorValue() > 0 && damageTaken >= 3.0f && random.nextFloat() < 0.18f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.TUTAMEN, 1, defender.position());
                    granted = true;
                }

                if (defender.isAlive() && damageTaken >= 4.0f && random.nextFloat() < 0.22f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.CORPUS, 1, defender.position());
                    granted = true;
                }

                if (source.is(DamageTypeTags.IS_FIRE) && random.nextFloat() < 0.20f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.IGNIS, 1, defender.position());
                    granted = true;
                } else if (source.is(DamageTypeTags.IS_LIGHTNING)) {
                    ArcanaHelper.grantAspect(defender, ModAspects.TEMPESTAS, 2, defender.position());
                    granted = true;
                }

                if (granted) {
                    state.lastDefenseGrantTick = now;
                }
            }
        }
    }

    private static void onEntityDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        // Смерть самого игрока -> Mortuus (при достаточной зрелости души)
        if (entity instanceof ServerPlayer deadPlayer) {
            PlayerArcanaData data = ArcanaHelper.getData(deadPlayer);
            float maturity = data.soulMaturity();
            if (maturity >= 0.5f) {
                int mortuusAmount = Math.max(3, Math.round(maturity * 10.0f));
                ArcanaHelper.grantAspect(deadPlayer, ModAspects.MORTUUS, mortuusAmount, deadPlayer.position());
                ArcanaHelper.updateData(deadPlayer, d -> d.withSoulMaturity(0.0f));
            }
            return;
        }

        if (!(source.getEntity() instanceof ServerPlayer killer) || killer.isCreative()) {
            return;
        }

        RandomSource random = killer.getRandom();
        Vec3 pos = entity.position();

        // 1. Правила из датапаков (data/*/aspect_sources/*.json)
        List<AspectSourceManager.CompiledRule> rules = AspectSourceManager.getEntityRules(entity.getType());
        for (AspectSourceManager.CompiledRule entry : rules) {
            AspectSourceRule rule = entry.rule();
            if (random.nextFloat() < rule.chance()) {
                int amount = AspectTriggerUtils.rollRuleAmount(random, rule);
                ArcanaHelper.grantAspect(killer, entry.aspect(), amount, pos);
            }
        }

        // 2. Победа над боссами и элитными целями -> Superbia + Auram
        if (entity.getMaxHealth() >= 80.0f) {
            ArcanaHelper.grantAspect(killer, ModAspects.SUPERBIA, 2, pos);
            ArcanaHelper.grantAspect(killer, ModAspects.AURAM, 2, pos);
            if (entity.is(EntityTypeTags.UNDEAD)) {
                ArcanaHelper.grantAspect(killer, ModAspects.MORTUUS, 2, pos);
            }
        }

        // 3. Серия быстрых убийств (от 3 мобов за 6 секунд) -> Ira
        long now = serverLevel.getGameTime();
        PlayerCombatState state = COMBAT_STATES.computeIfAbsent(killer.getUUID(), id -> new PlayerCombatState());
        if (now - state.lastKillTick <= 120L) {
            state.killStreak++;
            if (state.killStreak >= 3 && random.nextFloat() < 0.45f) {
                ArcanaHelper.grantAspect(killer, ModAspects.IRA, 1, pos);
                state.killStreak = 0;
            }
        } else {
            state.killStreak = 1;
        }
        state.lastKillTick = now;
    }

    private static InteractionResult onUseEntity(
            Player player,
            Level world,
            InteractionHand hand,
            Entity entity,
            @Nullable EntityHitResult hitResult
    ) {
        if (!(world instanceof ServerLevel) || !(player instanceof ServerPlayer serverPlayer) || serverPlayer.isCreative()) {
            return InteractionResult.PASS;
        }

        ItemStack held = serverPlayer.getItemInHand(hand);
        RandomSource random = serverPlayer.getRandom();

        // Разведение животных -> Luxuria + Victus
        if (entity instanceof Animal animal && animal.isFood(held) && animal.canFallInLove() && animal.getAge() == 0) {
            if (random.nextFloat() < 0.45f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.LUXURIA, 1, animal.position());
            }
            if (random.nextFloat() < 0.35f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VICTUS, 1, animal.position());
            }
        }

        // Стрижка овец -> Pannus + Meto
        if (entity instanceof Sheep sheep && held.getItem() instanceof ShearsItem && sheep.readyForShearing()) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.PANNUS, 1, sheep.position());
            if (random.nextFloat() < 0.40f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.METO, 1, sheep.position());
            }
        }

        return InteractionResult.PASS;
    }
}