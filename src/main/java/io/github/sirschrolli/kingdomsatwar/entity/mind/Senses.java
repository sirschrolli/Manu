package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate;
import io.github.sirschrolli.kingdomsatwar.world.ShadowGate;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

/**
 * Was die Monster von einem Spieler mitbekommen, den sie (noch) nicht sehen (seit 2.0): Sie hören ihn rennen, graben, Truhen öffnen und kämpfen; sie sehen sein
 * Licht von weitem; und wenn er blutet, riechen sie es sogar durch Wände. Wer schleicht, ist leise. In den Dungeons, Arenen und Bosswelten gilt das nicht:
 * Dort bleibt jeder in seinem Raum.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Senses {
    /** Durch Wände hört man nur noch so weit (Anteil), im Regen so weit. */
    private static final double WALLS = 0.6;
    private static final double RAIN = 0.75;
    /** So weit (Blöcke) riechen sie Blut, so weit fällt ein Licht in der Nacht auf. */
    static final double SMELL = 26.0;
    static final double GLIMPSE = 60.0;
    /** Sind schon so viele hinter ihm her, lockt ein Licht niemanden mehr an, sind es so viele, auch Blut nicht mehr. */
    private static final int DRAWN_BY_LIGHT = 4;
    private static final int DRAWN_BY_BLOOD = 6;
    /** Lauter als das hört auch, wer schleicht, nicht leiser. */
    private static final float BLAST = 40.0f;

    private static final Set<ResourceKey<Level>> OPEN = Set.of(Level.OVERWORLD, Level.NETHER, Level.END, ShadowGate.SHADOW_WORLD, FaeGate.FAE_REALM,
            VoidGate.THE_VOID, UrmeerDimension.LEVEL);

    private Senses() {}

    /** Ist das eine freie Welt, in der sie umherstreifen? */
    static boolean open(Level level) {
        return OPEN.contains(level.dimension());
    }

    // =====================================================================================
    // Hören
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onGameEvent(VanillaGameEvent event) {
        Entity cause = event.getCause();
        if (cause == null || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = cause instanceof ServerPlayer self ? self : cause.getControllingPassenger() instanceof ServerPlayer rider ? rider : null;
        if (player != null) {
            float loud = loudness(player, event.getVanillaEvent());
            noise(level, player, event.getEventPosition(), loud);
            io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon.noise(level, player, event.getEventPosition(), loud);
        }
    }

    /** Wie weit (Blöcke) man das hört, wenn nichts dazwischen ist. */
    static float loudness(ServerPlayer player, Holder<GameEvent> event) {
        float loud;
        if (event.is(GameEvent.STEP)) {
            loud = player.isPassenger() ? 13.0f : player.isSprinting() ? 12.0f : 5.5f;
        } else if (event.is(GameEvent.BLOCK_DESTROY)) {
            loud = 16.0f;
        } else if (event.is(GameEvent.EXPLODE)) {
            return BLAST;
        } else if (event.is(GameEvent.INSTRUMENT_PLAY)) {
            return BLAST + 8.0f;
        } else if (event.is(GameEvent.PROJECTILE_SHOOT) || event.is(GameEvent.PRIME_FUSE) || event.is(GameEvent.NOTE_BLOCK_PLAY)) {
            loud = 12.0f;
        } else if (event.is(GameEvent.CONTAINER_OPEN) || event.is(GameEvent.CONTAINER_CLOSE)) {
            loud = 10.0f;
        } else if (event.is(GameEvent.BLOCK_OPEN) || event.is(GameEvent.BLOCK_CLOSE) || event.is(GameEvent.SPLASH)) {
            loud = 9.0f;
        } else if (event.is(GameEvent.HIT_GROUND) || event.is(GameEvent.BLOCK_PLACE) || event.is(GameEvent.ELYTRA_GLIDE)) {
            loud = 8.0f;
        } else if (event.is(GameEvent.SWIM) || event.is(GameEvent.EAT) || event.is(GameEvent.DRINK) || event.is(GameEvent.SHEAR)) {
            loud = 5.5f;
        } else {
            return 0.0f;
        }
        return player.isCrouching() ? loud * 0.4f : loud;
    }

    /** Ein Geräusch dieses Spielers: Wer es hört, horcht auf und sieht nach. */
    public static void noise(ServerLevel level, ServerPlayer player, Vec3 at, float loud) {
        if (loud <= 0.0f || !Prey.fair(player) || !open(level) || !Minds.awake(level)) {
            return;
        }
        Prey prey = Prey.of(player);
        long now = level.getGameTime();
        if (prey.home() || now < prey.loudUntil && loud <= prey.loud) {
            return;
        }
        prey.loud = loud;
        prey.loudUntil = now + 8L;
        double reach = level.isRainingAt(BlockPos.containing(at).above()) ? loud * RAIN : loud;
        for (Mind mind : Minds.around(level, at, reach)) {
            Mob mob = mind.mob();
            double far = mob.getEyePosition().distanceTo(at);
            if (far > reach || !mind.listens(level, player)) {
                continue;
            }
            double hears = Spots.clear(level, mob.getEyePosition(), at.add(0.0, 0.6, 0.0), mob) ? reach : reach * WALLS;
            if (far <= hears) {
                mind.hear(level, player, at, (float) (1.0 - far / hears));
                if (mind.mood() == Mind.Mood.CURIOUS) {
                    Tip.HEARD.tell(player);
                }
            }
        }
    }

    // =====================================================================================
    // Riechen und das Licht in der Ferne
    // =====================================================================================

    /** Er blutet: Wer in der Nähe ist, wittert es, auch durch Wände. */
    public static void smell(ServerLevel level, ServerPlayer player) {
        if (!Minds.awake(level) || Minds.after(player) >= DRAWN_BY_BLOOD) {
            return;
        }
        for (Mind mind : Minds.around(level, player.position(), SMELL)) {
            double far = mind.mob().position().distanceTo(player.position());
            if (far <= SMELL && Math.abs(mind.mob().getY() - player.getY()) <= 12.0 && mind.listens(level, player)) {
                mind.sense(level, player, 0.26f + 0.5f * (float) (1.0 - far / SMELL));          // (am Rand nach acht Sekunden, nahe nach vier)
                Tip.BLEEDING.tell(player);
            }
        }
    }

    /** Sein Licht leuchtet in die Nacht: Wer es von weitem sieht, kommt näher. */
    public static void glimpse(ServerLevel level, ServerPlayer player) {
        if (!Minds.awake(level) || Minds.after(player) >= DRAWN_BY_LIGHT) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        List<Mind> minds = Minds.around(level, eyes, GLIMPSE);
        int looks = 0;
        int start = minds.isEmpty() ? 0 : level.getRandom().nextInt(minds.size());
        for (int i = 0; i < minds.size() && looks < 6; i++) {
            Mind mind = minds.get((start + i) % minds.size());
            if (!mind.listens(level, player)) {
                continue;
            }
            looks++;
            if (Spots.clear(level, mind.mob().getEyePosition(), eyes, mind.mob())) {
                mind.sense(level, player, 0.55f);                                                // (wer es zweimal kurz hintereinander sieht, kommt)
            }
        }
    }
}
