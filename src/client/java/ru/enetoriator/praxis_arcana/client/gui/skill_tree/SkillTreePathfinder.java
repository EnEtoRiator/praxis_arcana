package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public final class SkillTreePathfinder {

    public record PathPlan(
            List<SkillNode> steps,
            Set<String> edgeKeys,
            Map<Aspect, Integer> totalCost,
            boolean reachable
    ) {}

    private @Nullable Identifier cachedTargetId = null;
    private int cachedUnlockedHash = 0;
    private @Nullable PathPlan cachedPlan = null;

    public static String canonicalEdgeKey(Identifier a, Identifier b) {
        String sa = a.toString();
        String sb = b.toString();
        return sa.compareTo(sb) < 0 ? sa + "|" + sb : sb + "|" + sa;
    }

    public boolean isBlockedByMutex(SkillNode node, Map<Identifier, SkillNode> tree, PlayerArcanaData data) {
        if (node.mutexGroup().isEmpty()) return false;
        String targetGroup = node.mutexGroup().get();
        for (Identifier unlockedId : data.unlockedNodes()) {
            SkillNode unlocked = tree.get(unlockedId);
            if (unlocked != null && unlocked.mutexGroup().filter(targetGroup::equals).isPresent()) {
                return true;
            }
        }
        return false;
    }

    public boolean isNodeReachable(SkillNode node, PlayerArcanaData data) {
        if (node.nodeType() == SkillNode.NodeType.START) {
            return true;
        }
        for (Identifier neighborId : node.connections()) {
            if (data.hasNode(neighborId)) {
                return true;
            }
        }
        return false;
    }

    public @Nullable PathPlan resolvePathPlan(
            @Nullable SkillNode target,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data
    ) {
        if (target == null
                || data.hasNode(target.id())
                || isBlockedByMutex(target, tree, data)
                || isNodeReachable(target, data)) {
            this.cachedTargetId = null;
            this.cachedPlan = null;
            return null;
        }

        int unlockedHash = data.unlockedNodes().hashCode();
        if (target.id().equals(this.cachedTargetId) && unlockedHash == this.cachedUnlockedHash) {
            return this.cachedPlan;
        }

        Map<Identifier, List<Identifier>> adj = new HashMap<>();
        for (SkillNode n : tree.values()) {
            adj.computeIfAbsent(n.id(), k -> new ArrayList<>());
            for (Identifier to : n.connections()) {
                if (tree.containsKey(to)) {
                    adj.get(n.id()).add(to);
                    adj.computeIfAbsent(to, k -> new ArrayList<>()).add(n.id());
                }
            }
        }

        Queue<Identifier> queue = new ArrayDeque<>();
        Map<Identifier, Identifier> parent = new HashMap<>();
        Set<Identifier> visited = new HashSet<>();

        for (SkillNode n : tree.values()) {
            if (data.hasNode(n.id())) {
                queue.add(n.id());
                visited.add(n.id());
            }
        }

        if (queue.isEmpty()) {
            for (SkillNode n : tree.values()) {
                if (n.nodeType() == SkillNode.NodeType.START) {
                    queue.add(n.id());
                    visited.add(n.id());
                }
            }
        }

        boolean found = false;
        while (!queue.isEmpty()) {
            Identifier curr = queue.poll();
            if (curr.equals(target.id())) {
                found = true;
                break;
            }
            for (Identifier next : adj.getOrDefault(curr, List.of())) {
                SkillNode nextNode = tree.get(next);
                if (nextNode != null && !isBlockedByMutex(nextNode, tree, data) && visited.add(next)) {
                    parent.put(next, curr);
                    queue.add(next);
                }
            }
        }

        PathPlan plan;
        if (!found) {
            plan = new PathPlan(List.of(), Set.of(), Map.of(), false);
        } else {
            List<SkillNode> steps = new ArrayList<>();
            Set<String> edges = new HashSet<>();
            Map<Aspect, Integer> totalCost = new LinkedHashMap<>();

            Identifier stepId = target.id();
            while (stepId != null && !data.hasNode(stepId)) {
                SkillNode stepNode = tree.get(stepId);
                if (stepNode != null) {
                    steps.add(stepNode);
                    for (Map.Entry<Aspect, Integer> e : stepNode.cost().entrySet()) {
                        totalCost.merge(e.getKey(), e.getValue(), Integer::sum);
                    }
                }
                Identifier prevId = parent.get(stepId);
                if (prevId != null) {
                    edges.add(canonicalEdgeKey(prevId, stepId));
                }
                stepId = prevId;
            }
            Collections.reverse(steps);
            plan = new PathPlan(List.copyOf(steps), Set.copyOf(edges), Collections.unmodifiableMap(totalCost), true);
        }

        this.cachedTargetId = target.id();
        this.cachedUnlockedHash = unlockedHash;
        this.cachedPlan = plan;
        return plan;
    }
}