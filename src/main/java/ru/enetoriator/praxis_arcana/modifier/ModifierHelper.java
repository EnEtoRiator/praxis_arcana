package ru.enetoriator.praxis_arcana.modifier;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ModifierHelper {

    public record StatTotals(double flat, double percent) {
        public static final StatTotals ZERO = new StatTotals(0.0, 0);

        public StatTotals add(ModifierAmount amount) {
            return switch (amount.mode()) {
                case FLAT -> new StatTotals(this.flat + amount.value(), this.percent);
                case PERCENT -> new StatTotals(this.flat, this.percent + amount.value());
            };
        }

        public double applyTo(double baseValue) {
            return (baseValue + this.flat) * (1.0 + this.percent);
        }
    }

    @FunctionalInterface
    public interface ExternalModifierProvider {
        void collect(ServerPlayer player, Map<Identifier, StatTotals> accumulator);
    }

    private static final Map<UUID, Map<Identifier, StatTotals>> PLAYER_CUSTOM_STATS = new ConcurrentHashMap<>();
    private static final List<ExternalModifierProvider> EXTERNAL_PROVIDERS = new CopyOnWriteArrayList<>();

    private ModifierHelper() {}

    public static void registerExternalSource(ExternalModifierProvider provider) {
        EXTERNAL_PROVIDERS.add(provider);
    }

    public static List<ExternalModifierProvider> getExternalProviders() {
        return EXTERNAL_PROVIDERS;
    }

    public static void setPlayerCustomStats(ServerPlayer player, Map<Identifier, StatTotals> stats) {
        if (stats.isEmpty()) {
            PLAYER_CUSTOM_STATS.remove(player.getUUID());
        } else {
            PLAYER_CUSTOM_STATS.put(player.getUUID(), Map.copyOf(stats));
        }
    }

    public static void clearPlayer(UUID playerId) {
        PLAYER_CUSTOM_STATS.remove(playerId);
    }

    public static StatTotals getTotals(ServerPlayer player, ArcanaModifier modifier) {
        return getTotals(player, modifier.id());
    }

    public static StatTotals getTotals(ServerPlayer player, Identifier modifierId) {
        Map<Identifier, StatTotals> stats = PLAYER_CUSTOM_STATS.get(player.getUUID());
        return stats != null ? stats.getOrDefault(modifierId, StatTotals.ZERO) : StatTotals.ZERO;
    }

    public static double getFlat(ServerPlayer player, ArcanaModifier modifier) {
        return getTotals(player, modifier).flat();
    }

    public static double getPercent(ServerPlayer player, ArcanaModifier modifier) {
        return getTotals(player, modifier).percent();
    }

    public static double apply(ServerPlayer player, ArcanaModifier modifier, double baseValue) {
        return getTotals(player, modifier).applyTo(baseValue);
    }
}
