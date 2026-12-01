package ru.enetoriator.praxis_arcana.modifier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.jspecify.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public record ArcanaModifier(
        Identifier id,
        @Nullable Holder<Attribute> attributeHolder
        ) {

    private static final DecimalFormat NUMBER_FORMAT =
            new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    public static ArcanaModifier ofAttribute(Identifier id, Holder<Attribute> attributeHolder) {
        return new ArcanaModifier(id, attributeHolder);
    }

    public static ArcanaModifier custom(Identifier id) {
        return new ArcanaModifier(id, null);
    }

    public boolean isVanillaAttribute() {
        return this.attributeHolder != null;
    }

    public String tooltipKey(boolean isDebuff) {
        String prefix = isDebuff ? "debuff" : "buff";
        return "tooltip.praxis_arcana." + prefix + "." + this.id.getPath().replace('/', '.');
    }

    public Component formatTooltip(ModifierAmount amount, boolean isDebuff) {
        double abs = Math.abs(amount.value());
        String formatted = switch (amount.mode()) {
            case FLAT -> NUMBER_FORMAT.format(abs);
            case PERCENT -> NUMBER_FORMAT.format(abs * 100) + "%";
        };
        ChatFormatting color = isDebuff ? ChatFormatting.RED : ChatFormatting.GREEN;
        return Component.translatable(tooltipKey(isDebuff), formatted).withStyle(color);
    }
}
