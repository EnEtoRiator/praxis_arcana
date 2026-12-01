package ru.enetoriator.praxis_arcana.aspect;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public final class ModAspects {
    private ModAspects() {}

    public static final ResourceKey<Registry<Aspect>> REGISTRY_KEY = ResourceKey.createRegistryKey(PraxisArcana.id("aspect"));

    public static final Registry<Aspect> REGISTRY = FabricRegistryBuilder.create(REGISTRY_KEY).buildAndRegister();

    public static Aspect register(String path, int color) {
        Identifier id = PraxisArcana.id(path);
        return Registry.register(REGISTRY, id, new Aspect(id, color));
    }

    // ASPECTS POOL
    public static final Aspect TERRA = register("terra", 0x5C8D3E);
    public static final Aspect PERDITIO = register("perditio", 0x4A4A52);
    public static final Aspect IGNIS = register("ignis", 0xE85D2A);
    public static final Aspect AQUA = register("aqua", 0x2E8BC0);
    public static final Aspect AER = register("aer", 0xFACC15);
    public static final Aspect ORDO = register("ordo", 0xE2E8F0);

    public static final Aspect METALLUM = register("metallum", 0x9AA5B1);
    public static final Aspect FABRICO = register("fabrico", 0xD49B35);
    public static final Aspect HERBA = register("herba", 0x3FA34D);
    public static final Aspect ARBOR = register("arbor", 0x7A5230);
    public static final Aspect VICTUS = register("victus", 0xD64550);
    public static final Aspect BESTIA = register("bestia", 0x9E6240);
    public static final Aspect COGNITIO = register("cognitio", 0x3B82F6);
    public static final Aspect PRAECANTATIO = register("praecantatio", 0xA855F7);
    public static final Aspect ITER = register("iter", 0x14B8A6);
    public static final Aspect EXANIMIS = register("exanimis", 0x6B7280);
    public static final Aspect MORTUUS = register("mortuus", 0x2E2842);

    public static final Aspect METO = register("meto", 0xEAB308);
    public static final Aspect MESSIS = register("messis", 0xCA8A04);
    public static final Aspect VITIUM = register("vitium", 0x9333EA);
    public static final Aspect VACUOS = register("vacuos", 0x334155);
    public static final Aspect INSTRUMENTUM = register("instrumentum", 0x38BDF8);
    public static final Aspect TELUM = register("telum", 0xDC2626);
    public static final Aspect GELUM = register("gelum", 0x7DD3FC);
    public static final Aspect LUX = register("lux", 0xFEF08A);
    public static final Aspect MOTUS = register("motus", 0xA3E635);
    public static final Aspect PERMUTATIO = register("permutatio", 0x10B981);
    public static final Aspect POTENTIA = register("potentia", 0xF97316);
    public static final Aspect TEMPESTAS = register("tempestas", 0x60A5FA);
    public static final Aspect VENENUM = register("venenum", 0x65A30D);
    public static final Aspect VITREUS = register("vitreus", 0x67E8F9);
    public static final Aspect FAMES = register("fames", 0x991B1B);
    public static final Aspect LIMUS = register("limus", 0x4ADE80);
    public static final Aspect SANO = register("sano", 0xFB7185);
    public static final Aspect TENEBRAE = register("tenebrae", 0x312E81);
    public static final Aspect VINCULUM = register("vinculum", 0x78350F);
    public static final Aspect VOLATUS = register("volatus", 0xBAE6FD);
    public static final Aspect ALIENIS = register("alienis", 0x7E22CE);
    public static final Aspect AURAM = register("auram", 0xF472B6);
    public static final Aspect CORPUS = register("corpus", 0xE11D48);
    public static final Aspect SPIRITUS = register("spiritus", 0xE0F2FE);
    public static final Aspect SENSUS = register("sensus", 0x2DD4BF);
    public static final Aspect HUMANUS = register("humanus", 0xFDBA74);
    public static final Aspect PERFODIO = register("perfodio", 0x94A3B8);
    public static final Aspect MACHINA = register("machina", 0xB45309);
    public static final Aspect PANNUS = register("pannus", 0xFDE68A);
    public static final Aspect TUTAMEN = register("tutamen", 0x0284C7);
    public static final Aspect INFERNUS = register("infernus", 0xB91C1C);

    // 7 deadly sins
    public static final Aspect AVARITIA = register("avaritia", 0xFFAA00);
    public static final Aspect GULA = register("gula", 0x884422);
    public static final Aspect SUPERBIA = register("superbia", 0xAA00AA);
    public static final Aspect ACEDIA = register("acedia", 0x446676);
    public static final Aspect LUXURIA = register("luxuria", 0xFF55FF);
    public static final Aspect INVIDIA = register("invidia", 0x00AA00);
    public static final Aspect IRA = register("ira", 0xAA0000);

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModAspects] Aspects are registered: {}", REGISTRY.size());
    }
}
