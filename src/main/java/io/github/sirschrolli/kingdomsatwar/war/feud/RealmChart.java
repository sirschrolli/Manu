package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.RealmChartPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.trade.TerrainMap;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Die Karte der Reiche (seit 2.0, Teil 10): wem welches Land gehört, unter wessen Banner die Burgen stehen und wo gerade gekämpft wird. Verschiebt ein Krieg die Grenzen, sieht man es hier.
 * Wer was besitzt, wird nach und nach ausgerechnet (höchstens ein paar Millisekunden je Tick), die Landschaft in einem eigenen Faden.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class RealmChart {
    /** So viele Felder je Seite; ein Feld ist zwei Pixel breit. */
    public static final int CELLS = TerrainMap.SIZE / 2;
    /** So viele Blöcke deckt ein Feld. */
    public static final int BLOCKS = TerrainMap.STEP * 2;
    private static final long BUDGET = 3_000_000L;

    private static final class Job {
        final int x;
        final int z;
        final CompletableFuture<byte[]> terrain;
        final byte[] owners = new byte[CELLS * CELLS];
        final List<Realm> realms = new ArrayList<>();
        int next;

        Job(ServerLevel level, int x, int z) {
            this.x = x;
            this.z = z;
            this.terrain = TerrainMap.render(level, x, z);
        }
    }

    private static final Map<UUID, Job> JOBS = new HashMap<>();

    private RealmChart() {}

    /** Zeichnet dem Spieler die Karte rings um ihn; sie kommt, sobald sie fertig ist. */
    public static void request(ServerPlayer player) {
        if (player.level().dimension() == Level.OVERWORLD) {
            // (auf ein Raster gerückt: So bleibt dieselbe Gegend dieselbe Karte)
            int x = Math.round(player.getBlockX() / 256.0f) * 256;
            int z = Math.round(player.getBlockZ() / 256.0f) * 256;
            JOBS.putIfAbsent(player.getUUID(), new Job(player.level(), x, z));
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (JOBS.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long until = System.nanoTime() + BUDGET;
        for (Iterator<Map.Entry<UUID, Job>> all = JOBS.entrySet().iterator(); all.hasNext();) {
            Map.Entry<UUID, Job> entry = all.next();
            Job job = entry.getValue();
            if (!(level.getPlayerByUUID(entry.getKey()) instanceof ServerPlayer player)) {
                all.remove();
                continue;
            }
            while (job.next < job.owners.length && System.nanoTime() < until) {
                step(level, job);
            }
            if (job.next >= job.owners.length && job.terrain.isDone()) {
                all.remove();
                byte[] terrain = job.terrain.isCompletedExceptionally() ? new byte[0] : job.terrain.join();
                ModNetwork.send(player, payload(level, player, job, terrain));
            }
        }
    }

    private static void step(ServerLevel level, Job job) {
        int px = job.next % CELLS;
        int pz = job.next / CELLS;
        Realm realm = RealmMap.owner(level, job.x + (px - CELLS / 2) * BLOCKS + BLOCKS / 2, job.z + (pz - CELLS / 2) * BLOCKS + BLOCKS / 2);
        int index = job.realms.indexOf(realm);
        if (index < 0 && job.realms.size() < 254) {
            index = job.realms.size();
            job.realms.add(realm);
        }
        job.owners[job.next++] = (byte) index;
    }

    /** Die ganze Karte auf einmal (für Tests und Vorführungen). */
    public static RealmChartPayload now(ServerLevel level, ServerPlayer player, int x, int z) {
        Job job = new Job(level, x, z);
        while (job.next < job.owners.length) {
            step(level, job);
        }
        return payload(level, player, job, job.terrain.join());
    }

    private static RealmChartPayload payload(ServerLevel level, ServerPlayer player, Job job, byte[] terrain) {
        RealmState state = RealmState.of(level);
        List<String> seen = player.getData(ModAttachments.REALMS_SEEN);
        List<Feud> feuds = Feuds.all(level);
        List<RealmChartPayload.Seat> seats = new ArrayList<>();
        for (Realm realm : job.realms) {
            ChunkPos seat = RealmWar.seatChunk(level, realm);
            boolean known = seen.contains(realm.id()) || state.atWar(realm, player.getUUID()) || state.isConquered(realm) || Vassals.isVassal(level, realm) || !Vassals.of(level, realm).isEmpty()
                    || feuds.stream().anyMatch(feud -> feud.involves(realm));
            seats.add(new RealmChartPayload.Seat(realm.id(), seat == null ? Integer.MIN_VALUE : seat.getMiddleBlockX(), seat == null ? Integer.MIN_VALUE : seat.getMiddleBlockZ(),
                    Vassals.isVassal(level, realm) ? Vassals.lord(level, realm).id() : "", standing(Diplomacy.standing(level, realm, player.getUUID())), known));
        }
        List<RealmChartPayload.Fight> fights = new ArrayList<>();
        for (Feud feud : feuds) {
            if (feud.field != null) {
                fights.add(new RealmChartPayload.Fight(feud.field.getX(), feud.field.getZ(), feud.a.id(), feud.b.id(), feud.winsA, feud.winsB, feud.stage.ordinal(),
                        (int) Math.max(0L, Math.min(Integer.MAX_VALUE, feud.due - Feuds.clock(level)))));
            }
        }
        List<RealmChartPayload.Home> homes = new ArrayList<>();
        for (Town town : Towns.of(level.getServer()).all()) {
            if (town.hasBanner() && town.dimension() == Level.OVERWORLD) {
                homes.add(new RealmChartPayload.Home(town.banner().getX(), town.banner().getZ(), town.name(), town.owner().equals(player.getUUID())));
            }
        }
        return new RealmChartPayload(new BlockPos(job.x, 0, job.z), terrain, job.owners, seats, fights, homes);
    }

    /** 0 Frieden, 1 Krieg, 2 Vertrag, 3 Bündnis, 4 erobert. */
    private static int standing(Diplomacy.Standing standing) {
        return switch (standing) {
            case PEACE -> 0;
            case WAR -> 1;
            case TRADE -> 2;
            case ALLIANCE -> 3;
            case CONQUERED -> 4;
        };
    }
}
