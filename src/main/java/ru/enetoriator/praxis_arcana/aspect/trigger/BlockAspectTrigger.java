package ru.enetoriator.praxis_arcana.aspect.trigger;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceManager;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceRule;
import ru.enetoriator.praxis_arcana.block.ModBlocks;
import ru.enetoriator.praxis_arcana.gem.MixedGemGenerator;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BlockAspectTrigger {

    private static final class BreakBucket {
        @Nullable Identifier lastBlockId;
        long windowStartTick;
        int count;
    }

    private static final Map<UUID, BreakBucket> BREAK_BUCKETS = new HashMap<>();
    private static final long WINDOW_TICKS = 200L;
    private static final int MAX_SAME_BLOCK_IN_WINDOW = 60;

    private BlockAspectTrigger() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(BlockAspectTrigger::onBlockBreak);
    }

    public static void clearPlayer(UUID playerId) {
        BREAK_BUCKETS.remove(playerId);
    }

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

        Block block = state.getBlock();
        RandomSource random = serverPlayer.getRandom();
        ItemStack tool = serverPlayer.getMainHandItem();
        boolean silkTouch = AspectTriggerUtils.hasSilkTouch(tool, serverLevel);
        boolean canHarvest = serverPlayer.hasCorrectToolForDrops(state);
        Vec3 center = AspectTriggerUtils.blockCenter(pos);

        // 1. Специальные руды самоцветов Praxis Arcana
        if (block == ModBlocks.ARCANE_GEM_ORE
                || block == ModBlocks.DEEPSLATE_ARCANE_GEM_ORE
                || block == ModBlocks.OUTER_GEM_ORE) {
            handleWildGemOreBreak(serverLevel, serverPlayer, pos, block, center, random, tool, silkTouch, canHarvest);
            return;
        }

        // 2. Разломные жилы Praxis Arcana
        if (block == ModBlocks.RIFT_VEIN || block == ModBlocks.DENSE_RIFT_VEIN) {
            handleRiftVeinBreak(serverLevel, serverPlayer, pos, block, center, random, silkTouch, canHarvest);
            return;
        }

        // Незрелые посевы не дают аспектов
        if (block instanceof CropBlock crop && !crop.isMaxAge(state)) {
            return;
        }

        // Защита от автокликеров и фарма одного блока на месте
        if (isSpammingBlock(serverPlayer, block, serverLevel.getGameTime())) {
            return;
        }

        // 3. Правила из датапаков (data/*/aspect_sources/*.json)
        List<AspectSourceManager.CompiledRule> rules = AspectSourceManager.getBlockRules(block);
        for (AspectSourceManager.CompiledRule entry : rules) {
            AspectSourceRule rule = entry.rule();
            if (silkTouch && !rule.allowSilkTouch()) {
                continue;
            }
            if (random.nextFloat() < rule.chance()) {
                int amount = AspectTriggerUtils.rollRuleAmount(random, rule);
                ArcanaHelper.grantAspect(serverPlayer, entry.aspect(), amount, center);
            }
        }

        // 4. Удвоение лута обычных руд от древа навыков (double_ore_chance)
        if (state.is(ConventionalBlockTags.ORES) && !silkTouch && canHarvest) {
            tryDoubleConventionalOreLoot(serverLevel, serverPlayer, pos, state, blockEntity, tool, random);
        }

        // 5. Контекстные триггеры инструментов, пород и среды
        applyContextualBlockTriggers(serverLevel, serverPlayer, pos, state, block, center, tool, silkTouch, random);
    }

    private static void handleWildGemOreBreak(
            ServerLevel serverLevel,
            ServerPlayer serverPlayer,
            BlockPos pos,
            Block block,
            Vec3 center,
            RandomSource random,
            ItemStack tool,
            boolean silkTouch,
            boolean canHarvest
    ) {
        if (!canHarvest) return;

        if (silkTouch) {
            Block.popResource(serverLevel, pos, new ItemStack(block));
            return;
        }

        MixedGemGenerator.OreTier tier = block == ModBlocks.OUTER_GEM_ORE
                ? MixedGemGenerator.OreTier.OUTER_LANDS
                : (block == ModBlocks.DEEPSLATE_ARCANE_GEM_ORE
                ? MixedGemGenerator.OreTier.DEEPSLATE
                : MixedGemGenerator.OreTier.SURFACE);

        int fortune = AspectTriggerUtils.getFortuneLevel(tool, serverLevel);
        int dropCount = 1 + (fortune > 0 && random.nextFloat() < Math.min(0.60f, fortune * 0.20f) ? 1 : 0);

        if (rollDoubleOreProc(serverPlayer, random)) {
            dropCount *= 2;
            playDoubleOreFeedback(serverLevel, pos);
        }

        for (int i = 0; i < dropCount; i++) {
            Block.popResource(serverLevel, pos, MixedGemGenerator.generateWildGem(random, tier));
        }

        ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITREUS, 1, center);
        if (tier == MixedGemGenerator.OreTier.OUTER_LANDS) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, center);
            if (random.nextFloat() < 0.55f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VACUOS, 1, center);
            }
        }
    }

    private static void handleRiftVeinBreak(
            ServerLevel serverLevel,
            ServerPlayer serverPlayer,
            BlockPos pos,
            Block block,
            Vec3 center,
            RandomSource random,
            boolean silkTouch,
            boolean canHarvest
    ) {
        if (!canHarvest) return;

        if (silkTouch) {
            Block.popResource(serverLevel, pos, new ItemStack(block));
            return;
        }

        boolean dense = block == ModBlocks.DENSE_RIFT_VEIN;
        ArcanaHelper.grantAspect(serverPlayer, ModAspects.ITER, dense ? 2 : 1, center);
        ArcanaHelper.grantAspect(serverPlayer, ModAspects.PRAECANTATIO, dense ? 2 : 1, center);
        ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, center);

        if (dense || random.nextFloat() < 0.50f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.VACUOS, 1, center);
        }
        if (dense || random.nextFloat() < 0.40f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITIUM, 1, center);
        }
    }

    private static void tryDoubleConventionalOreLoot(
            ServerLevel serverLevel,
            ServerPlayer serverPlayer,
            BlockPos pos,
            BlockState state,
            @Nullable BlockEntity blockEntity,
            ItemStack tool,
            RandomSource random
    ) {
        if (!rollDoubleOreProc(serverPlayer, random)) {
            return;
        }

        LootParams.Builder lootBuilder = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL, tool)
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
            playDoubleOreFeedback(serverLevel, pos);
        }
    }

    private static boolean rollDoubleOreProc(ServerPlayer player, RandomSource random) {
        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(player, ModModifiers.DOUBLE_ORE_CHANCE);
        double chance = Mth.clamp(totals.flat() + totals.percent(), 0.0, 0.95);
        return chance > 0.0 && random.nextDouble() < chance;
    }

    private static void playDoubleOreFeedback(ServerLevel level, BlockPos pos) {
        level.playSound(
                null, pos,
                SoundEvents.AMETHYST_CLUSTER_BREAK,
                SoundSource.BLOCKS,
                0.65f, 1.4f
        );
        level.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.35, 0.35, 0.35, 0.05
        );
    }

    private static void applyContextualBlockTriggers(
            ServerLevel serverLevel,
            ServerPlayer serverPlayer,
            BlockPos pos,
            BlockState state,
            Block block,
            Vec3 center,
            ItemStack tool,
            boolean silkTouch,
            RandomSource random
    ) {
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

        // Руды и кристаллы (Potentia / Vitreus)
        if (!silkTouch && state.is(ConventionalBlockTags.ORES) && random.nextFloat() < 0.14f) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.POTENTIA, 1, center);
        }
        if (!silkTouch && (state.is(Blocks.AMETHYST_CLUSTER) || state.is(Blocks.QUARTZ_BLOCK) || state.is(Blocks.GLASS))) {
            if (random.nextFloat() < 0.30f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.VITREUS, 1, center);
            }
        }

        // Породы и руда Внешних Земель (Alienis / Tenebrae / Metallum)
        if (!silkTouch && block == ModBlocks.EREBIUM_ORE) {
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, center);
            ArcanaHelper.grantAspect(serverPlayer, ModAspects.METALLUM, 1, center);
            if (random.nextFloat() < 0.50f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.TENEBRAE, 1, center);
            }
        } else if (block == ModBlocks.OUTER_STONE || block == ModBlocks.OUTER_COBBLE || block == ModBlocks.OUTER_GRAVEL) {
            if (random.nextFloat() < 0.07f) {
                ArcanaHelper.grantAspect(serverPlayer, ModAspects.ALIENIS, 1, center);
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

    private static boolean isSpammingBlock(ServerPlayer player, Block block, long currentTick) {
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
        BreakBucket bucket = BREAK_BUCKETS.computeIfAbsent(player.getUUID(), id -> new BreakBucket());

        if (!blockId.equals(bucket.lastBlockId) || (currentTick - bucket.windowStartTick) > WINDOW_TICKS) {
            bucket.lastBlockId = blockId;
            bucket.windowStartTick = currentTick;
            bucket.count = 1;
            return false;
        }

        bucket.count++;
        return bucket.count > MAX_SAME_BLOCK_IN_WINDOW;
    }
}