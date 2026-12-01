package ru.enetoriator.praxis_arcana.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;

public record SkillNode(
        Identifier id,
        NodeType nodeType,
        Item icon,
        Optional<Identifier> iconTexture,
        int x,
        int y,
        Map<Aspect, Integer> cost,
        List<Identifier> connections,
        Optional<String> mutexGroup,
        List<AttributeEntry> attributes,
        Map<Identifier, ModifierAmount> modifiers,
        Optional<SocketResonance> socketResonance
) {
    public enum NodeType implements StringRepresentable {
        START(0xFFFBBF24, 28),
        COMMON(0xFF94A3B8, 18),
        UNCOMMON(0xFF22C55E, 20),
        RARE(0xFF3B82F6, 22),
        EPIC(0xFFA855F7, 24),
        LEGENDARY(0xFFF59E0B, 28),
        SOCKET(0xFF06B6D4, 24);

        private final String serializedName;
        private final int frameColor;
        private final int renderSize;

        NodeType(int frameColor, int renderSize) {
            this.serializedName = this.name().toLowerCase(Locale.ROOT);
            this.frameColor = frameColor;
            this.renderSize = renderSize;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }

        public static final Codec<NodeType> CODEC = StringRepresentable.fromEnum(NodeType::values);
        private static final IntFunction<NodeType> BY_ID = ByIdMap.continuous(
                NodeType::ordinal,
                values(),
                ByIdMap.OutOfBoundsStrategy.ZERO
        );

        public static final StreamCodec<ByteBuf, NodeType> STREAM_CODEC =
                ByteBufCodecs.idMapper(BY_ID, NodeType::ordinal);

        public int getFrameColor() {
            return this.frameColor;
        }

        public int getRenderSize() {
            return this.renderSize;
        }
    }

    public static Codec<SkillNode> fileCodec(Identifier defaultId) {
        return RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("id", defaultId)
                        .forGetter(SkillNode::id),
                NodeType.CODEC.optionalFieldOf("type", NodeType.COMMON)
                        .forGetter(SkillNode::nodeType),
                BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon", Items.BOOK)
                        .forGetter(SkillNode::icon),
                Codec.STRING.optionalFieldOf("icon_texture")
                        .xmap(opt -> opt.map(SkillNode::resolveIconTexture), opt -> opt.map(Identifier::toString))
                        .forGetter(SkillNode::iconTexture),
                Codec.INT.fieldOf("x")
                        .forGetter(SkillNode::x),
                Codec.INT.fieldOf("y")
                        .forGetter(SkillNode::y),
                Codec.unboundedMap(Aspect.CODEC, Codec.INT).optionalFieldOf("cost", Map.of())
                        .forGetter(SkillNode::cost),
                Identifier.CODEC.listOf().optionalFieldOf("connections", List.of())
                        .forGetter(SkillNode::connections),
                Codec.STRING.optionalFieldOf("mutex_group")
                        .forGetter(SkillNode::mutexGroup),
                AttributeEntry.CODEC.listOf().optionalFieldOf("attributes", List.of())
                        .forGetter(SkillNode::attributes),
                Codec.unboundedMap(Identifier.CODEC, ModifierAmount.CODEC).optionalFieldOf("modifiers", Map.of())
                        .forGetter(SkillNode::modifiers),
                SocketResonance.CODEC.optionalFieldOf("socket_resonance")
                        .forGetter(SkillNode::socketResonance)
        ).apply(instance, SkillNode::new));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillNode> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SkillNode::id,
            NodeType.STREAM_CODEC, SkillNode::nodeType,
            ByteBufCodecs.registry(BuiltInRegistries.ITEM.key()), SkillNode::icon,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), SkillNode::iconTexture,
            ByteBufCodecs.VAR_INT, SkillNode::x,
            ByteBufCodecs.VAR_INT, SkillNode::y,
            ByteBufCodecs.map(HashMap::new, Aspect.STREAM_CODEC, ByteBufCodecs.VAR_INT), SkillNode::cost,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), SkillNode::connections,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), SkillNode::mutexGroup,
            AttributeEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SkillNode::attributes,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ModifierAmount.STREAM_CODEC), SkillNode::modifiers,
            ByteBufCodecs.optional(SocketResonance.STREAM_CODEC), SkillNode::socketResonance,
            SkillNode::new
    );

    /**
     * Преобразует короткое имя вроде "combat/fire_orb" или "praxis_arcana:fire_orb"
     * в полный путь ресурса "praxis_arcana:textures/icons/combat/fire_orb.png".
     */
    public static Identifier resolveIconTexture(String raw) {
        Identifier parsed = raw.contains(":") ? Identifier.parse(raw) : PraxisArcana.id(raw);
        String path = parsed.getPath();
        if (!path.startsWith("textures/")) {
            path = path.startsWith("icons/") ? "textures/" + path : "textures/icons/" + path;
        }
        if (!path.endsWith(".png")) {
            path = path + ".png";
        }
        return Identifier.fromNamespaceAndPath(parsed.getNamespace(), path);
    }

    public SkillNode withConnections(List<Identifier> resolvedConnections) {
        return new SkillNode(
                this.id,
                this.nodeType,
                this.icon,
                this.iconTexture,
                this.x,
                this.y,
                this.cost,
                List.copyOf(resolvedConnections),
                this.mutexGroup,
                this.attributes,
                this.modifiers,
                this.socketResonance
        );
    }

    public double getResonanceBonus(Identifier gemId) {
        if (this.socketResonance.isPresent() && this.socketResonance.get().matches(gemId)) {
            return this.socketResonance.get().bonusMultiplier();
        }
        return 0.0;
    }

    public String titleKey() {
        return "skill." + this.id.getNamespace() + "." + this.id.getPath().replace('/', '.');
    }

    public String descriptionKey() {
        return titleKey() + ".desc";
    }

    public record AttributeEntry(
            Holder<Attribute> attribute,
            double amount,
            AttributeModifier.Operation operation
    ) {
        public static final Codec<AttributeEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute")
                        .forGetter(AttributeEntry::attribute),
                Codec.DOUBLE.fieldOf("amount")
                        .forGetter(AttributeEntry::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE)
                        .forGetter(AttributeEntry::operation)
        ).apply(instance, AttributeEntry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, AttributeEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.holderRegistry(BuiltInRegistries.ATTRIBUTE.key()), AttributeEntry::attribute,
                ByteBufCodecs.DOUBLE, AttributeEntry::amount,
                AttributeModifier.Operation.STREAM_CODEC, AttributeEntry::operation,
                AttributeEntry::new
        );
    }
}