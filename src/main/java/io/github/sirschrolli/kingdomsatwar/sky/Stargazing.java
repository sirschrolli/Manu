package io.github.sirschrolli.kingdomsatwar.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.network.ConstellationsTonightPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Sternbilder finden (seit 3.6.4): Wer nachts bei klarem Himmel unter freiem Himmel durch ein Fernrohr {@link #WATCH_TICKS zwei Sekunden}
 * lang ein {@link Constellation Sternbild} anschaut, hat es gefunden. Das erste Sternbild jeder Nacht segnet ihn mit seinem Effekt bis zum
 * Morgen – welches, wählt er also selbst; die anderen kann er in derselben Nacht noch finden (für die Sternkarte), aber nicht noch einmal
 * gesegnet werden.
 *
 * <p>Seit 3.7.3 sind die Sternbilder selten: Der {@link #schedule Himmelskalender} zeigt in einer Nacht höchstens zwei, oft eins, manchmal
 * keins – in mondlosen Nächten eher zwei, bei Vollmond eher keins. In {@link #cycle() achtzehn Nächten} steht jedes genau einmal am Himmel.
 * Welche es heute Nacht sind, erfährt das Spiel vom Server ({@link ConstellationsTonightPayload}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Stargazing {
    /** So lange muss man ein Sternbild durch das Fernrohr anschauen (Takte). */
    public static final int WATCH_TICKS = 40;
    /** So nah (Grad) muss der Blick an seiner Mitte liegen. */
    public static final float AIM_DEGREES = 7.0f;
    /** So hell müssen die Sterne mindestens sein (die Nacht hat 0,5). */
    public static final float MIN_BRIGHTNESS = 0.2f;
    /** So viele Nächte eines Laufs zeigen zwei Sternbilder – ebenso viele gar keins, die übrigen eins. */
    public static final int PAIRS = 5;
    /** Alle Sternbilder (als Liste der Bits). */
    public static final int ALL = (1 << Constellation.values().length) - 1;

    /** Was ein Spieler am Himmel gefunden hat und in welcher Nacht ihn zuletzt ein Sternbild segnete (−1: nie). */
    public record Stargazer(int found, long blessedNight, int blessing) {
        public static final Stargazer NONE = new Stargazer(0, -1L, -1);
        public static final Codec<Stargazer> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("found", 0).forGetter(Stargazer::found),
                Codec.LONG.optionalFieldOf("blessed_night", -1L).forGetter(Stargazer::blessedNight),
                Codec.INT.optionalFieldOf("blessing", -1).forGetter(Stargazer::blessing)).apply(i, Stargazer::new));
        public static final StreamCodec<ByteBuf, Stargazer> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Stargazer::found, ByteBufCodecs.VAR_LONG, Stargazer::blessedNight, ByteBufCodecs.VAR_INT,
                Stargazer::blessing, Stargazer::new);

        public boolean has(Constellation constellation) {
            return (this.found & constellation.bit()) != 0;
        }

        public int count() {
            return Integer.bitCount(this.found & ((1 << Constellation.values().length) - 1));
        }

        /** Das Sternbild, das ihn in dieser Nacht gesegnet hat, oder null. */
        public @Nullable Constellation blessedBy(long night) {
            return this.blessedNight == night && this.blessing >= 0 && this.blessing < Constellation.values().length
                    ? Constellation.values()[this.blessing] : null;
        }
    }

    /** Wen gerade wer durch das Fernrohr anschaut (Spieler → Sternbild und wie lange schon); nur auf dem Server. */
    private record Watch(Constellation constellation, int ticks) {}

    private static final Map<UUID, Watch> WATCHING = new HashMap<>();

    /** Was die Spieler zuletzt über den Himmel dieser Nacht erfahren haben (−1: noch nichts). */
    private static int announced = -1;
    /** Ein erzwungener Himmel für eine Nacht (Befehl, Tests, Vorführung). */
    private static long forcedNight = Long.MIN_VALUE;
    private static int forcedMask;
    /** Der zuletzt gefragte Kalendertag (er rechnet nicht in jedem Takt neu). */
    private static long cachedSeed;
    private static long cachedNight = Long.MIN_VALUE;
    private static int cachedMask;

    private Stargazing() {}

    // =====================================================================================
    // Der Himmelskalender
    // =====================================================================================

    /** So viele Nächte dauert ein Lauf des Himmelskalenders: In ihm steht jedes Sternbild genau einmal am Himmel. */
    public static int cycle() {
        return Constellation.values().length;
    }

    /**
     * Welche Sternbilder in dieser Nacht am Himmel stehen (die Bits), nach dem Kalender dieser Welt: In jedem Lauf von {@link #cycle()}
     * Nächten zeigen {@link #PAIRS} Nächte zwei Sternbilder und ebenso viele keins, die übrigen eins – die dunkelsten Nächte (um Neumond)
     * eher zwei, die hellsten (um Vollmond) eher keins. Die Sternbilder sind für jeden Lauf neu gemischt, so steht jedes genau einmal am
     * Himmel.
     */
    public static int schedule(long seed, long night) {
        int nights = cycle();
        long run = Math.floorDiv(night, nights);
        int day = (int) Math.floorMod(night, nights);
        RandomSource random = RandomSource.create(seed ^ (run * 0x9E3779B97F4A7C15L) ^ 0x5EB1A7E5C0FFEEL);
        // wie hell der Mond in jeder Nacht des Laufs ist (0 bei Neumond, 1 bei Vollmond) – ein wenig Zufall dazu
        float[] light = new float[nights];
        Integer[] order = new Integer[nights];
        for (int i = 0; i < nights; i++) {
            long n = run * nights + i;
            light[i] = Math.abs(4 - Math.floorMod(n, 8)) / 4.0f + random.nextFloat() * 0.6f;
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble(i -> light[i]));
        int[] count = new int[nights];
        for (int k = 0; k < nights; k++) {
            count[order[k]] = k < PAIRS ? 2 : k < nights - PAIRS ? 1 : 0;
        }
        // die Sternbilder, gemischt, der Reihe nach auf die Nächte verteilt
        Constellation[] deck = Constellation.values().clone();
        for (int i = deck.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Constellation swap = deck[i];
            deck[i] = deck[j];
            deck[j] = swap;
        }
        int at = 0;
        for (int i = 0; i < day; i++) {
            at += count[i];
        }
        int mask = 0;
        for (int k = 0; k < count[day]; k++) {
            mask |= deck[at + k].bit();
        }
        return mask;
    }

    /** Welche Sternbilder heute Nacht am Himmel stehen (die Bits; der Kalender dieser Welt, wenn nichts erzwungen ist). */
    public static int tonight(ServerLevel level) {
        long night = night(level);
        if (night == forcedNight) {
            return forcedMask;
        }
        long seed = level.getSeed();
        if (night != cachedNight || seed != cachedSeed) {
            cachedMask = schedule(seed, night);
            cachedNight = night;
            cachedSeed = seed;
        }
        return cachedMask;
    }

    /** Für diese Nacht stehen genau diese Sternbilder am Himmel (Befehl, Tests, Vorführung); −1: wieder, was der Kalender sagt. */
    public static void force(ServerLevel level, int mask) {
        if (mask < 0) {
            forcedNight = Long.MIN_VALUE;
        } else {
            forcedNight = night(level);
            forcedMask = mask & ALL;
        }
        announce(level);
    }

    /** Sagt allen Spielern, welche Sternbilder heute Nacht am Himmel stehen – wenn sich etwas geändert hat. */
    private static void announce(ServerLevel level) {
        int mask = tonight(level);
        if (mask != announced) {
            announced = mask;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                ModNetwork.send(player, new ConstellationsTonightPayload(mask));
            }
        }
    }

    /** Die Sternbilder dieser Bits, in ihrer Reihenfolge. */
    public static List<Constellation> of(int mask) {
        List<Constellation> list = new ArrayList<>();
        for (Constellation c : Constellation.values()) {
            if ((mask & c.bit()) != 0) {
                list.add(c);
            }
        }
        return list;
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        announced = -1;
        forcedNight = Long.MIN_VALUE;
        cachedNight = Long.MIN_VALUE;
    }

    /** Jede Sekunde: Ist eine neue Nacht angebrochen (oder etwas erzwungen), erfahren es die Spieler. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 20L == 7L) {
            announce(level);
        }
    }

    /** Wer sich anmeldet, erfährt, welche Sternbilder heute Nacht am Himmel stehen. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new ConstellationsTonightPayload(tonight(player.level().getServer().overworld())));
        }
    }

    // =====================================================================================
    // Der Himmel
    // =====================================================================================

    /** Der Sternenwinkel (Grad), wie ihn der Himmel an dieser Stelle gerade zeigt. */
    public static float starAngle(Level level, Vec3 at) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.STAR_ANGLE, at, null);
    }

    /** Wie hell die Sterne an dieser Stelle gerade sind (0 am Tag, 0,5 in der Nacht), Regen dämpft sie. */
    public static float brightness(Level level, Vec3 at) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.STAR_BRIGHTNESS, at, null) * (1.0f - level.getRainLevel(1.0f));
    }

    /** Die Nacht, in die dieser Augenblick gehört (die Nacht von Tag n endet am Morgen von Tag n + 1). */
    public static long night(Level level) {
        return Tarot.day(level);
    }

    /** Wo ein Sternbild gerade am Himmel steht (Welt; y nach oben). */
    public static Vector3f direction(Constellation constellation, float starAngle) {
        return Constellation.sky(constellation.center(), starAngle);
    }

    /** Das Sternbild, auf das dieser Blick zeigt (über dem Horizont, nah genug an der Mitte), oder null – unter allen. */
    public static @Nullable Constellation aimed(Vec3 look, float starAngle) {
        return aimed(look, starAngle, ALL);
    }

    /** Das Sternbild, auf das dieser Blick zeigt, oder null – nur unter diesen (denen, die heute Nacht am Himmel stehen). */
    public static @Nullable Constellation aimed(Vec3 look, float starAngle, int mask) {
        Constellation best = null;
        double bestDot = Math.cos(AIM_DEGREES * Math.PI / 180.0);
        for (Constellation constellation : Constellation.values()) {
            if ((mask & constellation.bit()) == 0) {
                continue;
            }
            Vector3f dir = direction(constellation, starAngle);
            if (dir.y < 0.08f) {
                continue;
            }
            double dot = look.x * dir.x + look.y * dir.y + look.z * dir.z;
            if (dot > bestDot) {
                bestDot = dot;
                best = constellation;
            }
        }
        return best;
    }

    /** Kann dieser Spieler gerade Sterne schauen: in der Oberwelt, nachts, klarer Himmel, über ihm nur Himmel, durch ein Fernrohr? */
    public static boolean canWatch(Player player) {
        Level level = player.level();
        return level.dimension() == Level.OVERWORLD && player.isScoping() && brightness(level, player.getEyePosition()) >= MIN_BRIGHTNESS
                && level.canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    // =====================================================================================
    // Beobachten, finden, segnen
    // =====================================================================================

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            watch(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHING.remove(event.getEntity().getUUID());
    }

    /** Ein Takt am Fernrohr: Schaut er ein Sternbild lange genug an (eines, das heute Nacht am Himmel steht), hat er es gefunden. */
    public static void watch(ServerPlayer player) {
        watch(player, canWatch(player) ? aimed(player.getViewVector(1.0f), starAngle(player.level(), player.getEyePosition()),
                tonight(player.level().getServer().overworld())) : null);
    }

    /**
     * Ein Takt am Fernrohr, auf dieses Sternbild gerichtet (null: auf keines – dann fängt er von vorn an).
     *
     * @return ob er es in diesem Takt gefunden hat
     */
    public static boolean watch(ServerPlayer player, @Nullable Constellation aimed) {
        UUID id = player.getUUID();
        if (aimed == null) {
            WATCHING.remove(id);
            return false;
        }
        Watch watch = WATCHING.get(id);
        int ticks = watch != null && watch.constellation() == aimed ? watch.ticks() + 1 : 1;
        WATCHING.put(id, new Watch(aimed, ticks));
        if (ticks == WATCH_TICKS) {
            find(player, aimed);
            return true;
        }
        return false;
    }

    /**
     * Er hat ein Sternbild gefunden: Es kommt auf seine Sternkarte, und ist es das erste dieser Nacht, segnet es ihn bis zum Morgen.
     *
     * @return ob es ihn gesegnet hat
     */
    public static boolean find(ServerPlayer player, Constellation constellation) {
        Level level = player.level();
        Stargazer gazer = player.getData(Starlore.STARGAZER);
        boolean fresh = !gazer.has(constellation);
        long night = night(level);
        boolean bless = gazer.blessedBy(night) == null;
        Stargazer next = new Stargazer(gazer.found() | constellation.bit(), bless ? night : gazer.blessedNight(),
                bless ? constellation.ordinal() : gazer.blessing());
        player.setData(Starlore.STARGAZER, next);
        if (bless) {
            player.addEffect(new MobEffectInstance(constellation.blessing(), Tarot.untilDawn(level), constellation.amplifier(), true, true, true));
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.constellation.blessing", constellation.displayName(),
                    Component.translatable(constellation.blessing().value().getDescriptionId())).withColor(constellation.color()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.4f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5f, 1.6f);
        } else {
            // schon gesegnet: ein neues kommt trotzdem auf die Karte; wer seines noch einmal anschaut, hört, dass es über ihn wacht
            Constellation tonight = gazer.blessedBy(night);
            String key = constellation == tonight ? "message.kingdomsatwar.constellation.watching"
                    : fresh ? "message.kingdomsatwar.constellation.found" : "message.kingdomsatwar.constellation.again";
            player.sendOverlayMessage(Component.translatable(key, constellation.displayName(), tonight == null ? Component.empty()
                    : tonight.displayName()).withColor(constellation.color()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
        }
        if (fresh) {
            Achievements.grant(player, "adventure/constellation");
            Achievements.grantCriterion(player, "adventure/all_constellations", constellation.id());
        }
        // ein zweites Sternbild in derselben Nacht: eine Sternstunde (selten – meist steht nur eines am Himmel)
        if (!bless && gazer.blessedBy(night) != constellation) {
            Achievements.grant(player, "adventure/star_hour");
        }
        return bless;
    }

    /** Wie lange er gerade schon hinschaut (für Tests), 0: gar nicht. */
    public static int watching(Player player, Constellation constellation) {
        Watch watch = WATCHING.get(player.getUUID());
        return watch != null && watch.constellation() == constellation ? watch.ticks() : 0;
    }
}
