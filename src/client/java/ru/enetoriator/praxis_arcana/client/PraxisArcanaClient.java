package ru.enetoriator.praxis_arcana.client;

import com.mojang.blaze3d.platform.InputConstants;
import mod.azure.azurelib.render.item.AzItemRendererRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.block.ModBlocks;
import ru.enetoriator.praxis_arcana.block.entity.ModBlockEntities;
import ru.enetoriator.praxis_arcana.client.gui.SkillTreeScreen;
import ru.enetoriator.praxis_arcana.client.hud.WarpHudOverlay;
import ru.enetoriator.praxis_arcana.client.render.ArcanistRenderer;
import ru.enetoriator.praxis_arcana.client.render.RiftRenderer;
import ru.enetoriator.praxis_arcana.client.renderer.base.SimpleBlockRenderer;
import ru.enetoriator.praxis_arcana.client.renderer.base.SimpleItemRenderer;
import ru.enetoriator.praxis_arcana.entity.ModEntities;

public class PraxisArcanaClient implements ClientModInitializer {

	private static final KeyMapping.Category KEY_CATEGORY =
			KeyMapping.Category.register(PraxisArcana.id("general"));

	public static final KeyMapping OPEN_SKILL_TREE_KEY = new KeyMapping(
			"key.praxis_arcana.open_skill_tree",
			InputConstants.Type.KEYBOARD,
			InputConstants.KEY_K,
			KEY_CATEGORY
	);

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(OPEN_SKILL_TREE_KEY);
		ClientNetworking.initialize();
		ArcanaHudOverlay.initialize();
		EntityRenderers.register(ModEntities.RIFT, RiftRenderer::new);
		EntityRenderers.register(ModEntities.ARCANIST, ArcanistRenderer::new);
		WarpHudOverlay.initialize();

		BlockEntityRenderers.register(
				ModBlockEntities.GEM_INFUSER,
				context -> new SimpleBlockRenderer<>("gem_infuser")
		);

		AzItemRendererRegistry.register(
				ModBlocks.GEM_INFUSER.asItem(),
				() -> SimpleItemRenderer.of(ModBlocks.GEM_INFUSER)
		);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level != null) {
				ClientArcanaCache.tick();
				while (OPEN_SKILL_TREE_KEY.consumeClick()) {
					if (client.gui.screen() == null) {
						client.setScreenAndShow(new SkillTreeScreen());
					}
				}
			}
		});
	}
}