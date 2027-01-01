package io.github.sirschrolli.kingdomsatwar.urmeer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Das Gelände des Urmeers (seit 0.89) – ein Meer ohne Küsten, so alt wie die Welt. Seit 2.0 ist es gut sechshundert Blöcke tief:
 * <ul>
 *     <li>der Meeresspiegel liegt hoch (Höhe 96); auf dem <b>Schelf</b>, knapp der Hälfte der Fläche, wellt sich der Grund um Höhe 56;</li>
 *     <li>wo die Riff-Noise hoch liegt, steigen flache <b>Korallenbänke</b> bis knapp unter die Oberfläche;</li>
 *     <li>selten durchbrechen <b>Inseln</b> die Oberfläche – Felsen mit Stränden, auf denen Palmen stehen;</li>
 *     <li>wo die Abgrund-Noise steigt, bricht der Schelf ab: erst ein Steilhang hinab zur <b>Tiefsee-Ebene</b> (Höhe −149), dann ein zweiter in den
 *     <b>Abgrund</b> (Höhe −364); in beide sind schmale <b>Gräben</b> geschnitten, der tiefste Punkt liegt sechshundert Blöcke unter dem Licht;</li>
 *     <li>aus der Tiefe steigen <b>Unterwasserberge</b>; überall ragen <b>Felsnadeln</b>, und eine dreidimensionale Noise, die nach unten hin stärker
 *     wird, lässt Überhänge, Bögen und <b>Grotten</b> in den Wänden entstehen.</li>
 * </ul>
 */
public final class UrmeerTerrain {
    public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, KingdomsAtWar.id("urmeer"));

    public static final ResourceKey<NormalNoise> REEF = noise("reef");
    public static final ResourceKey<NormalNoise> VEGETATION = noise("vegetation");
    public static final ResourceKey<NormalNoise> ISLANDS = noise("islands");
    public static final ResourceKey<NormalNoise> TRENCH = noise("trench");
    public static final ResourceKey<NormalNoise> HILLS = noise("hills");
    public static final ResourceKey<NormalNoise> SWELL = noise("swell");
    public static final ResourceKey<NormalNoise> SPIRES = noise("spires");
    public static final ResourceKey<NormalNoise> DETAIL = noise("detail");
    /** Wo der Schelf abbricht (seit 2.0), und die Berge in der Tiefe. */
    public static final ResourceKey<NormalNoise> ABYSS = noise("abyss");
    public static final ResourceKey<NormalNoise> MOUNTS = noise("mounts");
    /** Wo beide nahe null sind, läuft eine Grotte durch den Fels. */
    public static final ResourceKey<NormalNoise> GROTTO_A = noise("grotto_a");
    public static final ResourceKey<NormalNoise> GROTTO_B = noise("grotto_b");
    /** Flecken für die Oberflächenregeln. */
    public static final ResourceKey<NormalNoise> SURFACE = noise("surface");
    public static final ResourceKey<NormalNoise> PATCHES = noise("patches");

    public static final ResourceKey<DensityFunction> REEF_F = function("reef");
    public static final ResourceKey<DensityFunction> VEGETATION_F = function("vegetation");
    public static final ResourceKey<DensityFunction> ISLANDS_F = function("islands");
    public static final ResourceKey<DensityFunction> TRENCH_F = function("trench");
    /** Wie weit es hinabgeht: unter null der Schelf, darüber erst die Tiefsee-Ebene, dann der Abgrund. */
    public static final ResourceKey<DensityFunction> FALL_F = function("fall");
    /** Die Tiefe unter dem Meeresspiegel für die Biome (0 an der Oberfläche, 2 ganz unten). */
    public static final ResourceKey<DensityFunction> DEPTH_F = function("depth");
    public static final ResourceKey<DensityFunction> HEIGHT_F = function("height");
    public static final ResourceKey<DensityFunction> FINAL_DENSITY_F = function("final_density");

    /** Bis 1.1 waren es −32 und 288; ein Urmeer aus dieser Zeit legt {@link OldUrmeer} beiseite. */
    public static final int MIN_Y = -528;
    public static final int HEIGHT = 784;
    /** Der Meeresspiegel. */
    public static final int SEA_LEVEL = 96;
    /** Der mittlere Grund: auf dem Schelf, in der Tiefsee-Ebene, im Abgrund. */
    public static final int FLOOR = 56;
    public static final int PLAIN = FLOOR - 205;
    public static final int ABYSS_FLOOR = PLAIN - 215;
    /** Tiefer reicht kein Graben (darunter ist noch Platz für das Grundgestein). */
    public static final int DEEPEST = MIN_Y + 9;
    /** Ab diesen Werten: Inseln (Kontinentalität) und Riffe (Temperatur) – auch für die Biome. */
    public static final float ISLAND_EDGE = 0.47f;
    public static final float REEF_EDGE = 0.26f;
    /** Hier beginnt und endet der Hang zur Tiefsee-Ebene, hier der zum Abgrund (in {@link #FALL_F}). */
    public static final float SLOPE_FROM = -0.02f;
    public static final float SLOPE_TO = 0.10f;
    public static final float DROP_FROM = 0.20f;
    public static final float DROP_TO = 0.31f;

    private UrmeerTerrain() {}

    private static ResourceKey<NormalNoise> noise(String name) {
        return ResourceKey.create(Registries.NOISE, KingdomsAtWar.id("urmeer/" + name));
    }

    private static ResourceKey<DensityFunction> function(String name) {
        return ResourceKey.create(Registries.DENSITY_FUNCTION, KingdomsAtWar.id("urmeer/" + name));
    }

    public static void bootstrapNoises(BootstrapContext<NormalNoise> context) {
        context.register(REEF, NormalNoise.createParity(-9, 1.0, 0.6, 0.3));
        context.register(VEGETATION, NormalNoise.createParity(-8, 1.0, 0.5));
        context.register(ISLANDS, NormalNoise.createParity(-9, 1.0, 0.7, 0.35));
        context.register(TRENCH, NormalNoise.createParity(-9, 1.0, 0.5, 0.25));
        context.register(HILLS, NormalNoise.createParity(-7, 1.0, 0.55, 0.25));
        context.register(SWELL, NormalNoise.createParity(-5, 1.0, 0.5));
        context.register(SPIRES, NormalNoise.createParity(-4, 1.0, 0.4));
        context.register(DETAIL, NormalNoise.createParity(-5, 1.0, 0.6, 0.3));
        context.register(ABYSS, NormalNoise.createParity(-10, 1.0, 0.6, 0.35, 0.18));
        context.register(MOUNTS, NormalNoise.createParity(-7, 1.0, 0.5));
        context.register(GROTTO_A, NormalNoise.createParity(-7, 1.0, 0.5));
        context.register(GROTTO_B, NormalNoise.createParity(-7, 1.0, 0.5));
        context.register(SURFACE, NormalNoise.createParity(-5, 1.0, 1.0));
        context.register(PATCHES, NormalNoise.createParity(-3, 1.0, 1.0));
    }

    public static void bootstrapDensityFunctions(BootstrapContext<DensityFunction> context) {
        HolderGetter<NormalNoise> noises = context.lookup(Registries.NOISE);
        DensityFunction reef = wrap(context, REEF_F, DensityFunctions.cache(DensityFunctions.noise(noises.getOrThrow(REEF), 1.0, 0.0)));
        wrap(context, VEGETATION_F, DensityFunctions.noise(noises.getOrThrow(VEGETATION), 1.0, 0.0));
        DensityFunction islands = wrap(context, ISLANDS_F, DensityFunctions.cache(DensityFunctions.noise(noises.getOrThrow(ISLANDS), 1.0, 0.0)));
        DensityFunction trench = wrap(context, TRENCH_F, DensityFunctions.cache(DensityFunctions.noise(noises.getOrThrow(TRENCH), 1.0, 0.0)));

        // --- die Höhe des Grunds (zweidimensional) ---
        DensityFunction one = DensityFunctions.constant(1.0f);
        DensityFunction hills = DensityFunctions.noise(noises.getOrThrow(HILLS), 1.0, 0.0).mul(11.0f);
        DensityFunction swellNoise = DensityFunctions.noise(noises.getOrThrow(SWELL), 1.0, 0.0);
        DensityFunction swell = swellNoise.mul(2.6f);
        // Korallenbänke: der Grund steigt sanft bis vier Blöcke unter die Oberfläche
        DensityFunction reefLift = DensityFunctions.clampedMap(reef, REEF_EDGE - 0.1f, REEF_EDGE + 0.1f, 0.0f, 1.0f);
        // Inseln: steigen über die Oberfläche, zur Mitte hin bis knapp zwanzig Blöcke hoch (ringsum ein flacher Sockel)
        DensityFunction isle = DensityFunctions.clampedMap(islands, ISLAND_EDGE - 0.08f, ISLAND_EDGE + 0.12f, 0.0f, 1.0f);
        DensityFunction islandHeight = isle.mul((float) (SEA_LEVEL + 18 - FLOOR)).add(isle.mul(hills).mul(0.6f));
        // Der Abgrund (seit 2.0): in zwei Stufen hinab; Inseln und Riffe halten den Schelf um sich herum oben
        DensityFunction fall = wrap(context, FALL_F, DensityFunctions.cache(DensityFunctions.noise(noises.getOrThrow(ABYSS), 1.0, 0.0)
                .sub(DensityFunctions.max(isle, reefLift.mul(0.8f)).mul(0.30f))));
        DensityFunction slope = DensityFunctions.clampedMap(fall, SLOPE_FROM, SLOPE_TO, 0.0f, 1.0f);
        DensityFunction drop = DensityFunctions.clampedMap(fall, DROP_FROM, DROP_TO, 0.0f, 1.0f);
        DensityFunction shelf = one.sub(slope);
        // Gräben: schmale Risse durch die Ebene und den Abgrund
        DensityFunction rift = DensityFunctions.clampedMap(trench.abs(), 0.03f, 0.09f, 1.0f, 0.0f).mul(slope);
        // Unterwasserberge: einzelne Kuppen, bis hundertfünfzig Blöcke hoch
        DensityFunction mounts = DensityFunctions.clampedMap(DensityFunctions.noise(noises.getOrThrow(MOUNTS), 1.0, 0.0), 0.42f, 0.95f, 0.0f, 150.0f)
                .mul(slope).mul(one.sub(rift));
        DensityFunction base = hills.mul(one.sub(reefLift.mul(0.7f))).mul(slope.mul(1.1f).add(1.0f)).add(swell)
                .add(reefLift.mul(shelf).mul((float) (SEA_LEVEL - 4 - FLOOR))).add(islandHeight)
                .sub(slope.mul((float) (FLOOR - PLAIN))).sub(drop.mul((float) (PLAIN - ABYSS_FLOOR)))
                .sub(rift.mul(drop.mul(75.0f).add(70.0f))).add(mounts).add((float) FLOOR);
        // Felsnadeln: schmale, steile Säulen. Auf dem Schelf bis knapp unter die Oberfläche (nie darüber, nicht auf Riffen und Inseln), im Abgrund
        // bis achtzig Blöcke hoch; verschieden hoch
        DensityFunction spireNoise = DensityFunctions.noise(noises.getOrThrow(SPIRES), 1.0, 0.0);
        DensityFunction spire = DensityFunctions.clampedMap(spireNoise, 0.6f, 0.68f, 0.0f, 1.0f);
        DensityFunction cone = DensityFunctions.clampedMap(spireNoise, 0.40f, 0.74f, 0.0f, 1.0f).square();
        DensityFunction room = DensityFunctions.max(DensityFunctions.constant((float) (SEA_LEVEL - 7)).sub(base), DensityFunctions.zero());
        DensityFunction reach = DensityFunctions.clampedMap(swellNoise, -0.5f, 0.5f, 0.45f, 1.0f);
        DensityFunction spireHeight = reach.mul(spire.mul(room).mul(shelf).add(cone.mul(drop).mul(one.sub(rift)).mul(80.0f)));
        DensityFunction height = wrap(context, HEIGHT_F, DensityFunctions.cache(
                DensityFunctions.max(base.add(spireHeight), DensityFunctions.constant((float) DEEPEST))));

        // --- die Tiefe für die Biome ---
        wrap(context, DEPTH_F, DensityFunctions.yClampedGradient(MIN_Y, SEA_LEVEL, 2.0f, 0.0f));

        // --- Dichte: unter der Höhe Fels, mit Überhängen, Bögen und Grotten ---
        DensityFunction y = DensityFunctions.yClampedGradient(MIN_Y, MIN_Y + HEIGHT, (float) MIN_Y, (float) (MIN_Y + HEIGHT));
        DensityFunction ground = height.sub(y).mul(1.0f / 8.0f);
        DensityFunction deep = DensityFunctions.yClampedGradient(-80, 40, 1.0f, 0.0f);
        DensityFunction detail = DensityFunctions.noise(noises.getOrThrow(DETAIL), 1.0, 1.3).mul(deep.mul(0.66f).add(0.3f));
        // Grotten nur in den Wänden und im Grund der Tiefe (nicht unter dem Schelf, wo niemand sie fände) und nicht durch das Grundgestein
        DensityFunction tube = DensityFunctions.max(DensityFunctions.noise(noises.getOrThrow(GROTTO_A), 1.0, 1.4).abs(),
                DensityFunctions.noise(noises.getOrThrow(GROTTO_B), 1.0, 1.4).abs());
        DensityFunction grotto = tube.sub(0.07f).mul(16.0f).add(DensityFunctions.yClampedGradient(-70, 10, 0.0f, 12.0f))
                .add(DensityFunctions.yClampedGradient(MIN_Y + 6, MIN_Y + 26, 12.0f, 0.0f))
                .add(DensityFunctions.clampedMap(fall, SLOPE_FROM - 0.08f, SLOPE_FROM - 0.02f, 12.0f, 0.0f));
        DensityFunction ceiling = DensityFunctions.yClampedGradient(220, 240, 0.0f, -3.0f);
        context.register(FINAL_DENSITY_F, DensityFunctions.interpolated(
                DensityFunctions.min(ground.add(detail), grotto).add(ceiling), 4, 8).squeeze());
    }

    private static DensityFunction wrap(BootstrapContext<DensityFunction> context, ResourceKey<DensityFunction> key, DensityFunction value) {
        return new DensityFunctions.HolderHolder(context.register(key, value));
    }

    public static void bootstrapSettings(BootstrapContext<NoiseGeneratorSettings> context) {
        HolderGetter<DensityFunction> functions = context.lookup(Registries.DENSITY_FUNCTION);
        NoiseRouter router = new NoiseRouter(
                NoiseRouterData.getFunction(functions, REEF_F),
                NoiseRouterData.getFunction(functions, VEGETATION_F),
                NoiseRouterData.getFunction(functions, ISLANDS_F),
                NoiseRouterData.getFunction(functions, TRENCH_F),
                NoiseRouterData.getFunction(functions, DEPTH_F),
                NoiseRouterData.getFunction(functions, FALL_F),
                NoiseRouterData.getFunction(functions, HEIGHT_F),
                NoiseRouterData.getFunction(functions, FINAL_DENSITY_F));
        context.register(SETTINGS, new NoiseGeneratorSettings(
                NoiseSettings.create(MIN_Y, HEIGHT),
                io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_STONE.base().get().defaultBlockState(),
                Blocks.WATER.defaultBlockState(),
                router,
                context.lookup(Registries.MATERIAL_RULE).getOrThrow(UrmeerSurface.SURFACE),
                List.of(),
                SEA_LEVEL,
                false,
                Optional.empty(),
                false,
                new NoiseGeneratorSettings.DebugFunctions(List.of(
                        new NoiseGeneratorSettings.DebugFunctionEntry("N", router.finalDensity()),
                        new NoiseGeneratorSettings.DebugFunctionEntry("T", router.temperature()),
                        new NoiseGeneratorSettings.DebugFunctionEntry("C", router.continents()),
                        new NoiseGeneratorSettings.DebugFunctionEntry("E", router.erosion()),
                        new NoiseGeneratorSettings.DebugFunctionEntry("F", NoiseRouterData.getFunction(functions, FALL_F)),
                        new NoiseGeneratorSettings.DebugFunctionEntry("H", NoiseRouterData.getFunction(functions, HEIGHT_F))))));
    }
}
