package io.github.sirschrolli.kingdomsatwar.dungeon;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.AmbientSounds;
import net.minecraft.world.attribute.BackgroundMusic;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.CardinalLighting;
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
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Die Welten der Dungeons (seit 3.2.5, siehe {@link DungeonTheme}): leere Welten ohne Himmel und ohne Himmelslicht, mit Decke wie der
 * Nether – Licht gibt es nur, wo die Erbauer es aufgestellt haben. Jede Art hat ihr eigenes Wetter aus Farben:
 *
 * <ul>
 *     <li>die Gruft: fast schwarzer, bläulicher Dunst, Staub in der Luft, das Grollen der Höhlen;</li>
 *     <li>die Feuerschmiede: rotbrauner Rauch, Asche, die rieselt, hin und wieder ein Glutfunke, das Brummen der Basaltdeltas;</li>
 *     <li>das Eisgewölbe: blasser, eisblauer Nebel, in dem Schneeflocken treiben, die Musik der Gipfel;</li>
 *     <li>der versunkene Tempel: grüngraue Tiefe, Schwebeteilchen wie unter Wasser, die Musik des Meeres;</li>
 *     <li>das Sandgrab (seit 3.3.3): goldbrauner Staub, feiner Sand rieselt, die Musik der Wüste;</li>
 *     <li>das Spinnennest (seit 3.3.4): dunkler, grünlicher Dunst, in dem Seidenfäden treiben, die Musik der Tropfsteinhöhlen;</li>
 *     <li>die Pilzhöhle (seit 3.3.5): feuchter, bläulicher Dunst, Sporen und Leuchtsporen, die Musik der üppigen Höhlen;</li>
 *     <li>das Uhrwerk (seit 3.3.6): warmer, messingbrauner Dunst, Staub und hin und wieder ein Funke, die Musik der Gipfel.</li>
 * </ul>
 */
public final class DungeonDimensions {
    private DungeonDimensions() {}

    /** Farben und Klang einer Dungeonwelt. */
    private record Look(int fog, float fogStart, float fogEnd, int ambient, float ambientLight, List<AmbientParticle> particles,
            Holder<SoundEvent> music, Holder<SoundEvent> mood, TagKey<Block> infiniburn, int water) {}

    private static Look look(DungeonTheme theme) {
        return switch (theme) {
            case CRYPT -> new Look(0x15151C, 10.0f, 80.0f, 0x6A6A86, 0.06f,
                    List.of(new AmbientParticle(ParticleTypes.WHITE_ASH, 0.0012f)), SoundEvents.MUSIC_BIOME_DEEP_DARK, SoundEvents.AMBIENT_CAVE,
                    BlockTags.INFINIBURN_OVERWORLD, 0x3F5A6A);
            case FORGE -> new Look(0x2A0D06, 8.0f, 72.0f, 0xFF9A6A, 0.1f,
                    List.of(new AmbientParticle(ParticleTypes.ASH, 0.004f), new AmbientParticle(ParticleTypes.LAVA, 0.00006f)),
                    SoundEvents.MUSIC_BIOME_BASALT_DELTAS, SoundEvents.AMBIENT_BASALT_DELTAS_MOOD, BlockTags.INFINIBURN_NETHER, 0x3F76E4);
            case ICE -> new Look(0x8FB6D6, 10.0f, 84.0f, 0xB8D8FF, 0.12f,
                    List.of(new AmbientParticle(ParticleTypes.SNOWFLAKE, 0.0025f)), SoundEvents.MUSIC_BIOME_FROZEN_PEAKS, SoundEvents.AMBIENT_CAVE,
                    BlockTags.INFINIBURN_OVERWORLD, 0x3D57D6);
            case SUNKEN -> new Look(0x0C2A30, 8.0f, 72.0f, 0x6AC8C0, 0.08f,
                    List.of(new AmbientParticle(ParticleTypes.UNDERWATER, 0.006f)), SoundEvents.MUSIC_UNDER_WATER, SoundEvents.AMBIENT_CAVE,
                    BlockTags.INFINIBURN_OVERWORLD, 0x3AB0A0);
            // seit 3.3.3: das Sandgrab – warmer, goldbrauner Staub, in dem feiner Sand rieselt, die Musik der Wüste
            case TOMB -> new Look(0x2A1E10, 9.0f, 76.0f, 0xFFC878, 0.1f,
                    List.of(new AmbientParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST,
                            Blocks.SAND.defaultBlockState()), 0.0022f), new AmbientParticle(ParticleTypes.WHITE_ASH, 0.0008f)),
                    SoundEvents.MUSIC_BIOME_DESERT, SoundEvents.AMBIENT_CAVE, BlockTags.INFINIBURN_OVERWORLD, 0x32A598);
            // seit 3.3.4: das Spinnennest – dunkler, grünlicher Dunst, Seidenfäden treiben, die Musik der Tropfsteinhöhlen
            case NEST -> new Look(0x12160E, 7.0f, 64.0f, 0x9AAE86, 0.07f,
                    List.of(new AmbientParticle(ParticleTypes.WHITE_ASH, 0.0016f), new AmbientParticle(ParticleTypes.SPORE_BLOSSOM_AIR, 0.0012f)),
                    SoundEvents.MUSIC_BIOME_DRIPSTONE_CAVES, SoundEvents.AMBIENT_CAVE, BlockTags.INFINIBURN_OVERWORLD, 0x4A6A3A);
            // seit 3.3.5: die Pilzhöhle – feuchter, bläulicher Dunst, Sporen und Leuchtsporen treiben, die Musik der üppigen Höhlen
            case FUNGAL -> new Look(0x101A1C, 7.0f, 60.0f, 0x7AB8A8, 0.08f,
                    List.of(new AmbientParticle(ParticleTypes.SPORE_BLOSSOM_AIR, 0.0024f), new AmbientParticle(ParticleTypes.WHITE_ASH, 0.0012f)),
                    SoundEvents.MUSIC_BIOME_LUSH_CAVES, SoundEvents.AMBIENT_CAVE, BlockTags.INFINIBURN_OVERWORLD, 0x3A6A6A);
            // seit 3.3.6: das Uhrwerk – warmer, messingbrauner Dunst, Staub und hin und wieder ein Funke, die Musik der Gipfel
            case CLOCKWORK -> new Look(0x221A10, 9.0f, 76.0f, 0xFFD08A, 0.1f,
                    List.of(new AmbientParticle(ParticleTypes.WHITE_ASH, 0.0014f), new AmbientParticle(ParticleTypes.ELECTRIC_SPARK, 0.0003f)),
                    SoundEvents.MUSIC_BIOME_STONY_PEAKS, SoundEvents.AMBIENT_CAVE, BlockTags.INFINIBURN_OVERWORLD, 0x4A7A8A);
        };
    }

    public static void bootstrapTypes(BootstrapContext<DimensionType> context) {
        HolderGetter<Block> blocks = context.lookup(Registries.BLOCK);
        for (DungeonTheme theme : DungeonTheme.values()) {
            Look l = look(theme);
            EnvironmentAttributeMap.Builder attributes = EnvironmentAttributeMap.builder()
                    .set(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(l.fog()))
                    .set(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(l.fog()))
                    .set(EnvironmentAttributes.FOG_START_DISTANCE, l.fogStart())
                    .set(EnvironmentAttributes.FOG_END_DISTANCE, l.fogEnd())
                    .set(EnvironmentAttributes.AMBIENT_LIGHT_COLOR, ARGB.vector3fFromRGB24(l.ambient()))
                    .set(EnvironmentAttributes.AMBIENT_PARTICLES, l.particles())
                    .set(EnvironmentAttributes.BACKGROUND_MUSIC, new BackgroundMusic(l.music()))
                    .set(EnvironmentAttributes.AMBIENT_SOUNDS, new AmbientSounds(Optional.empty(),
                            Optional.of(new AmbientMoodSettings(l.mood(), 6000, 8, 2.0)), List.of()))
                    .set(EnvironmentAttributes.BED_RULE, new BedRule(BedRule.Rule.NEVER, BedRule.Rule.NEVER, false, false,
                            Optional.of(Component.translatable("block.kingdomsatwar.bed.dungeon"))))
                    .set(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS, false)
                    .set(EnvironmentAttributes.CAN_START_RAID, false)
                    .set(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, false);
            if (theme == DungeonTheme.FORGE) {
                attributes.set(EnvironmentAttributes.FAST_LAVA, true);
            }
            context.register(theme.type(), new DimensionType(
                    true,      // feste Zeit
                    false,     // kein Himmelslicht: Licht nur von Laternen, Kerzen, Glut
                    true,      // eine Decke wie im Nether
                    false,     // kein Enderdrache
                    1.0,
                    0, 256, 256,
                    blocks.getOrThrow(l.infiniburn()),
                    l.ambientLight(),
                    new DimensionType.MonsterSettings(UniformInt.of(0, 7), 0),
                    DimensionType.Skybox.NONE,
                    CardinalLighting.Type.DEFAULT,
                    attributes.build(),
                    HolderSet.empty(),
                    Optional.empty()));
        }
    }

    public static void bootstrapStems(BootstrapContext<LevelStem> context) {
        HolderGetter<DimensionType> types = context.lookup(Registries.DIMENSION_TYPE);
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        for (DungeonTheme theme : DungeonTheme.values()) {
            FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.<StructureSet>direct()),
                    biomes.getOrThrow(theme.biome()), List.of());
            settings.getLayersInfo().add(new FlatLayerInfo(1, Blocks.AIR));
            settings.updateLayers();
            context.register(theme.stem(), new LevelStem(types.getOrThrow(theme.type()), new FlatLevelSource(settings)));
        }
    }

    /** Die Biome der Dungeonwelten: leer, ohne Wesen und ohne Wetter. */
    public static void bootstrapBiomes(BootstrapContext<Biome> context) {
        for (DungeonTheme theme : DungeonTheme.values()) {
            Look l = look(theme);
            context.register(theme.biome(), new Biome.BiomeBuilder()
                    .hasPrecipitation(false)
                    .temperature(theme == DungeonTheme.ICE ? -0.5f : theme == DungeonTheme.FORGE || theme == DungeonTheme.TOMB ? 2.0f : 0.5f)
                    .downfall(0.0f)
                    .specialEffects(new BiomeSpecialEffects.Builder().waterColor(l.water()).build())
                    .setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(l.fog()))
                    .setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(l.fog()))
                    .mobSpawnSettings(MobSpawnSettings.EMPTY)
                    .generationSettings(BiomeGenerationSettings.EMPTY)
                    .build());
        }
    }
}
