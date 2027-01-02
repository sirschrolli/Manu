package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import org.jspecify.annotations.Nullable;

/**
 * Die Arten der Dungeons (seit 3.2.5). Jede Art hat ihre eigene Welt – Licht, Nebel, Klang und was in der Luft treibt
 * ({@link DungeonDimensions}) –, ihre eigenen Steine ({@link DungeonStyle}), Wesen, Fallen und ihren Endgegner. In der Welt einer
 * Art liegt jeder Dungeon an seinem eigenen Platz, {@link DungeonRealm#SPACING} Blöcke vom nächsten.
 *
 * <ul>
 *     <li>{@link #CRYPT} – die Gruft: graues, bemoostes Mauerwerk über dunklen Fliesen, Särge, Gebeine, Kerzen und Spinnweben;</li>
 *     <li>{@link #FORGE} – die Feuerschmiede: schwarzer Stein und Basalt, Lavarinnen, Ambosse, Ketten und Glut;</li>
 *     <li>{@link #ICE} – das Eisgewölbe: Raureifstein und Gletschereis, Schnee, Eiszapfen und blaues Licht;</li>
 *     <li>{@link #SUNKEN} – der versunkene Tempel: Prismarin, Meereslaternen, Tang und halb überflutete Säle;</li>
 *     <li>{@link #TOMB} (seit 3.3.3) – das Sandgrab: Sandstein, Gold und tiefes Blau, Sarkophage, Urnen und rieselnder Sand – unter
 *     den Wüsten;</li>
 *     <li>{@link #NEST} (seit 3.3.4) – das Spinnennest: Wurzeln, Erde und Seide, Netze von Wand zu Wand, Eiersäcke und Kokons – unter
 *     den dunklen Wäldern und Dschungeln;</li>
 *     <li>{@link #FUNGAL} (seit 3.3.5) – die Pilzhöhle: Myzel, Moos und feuchter Stein, Riesenpilze, Leuchtpilze und Sporen in der Luft
 *     – unter den Pilzinseln und den alten Taigas;</li>
 *     <li>{@link #CLOCKWORK} (seit 3.3.6) – das Uhrwerk: Bronze, Kupfer und Messing, Zahnräder, Pendel, Zifferblätter und Dampf – unter
 *     den Bergen und Hochwiesen.</li>
 * </ul>
 */
public enum DungeonTheme implements StringRepresentable {
    CRYPT("crypt"),
    FORGE("forge"),
    ICE("ice"),
    SUNKEN("sunken"),
    TOMB("tomb"),
    NEST("nest"),
    FUNGAL("fungal"),
    CLOCKWORK("clockwork");

    public static final com.mojang.serialization.Codec<DungeonTheme> CODEC = StringRepresentable.fromEnum(DungeonTheme::values);

    private final String id;
    private final ResourceKey<Level> level;
    private final ResourceKey<DimensionType> type;
    private final ResourceKey<LevelStem> stem;
    private final ResourceKey<Biome> biome;

    DungeonTheme(String id) {
        this.id = id;
        net.minecraft.resources.Identifier name = KingdomsAtWar.id("dungeon_" + id);
        this.level = ResourceKey.create(Registries.DIMENSION, name);
        this.type = ResourceKey.create(Registries.DIMENSION_TYPE, name);
        this.stem = ResourceKey.create(Registries.LEVEL_STEM, name);
        this.biome = ResourceKey.create(Registries.BIOME, name);
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public ResourceKey<Level> level() {
        return this.level;
    }

    public ResourceKey<DimensionType> type() {
        return this.type;
    }

    public ResourceKey<LevelStem> stem() {
        return this.stem;
    }

    public ResourceKey<Biome> biome() {
        return this.biome;
    }

    /** Der Name der Art (für Titel und Texte). */
    public String translationKey() {
        return "dungeon.kingdomsatwar.theme." + this.id;
    }

    /** Die Art, deren Welt das ist – oder {@code null}. */
    public static @Nullable DungeonTheme of(ResourceKey<Level> dimension) {
        for (DungeonTheme theme : values()) {
            if (theme.level == dimension) {
                return theme;
            }
        }
        return null;
    }

    public static @Nullable DungeonTheme byId(String id) {
        for (DungeonTheme theme : values()) {
            if (theme.id.equals(id.toLowerCase(Locale.ROOT))) {
                return theme;
            }
        }
        return null;
    }
}
