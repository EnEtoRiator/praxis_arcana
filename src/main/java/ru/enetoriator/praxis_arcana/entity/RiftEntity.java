package ru.enetoriator.praxis_arcana.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RiftEntity extends Entity {

    public static final ResourceKey<Level> OUTER_LANDS_KEY =
            ResourceKey.create(Registries.DIMENSION, PraxisArcana.id("outer_lands"));

    private static final EntityDataAccessor<Boolean> DATA_STABILIZED =
            SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);

    private static final Map<UUID, Long> TELEPORT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Set<UUID> MUST_EXIT_RIFT = ConcurrentHashMap.newKeySet();
    private static final long TELEPORT_COOLDOWN_TICKS = 40L; // 2 секунды
    private static final double PAIRED_SEARCH_RADIUS = 16.0;

    private Identifier targetDimension = OUTER_LANDS_KEY.identifier();
    private @Nullable BlockPos targetPos = null;
    private int maxAge = 6000; // -1 = бесконечный разлом

    public RiftEntity(EntityType<? extends RiftEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static RiftEntity create(
            ServerLevel level,
            Vec3 pos,
            Identifier targetDimension,
            @Nullable BlockPos targetPos,
            boolean stabilized,
            int maxAge
    ) {
        RiftEntity rift = new RiftEntity(ModEntities.RIFT, level);
        rift.setPos(pos.x, pos.y, pos.z);
        rift.setTargetDimension(targetDimension);
        rift.setTargetPos(targetPos);
        rift.setStabilized(stabilized);
        rift.setMaxAge(stabilized ? -1 : maxAge);
        return rift;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STABILIZED, false);
    }

    public boolean isStabilized() {
        return this.entityData.get(DATA_STABILIZED);
    }

    public void setStabilized(boolean stabilized) {
        this.entityData.set(DATA_STABILIZED, stabilized);
        if (stabilized) {
            this.maxAge = -1;
        }
    }

    public Identifier getTargetDimension() {
        return this.targetDimension;
    }

    public void setTargetDimension(Identifier targetDimension) {
        this.targetDimension = targetDimension;
    }

    public @Nullable BlockPos getTargetPos() {
        return this.targetPos;
    }

    public void setTargetPos(@Nullable BlockPos targetPos) {
        this.targetPos = targetPos;
    }

    public void setMaxAge(int maxAge) {
        this.maxAge = maxAge;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            spawnClientParticles();
            return;
        }

        if (!isStabilized() && this.maxAge > 0 && this.tickCount >= this.maxAge) {
            this.level().playSound(
                    null,
                    this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ENDER_EYE_DEATH,
                    SoundSource.AMBIENT,
                    0.9f,
                    0.6f
            );
            this.discard();
            return;
        }

        if (this.tickCount % 80 == 0) {
            this.level().playSound(
                    null,
                    this.getX(), this.getY() + 1.0, this.getZ(),
                    SoundEvents.PORTAL_AMBIENT,
                    SoundSource.AMBIENT,
                    0.35f,
                    isStabilized() ? 1.25f : 0.75f
            );
        }
    }

    private void spawnClientParticles() {
        if (this.random.nextInt(2) != 0) return;

        double ox = (this.random.nextDouble() - 0.5) * 0.9;
        double oy = this.random.nextDouble() * 2.2 + 0.15;
        double oz = (this.random.nextDouble() - 0.5) * 0.9;

        double vx = (this.random.nextDouble() - 0.5) * 0.04;
        double vy = (this.random.nextDouble() - 0.5) * 0.04;
        double vz = (this.random.nextDouble() - 0.5) * 0.04;

        this.level().addParticle(
                isStabilized() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                this.getX() + ox,
                this.getY() + oy,
                this.getZ() + oz,
                vx, vy, vz
        );

        if (this.random.nextInt(3) == 0) {
            this.level().addParticle(
                    ParticleTypes.PORTAL,
                    this.getX() + ox * 1.4,
                    this.getY() + oy,
                    this.getZ() + oz * 1.4,
                    -ox * 0.15, 0.02, -oz * 0.15
            );
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (this.level().isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        // Если игрок только что появился рядом с порталом и ещё не отходил от него — ждём выхода
        if (MUST_EXIT_RIFT.contains(serverPlayer.getUUID())) {
            return;
        }

        tryTransferPlayer(serverPlayer);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            MUST_EXIT_RIFT.remove(serverPlayer.getUUID());
            tryTransferPlayer(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    public void tryTransferPlayer(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel currentLevel)) return;

        MinecraftServer server = currentLevel.getServer();
        long now = server.getTickCount();
        Long cooldownUntil = TELEPORT_COOLDOWNS.get(player.getUUID());
        if (cooldownUntil != null && now < cooldownUntil) {
            return;
        }

        ResourceKey<Level> destKey = ResourceKey.create(Registries.DIMENSION, this.targetDimension);
        ServerLevel destLevel = server.getLevel(destKey);
        if (destLevel == null) {
            player.sendSystemMessage(
                    Component.translatable("message.praxis_arcana.rift.unstable_void")
            );
            TELEPORT_COOLDOWNS.put(player.getUUID(), now + 40L);
            return;
        }

        TELEPORT_COOLDOWNS.put(player.getUUID(), now + TELEPORT_COOLDOWN_TICKS);

        // 1. Определяем базовую точку и находим/создаём парный разлом в радиусе 16 блоков
        BlockPos baseAnchor = resolveRiftAnchorPos(destLevel);
        RiftEntity pairedRift = findOrCreatePairedRift(
                destLevel,
                baseAnchor,
                currentLevel.dimension().identifier(),
                this.blockPosition()
        );

        // Жёстко привязываем targetPos к координатам самого парного разлома, чтобы порталы не плодились
        BlockPos riftAnchorPos = pairedRift.blockPosition();
        this.targetPos = riftAnchorPos;

        // 2. Высаживаем игрока в 2-3 блоках сбоку от разлома, а не внутри него
        Vec3 safeLanding = findSafeLandingVec(destLevel, riftAnchorPos);

        // Ставим блокировку повторного касания до выхода из зоны портала
        MUST_EXIT_RIFT.add(player.getUUID());

        currentLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.85f);
        player.teleport(new TeleportTransition(
                destLevel,
                safeLanding,
                Vec3.ZERO,
                player.getYRot(),
                player.getXRot(),
                TeleportTransition.DO_NOTHING
        ));
        destLevel.playSound(null, safeLanding.x, safeLanding.y, safeLanding.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.15f);
    }

    /**
     * Вызывается из серверного тика для снятия блокировки касания, когда игрок отошёл от всех разломов.
     */
    public static void updatePlayerExitState(ServerPlayer player) {
        if (!MUST_EXIT_RIFT.contains(player.getUUID())) {
            return;
        }
        AABB checkArea = player.getBoundingBox().inflate(0.75);
        List<RiftEntity> touching = player.level().getEntitiesOfClass(RiftEntity.class, checkArea);
        if (touching.isEmpty()) {
            MUST_EXIT_RIFT.remove(player.getUUID());
        }
    }

    private BlockPos resolveRiftAnchorPos(ServerLevel destLevel) {
        if (this.targetPos != null) {
            destLevel.getChunk(this.targetPos.getX() >> 4, this.targetPos.getZ() >> 4);
            return this.targetPos;
        }

        int baseX = this.getBlockX();
        int baseZ = this.getBlockZ();

        // 1. Ищем ближайшую твёрдую поверхность острова в радиусе до 48 блоков
        for (int radius = 0; radius <= 48; radius += 4) {
            for (int dx = -radius; dx <= radius; dx += 4) {
                for (int dz = -radius; dz <= radius; dz += 4) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) continue;

                    int checkX = baseX + dx;
                    int checkZ = baseZ + dz;
                    destLevel.getChunk(checkX >> 4, checkZ >> 4);

                    int topY = destLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, checkX, checkZ);
                    if (topY > destLevel.getMinY() + 1) {
                        return new BlockPos(checkX, topY, checkZ);
                    }
                }
            }
        }

        // 2. Если рядом нет островов — создаём безопасную обсидиановую площадку 5x5
        BlockPos platformCenter = new BlockPos(baseX, 80, baseZ);
        for (int px = -2; px <= 2; px++) {
            for (int pz = -2; pz <= 2; pz++) {
                BlockPos floorPos = platformCenter.offset(px, -1, pz);
                destLevel.setBlockAndUpdate(
                        floorPos,
                        (Math.abs(px) == 2 || Math.abs(pz) == 2)
                                ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                                : Blocks.OBSIDIAN.defaultBlockState()
                );
                for (int py = 0; py <= 2; py++) {
                    destLevel.setBlockAndUpdate(platformCenter.offset(px, py, pz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        return platformCenter;
    }

    private RiftEntity findOrCreatePairedRift(
            ServerLevel destLevel,
            BlockPos anchorBlock,
            Identifier returnDimension,
            BlockPos returnRiftPos
    ) {
        destLevel.getChunk(anchorBlock.getX() >> 4, anchorBlock.getZ() >> 4);

        AABB searchBox = new AABB(anchorBlock).inflate(PAIRED_SEARCH_RADIUS);
        List<RiftEntity> nearby = destLevel.getEntitiesOfClass(RiftEntity.class, searchBox);
        if (!nearby.isEmpty()) {
            RiftEntity existing = nearby.stream()
                    .min(Comparator.comparingDouble(r -> r.blockPosition().distSqr(anchorBlock)))
                    .orElse(nearby.getFirst());

            if (existing.getTargetPos() == null) {
                existing.setTargetPos(returnRiftPos);
            }
            return existing;
        }

        RiftEntity returnRift = create(
                destLevel,
                Vec3.atBottomCenterOf(anchorBlock),
                returnDimension,
                returnRiftPos,
                isStabilized(),
                isStabilized() ? -1 : 6000
        );
        destLevel.addFreshEntity(returnRift);
        return returnRift;
    }

    private Vec3 findSafeLandingVec(ServerLevel destLevel, BlockPos riftPos) {
        // Проверяем точки на расстоянии 2 и 3 блоков по всем 8 направлениям вокруг портала
        int[][] offsets = {
                {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                {2, 2}, {-2, 2}, {2, -2}, {-2, -2},
                {3, 0}, {-3, 0}, {0, 3}, {0, -3}
        };

        for (int[] off : offsets) {
            int cx = riftPos.getX() + off[0];
            int cz = riftPos.getZ() + off[1];
            destLevel.getChunk(cx >> 4, cz >> 4);

            for (int dy = 1; dy >= -2; dy--) {
                BlockPos feet = new BlockPos(cx, riftPos.getY() + dy, cz);
                if (isStandableSpot(destLevel, feet)) {
                    return Vec3.atBottomCenterOf(feet);
                }
            }
        }

        // Запасной вариант (например, на узком шпиле): ставим опору в 2 блоках сбоку от разлома
        BlockPos fallbackFeet = riftPos.offset(2, 0, 0);
        destLevel.setBlockAndUpdate(fallbackFeet.below(), Blocks.OBSIDIAN.defaultBlockState());
        destLevel.setBlockAndUpdate(fallbackFeet, Blocks.AIR.defaultBlockState());
        destLevel.setBlockAndUpdate(fallbackFeet.above(), Blocks.AIR.defaultBlockState());
        return Vec3.atBottomCenterOf(fallbackFeet);
    }

    private static boolean isStandableSpot(ServerLevel level, BlockPos feet) {
        boolean hasFloor = !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
        boolean feetClear = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
        boolean headClear = level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
        return hasFloor && feetClear && headClear;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        String dimStr = input.getStringOr("TargetDimension", OUTER_LANDS_KEY.identifier().toString());
        Identifier parsed = Identifier.tryParse(dimStr);
        this.targetDimension = parsed != null ? parsed : OUTER_LANDS_KEY.identifier();

        if (input.getBooleanOr("HasTargetPos", false)) {
            this.targetPos = new BlockPos(
                    input.getIntOr("TargetX", 0),
                    input.getIntOr("TargetY", 80),
                    input.getIntOr("TargetZ", 0)
            );
        } else {
            this.targetPos = null;
        }

        this.maxAge = input.getIntOr("MaxAge", 6000);
        setStabilized(input.getBooleanOr("Stabilized", false));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("TargetDimension", this.targetDimension.toString());
        output.putBoolean("HasTargetPos", this.targetPos != null);
        if (this.targetPos != null) {
            output.putInt("TargetX", this.targetPos.getX());
            output.putInt("TargetY", this.targetPos.getY());
            output.putInt("TargetZ", this.targetPos.getZ());
        }
        output.putInt("MaxAge", this.maxAge);
        output.putBoolean("Stabilized", isStabilized());
    }
}