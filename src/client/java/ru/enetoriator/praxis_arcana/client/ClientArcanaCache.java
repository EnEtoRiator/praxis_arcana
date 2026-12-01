package ru.enetoriator.praxis_arcana.client;

import net.minecraft.resources.Identifier;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.util.*;

/**
 * Client cache and notification feed
 */
public final class ClientArcanaCache {
    private static PlayerArcanaData cachedData = PlayerArcanaData.EMPTY;
    private static final List<AspectToast> TOASTS = new ArrayList<>();
    private static Map<Identifier, SkillNode> skilltree = Map.of();
    private static volatile float warp = 0.0f;

    public static float getWarp() {
        return warp;
    }

    public static void setWarp(float value) {
        warp = Math.clamp(value, 0.0f, 100.0f);
    }

    private ClientArcanaCache() {}

    public static PlayerArcanaData getCachedData() { return cachedData; }

    public static void setCachedData(PlayerArcanaData data) { cachedData = data; }

    public static void addToast(Aspect aspect, int amount) {
        // if aspect already in list, sum and update timer
        for (AspectToast toast : TOASTS) {
            if (toast.aspect == aspect) {
                toast.amount += amount;
                toast.remainingTicks = 50;
                return;
            }
        }
        if (TOASTS.size() >= 5) {
            TOASTS.removeFirst();
        }
        TOASTS.add(new AspectToast(aspect, amount, 50));
    }

    public static Map<Identifier, SkillNode> getSkilltree() {
        return skilltree;
    }

    public static void setSkilltree(List<SkillNode> nodes) {
        Map<Identifier, SkillNode> map = new LinkedHashMap<>(nodes.size());
        for (SkillNode node : nodes) {
            map.put(node.id(), node);
        }
        skilltree = Map.copyOf(map);
    }

    public static void tick() {
        Iterator<AspectToast> it = TOASTS.iterator();
        while (it.hasNext()) {
            AspectToast toast = it.next();
            toast.remainingTicks--;
            if (toast.remainingTicks <= 0) {
                it.remove();
            }
        }
    }

    public static List<AspectToast> getActiveToasts() { return TOASTS; }

    public static final class AspectToast {
        public final Aspect aspect;
        public int amount;
        public int remainingTicks;

        public AspectToast(Aspect aspect, int amount, int remainingTicks) {
            this.aspect = aspect;
            this.amount = amount;
            this.remainingTicks = remainingTicks;
        }
    }
}
