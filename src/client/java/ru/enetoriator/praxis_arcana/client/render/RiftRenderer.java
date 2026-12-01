package ru.enetoriator.praxis_arcana.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.entity.RiftEntity;

public class RiftRenderer extends EntityRenderer<RiftEntity, RiftRenderState> {

    private static final Identifier TEXTURE = PraxisArcana.id("textures/entity/rift.png");
    private static final int FRAME_COUNT = 7;
    private static final int TICKS_PER_FRAME = 3;

    public RiftRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public RiftRenderState createRenderState() {
        return new RiftRenderState();
    }

    @Override
    public void extractRenderState(RiftEntity entity, RiftRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.age = entity.tickCount + partialTick;
        state.stabilized = entity.isStabilized();
    }

    @Override
    public void submit(
            RiftRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        super.submit(state, poseStack, collector, cameraState);

        poseStack.pushPose();
        poseStack.translate(0.0, 1.25, 0.0);
        poseStack.rotate(cameraState.orientation);

        float pulse = 1.0f + 0.07f * Mth.sin(state.age * 0.12f);
        float halfW = 0.65f * pulse;
        float halfH = 1.35f * pulse;

        int frame = ((int) (state.age / TICKS_PER_FRAME)) % FRAME_COUNT;
        float vMin = (float) frame / FRAME_COUNT;
        float vMax = (float) (frame + 1) / FRAME_COUNT;

        int coreColor = state.stabilized ? 0xFFA5F3FC : 0xFFFFFFFF;
        int auraColor = state.stabilized ? 0x55FBBF24 : 0x559333EA;

        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(TEXTURE),
                (pose, consumer) -> {
                    Matrix4f mat = pose.pose();
                    // Внешний полупрозрачный ореол
                    drawQuad(consumer, mat, halfW * 1.25f, halfH * 1.12f, -0.01f, vMin, vMax, auraColor);
                    // Яркое ядро разлома
                    drawQuad(consumer, mat, halfW, halfH, 0.0f, vMin, vMax, coreColor);
                }
        );

        poseStack.popPose();
    }

    private static void drawQuad(
            VertexConsumer consumer,
            Matrix4f mat,
            float halfW,
            float halfH,
            float z,
            float vMin,
            float vMax,
            int argb
    ) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        consumer.addVertex(mat, -halfW, -halfH, z)
                .setColor(r, g, b, a)
                .setUv(0.0f, vMax)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(0.0f, 0.0f, 1.0f);

        consumer.addVertex(mat, halfW, -halfH, z)
                .setColor(r, g, b, a)
                .setUv(1.0f, vMax)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(0.0f, 0.0f, 1.0f);

        consumer.addVertex(mat, halfW, halfH, z)
                .setColor(r, g, b, a)
                .setUv(1.0f, vMin)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(0.0f, 0.0f, 1.0f);

        consumer.addVertex(mat, -halfW, halfH, z)
                .setColor(r, g, b, a)
                .setUv(0.0f, vMin)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(0.0f, 0.0f, 1.0f);
    }
}