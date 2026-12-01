package ru.enetoriator.praxis_arcana.attachment;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public final class ModAttachments {

    public static final AttachmentType<PlayerArcanaData> ARCANA_DATA = AttachmentRegistry.create(
            PraxisArcana.id("arcana_data"),
            builder -> builder
                    .initializer(() -> PlayerArcanaData.EMPTY)
                    .persistent(PlayerArcanaData.CODEC)
                    .copyOnDeath()
    );

    private ModAttachments() {}

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModAttachments] Aspect holder and progressing registered");
    }

}
