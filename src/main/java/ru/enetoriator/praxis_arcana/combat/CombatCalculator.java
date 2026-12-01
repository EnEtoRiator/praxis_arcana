package ru.enetoriator.praxis_arcana.combat;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.attribute.ModAttributes;
import ru.enetoriator.praxis_arcana.modifier.ArcanaModifier;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatCalculator {

    private static final Map<UUID, Long> LAST_AEGIS_FEEDBACK_TICK = new ConcurrentHashMap<>();

    private CombatCalculator() {}

    public record HitContext(
            float finalDamage,
            float physicalComponent,
            boolean handledArmor
    ) {}

    private record StatBreakdown(double flat, double multiplier) {
        static final StatBreakdown ZERO = new StatBreakdown(0.0, 1.0);
    }

    /**
     * Проверяет шанс уклонения цели от входящей атаки сущности или снаряда.
     */
    public static boolean tryDodge(LivingEntity defender, ServerLevel level, DamageSource source) {
        if (source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }

        double dodgeChance = Mth.clamp(getAttr(defender, ModAttributes.DODGE_CHANCE, 0.0), 0.0, 0.80);
        if (dodgeChance <= 0.0 || defender.getRandom().nextDouble() >= dodgeChance) {
            return false;
        }

        level.playSound(
                null,
                defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                0.7f,
                1.45f
        );
        level.sendParticles(
                ParticleTypes.CLOUD,
                defender.getX(), defender.getY() + defender.getBbHeight() * 0.5, defender.getZ(),
                8, 0.35, 0.35, 0.35, 0.05
        );
        return true;
    }

    /**
     * Полный расчёт урона по 4 каналам (Физический, Магический, Божественный, Бездна)
     * с учётом ключевых доктрин, процентных модификаторов, пробивания брони и сопротивлений цели.
     */
    public static HitContext calculateDamage(
            LivingEntity defender,
            ServerLevel level,
            DamageSource source,
            float incomingAmount
    ) {
        LivingEntity attacker = resolveAttacker(source);
        boolean isVanillaPhysical = !source.is(DamageTypeTags.BYPASSES_ARMOR);

        // Для урона от окружения (падение, огонь, утопление, магия без атакующего)
        // оставляем ванильную броню и применяем профильные сопротивления + Тайную Эгиду.
        if (attacker == null) {
            double dmg = incomingAmount;
            if (isVanillaPhysical) {
                dmg *= getResistanceMultiplier(getEffectiveResistance(defender, ModAttributes.PHYSICAL_RESISTANCE, 0.0));
            } else {
                double magicRes = getMagicResistance(defender);
                dmg *= getResistanceMultiplier(magicRes);
                dmg = applyArcaneAegisWard(defender, level, dmg);
            }
            return new HitContext((float) Math.max(0.0, dmg), isVanillaPhysical ? (float) dmg : 0.0f, false);
        }

        boolean isProjectile = source.getDirectEntity() instanceof Projectile;
        double baseAttack = Math.max(1.0, getAttr(attacker, Attributes.ATTACK_DAMAGE, 1.0));
        double hitFactor = isProjectile
                ? 1.0
                : Mth.clamp(incomingAmount / baseAttack, 0.20, 1.25);

        // 1. Считываем плоские и процентные модификаторы каждого канала урона отдельно
        StatBreakdown physStat = breakdownAttribute(attacker, ModAttributes.PHYSICAL_DAMAGE);
        StatBreakdown magicStat = breakdownAttribute(attacker, ModAttributes.MAGIC_DAMAGE);
        StatBreakdown divineStat = breakdownAttribute(attacker, ModAttributes.DIVINE_DAMAGE);
        StatBreakdown voidStat = breakdownAttribute(attacker, ModAttributes.VOID_DAMAGE);

        double physical = (isVanillaPhysical ? incomingAmount : 0.0) + physStat.flat() * hitFactor;
        double magic = (!isVanillaPhysical ? incomingAmount : 0.0) + magicStat.flat() * hitFactor;
        double divine = divineStat.flat() * hitFactor;
        double voidDmg = voidStat.flat() * hitFactor;

        // 2. Ключевые доктрины-преобразователи (Keystones)
        if (attacker instanceof ServerPlayer playerAttacker) {
            // Доктрина: Чародей-мечник — 100% физического урона с мечей переходит в магический
            if (!isProjectile
                    && hasKeystone(playerAttacker, ModModifiers.ARCANE_SWORDSMAN)
                    && playerAttacker.getMainHandItem().is(ItemTags.SWORDS)
                    && physical > 0.0) {
                magic += physical;
                physical = 0.0;

                level.sendParticles(
                        ParticleTypes.WITCH,
                        defender.getX(), defender.getY() + defender.getBbHeight() * 0.55, defender.getZ(),
                        7, 0.3, 0.3, 0.3, 0.04
                );
            }

            // Доктрина: Проводник Бездны — 25% физ. и маг. урона уходит в Бездну + масштабирование от Искажения
            if (hasKeystone(playerAttacker, ModModifiers.VOID_CHANNELER)) {
                double convPhys = physical * 0.25;
                double convMagic = magic * 0.25;
                physical -= convPhys;
                magic -= convMagic;

                float warp = WarpManager.getWarp(playerAttacker);
                double warpFlatBonus = warp * 0.10 * hitFactor;
                double warpScale = 1.0 + (warp * 0.005); // до +50% при 100 Искажения
                voidDmg = (voidDmg + convPhys + convMagic + warpFlatBonus) * warpScale;

                if (voidDmg > 0.0) {
                    level.sendParticles(
                            ParticleTypes.REVERSE_PORTAL,
                            defender.getX(), defender.getY() + defender.getBbHeight() * 0.55, defender.getZ(),
                            8, 0.3, 0.35, 0.3, 0.05
                    );
                }
            }

            // Доктрина: Божественный инквизитор — 30% физ. и маг. урона в Божественный + кара по нежити и Бездне
            if (hasKeystone(playerAttacker, ModModifiers.DIVINE_INQUISITOR)) {
                double convPhys = physical * 0.30;
                double convMagic = magic * 0.30;
                physical -= convPhys;
                magic -= convMagic;
                divine += convPhys + convMagic;

                if (isUnholyOrVoidTarget(defender)) {
                    divine *= 1.25;
                    level.sendParticles(
                            ParticleTypes.END_ROD,
                            defender.getX(), defender.getY() + defender.getBbHeight() * 0.6, defender.getZ(),
                            6, 0.25, 0.3, 0.25, 0.04
                    );
                }
            }
        }

        // 3. Применяем процентные множители каналов урона (из древа и самоцветов)
        physical *= physStat.multiplier();
        magic *= magicStat.multiplier();
        divine *= divineStat.multiplier();
        voidDmg *= voidStat.multiplier();

        // 4. Критический удар
        double critChance = Mth.clamp(getAttr(attacker, ModAttributes.CRIT_CHANCE, 0.05), 0.0, 1.0);
        if (critChance > 0.0 && attacker.getRandom().nextDouble() < critChance) {
            double critMult = Math.max(1.0, getAttr(attacker, ModAttributes.CRIT_DAMAGE, 1.5));
            physical *= critMult;
            magic *= critMult;
            divine *= critMult;
            voidDmg *= critMult;

            level.sendParticles(
                    ParticleTypes.ENCHANTED_HIT,
                    defender.getX(), defender.getY() + defender.getBbHeight() * 0.6, defender.getZ(),
                    12, 0.35, 0.4, 0.35, 0.12
            );
            level.playSound(
                    null,
                    defender.getX(), defender.getY(), defender.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS,
                    0.8f,
                    1.15f
            );
        }

        // 5. Расчёт защиты цели по каждому каналу отдельно
        double finalPhysical = mitigatePhysical(defender, attacker, physical);
        double finalMagic = magic * getResistanceMultiplier(getMagicResistance(defender));
        double finalDivine = divine * getResistanceMultiplier(getEffectiveResistance(defender, ModAttributes.DIVINE_RESISTANCE, 0.0));
        double finalVoid = voidDmg * getResistanceMultiplier(getEffectiveResistance(defender, ModAttributes.VOID_RESISTANCE, 0.0));

        // Барьер Тайной Эгиды дополнительно гасит 15% входящего нефизического урона
        double nonPhysicalSum = finalMagic + finalDivine + finalVoid;
        if (nonPhysicalSum > 0.0) {
            double warded = applyArcaneAegisWard(defender, level, nonPhysicalSum);
            double scale = warded / nonPhysicalSum;
            finalMagic *= scale;
            finalDivine *= scale;
            finalVoid *= scale;
        }

        float total = (float) Math.max(0.0, finalPhysical + finalMagic + finalDivine + finalVoid);
        return new HitContext(total, (float) Math.max(0.0, physical), true);
    }

    /**
     * Применяет вампиризм атакующего после фактического нанесения урона.
     */
    public static void applyPostHitEffects(DamageSource source, float actualDamageDealt) {
        if (actualDamageDealt <= 0.0f) return;

        LivingEntity attacker = resolveAttacker(source);
        if (attacker == null || !attacker.isAlive()) return;

        double lifesteal = Mth.clamp(getAttr(attacker, ModAttributes.LIFESTEAL, 0.0), 0.0, 1.0);
        if (lifesteal > 0.0) {
            float heal = (float) (actualDamageDealt * lifesteal);
            if (heal >= 0.05f) {
                attacker.heal(heal);
            }
        }
    }

    private static double mitigatePhysical(LivingEntity defender, LivingEntity attacker, double rawPhysical) {
        if (rawPhysical <= 0.0) return 0.0;

        double armorPen = Math.max(0.0, getAttr(attacker, ModAttributes.ARMOR_PENETRATION, 0.0));
        double effectiveArmor = Math.max(0.0, defender.getArmorValue() - armorPen);
        double toughness = Math.max(0.0, getAttr(defender, Attributes.ARMOR_TOUGHNESS, 0.0));

        double defensePoints = Mth.clamp(
                Math.max(effectiveArmor / 5.0, effectiveArmor - (4.0 * rawPhysical) / (toughness + 8.0)),
                0.0,
                20.0
        );
        double afterArmor = rawPhysical * (1.0 - defensePoints / 25.0);

        double physRes = getEffectiveResistance(defender, ModAttributes.PHYSICAL_RESISTANCE, 0.0);
        return afterArmor * getResistanceMultiplier(physRes);
    }

    private static double getMagicResistance(LivingEntity defender) {
        double armorBonus = 0.0;
        // Доктрина: Тайная Эгида — 35% от Брони и Твёрдости брони переходит в Магическое сопротивление
        if (defender instanceof ServerPlayer playerDefender && hasKeystone(playerDefender, ModModifiers.ARCANE_AEGIS)) {
            double toughness = Math.max(0.0, getAttr(defender, Attributes.ARMOR_TOUGHNESS, 0.0));
            armorBonus = (defender.getArmorValue() + toughness) * 0.35;
        }
        return getEffectiveResistance(defender, ModAttributes.MAGIC_RESISTANCE, armorBonus);
    }

    private static double applyArcaneAegisWard(LivingEntity defender, ServerLevel level, double nonPhysicalDamage) {
        if (!(defender instanceof ServerPlayer playerDefender)
                || !hasKeystone(playerDefender, ModModifiers.ARCANE_AEGIS)) {
            return nonPhysicalDamage;
        }

        long now = level.getGameTime();
        Long lastTick = LAST_AEGIS_FEEDBACK_TICK.get(playerDefender.getUUID());
        if (lastTick == null || now - lastTick >= 15L) {
            LAST_AEGIS_FEEDBACK_TICK.put(playerDefender.getUUID(), now);
            level.sendParticles(
                    ParticleTypes.ENCHANT,
                    defender.getX(), defender.getY() + defender.getBbHeight() * 0.5, defender.getZ(),
                    10, 0.45, 0.45, 0.45, 0.08
            );
            level.playSound(
                    null,
                    defender.getX(), defender.getY(), defender.getZ(),
                    SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.PLAYERS,
                    0.45f,
                    1.35f
            );
        }

        return nonPhysicalDamage * 0.85;
    }

    private static boolean isUnholyOrVoidTarget(LivingEntity defender) {
        if (defender.is(EntityTypeTags.UNDEAD)
                || defender.is(EntityTypes.ENDERMAN)
                || defender.is(EntityTypes.ENDERMITE)
                || defender.is(EntityTypes.SHULKER)
                || defender.is(EntityTypes.ENDER_DRAGON)) {
            return true;
        }
        return defender.level().dimension().identifier().equals(PraxisArcana.id("outer_lands"));
    }

    private static double getEffectiveResistance(LivingEntity entity, Holder<Attribute> attribute, double extraFlat) {
        StatBreakdown breakdown = breakdownAttribute(entity, attribute);
        return (breakdown.flat() + extraFlat) * breakdown.multiplier();
    }

    private static StatBreakdown breakdownAttribute(LivingEntity entity, Holder<Attribute> attribute) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return StatBreakdown.ZERO;
        }
        double flat = instance.getBaseValue();
        double multBase = 0.0;
        double multTotal = 1.0;

        for (AttributeModifier mod : instance.getModifiers()) {
            switch (mod.operation()) {
                case ADD_VALUE -> flat += mod.amount();
                case ADD_MULTIPLIED_BASE -> multBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> multTotal *= (1.0 + mod.amount());
            }
        }
        return new StatBreakdown(flat, Math.max(0.0, (1.0 + multBase) * multTotal));
    }

    private static double getResistanceMultiplier(double resistance) {
        if (resistance >= 0.0) {
            double reduction = Math.min(0.85, resistance / (resistance + 50.0));
            return 1.0 - reduction;
        } else {
            double amplification = Math.min(1.0, Math.abs(resistance) / 100.0);
            return 1.0 + amplification;
        }
    }

    private static @Nullable LivingEntity resolveAttacker(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    private static boolean hasKeystone(ServerPlayer player, ArcanaModifier keystone) {
        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(player, keystone);
        return (totals.flat() + totals.percent()) > 0.0;
    }

    private static double getAttr(LivingEntity entity, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance != null ? instance.getValue() : fallback;
    }
}