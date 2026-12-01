package ru.enetoriator.praxis_arcana.aspect;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceManager;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceRule;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.block.ModBlocks;
import ru.enetoriator.praxis_arcana.entity.RiftEntity;
import ru.enetoriator.praxis_arcana.gem.MixedGemGenerator;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.warp.WarpManager;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AspectTriggerHandler {

    private AspectTriggerHandler() {}

    private static final class BreakBucket {
        @Nullable Identifier lastBlockId;
        long windowStartTick;
        int count;
    }

    private static final class PlayerActivityState {
        @Nullable Vec3 lastPos;
        int idleIntervals = 0;
        long lastCombatGrantTick = -1000L;
        long lastDefenseGrantTick = -1000L;
        long lastKillTick = -1000L;
        int killStreak = 0;
    }

    private static final Map<UUID, BreakBucket> BREAK_BUCKET = new HashMap<>();
    private static final Map<UUID, PlayerActivityState> ACTIVITY_STATES = new HashMap<>();

    private static final long WINDOW_TICKS = 200L;
    private static final int MAX_SAME_BLOCK_IN_WINDOW = 60;

    public static void initialize() {
        PlayerBlockBreakEvents.AFTER.register(AspectTriggerHandler::onBlockBreak);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(AspectTriggerHandler::onEntityDamaged);
        ServerLivingEntityEvents.AFTER_DEATH.register(AspectTriggerHandler::onEntityDeath);
        UseEntityCallback.EVENT.register(AspectTriggerHandler::onUseEntity);
        ServerTickEvents.END_SERVER_TICK.register(AspectTriggerHandler::onServerTick);

        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
            UUID id = listener.getPlayer().getUUID();
            BREAK_BUCKET.remove(id);
            ACTIVITY_STATES.remove(id);
        });

        PraxisArcana.LOGGER.info("[AspectTriggerHandler] Расширенные триггеры 55 аспектов зарегистрированы.");
    }

    // =========================================================================
    // 1. Разрушение блоков + контекстные условия среды и инструментов
    // =========================================================================

    private static void onBlockBreak(
            Level level,
            Player player,
            BlockPos pos,
            BlockState state,
            @Nullable BlockEntity blockEntity
    ) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (serverPlayer.isCreative()) {
            return;
        }

        if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
            return;
        }

        if (isSpammingBlock(serverPlayer, state.getBlock(), serverLevel.getGameTime())) {
            return;
        }

        RandomSource random = serverPlayer.getRandom();
        ItemStack tool = serverPlayer.getMainHandItem();
        boolean silkTouch = hasSilkTouch(tool, serverLevel);
        Vec3 center = getCenter(pos);


        // 1. Правила из датапаков (aspect_sources/*.json)
        List<AspectSourceManager.CompiledRule> rules = AspectSourceManager.getBlockRules(state.getBlock());
        for (AspectSourceManager.CompiledRule entry : rules) {
            AspectSourceRule rule = entry.rule();
            if (silkTouch && !rule.allowSilkTouch()) {
                continue;
            }
            if (random.nextFloat() < rule.chance()) {
                int amount = Mth.nextInt(random, rule.minAmount(), rule.maxAmount());
                ArcanaHelper.grantAspect(serverPlayer, entry.aspect(), amount, center);
            }
        }

        Block block = state.getBlock();
        boolean canHarvest = serverPlayer.hasCorrectToolForDrops(state);

        // 1. Руды диких самоцветов -> генерация дикого кристалла-смеси
        if (block == ModBlocks.ARCANE_GEM_ORE
                || block == ModBlocks.DEEPSLATE_ARCANE_GEM_ORE
                || block == ModBlocks.OUTER_GEM_ORE) {
            if (canHarvest &&!silkTouch) {
                MixedGemGenerator.OreTier tier = block == ModBlocks.OUTER_GEM_ORE
                        ? MixedGemGenerator.OreTier.OUTER_LANDS
                        : (block == ModBlocks.DEEPSLATE_ARCANE_GEM_ORE
                        ? MixedGemGenerator.OreTier.DEEPSLATE
                        : MixedGemGenerator.OreTier.SURFACE);

                int fortune = getFortuneLevel(serverPlayer.getMainHandItem(), serverLevel);
                int dropCount = 1 + (fortune > 0 && random.nextFloat() < Math.min(0.60f, fortune * 0.20f) ? 1 : 0);

                ModifierHelper.StatTotals oreTotals = ModifierHelper.getTotals(serverPlayer, ModModifiers.DOUBLE_ORE_CHANCE);
                double doubleOreChance = Mth.clamp(oreTotals.flat() + oreTotals.percent(), 0.0, 0.95);
                if (doubleOreChance > 0.0 && random.nextDouble() < doubleOreChance) {
                    dropCount *= 2;
                    serverLevel.playSound(
                            null, pos,
                            SoundEvents.AMETHYST_CLUSTER_BREAK,
                            SoundSource.BLOCKS,
                            0.65f, 1.4f
                    );
                    serverLevel.sendParticles(
                            ParticleTypes.HAPPY_VILLAGER,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            8, 0.35, 0.35, 0.35, 0.05
                    );
                }

                for (int i = 0; i < dropCount; i++) {
                    Block.popResource(serverLevel, pos, MixedGemGenerator.generateWildGem(random, tier));
                }

                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITREUS, 1, getCenter(pos));
                if (tier == MixedGemGenerator.OreTier.OUTER_LANDS) {
                    ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, getCenter(pos));
                }
            }
            return;
        }

        // 2. Разломные жилы -> пространственные и тайные аспекты
        if (block == ModBlocks.RIFT_VEIN || block == ModBlocks.DENSE_RIFT_VEIN) {
            if (canHarvest && !silkTouch) {
                boolean dense = block == ModBlocks.DENSE_RIFT_VEIN;
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.ITER, dense ? 2 : 1, getCenter(pos));
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.PRAECANTATIO, dense ? 2 : 1, getCenter(pos));
                if (dense || random.nextFloat() < 0.45f) {
                    ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, getCenter(pos));
                }
            }
            return;
        }

        // Урожай и жатва (Messis + Meto)
        if (block instanceof CropBlock || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN) || state.is(Blocks.NETHER_WART)) {
            if (random.nextFloat() < 0.45f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.MESSIS, 1, center);
            }
            if ((tool.is(ItemTags.HOES) || tool.getItem() instanceof ShearsItem) && random.nextFloat() < 0.40f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.METO, 1, center);
            }
        }

        // Твёрдые глубинные породы и обсидиан (Perfodio)
        if (!silkTouch && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.ANCIENT_DEBRIS))) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.PERFODIO, 1, center);
        } else if (pos.getY() < 0 && state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) && random.nextFloat() < 0.05f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.PERFODIO, 1, center);
        }

        // Руды и редкие кристаллы (Potentia / Vitreus)
        if (state.is(ConventionalBlockTags.ORES)) {
            if (!silkTouch) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.METALLUM, 1, getCenter(pos));
                if (random.nextFloat() < 0.35f) {
                    ArcanaHelper.grantAspect(serverPlayer, ModAspects.TERRA, 1, getCenter(pos));
                }

                if (canHarvest) {
                    ModifierHelper.StatTotals oreTotals = ModifierHelper.getTotals(serverPlayer, ModModifiers.DOUBLE_ORE_CHANCE);
                    double doubleOreChance = Mth.clamp(oreTotals.flat() + oreTotals.percent(), 0.0, 0.95);
                    if (doubleOreChance > 0.0 && random.nextDouble() < doubleOreChance) {
                        LootParams.Builder lootBuilder = new LootParams.Builder(serverLevel)
                                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                                .withParameter(LootContextParams.TOOL, serverPlayer.getMainHandItem())
                                .withOptionalParameter(LootContextParams.THIS_ENTITY, serverPlayer)
                                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, blockEntity);

                        List<ItemStack> extraDrops = state.getDrops(lootBuilder);
                        boolean spawnedAny = false;
                        for (ItemStack drop : extraDrops) {
                            if (!drop.isEmpty() && !Block.byItem(drop.getItem()).defaultBlockState().is(ConventionalBlockTags.ORES)) {
                                Block.popResource(serverLevel, pos, drop.copy());
                                spawnedAny = true;
                            }
                        }

                        if (spawnedAny) {
                            serverLevel.playSound(
                                    null, pos,
                                    SoundEvents.AMETHYST_CLUSTER_BREAK,
                                    SoundSource.BLOCKS,
                                    0.65f, 1.4f
                            );
                            serverLevel.sendParticles(
                                    ParticleTypes.HAPPY_VILLAGER,
                                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                    8, 0.35, 0.35, 0.35, 0.05
                            );
                        }
                    }
                }
            }
            return;
        }
        if (!silkTouch && (state.is(Blocks.AMETHYST_CLUSTER) || state.is(Blocks.QUARTZ_BLOCK) || state.is(Blocks.GLASS))) {
            if (random.nextFloat() < 0.30f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITREUS, 1, center);
            }
        }

        // Руды и жилы Внешних Земель (Alienis, Vacuos, Vitium)
        if (block == ModBlocks.OUTER_GEM_ORE || block == ModBlocks.RIFT_VEIN || block == ModBlocks.DENSE_RIFT_VEIN) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, center);
            if (random.nextFloat() < 0.55f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VACUOS, 1, center);
            }
            if (random.nextFloat() < 0.40f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITIUM, 1, center);
            }
        }

        // Добыча в полной темноте (Tenebrae) и под водой (Aqua)
        if (serverLevel.getMaxLocalRawBrightness(pos) <= 2 && random.nextFloat() < 0.04f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.TENEBRAE, 1, center);
        }
        if (serverPlayer.isUnderWater() && random.nextFloat() < 0.12f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.AQUA, 1, center);
        }
    }

    // =========================================================================
    // 2. Бой и защита (Telum, Tutamen, Corpus, Ira, Venenum, Infernus, Tempestas)
    // =========================================================================

    private static void onEntityDamaged(
            LivingEntity entity,
            DamageSource source,
            float baseDamageTaken,
            float damageTaken,
            boolean blocked
    ) {
        if (!(entity.level() instanceof ServerLevel serverLevel) || damageTaken <= 0.5f && !blocked) {
            return;
        }

        long now = serverLevel.getGameTime();

        // Атакующий игрок
        if (source.getEntity() instanceof ServerPlayer attacker && !attacker.isCreative()) {
            PlayerActivityState state = ACTIVITY_STATES.computeIfAbsent(attacker.getUUID(), id -> new PlayerActivityState());
            if (now - state.lastCombatGrantTick >= 40L) {
                RandomSource random = attacker.getRandom();
                boolean granted = false;

                // Оружие / боевой урон -> Telum
                if (damageTaken >= 4.0f && random.nextFloat() < 0.22f) {
                    ArcanaHelper.grantAspect(attacker, ModAspects.TELUM, 1, entity.position());
                    granted = true;
                }

                // Бой на грани гибели (<= 30% HP) -> Ira (Гнев)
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
            PlayerActivityState state = ACTIVITY_STATES.computeIfAbsent(defender.getUUID(), id -> new PlayerActivityState());
            if (now - state.lastDefenseGrantTick >= 50L) {
                RandomSource random = defender.getRandom();
                boolean granted = false;

                // Блок щитом -> Tutamen
                if (blocked && random.nextFloat() < 0.45f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.TUTAMEN, 1, defender.position());
                    granted = true;
                } else if (defender.getArmorValue() > 0 && damageTaken >= 3.0f && random.nextFloat() < 0.18f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.TUTAMEN, 1, defender.position());
                    granted = true;
                }

                // Выживание после ощутимого удара -> Corpus
                if (defender.isAlive() && damageTaken >= 4.0f && random.nextFloat() < 0.22f) {
                    ArcanaHelper.grantAspect(defender, ModAspects.CORPUS, 1, defender.position());
                    granted = true;
                }

                // Огонь / молния -> Ignis / Tempestas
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

    // =========================================================================
    // 3. Смерть сущностей (JSON-пул + Боссы / Серии / Mortuus)
    // =========================================================================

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

        // 1. Правила из датапаков
        List<AspectSourceManager.CompiledRule> rules = AspectSourceManager.getEntityRules(entity.getType());
        for (AspectSourceManager.CompiledRule entry : rules) {
            AspectSourceRule rule = entry.rule();
            if (random.nextFloat() < rule.chance()) {
                int amount = Mth.nextInt(random, rule.minAmount(), rule.maxAmount());
                ArcanaHelper.grantAspect(killer, entry.aspect(), amount, pos);
            }
        }

        // 2. Победа над боссами и элитными целями -> Superbia + Auram + Spiritus
        if (entity.getMaxHealth() >= 80.0f) {
            ArcanaHelper.grantAspect(killer, ModAspects.SUPERBIA, 2, pos);
            ArcanaHelper.grantAspect(killer, ModAspects.AURAM, 2, pos);
            if (entity.is(EntityTypeTags.UNDEAD)) {
                ArcanaHelper.grantAspect(killer, ModAspects.MORTUUS, 2, pos);
            }
        }

        // 3. Серия быстрых убийств (3+ моба за 6 секунд) -> Ira
        long now = serverLevel.getGameTime();
        PlayerActivityState state = ACTIVITY_STATES.computeIfAbsent(killer.getUUID(), id -> new PlayerActivityState());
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

    // =========================================================================
    // 4. Взаимодействие с сущностями (Разведение -> Luxuria, Стрижка -> Pannus)
    // =========================================================================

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

    // =========================================================================
    // 5. Периодический тик мира (раз в 5 сек): Биомы, полёт, транспорт, Искажение
    // =========================================================================

    private static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 0) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;

            ServerLevel level = player.level();
            RandomSource random = player.getRandom();
            BlockPos blockPos = player.blockPosition();

            // А. Открытие нового биома -> Iter + Sensus + стихия биома
            level.getBiome(blockPos).unwrapKey().map(ResourceKey::identifier).ifPresent(biomeId -> {
                PlayerArcanaData data = ArcanaHelper.getData(player);
                if (!data.visitedBiomes().contains(biomeId)) {
                    ArcanaHelper.updateData(player, d -> d.withBiomeVisited(biomeId));
                    ArcanaHelper.grantAspect(player, ModAspects.ITER, 2, player.position());
                    ArcanaHelper.grantAspect(player, ModAspects.SENSUS, 1, player.position());
                    grantBiomeThemeAspect(player, biomeId);
                }
            });

            // Б. Перемещение, полёт на элитрах и бездействие
            PlayerActivityState state = ACTIVITY_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerActivityState());
            Vec3 currentPos = player.position();
            if (state.lastPos != null) {
                double distSq = currentPos.distanceToSqr(state.lastPos);

                if (distSq < 0.04) {
                    state.idleIntervals++;
                    // Стоит без движения 20+ секунд -> Acedia (Уныние)
                    if (state.idleIntervals >= 4 && random.nextFloat() < 0.25f) {
                        ArcanaHelper.grantAspect(player, ModAspects.ACEDIA, 1, currentPos);
                        state.idleIntervals = 0;
                    }
                } else {
                    state.idleIntervals = 0;

                    if (player.isFallFlying() && distSq > 400.0 && random.nextFloat() < 0.45f) {
                        ArcanaHelper.grantAspect(player, ModAspects.VOLATUS, 1, currentPos);
                        if (random.nextFloat() < 0.35f) {
                            ArcanaHelper.grantAspect(player, ModAspects.AER, 1, currentPos);
                        }
                    } else if (player.isPassenger() && distSq > 225.0 && random.nextFloat() < 0.35f) {
                        ArcanaHelper.grantAspect(player, ModAspects.MOTUS, 1, currentPos);
                    } else if (distSq > 400.0 && random.nextFloat() < 0.22f) {
                        ArcanaHelper.grantAspect(player, ModAspects.ITER, 1, currentPos);
                    }
                }
            }
            state.lastPos = currentPos;

            // В. Гроза на открытом небе -> Tempestas
            if (level.isThundering() && level.canSeeSky(blockPos) && random.nextFloat() < 0.20f) {
                ArcanaHelper.grantAspect(player, ModAspects.TEMPESTAS, 1, currentPos);
            }

            // Г. Внешние Земли и давление Искажения -> Vitium + Alienis + Vacuos
            if (level.dimension().equals(RiftEntity.OUTER_LANDS_KEY)) {
                float warp = WarpManager.getWarp(player);
                if (warp >= 35.0f && random.nextFloat() < 0.35f) {
                    ArcanaHelper.grantAspect(player, ModAspects.VITIUM, 1, currentPos);
                }
                if (random.nextFloat() < 0.20f) {
                    ArcanaHelper.grantAspect(player, ModAspects.ALIENIS, 1, currentPos);
                }
                if (warp >= 65.0f && random.nextFloat() < 0.25f) {
                    ArcanaHelper.grantAspect(player, ModAspects.VACUOS, 1, currentPos);
                }
            }
        }
    }

    private static void grantBiomeThemeAspect(ServerPlayer player, Identifier biomeId) {
        String path = biomeId.getPath();
        if (path.contains("snow") || path.contains("ice") || path.contains("frozen") || path.contains("grove")) {
            ArcanaHelper.grantAspect(player, ModAspects.GELUM, 1, player.position());
        } else if (path.contains("ocean") || path.contains("river") || path.contains("beach")) {
            ArcanaHelper.grantAspect(player, ModAspects.AQUA, 1, player.position());
        } else if (path.contains("swamp") || path.contains("mangrove")) {
            ArcanaHelper.grantAspect(player, ModAspects.LIMUS, 1, player.position());
        } else if (path.contains("nether") || path.contains("basalt") || path.contains("crimson") || path.contains("warped") || path.contains("soul")) {
            ArcanaHelper.grantAspect(player, ModAspects.INFERNUS, 1, player.position());
        } else if (path.contains("end") || path.contains("outer")) {
            ArcanaHelper.grantAspect(player, ModAspects.ALIENIS, 1, player.position());
        } else if (path.contains("dark") || path.contains("deep_dark")) {
            ArcanaHelper.grantAspect(player, ModAspects.TENEBRAE, 1, player.position());
        }
    }

    // =========================================================================
    // 6. Хуки для Миксинов (Крафт, Плавка, Чары, Торговля, Еда, Сундуки)
    // =========================================================================

    public static void onItemCrafted(ServerPlayer player, ItemStack stack, int uniqueIngredients) {
        if (player.isCreative() || stack.isEmpty()) return;

        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        RandomSource random = player.getRandom();
        Vec3 pos = player.position();

        // Первооткрыватель предмета -> Cognitio + Fabrico + профильный аспект категории
        if (ArcanaHelper.tryDiscoverItem(player, itemId)) {
            ArcanaHelper.grantAspect(player, ModAspects.COGNITIO, 2, pos);
            ArcanaHelper.grantAspect(player, ModAspects.FABRICO, 2, pos);
            grantCraftCategoryAspect(player, stack, 1);
            return;
        }

        float chance = switch (uniqueIngredients) {
            case 0, 1 -> 0.03f;
            case 2 -> 0.15f;
            default -> 0.35f;
        };

        if (random.nextFloat() < chance) {
            ArcanaHelper.grantAspect(player, ModAspects.FABRICO, 1, pos);
            if (uniqueIngredients >= 4 && random.nextFloat() < 0.25f) {
                ArcanaHelper.grantAspect(player, ModAspects.ORDO, 1, pos);
            }
            if (random.nextFloat() < 0.30f) {
                grantCraftCategoryAspect(player, stack, 1);
            }
        }
    }

    private static void grantCraftCategoryAspect(ServerPlayer player, ItemStack stack, int amount) {
        Vec3 pos = player.position();
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.BOW_ENCHANTABLE) || stack.is(ItemTags.CROSSBOW_ENCHANTABLE) || stack.is(Items.MACE)) {
            ArcanaHelper.grantAspect(player, ModAspects.TELUM, amount, pos);
        } else if (stack.is(ItemTags.ARMOR_ENCHANTABLE) || stack.is(Items.SHIELD)) {
            ArcanaHelper.grantAspect(player, ModAspects.TUTAMEN, amount, pos);
        } else if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES) || stack.is(Items.SHEARS)) {
            ArcanaHelper.grantAspect(player, ModAspects.INSTRUMENTUM, amount, pos);
        } else if (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS) || stack.is(ItemTags.BANNERS) || stack.is(Items.LEATHER)) {
            ArcanaHelper.grantAspect(player, ModAspects.PANNUS, amount, pos);
        } else if (stack.is(Items.PISTON) || stack.is(Items.STICKY_PISTON) || stack.is(Items.HOPPER)
                || stack.is(Items.OBSERVER) || stack.is(Items.COMPARATOR) || stack.is(Items.REPEATER)
                || stack.is(Items.DISPENSER) || stack.is(Items.DROPPER) || stack.is(Items.REDSTONE_TORCH)) {
            ArcanaHelper.grantAspect(player, ModAspects.MACHINA, amount, pos);
        }
    }

    public static void onItemSmelted(ServerPlayer player, ItemStack stack) {
        if (player.isCreative() || stack.isEmpty()) return;

        RandomSource random = player.getRandom();
        int count = Math.min(8, stack.getCount());
        float chance = Math.min(0.85f, 0.10f * count);

        if (random.nextFloat() < chance) {
            ArcanaHelper.grantAspect(player, ModAspects.IGNIS, 1, player.position());
            if (stack.is(Items.IRON_INGOT) || stack.is(Items.GOLD_INGOT) || stack.is(Items.COPPER_INGOT) || stack.is(Items.NETHERITE_SCRAP)) {
                ArcanaHelper.grantAspect(player, ModAspects.METALLUM, 1, player.position());
            } else if (stack.is(Items.GLASS) || stack.is(Items.SMOOTH_QUARTZ)) {
                ArcanaHelper.grantAspect(player, ModAspects.VITREUS, 1, player.position());
            }
        }
    }

    public static void onItemEnchanted(ServerPlayer player, int tier) {
        if (player.isCreative()) return;
        int amount = Math.max(1, tier);
        ArcanaHelper.grantAspect(player, ModAspects.PRAECANTATIO, amount, player.position());
        ArcanaHelper.grantAspect(player, ModAspects.COGNITIO, 1, player.position());
        if (tier >= 2) {
            ArcanaHelper.grantAspect(player, ModAspects.AURAM, 1, player.position());
        }
    }

    public static void onVillagerTrade(ServerPlayer player, ItemStack resultStack) {
        if (player.isCreative() || resultStack.isEmpty()) return;

        RandomSource random = player.getRandom();
        ArcanaHelper.grantAspect(player, ModAspects.PERMUTATIO, 1, player.position());
        if (random.nextFloat() < 0.65f) {
            ArcanaHelper.grantAspect(player, ModAspects.HUMANUS, 1, player.position());
        }
        if (resultStack.is(Items.EMERALD) || random.nextFloat() < 0.35f) {
            ArcanaHelper.grantAspect(player, ModAspects.AVARITIA, 1, player.position());
        }
    }

    public static void onItemConsumed(ServerPlayer player, ItemStack stack) {
        if (player.isCreative() || stack.isEmpty()) return;

        RandomSource random = player.getRandom();
        Vec3 pos = player.position();

        // Зелья и целебные предметы -> Praecantatio / Sano
        if (stack.has(DataComponents.POTION_CONTENTS) || stack.is(Items.MILK_BUCKET) || stack.is(Items.HONEY_BOTTLE)) {
            ArcanaHelper.grantAspect(player, ModAspects.PRAECANTATIO, 1, pos);
            if (random.nextFloat() < 0.45f) {
                ArcanaHelper.grantAspect(player, ModAspects.SANO, 1, pos);
            }
            return;
        }

        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GLISTERING_MELON_SLICE)) {
            ArcanaHelper.grantAspect(player, ModAspects.SANO, 2, pos);
            return;
        }

        // Еда -> Fames (если был сильный голод) или Gula (обжорство при почти полном голоде)
        if (stack.has(DataComponents.FOOD)) {
            int foodLevel = player.getFoodData().getFoodLevel();
            if (foodLevel <= 8 && random.nextFloat() < 0.40f) {
                ArcanaHelper.grantAspect(player, ModAspects.FAMES, 1, pos);
            } else if (foodLevel >= 18 && random.nextFloat() < 0.35f) {
                ArcanaHelper.grantAspect(player, ModAspects.GULA, 1, pos);
            }
        }
    }

    public static void onLootChestOpened(ServerPlayer player, BlockPos pos) {
        if (player.isCreative()) return;

        Vec3 center = getCenter(pos);
        ArcanaHelper.grantAspect(player, ModAspects.INVIDIA, 1, center);
        if (player.getRandom().nextFloat() < 0.50f) {
            ArcanaHelper.grantAspect(player, ModAspects.AVARITIA, 1, center);
        }
    }

    // =========================================================================
    // Вспомогательные проверки
    // =========================================================================

    public static boolean hasSilkTouch(ItemStack tool, ServerLevel level) {
        if (tool.isEmpty()) return false;
        ItemEnchantments enchantments = tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) return false;

        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(Enchantments.SILK_TOUCH)
                .map(holder -> enchantments.getLevel(holder) > 0)
                .orElse(false);
    }

    private static boolean isSpammingBlock(ServerPlayer player, Block block, long currentTick) {
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
        BreakBucket bucket = BREAK_BUCKET.computeIfAbsent(player.getUUID(), id -> new BreakBucket());

        if (!blockId.equals(bucket.lastBlockId) || (currentTick - bucket.windowStartTick) > WINDOW_TICKS) {
            bucket.lastBlockId = blockId;
            bucket.windowStartTick = currentTick;
            bucket.count = 1;
            return false;
        }

        bucket.count++;
        return bucket.count > MAX_SAME_BLOCK_IN_WINDOW;
    }

    private static int getFortuneLevel(ItemStack tool, ServerLevel level) {
        if (tool.isEmpty()) return 0;
        ItemEnchantments enchantments = tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) return 0;

        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(Enchantments.FORTUNE)
                .map(enchantments::getLevel)
                .orElse(0);
    }

    private static Vec3 getCenter(BlockPos pos) {
        return new Vec3(
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5
        );
    }
}