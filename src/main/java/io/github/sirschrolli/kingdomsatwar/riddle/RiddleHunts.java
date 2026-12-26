package io.github.sirschrolli.kingdomsatwar.riddle;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Riddles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Rätsel-Schatzsuche (seit 2.6.0). Eine Rätselkarte ist zunächst nur ein vergilbtes Blatt voller Verse; wer sie in der Oberwelt
 * zum ersten Mal liest, für den „erwacht“ sie: Von dieser Stelle aus führt der erste Vers so-und-so-viele Schritte in eine Richtung
 * (gen Mitternacht, gen Sonnenaufgang … – die Sonne weist den Weg) zu einem Wahrzeichen, von dort der zweite zu einem weiteren und
 * der dritte zum Schatz: einer vergrabenen Truhe unter einem Kreuz aus grober Erde. Liest man die Karte am Ziel eines Verses, gilt
 * er als gelöst, und der nächste wird lesbar.
 *
 * <p>Wahrzeichen und Schatz entstehen erst, wenn jemand in die Nähe kommt ({@link #APPROACH} Blöcke) und die Welt dort läuft.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class RiddleHunts {
    /** Der erste Vers führt so weit (Schritte) vom Ausgangspunkt fort, der zweite so weit weiter, der letzte so weit zum Schatz. */
    public static final int FIRST_MIN = 120;
    public static final int FIRST_MAX = 210;
    public static final int NEXT_MIN = 90;
    public static final int NEXT_MAX = 160;
    public static final int DIG_MIN = 8;
    public static final int DIG_MAX = 16;
    /** So nah (waagrecht) muss man einem Wahrzeichen sein, damit es als gefunden gilt – beim Schatz näher. */
    public static final double REACH = 7.0;
    public static final double REACH_TREASURE = 3.5;
    /** Ab so nah (Blöcke, waagrecht) entsteht ein Ort, sobald die Welt dort läuft. */
    public static final int APPROACH = 96;

    private RiddleHunts() {}

    // =====================================================================================
    // Eine neue Jagd
    // =====================================================================================

    /** Legt die Jagd von {@code start} aus fest (zwei Wahrzeichen, dann der Schatz) – oder {@code null}, wenn sich kein Weg findet. */
    public static @Nullable RiddleHunt create(ServerLevel level, BlockPos start, RandomSource random) {
        List<RiddleHunt.Clue> clues = new ArrayList<>();
        List<Landmark> marks = new ArrayList<>(List.of(Landmark.values()));
        int x = start.getX();
        int z = start.getZ();
        int last = -1;
        for (int i = 0; i < 3; i++) {
            boolean treasure = i == 2;
            RiddleHunt.Clue clue = null;
            for (int attempt = 0; attempt < 32 && clue == null; attempt++) {
                // der Schatz liegt in einer der vier Hauptrichtungen; nie geht es geradewegs zurück
                int direction = treasure ? random.nextInt(4) * 2 : random.nextInt(8);
                if (last >= 0 && Math.floorMod(direction - last, 8) == 4) {
                    continue;
                }
                int steps = treasure ? DIG_MIN + random.nextInt(DIG_MAX - DIG_MIN + 1)
                        : 10 * ((i == 0 ? FIRST_MIN + random.nextInt(FIRST_MAX - FIRST_MIN + 1)
                                : NEXT_MIN + random.nextInt(NEXT_MAX - NEXT_MIN + 1)) / 10);
                BlockPos to = step(x, z, direction, steps);
                BlockPos land = landAt(level, to.getX(), to.getZ());
                if (land == null) {
                    continue;
                }
                int mark = treasure ? RiddleHunt.TREASURE : marks.remove(random.nextInt(marks.size())).ordinal();
                clue = new RiddleHunt.Clue(mark, direction, steps, random.nextInt(Landmark.VERSES), land);
            }
            if (clue == null) {
                return null;
            }
            clues.add(clue);
            x = clue.pos().getX();
            z = clue.pos().getZ();
            last = clue.direction();
        }
        return new RiddleHunt(new BlockPos(start.getX(), start.getY(), start.getZ()), clues, 0);
    }

    /** {@code steps} Schritte von ({@code x}, {@code z}) in Richtung {@code direction} (0 = Mitternacht, in Achteln im Uhrzeigersinn). */
    public static BlockPos step(int x, int z, int direction, int steps) {
        double angle = Math.toRadians(Math.floorMod(direction, 8) * 45.0);
        // Mitternacht ist −Z (Norden), Sonnenaufgang +X (Osten)
        return new BlockPos(x + (int) Math.round(Math.sin(angle) * steps), 0, z - (int) Math.round(Math.cos(angle) * steps));
    }

    /** Taugt ({@code x}, {@code z}) für ein Wahrzeichen? Trockenes Land, nicht am Meer, an Flüssen, am Strand oder hoch auf Gipfeln. */
    static @Nullable BlockPos landAt(ServerLevel level, int x, int z) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        int sea = level.getSeaLevel();
        int y;
        try {
            y = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
        } catch (RuntimeException e) {
            return null;
        }
        // in einer flachen Welt taugt jede Stelle (dort gibt es weder Meer noch Gipfel)
        if (generator instanceof net.minecraft.world.level.levelgen.FlatLevelSource) {
            return new BlockPos(x, y, z);
        }
        if (y <= sea + 1 || y > sea + 70) {
            return null;
        }
        Holder<Biome> biome = level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    // =====================================================================================
    // Die Karte lesen
    // =====================================================================================

    /**
     * Liest die Karte: Beim ersten Mal (in der Oberwelt) erwacht die Jagd; ist man am Ziel des aktuellen Verses, gilt er als gelöst.
     * Gibt die Jagd zurück (oder {@code null}, wenn die Karte stumm bleibt) und {@code found[0]} = der eben gelöste Hinweis (−1: keiner).
     */
    public static @Nullable RiddleHunt read(ServerPlayer player, ItemStack map, int[] found) {
        found[0] = -1;
        ServerLevel level = player.level();
        RiddleHunt hunt = map.get(Riddles.HUNT.get());
        if (hunt == null) {
            if (level.dimension() != Level.OVERWORLD) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.riddle.overworld").withStyle(ChatFormatting.GRAY));
                return null;
            }
            hunt = create(level, player.blockPosition(), RandomSource.create(level.getRandom().nextLong()));
            if (hunt == null) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.riddle.faded").withStyle(ChatFormatting.GRAY));
                return null;
            }
            map.set(Riddles.HUNT.get(), hunt);
            RiddleSites sites = RiddleSites.of(level);
            for (RiddleHunt.Clue clue : hunt.clues()) {
                sites.add(new RiddleSites.Site(clue.pos(), clue.mark(), level.getRandom().nextLong()));
            }
            sites.save(level);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
            return hunt;
        }
        RiddleHunt.Clue clue = hunt.current();
        if (clue == null || level.dimension() != Level.OVERWORLD) {
            return hunt;
        }
        double dx = player.getX() - (clue.pos().getX() + 0.5);
        double dz = player.getZ() - (clue.pos().getZ() + 0.5);
        double reach = clue.treasure() ? REACH_TREASURE : REACH;
        if (dx * dx + dz * dz <= reach * reach) {
            found[0] = hunt.found();
            hunt = hunt.advance();
            map.set(Riddles.HUNT.get(), hunt);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.1f);
            level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(), 24, 0.5, 0.6, 0.5, 0.6);
            player.sendOverlayMessage(Component.translatable(clue.treasure() ? "message.kingdomsatwar.riddle.dig"
                    : "message.kingdomsatwar.riddle.found").withStyle(ChatFormatting.GOLD));
            if (clue.treasure()) {
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/riddle_treasure");
            }
        }
        return hunt;
    }

    // =====================================================================================
    // Die Orte entstehen
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 40L != 13L) {
            return;
        }
        RiddleSites sites = RiddleSites.of(level);
        boolean changed = false;
        for (RiddleSites.Site site : sites.pending()) {
            if (ready(level, site.pos())) {
                Landmarks.build(level, site);
                sites.remove(site);
                changed = true;
            }
        }
        if (changed) {
            sites.save(level);
        }
    }

    /** Ist jemand nah genug, und läuft die Welt rings um den Ort? */
    static boolean ready(ServerLevel level, BlockPos pos) {
        boolean near = false;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - pos.getX();
            double dz = player.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= (double) APPROACH * APPROACH) {
                near = true;
                break;
            }
        }
        BlockPos at = new BlockPos(pos.getX(), level.getSeaLevel(), pos.getZ());
        return near && level.isPositionEntityTicking(at) && level.hasChunksAt(pos.getX() - 12, pos.getZ() - 12, pos.getX() + 12, pos.getZ() + 12);
    }
}
