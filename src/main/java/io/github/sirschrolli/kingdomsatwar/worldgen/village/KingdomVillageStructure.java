package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Ein Dorf in einer der vier Bauweisen (Fachwerk, nordisch, Lehm, Pfahlbau). Geplant wird es ganz am Anfang aus den
 * Höhen des Geländegenerators (siehe {@link VillagePlanner}); taugt der Ort nicht (zu steil, zu nass, zu wenig Platz),
 * entsteht hier kein Dorf.
 *
 * <p>Mit {@code vampire} ist es ein Vampirdorf (seit 2.1): dunkles Fachwerk, Särge, Friedhöfe, Bewohner der Nacht – und es
 * entsteht nur in Welten im Vampir-Modus.
 */
public class KingdomVillageStructure extends Structure {
    public static final MapCodec<KingdomVillageStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            VillageStyle.CODEC.fieldOf("style").forGetter(KingdomVillageStructure::style),
            com.mojang.serialization.Codec.BOOL.optionalFieldOf("vampire", false).forGetter(KingdomVillageStructure::vampire)
    ).apply(instance, KingdomVillageStructure::new));

    private final VillageStyle style;
    private final boolean vampire;

    public KingdomVillageStructure(Structure.StructureSettings settings, VillageStyle style) {
        this(settings, style, false);
    }

    public KingdomVillageStructure(Structure.StructureSettings settings, VillageStyle style, boolean vampire) {
        super(settings);
        this.style = style;
        this.vampire = vampire;
    }

    /** Ein Vampirdorf (seit 2.1)? */
    public boolean vampire() {
        return this.vampire;
    }

    /** Nur für die Entwicklung: Bericht über jede geplante Siedlung (welche Bauplätze warum abgelehnt wurden). */
    public static void debug(java.util.function.@org.jspecify.annotations.Nullable Consumer<String> consumer) {
        debug(consumer, true);
    }

    /** Wie oben; ohne {@code maps} fehlen die Pläne von oben (sie sehen sich das ganze Land an, das dauert). */
    public static void debug(java.util.function.@org.jspecify.annotations.Nullable Consumer<String> consumer, boolean maps) {
        VillagePlanner.debug = consumer;
        VillagePlanner.debugMaps = maps;
    }

    public VillageStyle style() {
        return this.style;
    }

    /**
     * Für Tests und Vorführungen: ein Dorf auf ebenem Land planen, dessen oberster Block bei {@code y} liegt;
     * {@code layout}: vorgegebener Grundriss ({@code null}: nach Zufall und Bauweise). Leer, wenn es nicht taugt.
     */
    public static List<KingdomVillagePiece> planFlat(VillageStyle style, @org.jspecify.annotations.Nullable VillageLayout layout, int cx, int cz,
            int y, long seed) {
        return planFlat(style, layout, cx, cz, y, seed, false);
    }

    /** Wie {@link #planFlat(VillageStyle, VillageLayout, int, int, int, long)}; {@code vampire}: ein Vampirdorf. */
    public static List<KingdomVillagePiece> planFlat(VillageStyle style, @org.jspecify.annotations.Nullable VillageLayout layout, int cx, int cz,
            int y, long seed, boolean vampire) {
        return VillagePlanner.plan(style, cx, cz, seed, VillageGround.flat(y, y - 8, false), layout, vampire);
    }

    /**
     * Wie {@link #planFlat(VillageStyle, VillageLayout, int, int, int, long, boolean)}, aber in einer Landschaft nach Formel (seit 1.0 Beta 17,
     * für einen Hang oder ein Ufer): {@code height} gibt den obersten Block, unter {@code sea} steht Wasser.
     */
    public static List<KingdomVillagePiece> planOn(VillageStyle style, @org.jspecify.annotations.Nullable VillageLayout layout, int cx, int cz, long seed,
            java.util.function.IntBinaryOperator height, int sea, boolean vampire) {
        return VillagePlanner.plan(style, cx, cz, seed, VillageGround.shaped(height, sea), layout, vampire);
    }

    /**
     * Für Tests und Vorführungen: ein Dorf im echten Gelände planen, am Ort und mit dem Zufall von {@code context} – genau wie beim Erzeugen der
     * Welt; {@code layout}: vorgegebener Grundriss ({@code null}: nach Zufall und Bauweise). Leer, wenn der Ort nicht taugt.
     */
    public static List<KingdomVillagePiece> planIn(Structure.GenerationContext context, VillageStyle style,
            @org.jspecify.annotations.Nullable VillageLayout layout, boolean vampire) {
        ChunkPos chunk = context.chunkPos();
        return VillagePlanner.plan(style, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), context.random().nextLong(), new VillageTerrain(context),
                layout, vampire);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.VILLAGE.get();
    }

    @Override
    protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        // schneller Vorab-Test: ohne passendes Biom in der Chunkmitte muss das Gelände gar nicht erst geplant werden
        if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
            return Optional.empty();
        }
        // Vampirdörfer gibt es nur in Welten im Vampir-Modus
        if (this.vampire && !io.github.sirschrolli.kingdomsatwar.rules.WorldModes.vampire(
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer())) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        VillageTerrain terrain = new VillageTerrain(context);
        long seed = context.random().nextLong();
        List<KingdomVillagePiece> pieces = VillagePlanner.plan(this.style, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), seed, terrain, null,
                this.vampire);
        if (pieces.isEmpty()) {
            return Optional.empty();
        }
        KingdomVillagePiece square = pieces.get(0);
        return Optional.of(new Structure.GenerationStub(square.origin(), builder -> pieces.forEach(builder::addPiece)));
    }
}
