package ru.enetoriator.praxis_arcana.block;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import java.util.function.Function;

public final class ModBlocks {

    // --- 1. Руды диких самоцветов ---
    public static final Block ARCANE_GEM_ORE = registerBlock(
            "arcane_gem_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(3.0f, 3.0f)
                    .sound(SoundType.STONE),
            props -> new DropExperienceBlock(UniformInt.of(2, 5), props)
    );

    public static final Block DEEPSLATE_ARCANE_GEM_ORE = registerBlock(
            "deepslate_arcane_gem_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(4.5f, 3.0f)
                    .sound(SoundType.DEEPSLATE),
            props -> new DropExperienceBlock(UniformInt.of(2, 5), props)
    );

    public static final Block OUTER_GEM_ORE = registerBlock(
            "outer_gem_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(5.0f, 6.0f)
                    .lightLevel(state -> 4)
                    .sound(SoundType.GILDED_BLACKSTONE),
            props -> new DropExperienceBlock(UniformInt.of(4, 8), props)
    );

    public static final Block EREBIUM_ORE = registerBlock(
            "erebium_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(5.0f, 6.0f)
                    .lightLevel(state -> 1)
                    .sound(SoundType.GILDED_BLACKSTONE),
            props -> new DropExperienceBlock(UniformInt.of(2, 5), props)
    );

    // --- 2. Разломные жилы ---
    public static final Block RIFT_VEIN = registerBlock(
            "rift_vein",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .instrument(NoteBlockInstrument.CHIME)
                    .requiresCorrectToolForDrops()
                    .strength(4.0f, 6.0f)
                    .lightLevel(state -> 7)
                    .sound(SoundType.AMETHYST),
            props -> new DropExperienceBlock(UniformInt.of(3, 7), props)
    );

    public static final Block DENSE_RIFT_VEIN = registerBlock(
            "dense_rift_vein",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_MAGENTA)
                    .instrument(NoteBlockInstrument.CHIME)
                    .requiresCorrectToolForDrops()
                    .strength(6.0f, 9.0f)
                    .lightLevel(state -> 11)
                    .sound(SoundType.AMETHYST_CLUSTER),
            props -> new DropExperienceBlock(UniformInt.of(6, 12), props)
    );

    public static final Block GEM_INFUSER = registerBlock(
            "gem_infuser",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.GUITAR)
                    .requiresCorrectToolForDrops()
                    .strength(6.0f, 9.0f)
                    .lightLevel(state -> 11)
                    .sound(SoundType.STONE)
                    .noOcclusion(), // Обязательно для 3D-моделей нестандартной формы!
            GemInfuserBlock::new // Передаём props напрямую в ваш класс блока
    );

    public static final Block block = Blocks.QUARTZ_PILLAR;

    public static final Block OUTER_STONE = registerBlock(
            "outer_stone",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.DEEPSLATE),
            Block::new
    );

    public static final Block OUTER_COBBLE = registerBlock(
            "outer_cobble",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.DEEPSLATE),
            Block::new
    );

    public static final Block OUTER_GRAVEL = registerBlock(
            "outer_gravel",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(0.9F)
                    .sound(SoundType.GRAVEL),
            (p) -> new ColoredFallingBlock(new ColorRGBA(-8356741), p)
    );

    public static final Block OUTER_POLISHED_STONE = registerBlock(
            "outer_polished_stone",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.DEEPSLATE),
            Block::new
    );

    public static final Block OUTER_PILLAR = registerBlock(
            "outer_pillar",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.DEEPSLATE),
            RotatedPillarBlock::new
    );

    private ModBlocks() {}

    private static <T extends Block> T registerBlock(
            String name,
            BlockBehaviour.Properties properties,
            Function<BlockBehaviour.Properties, T> factory
    ) {
        Identifier id = PraxisArcana.id(name);
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        T block = factory.apply(properties.setId(blockKey));
        Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        BlockItem blockItem = new BlockItem(
                block,
                new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()
        );
        Registry.register(BuiltInRegistries.ITEM, itemKey, blockItem);

        return block;
    }

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModBlocks] Блоки руд и разломных жил зарегистрированы.");
    }
}