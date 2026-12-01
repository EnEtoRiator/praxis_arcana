package ru.enetoriator.praxis_arcana;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.enetoriator.praxis_arcana.aspect.AspectTriggerHandler;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceManager;
import ru.enetoriator.praxis_arcana.attachment.ModAttachments;
import ru.enetoriator.praxis_arcana.attribute.ModAttributes;
import ru.enetoriator.praxis_arcana.block.ModBlocks;
import ru.enetoriator.praxis_arcana.command.PraxisCommand;
import ru.enetoriator.praxis_arcana.component.ModComponents;
import ru.enetoriator.praxis_arcana.entity.ModEntities;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.item.ModCreativeTabs;
import ru.enetoriator.praxis_arcana.item.ModItems;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.network.ModNetworking;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

public class PraxisArcana implements ModInitializer {
	public static final String MOD_ID = "praxis_arcana";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Base registry
		ModAspects.initialize();
		ModAttributes.initialize();
		ModModifiers.initialize();

		// Attachments and Components
		ModAttachments.initialize();
		ModComponents.initialize();

		// Items and Creative tab
		ModBlocks.initialize();
		ModItems.initialize();
		ModEntities.initialize();
		ModCreativeTabs.initialize();

		// Datapack managers (JSON resources)
		AspectSourceManager.initialize();
		SkillTreeManager.initialize();
		GemManager.initialize();

		// Game events and Networking
		AspectTriggerHandler.initialize();
		WarpManager.initialize();
		ModNetworking.initialize();
		PraxisCommand.initialize();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
