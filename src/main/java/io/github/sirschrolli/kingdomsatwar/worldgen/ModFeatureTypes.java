package io.github.sirschrolli.kingdomsatwar.worldgen;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.registries.Registries;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.KingdomBiomeSource;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Eigene Arten von Weltgenerierungs-Features (Burgruinen, Bäume und Felsen der eigenen Biome), Platzierungen und Biomverteilungen. */
public final class ModFeatureTypes {
    public static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES =
            DeferredRegister.create(Registries.FEATURE_TYPE, KingdomsAtWar.MODID);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<CastleRuinFeature>> CASTLE_RUIN =
            FEATURE_TYPES.register("castle_ruin", () -> CastleRuinFeature.CODEC);
    /** Herz- und Manakristalle auf Höhlenböden. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<CrystalFormationFeature>> CRYSTAL_FORMATION =
            FEATURE_TYPES.register("crystal_formation", () -> CrystalFormationFeature.CODEC);

    // --- Schattenwelt ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.ShadowTreeFeature>> SHADOW_TREE =
            FEATURE_TYPES.register("shadow_tree", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.ShadowTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.CrystalGrowthFeature>> CRYSTAL_GROWTH =
            FEATURE_TYPES.register("crystal_growth", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.CrystalGrowthFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.RockSpireFeature>> ROCK_SPIRE =
            FEATURE_TYPES.register("rock_spire", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.RockSpireFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.BoneArchFeature>> BONE_ARCH =
            FEATURE_TYPES.register("bone_arch", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.BoneArchFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.HangingVinesFeature>> HANGING_VINES =
            FEATURE_TYPES.register("hanging_vines", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.HangingVinesFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.shadow.feature.RockBridgeFeature>> ROCK_BRIDGE =
            FEATURE_TYPES.register("rock_bridge", () -> io.github.sirschrolli.kingdomsatwar.shadow.feature.RockBridgeFeature.CODEC);

    // --- Die Leere ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.CrystalTreeFeature>> CRYSTAL_TREE =
            FEATURE_TYPES.register("void_crystal_tree", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.CrystalTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.ShardSpireFeature>> SHARD_SPIRE =
            FEATURE_TYPES.register("void_shard_spire", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.ShardSpireFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.VoidRuinFeature>> VOID_RUIN =
            FEATURE_TYPES.register("void_ruin", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.VoidRuinFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.FloatingDebrisFeature>> FLOATING_DEBRIS =
            FEATURE_TYPES.register("void_floating_debris", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.FloatingDebrisFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.StardustCraterFeature>> STARDUST_CRATER =
            FEATURE_TYPES.register("void_stardust_crater", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.StardustCraterFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.WorldRemnantFeature>> WORLD_REMNANT =
            FEATURE_TYPES.register("void_world_remnant", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.WorldRemnantFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.feature.HangingGrowthFeature>> HANGING_GROWTH =
            FEATURE_TYPES.register("void_hanging_growth", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.feature.HangingGrowthFeature.CODEC);

    // --- Der Abgrund ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.abyss.feature.WorldShardFeature>> WORLD_SHARD =
            FEATURE_TYPES.register("abyss_world_shard", () -> io.github.sirschrolli.kingdomsatwar.abyss.feature.WorldShardFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.abyss.feature.SeamVeinFeature>> SEAM_VEIN =
            FEATURE_TYPES.register("abyss_seam_vein", () -> io.github.sirschrolli.kingdomsatwar.abyss.feature.SeamVeinFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.abyss.feature.GravityCrystalFeature>> GRAVITY_CRYSTAL =
            FEATURE_TYPES.register("abyss_gravity_crystal", () -> io.github.sirschrolli.kingdomsatwar.abyss.feature.GravityCrystalFeature.CODEC);

    // --- Das Feenreich ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.GlimmerTreeFeature>> GLIMMER_TREE =
            FEATURE_TYPES.register("fae_glimmer_tree", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.GlimmerTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.GiantMushroomFeature>> FAE_GIANT_MUSHROOM =
            FEATURE_TYPES.register("fae_giant_mushroom", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.GiantMushroomFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.FairyRingFeature>> FAIRY_RING =
            FEATURE_TYPES.register("fae_fairy_ring", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.FairyRingFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.ThornTreeFeature>> THORN_TREE =
            FEATURE_TYPES.register("fae_thorn_tree", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.ThornTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.FaeRuinFeature>> FAE_RUIN =
            FEATURE_TYPES.register("fae_ruin", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.FaeRuinFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.MondhainFeature>> MONDHAIN =
            FEATURE_TYPES.register("fae_mondhain", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.MondhainFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.MystikStageFeature>> MYSTIK_STAGE =
            FEATURE_TYPES.register("fae_mystik_stage", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.MystikStageFeature.CODEC);
    /** Der alte Mondsteinbruch (seit 0.96): die Grube des Steinhüters. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.feature.MondsteinbruchFeature>> MOONSTONE_QUARRY =
            FEATURE_TYPES.register("fae_moonstone_quarry", () -> io.github.sirschrolli.kingdomsatwar.fae.feature.MondsteinbruchFeature.CODEC);

    // --- Oberwelt (eigene Biome) ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.BoulderFeature>> BOULDER =
            FEATURE_TYPES.register("boulder", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.BoulderFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.SpireFeature>> SPIRE =
            FEATURE_TYPES.register("spire", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.SpireFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.DuneFeature>> DUNE =
            FEATURE_TYPES.register("dune", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.DuneFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.VentFeature>> VENT =
            FEATURE_TYPES.register("vent", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.VentFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.FissureFeature>> FISSURE =
            FEATURE_TYPES.register("fissure", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.FissureFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.CharredTreeFeature>> CHARRED_TREE =
            FEATURE_TYPES.register("charred_tree", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.CharredTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.AncientTreeFeature>> ANCIENT_TREE =
            FEATURE_TYPES.register("ancient_tree", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.AncientTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.FallenTrunkFeature>> FALLEN_TRUNK =
            FEATURE_TYPES.register("fallen_trunk", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.FallenTrunkFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.PalmFeature>> PALM =
            FEATURE_TYPES.register("palm", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.PalmFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ReefFeature>> REEF =
            FEATURE_TYPES.register("reef", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ReefFeature.CODEC);

    // --- Meer (0.62) ---
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.SeaStackFeature>> SEA_STACK =
            FEATURE_TYPES.register("sea_stack", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.SeaStackFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.KelpForestFeature>> KELP_FOREST =
            FEATURE_TYPES.register("kelp_forest", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.KelpForestFeature.CODEC);
    /** Die Enderholzbäume und das Moos der End-Biome (2.0). */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.end.feature.EnderTreeFeature>> ENDER_TREE =
            FEATURE_TYPES.register("ender_tree", () -> io.github.sirschrolli.kingdomsatwar.end.feature.EnderTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.end.feature.EndGroundCoverFeature>> END_GROUND_COVER =
            FEATURE_TYPES.register("end_ground_cover", () -> io.github.sirschrolli.kingdomsatwar.end.feature.EndGroundCoverFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.end.feature.StarQuartzSpireFeature>> STAR_QUARTZ_SPIRE =
            FEATURE_TYPES.register("star_quartz_spire", () -> io.github.sirschrolli.kingdomsatwar.end.feature.StarQuartzSpireFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.end.feature.HugeEnderMushroomFeature>> HUGE_ENDER_MUSHROOM =
            FEATURE_TYPES.register("huge_ender_mushroom", () -> io.github.sirschrolli.kingdomsatwar.end.feature.HugeEnderMushroomFeature.CODEC);
    /** Aufräumen nach dem Bewuchs in den eigenen Bauwerken (2.0): Pilze auf Dielen und in der Sonne, Pflanzen ohne Halt. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<StructureTidyFeature>> STRUCTURE_TIDY =
            FEATURE_TYPES.register("structure_tidy", () -> StructureTidyFeature.CODEC);
    /** Die Bäume der Meereshölzer (0.92). */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaTreeFeature>> SEA_TREE =
            FEATURE_TYPES.register("sea_tree", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaTreeFeature.CODEC);
    /** Ganz unten im Urmeer (2.0): schwarze Raucher, Walgerippe, Laternenhaine, Kristalltürme, Drusen an den Wänden, Pflanzenflecken. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.BlackSmokerFeature>> BLACK_SMOKER =
            FEATURE_TYPES.register("black_smoker", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.BlackSmokerFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.WhaleFallFeature>> WHALE_FALL =
            FEATURE_TYPES.register("whale_fall", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.WhaleFallFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.LanternForestFeature>> LANTERN_FOREST =
            FEATURE_TYPES.register("lantern_forest", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.LanternForestFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.CrystalSpireFeature>> CRYSTAL_SPIRE =
            FEATURE_TYPES.register("crystal_spire", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.CrystalSpireFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.WallCrystalFeature>> WALL_CRYSTALS =
            FEATURE_TYPES.register("wall_crystals", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.WallCrystalFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaArchFeature>> SEA_ARCH =
            FEATURE_TYPES.register("sea_arch", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaArchFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeabedPatchFeature>> SEABED_PATCH =
            FEATURE_TYPES.register("seabed_patch", () -> io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeabedPatchFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.AnemoneGardenFeature>> ANEMONE_GARDEN =
            FEATURE_TYPES.register("anemone_garden", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.AnemoneGardenFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ShellBedFeature>> SHELL_BED =
            FEATURE_TYPES.register("shell_bed", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ShellBedFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.VentFieldFeature>> VENT_FIELD =
            FEATURE_TYPES.register("vent_field", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.VentFieldFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.GlowFieldFeature>> GLOW_FIELD =
            FEATURE_TYPES.register("glow_field", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.GlowFieldFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.GrandOakFeature>> GRAND_OAK =
            FEATURE_TYPES.register("grand_oak", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.GrandOakFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.WindsweptTreeFeature>> WINDSWEPT_TREE =
            FEATURE_TYPES.register("windswept_tree", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.WindsweptTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.MoorTreeFeature>> MOOR_TREE =
            FEATURE_TYPES.register("moor_tree", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.MoorTreeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.BogPoolFeature>> BOG_POOL =
            FEATURE_TYPES.register("bog_pool", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.BogPoolFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.OasisFeature>> OASIS =
            FEATURE_TYPES.register("oasis", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.OasisFeature.CODEC);
    /** Seit 3.3.7: Treibsand und Morast in freier Natur. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.QuicksandFeature>> QUICKSAND =
            FEATURE_TYPES.register("quicksand", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.QuicksandFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ReedBedFeature>> REED_BED =
            FEATURE_TYPES.register("reed_bed", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.ReedBedFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.IceSpikeFeature>> ICE_SPIKE =
            FEATURE_TYPES.register("ice_spike", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.IceSpikeFeature.CODEC);
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.IcicleFeature>> ICICLES =
            FEATURE_TYPES.register("icicles", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.IcicleFeature.CODEC);

    public static final DeferredRegister<MapCodec<? extends PlacementModifier>> PLACEMENT_TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, KingdomsAtWar.MODID);

    /** In der Leere: auf eine zufällige Ober- oder Unterseite der übereinander treibenden Bruchstücke. */
    public static final DeferredHolder<MapCodec<? extends PlacementModifier>, MapCodec<io.github.sirschrolli.kingdomsatwar.voidrealm.AnySurfacePlacement>>
            ANY_SURFACE = PLACEMENT_TYPES.register("any_surface", () -> io.github.sirschrolli.kingdomsatwar.voidrealm.AnySurfacePlacement.CODEC);

    /** Bauwerke mit Mindestabstand zueinander und zu den Drachennestern. */
    public static final DeferredHolder<MapCodec<? extends PlacementModifier>, MapCodec<SpacedPlacement>> SPACED =
            PLACEMENT_TYPES.register("spaced", () -> SpacedPlacement.CODEC);

    /** Nur außerhalb der Dörfer (Bäume, Felsen, Teiche und Ruinen halten Abstand zu Häusern und Wegen). */
    public static final DeferredHolder<MapCodec<? extends PlacementModifier>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageClearing.Filter>>
            NOT_IN_VILLAGE = PLACEMENT_TYPES.register("not_in_village", () -> io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageClearing.Filter.CODEC);

    /** Im Abgrund: nicht im leer gefegten Auge eines Uhrturms (Splitter und Pflanzen der Nachbarchunks wüchsen sonst hinein). */
    public static final DeferredHolder<MapCodec<? extends PlacementModifier>, MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.clock.ClockTowerClearing.Filter>>
            NOT_NEAR_CLOCK_TOWER = PLACEMENT_TYPES.register("not_near_clock_tower",
                    () -> io.github.sirschrolli.kingdomsatwar.worldgen.clock.ClockTowerClearing.Filter.CODEC);

    /** Im Feenreich: nicht im Mondhain (Bäume, Pilze, Felsen und Ruinen lassen die Lichtung der Mottenkönigin frei). */
    public static final DeferredHolder<MapCodec<? extends PlacementModifier>, MapCodec<io.github.sirschrolli.kingdomsatwar.fae.Mondhain.Filter>>
            NOT_IN_MONDHAIN = PLACEMENT_TYPES.register("not_in_mondhain", () -> io.github.sirschrolli.kingdomsatwar.fae.Mondhain.Filter.CODEC);

    /** Eigene Biom-Änderungen (Tausch der Vanilla-Wildtiere gegen die eigenen, siehe {@link ReplaceSpawnsBiomeModifier}). */
    public static final DeferredRegister<MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>> BIOME_MODIFIERS =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, KingdomsAtWar.MODID);
    public static final DeferredHolder<MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>, MapCodec<ReplaceSpawnsBiomeModifier>>
            REPLACE_SPAWNS = BIOME_MODIFIERS.register("replace_spawns", () -> ReplaceSpawnsBiomeModifier.CODEC);
    public static final DeferredHolder<MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>, MapCodec<AddCategorySpawnsBiomeModifier>>
            ADD_CATEGORY_SPAWNS = BIOME_MODIFIERS.register("add_spawns_in_category", () -> AddCategorySpawnsBiomeModifier.CODEC);
    /** Die Verschönerung der Standard-Biome (siehe {@link io.github.sirschrolli.kingdomsatwar.worldgen.overworld.StandardBiomes}). */
    public static final DeferredHolder<MapCodec<? extends net.neoforged.neoforge.common.world.BiomeModifier>,
            MapCodec<io.github.sirschrolli.kingdomsatwar.worldgen.overworld.StandardBiomes>> STANDARD_BIOMES =
            BIOME_MODIFIERS.register("standard_biomes", () -> io.github.sirschrolli.kingdomsatwar.worldgen.overworld.StandardBiomes.CODEC);

    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, KingdomsAtWar.MODID);

    /** Die Biomverteilung der Oberwelt mit den eigenen Biomen. */
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<KingdomBiomeSource>> OVERWORLD_BIOMES =
            BIOME_SOURCES.register("overworld", () -> KingdomBiomeSource.CODEC);

    private ModFeatureTypes() {}
}
