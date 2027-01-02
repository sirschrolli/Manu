package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostHoundEntity;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostRiderEntity;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.Spectral;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.WildHuntsmanEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Wilde Jagd (3.5.2): In Gewitternächten reitet der Wilde Jäger mit seinen Geisterreitern und seiner Meute über den Himmel.
 * <ul>
 *     <li>Nur in der Oberwelt, nur bei Gewitter und nur nachts, nicht auf „Friedlich“. Wer unter freiem Himmel steht, über den zieht sie
 *     vielleicht hinweg – alle {@value #CHECK} Ticks mit {@value #CHANCE} Wahrscheinlichkeit, höchstens einmal je Nacht und Spieler, und
 *     nie zwei Jagden nah beieinander.</li>
 *     <li>Ein Horn kündigt sie an („Duck dich!“); sie kommt aus der Ferne, hoch über dem Land, und zieht über den Spieler hinweg.
 *     Wer sich duckt oder unter einem Dach ist, den übersieht sie – wer offen dasteht, den wittert sie (siehe {@link WildHuntsmanEntity}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WildHunt {
    /** So oft (Ticks) wird gewürfelt. */
    public static final int CHECK = 200;
    public static final float CHANCE = 0.12f;
    /** So weit vor dem Spieler beginnt der Ritt (und so weit hinter ihm endet er). */
    public static final double REACH = 56.0;
    /** So hoch über dem Spieler (oder dem Gelände) reitet die Jagd. */
    public static final double HEIGHT = 20.0;
    /** Für Tests: erzwungenes Wetter (null = das echte). */
    public static @Nullable Boolean testStorm;
    /** Wer in welcher Nacht schon gejagt wurde (Nummer der Nacht). */
    private static final Map<UUID, Long> HUNTED = new HashMap<>();

    private WildHunt() {}

    /** Ist es eine Gewitternacht (nur dann reitet die Jagd)? */
    public static boolean stormNight(ServerLevel level) {
        if (testStorm != null) {
            return testStorm;
        }
        return level.isThundering() && isNight(level);
    }

    public static boolean isNight(Level level) {
        long t = Math.floorMod(level.getOverworldClockTime(), 24000L);
        return t >= 13000L && t < 23000L;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % CHECK != 0L) {
            return;
        }
        if (testStorm != null || !stormNight(level) || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        long night = level.getOverworldClockTime() / 24000L;
        for (ServerPlayer player : level.players()) {
            if (!MiniBossCore.fighter(player) || !Spectral.underSky(player) || HUNTED.getOrDefault(player.getUUID(), -1L) == night) {
                continue;
            }
            if (active(level, player.position(), 160.0) || level.getRandom().nextFloat() >= CHANCE) {
                continue;
            }
            start(level, player);
            return;
        }
    }

    /** Reitet hier in der Nähe schon eine Jagd? */
    public static boolean active(ServerLevel level, Vec3 at, double radius) {
        return !level.getEntitiesOfClass(WildHuntsmanEntity.class, new AABB(at, at).inflate(radius, 128.0, radius), e -> e.isAlive()).isEmpty();
    }

    /** Die Jagd zieht über diesen Spieler hinweg: aus der Ferne, hoch über dem Land, und weiter. */
    public static @Nullable WildHuntsmanEntity start(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        double a = random.nextDouble() * Math.PI * 2.0;
        Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale((random.nextDouble() - 0.5) * 10.0);
        Vec3 over = player.position().add(side);
        double alt = Math.max(player.getY(), Spectral.ground(level, over.x, over.z)) + HEIGHT;
        alt = Math.min(alt, level.getMaxY() - 8.0);
        Vec3 from = new Vec3(over.x - dir.x * REACH, alt, over.z - dir.z * REACH);
        Vec3 to = new Vec3(over.x + dir.x * REACH, alt, over.z + dir.z * REACH);
        WildHuntsmanEntity hunt = spawn(level, from, to, true, 2, 3);
        if (hunt == null) {
            return null;
        }
        long night = level.getOverworldClockTime() / 24000L;
        Component message = Component.translatable("message.kingdomsatwar.wild_hunt.horn").withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(player) < 96.0 * 96.0) {
                HUNTED.put(p.getUUID(), night);
                io.github.sirschrolli.kingdomsatwar.world.Tidings.overlay(p, message);
                level.playSound(null, p.getX() - dir.x * 30.0, p.getY() + 16.0, p.getZ() - dir.z * 30.0, ModSounds.WILD_HUNT_HORN.get(),
                        SoundSource.HOSTILE, 4.0f, 0.95f);
            }
        }
        return hunt;
    }

    /**
     * Ruft den Wilden Jäger mit Gefolge: er reitet von {@code from} nach {@code to} ({@code storm}: mit dem Sturm gekommen), dahinter
     * {@code riders} Reiter, voraus {@code hounds} Hunde.
     */
    public static @Nullable WildHuntsmanEntity spawn(ServerLevel level, Vec3 from, Vec3 to, boolean storm, int riders, int hounds) {
        WildHuntsmanEntity hunt = Foes.WILD_HUNTSMAN.get().create(level, EntitySpawnReason.EVENT);
        if (hunt == null) {
            return null;
        }
        hunt.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        hunt.ride(from, to, storm);
        level.addFreshEntity(hunt);
        for (int i = 0; i < riders; i++) {
            GhostRiderEntity rider = Foes.GHOST_RIDER.get().create(level, EntitySpawnReason.EVENT);
            if (rider != null) {
                rider.follow(hunt, i);
                Vec3 at = hunt.formation(i, false);
                rider.snapTo(at.x, at.y, at.z, hunt.getYRot(), 0.0f);
                level.addFreshEntity(rider);
                hunt.addFollower(rider);
            }
        }
        for (int i = 0; i < hounds; i++) {
            GhostHoundEntity hound = Foes.GHOST_HOUND.get().create(level, EntitySpawnReason.EVENT);
            if (hound != null) {
                hound.follow(hunt, i);
                Vec3 at = hunt.formation(i, true);
                hound.snapTo(at.x, at.y, at.z, hunt.getYRot(), 0.0f);
                level.addFreshEntity(hound);
                hunt.addFollower(hound);
            }
        }
        return hunt;
    }
}
