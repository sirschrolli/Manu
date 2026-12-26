package io.github.sirschrolli.kingdomsatwar.mirror;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.BackgroundMusic;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/**
 * Das Spiegelreich (seit 3.2.2): ein lavendelfarbenes Nichts hinter den alten Spiegeln – hell, ohne Sonne und Sterne, tief unten ein
 * Meer aus weißen Wolken, in der Luft ein leises Glitzern. Für jeden Spiegel schwebt hier eine eigene Insel ({@link MirrorHall}), jede
 * {@link #SPACING} Blöcke von der nächsten entfernt. Hier lässt sich nichts bauen und nichts abbauen, und niemand findet Schlaf.
 */
public final class MirrorRealm {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, KingdomsAtWar.id("mirror_realm"));
    public static final ResourceKey<DimensionType> TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, KingdomsAtWar.id("mirror_realm"));
    public static final ResourceKey<LevelStem> STEM = ResourceKey.create(Registries.LEVEL_STEM, LEVEL.identifier());
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, KingdomsAtWar.id("mirror_realm"));

    /** Höhe des Saalbodens (der erste freie Block darüber). */
    public static final int FLOOR_Y = 100;
    /** Abstand der Säle voneinander (jeder Spiegel bekommt seinen eigenen). */
    public static final int SPACING = 512;

    /** Ein Himmel in Lavendel, der Dunst etwas heller – davor leuchtet der weiße Saal. */
    private static final int SKY = 0x8F8AD0;
    private static final int FOG = 0xB9B3E6;

    private MirrorRealm() {}

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }

    /** Die Mitte (Schatzkammer, Höhe der Gänge) des Saals mit dieser Nummer. */
    public static BlockPos center(int index) {
        return new BlockPos(index * SPACING, FLOOR_Y, 0);
    }

    /** Die Nummer des Saals, in dessen Bereich dieser Punkt liegt. */
    public static int index(double x) {
        return Math.floorDiv((int) Math.floor(x) + SPACING / 2, SPACING);
    }

    public static void bootstrapType(BootstrapContext<DimensionType> context) {
        HolderGetter<Block> blocks = context.lookup(Registries.BLOCK);
        EnvironmentAttributeMap attributes = EnvironmentAttributeMap.builder()
                .set(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(SKY))
                .set(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(FOG))
                // weit genug, um die ganze Insel zu sehen
                .set(EnvironmentAttributes.FOG_START_DISTANCE, 70.0f)
                .set(EnvironmentAttributes.FOG_END_DISTANCE, 300.0f)
                // ein Meer aus weißen Wolken tief unter dem Saal
                .set(EnvironmentAttributes.CLOUD_COLOR, ARGB.vector4fFromARGB32(0xE6FFFFFF))
                .set(EnvironmentAttributes.CLOUD_HEIGHT, (float) (FLOOR_Y - 26))
                // keine Sonne, kein Mond, keine Sterne – das Licht kommt von überall
                .set(EnvironmentAttributes.SUN_ANGLE, 180.0f)
                .set(EnvironmentAttributes.MOON_PHASE, MoonPhase.NEW_MOON)
                .set(EnvironmentAttributes.STAR_BRIGHTNESS, 0.0f)
                .set(EnvironmentAttributes.SKY_LIGHT_LEVEL, 15.0f)
                .set(EnvironmentAttributes.SKY_LIGHT_FACTOR, 1.0f)
                .set(EnvironmentAttributes.SKY_LIGHT_COLOR, ARGB.vector3fFromRGB24(0xF2F0FF))
                .set(EnvironmentAttributes.AMBIENT_LIGHT_COLOR, ARGB.vector3fFromRGB24(0x8E8AB4))
                .set(EnvironmentAttributes.AMBIENT_PARTICLES, List.of(new AmbientParticle(ParticleTypes.END_ROD, 0.0004f)))
                .set(EnvironmentAttributes.BACKGROUND_MUSIC, new BackgroundMusic(SoundEvents.MUSIC_UNDER_WATER))
                .set(EnvironmentAttributes.BED_RULE, new BedRule(BedRule.Rule.NEVER, BedRule.Rule.NEVER, false, false,
                        Optional.of(Component.translatable("block.kingdomsatwar.bed.mirror_realm"))))
                .set(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS, false)
                .set(EnvironmentAttributes.CAN_START_RAID, false)
                .set(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, false)
                .build();
        context.register(TYPE, new DimensionType(
                true,      // feste Zeit
                true,      // Himmelslicht (silbern)
                false,     // keine Decke
                false,     // kein Enderdrache
                1.0,
                0, 256, 256,
                blocks.getOrThrow(BlockTags.INFINIBURN_OVERWORLD),
                0.2f,      // nie dunkel
                new DimensionType.MonsterSettings(UniformInt.of(0, 7), 0),
                DimensionType.Skybox.OVERWORLD,
                CardinalLighting.Type.DEFAULT,
                attributes,
                HolderSet.empty(),
                Optional.empty()));
    }

    public static void bootstrapStem(BootstrapContext<LevelStem> context) {
        HolderGetter<DimensionType> types = context.lookup(Registries.DIMENSION_TYPE);
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.<net.minecraft.world.level.levelgen.structure.StructureSet>direct()),
                biomes.getOrThrow(BIOME), List.of());
        settings.getLayersInfo().add(new FlatLayerInfo(1, Blocks.AIR));
        settings.updateLayers();
        context.register(STEM, new LevelStem(types.getOrThrow(TYPE), new FlatLevelSource(settings)));
    }

    /** Das Biom des Spiegelreichs: leer, ohne Wesen, ohne Wetter, silbern. */
    public static Biome biome() {
        return new Biome.BiomeBuilder()
                .hasPrecipitation(false)
                .temperature(0.5f)
                .downfall(0.0f)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0xB8C4E0).build())
                .setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(SKY))
                .setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(FOG))
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
    }
}
