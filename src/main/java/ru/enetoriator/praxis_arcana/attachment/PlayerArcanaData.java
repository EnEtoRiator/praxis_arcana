package ru.enetoriator.praxis_arcana.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.aspect.Aspect;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record PlayerArcanaData(
        Map<Aspect, Integer> aspects,
        Set<Identifier> unlockedNodes,
        Map<Identifier, ItemStack> socketedGems,
        Set<Identifier> unlockedRecipes,
        Set<Identifier> discoveredItems,
        Set<Identifier> visitedBiomes,
        float soulMaturity,
        float warp
) {

    public static final PlayerArcanaData EMPTY = new PlayerArcanaData(
            Map.of(),
            Set.of(),
            Map.of(),
            Set.of(),
            Set.of(),
            Set.of(),
            0.0f,
            0.0f
    );

    public static final Codec<PlayerArcanaData> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                            Codec.unboundedMap(Aspect.CODEC, Codec.INT)
                                    .optionalFieldOf("aspects", Map.of())
                                    .forGetter(PlayerArcanaData::aspects),
                            Identifier.CODEC.listOf()
                                    .optionalFieldOf("unlocked_nodes", List.of())
                                    .forGetter(data -> List.copyOf(data.unlockedNodes())),
                            Codec.unboundedMap(Identifier.CODEC, ItemStack.CODEC)
                                    .optionalFieldOf("socketed_gems", Map.of())
                                    .forGetter(PlayerArcanaData::socketedGems),
                            Identifier.CODEC.listOf()
                                    .optionalFieldOf("unlocked_recipes", List.of())
                                    .forGetter(data -> List.copyOf(data.unlockedRecipes())),
                            Identifier.CODEC.listOf()
                                    .optionalFieldOf("discovered_items", List.of())
                                    .forGetter(data -> List.copyOf(data.discoveredItems())),
                            Identifier.CODEC.listOf()
                                    .optionalFieldOf("visited_biomes", List.of())
                                    .forGetter(data -> List.copyOf(data.visitedBiomes())),
                            Codec.FLOAT
                                    .optionalFieldOf("soul_maturity", 0.0f)
                                    .forGetter(PlayerArcanaData::soulMaturity),
                            Codec.FLOAT
                                    .optionalFieldOf("warp", 0.0f)
                                    .forGetter(PlayerArcanaData::warp)
                    )
                    .apply(instance, PlayerArcanaData::fromCodec)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerArcanaData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Aspect.STREAM_CODEC, ByteBufCodecs.VAR_INT),
            PlayerArcanaData::aspects,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            PlayerArcanaData::unlockedNodes,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ItemStack.STREAM_CODEC),
            PlayerArcanaData::socketedGems,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            PlayerArcanaData::unlockedRecipes,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            PlayerArcanaData::discoveredItems,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            PlayerArcanaData::visitedBiomes,
            ByteBufCodecs.FLOAT,
            PlayerArcanaData::soulMaturity,
            ByteBufCodecs.FLOAT,
            PlayerArcanaData::warp,
            PlayerArcanaData::new
    );

    private static PlayerArcanaData fromCodec(
            Map<Aspect, Integer> aspects,
            List<Identifier> unlockedNodes,
            Map<Identifier, ItemStack> socketedGems,
            List<Identifier> unlockedRecipes,
            List<Identifier> discoveredItems,
            List<Identifier> visitedBiomes,
            float soulMaturity,
            float warp
    ) {
        Map<Aspect, Integer> normalizedAspects = aspects.isEmpty() ? Map.of() : Map.copyOf(aspects);
        Map<Identifier, ItemStack> normalizedGems = socketedGems.isEmpty()
                ? Map.of()
                : Collections.unmodifiableMap(new HashMap<>(socketedGems));

        return new PlayerArcanaData(
                normalizedAspects,
                Set.copyOf(unlockedNodes),
                normalizedGems,
                Set.copyOf(unlockedRecipes),
                Set.copyOf(discoveredItems),
                Set.copyOf(visitedBiomes),
                Math.clamp(soulMaturity, 0.0f, 1.0f),
                Math.clamp(warp, 0.0f, 100.0f)
        );
    }

    // read methods
    public int getAspect(Aspect aspect) {
        return this.aspects.getOrDefault(aspect, 0);
    }

    public boolean canAfford(Map<Aspect, Integer> cost) {
        for (var entry : cost.entrySet()) {
            if (getAspect(entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    public boolean hasNode(Identifier nodeId) {
        return this.unlockedNodes.contains(nodeId);
    }

    public ItemStack getSocketGem(Identifier nodeId) {
        return this.socketedGems.getOrDefault(nodeId, ItemStack.EMPTY);
    }

    public boolean hasRecipe(Identifier recipeId) {
        return this.unlockedRecipes.contains(recipeId);
    }

    // immutable update methods
    public PlayerArcanaData withAspectAdded(Aspect aspect, int amount) {
        if (amount <= 0) return this;
        HashMap<Aspect, Integer> updated = this.aspects.isEmpty() ? new HashMap<>() : new HashMap<>(this.aspects);
        updated.merge(aspect, amount, Integer::sum);
        return new PlayerArcanaData(
                Collections.unmodifiableMap(updated),
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withAspectSpent(Map<Aspect, Integer> cost) {
        if (cost.isEmpty()) return this;
        HashMap<Aspect, Integer> updated = this.aspects.isEmpty()
                ? new HashMap<>()
                : new HashMap<>(this.aspects);

        for (var entry : cost.entrySet()) {
            int remaining = updated.getOrDefault(entry.getKey(), 0) - entry.getValue();
            if (remaining > 0) {
                updated.put(entry.getKey(), remaining);
            } else {
                updated.remove(entry.getKey());
            }
        }

        return new PlayerArcanaData(
                updated.isEmpty() ? Map.of() : Collections.unmodifiableMap(updated),
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withNodeUnlocked(Identifier nodeId) {
        if (this.unlockedNodes.contains(nodeId)) return this;
        HashSet<Identifier> updated = new HashSet<>(this.unlockedNodes);
        updated.add(nodeId);
        return new PlayerArcanaData(
                this.aspects,
                Set.copyOf(updated),
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withSocketedGem(Identifier nodeId, ItemStack gemStack) {
        Map<Identifier, ItemStack> updated = this.socketedGems.isEmpty()
                ? new HashMap<>()
                : new HashMap<>(this.socketedGems);
        if (gemStack.isEmpty()) {
            updated.remove(nodeId);
        } else {
            updated.put(nodeId, gemStack.copyWithCount(1));
        }
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                updated.isEmpty() ? Map.of() : Collections.unmodifiableMap(updated),
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withRecipeUnlocked(Identifier recipeId) {
        if (this.unlockedRecipes.contains(recipeId)) return this;
        HashSet<Identifier> updated = new HashSet<>(this.unlockedRecipes);
        updated.add(recipeId);
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                this.socketedGems,
                Set.copyOf(updated),
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withItemDiscovered(Identifier itemId) {
        if (this.discoveredItems.contains(itemId)) return this;
        HashSet<Identifier> updated = new HashSet<>(this.discoveredItems);
        updated.add(itemId);
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                Set.copyOf(updated),
                this.visitedBiomes,
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withBiomeVisited(Identifier biomeId) {
        if (this.visitedBiomes.contains(biomeId)) return this;
        HashSet<Identifier> updated = new HashSet<>(this.visitedBiomes);
        updated.add(biomeId);
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                Set.copyOf(updated),
                this.soulMaturity,
                this.warp
        );
    }

    public PlayerArcanaData withSoulMaturity(float maturity) {
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                Math.clamp(maturity, 0.0f, 1.0f),
                this.warp
        );
    }

    public PlayerArcanaData withWarp(float warp) {
        return new PlayerArcanaData(
                this.aspects,
                this.unlockedNodes,
                this.socketedGems,
                this.unlockedRecipes,
                this.discoveredItems,
                this.visitedBiomes,
                this.soulMaturity,
                Math.clamp(warp, 0.0f, 100.0f)
        );
    }
}