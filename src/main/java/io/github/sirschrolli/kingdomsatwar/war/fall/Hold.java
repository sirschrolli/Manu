package io.github.sirschrolli.kingdomsatwar.war.fall;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.embassy.Embargoes;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Der innere Halt eines kleineren Reichs (seit 2.0, 0 bis 100): Solange es ihm gut geht, steht es fest. Missernten, zu hohe Steuern, Streit um das Erbe, verlorene Schlachten, ein toter Herrscher, leere
 * Märkte (eine Handelssperre) und böse Gerüchte zehren daran; im Frieden erholt es sich. Wer schon wankt, dem geht es oft von Tag zu Tag schlechter – und bei null zerbricht es an einem {@link Strifes
 * Thronstreit}. Geschenke helfen ihm wieder auf die Beine.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Hold {
    /** Ein neues Reich beginnt mit frischem Mut. */
    static final int FRESH = 88;
    /** Nach einem überstandenen Thronstreit. */
    static final int SAVED = 60;
    /** Darunter merkt man es, darunter wankt es. */
    private static final int FIRM = 55;
    private static final int BRITTLE = 34;
    private static final int TOP = 84;
    private static final int HEALS = 3;
    /** So viel nimmt ein Unglück, und so viele Tage bleibt es danach wenigstens ruhig. */
    private static final int BLOW = 52;
    private static final int CALM = 7;
    /** Auf so viele Tage kommt (danach) im Mittel ein Unglück in der Gegend der Spieler. */
    private static final int ODDS = 5;
    /** So viel kostet eine Handelssperre jeden Tag. */
    private static final int SEALED = 6;

    /** Woran ein Reich krankt: die ersten drei kommen von selbst, für die anderen sorgt jemand. */
    public enum Cause {
        HARVEST, TAXES, HEIRS, DEFEAT, MARKETS, RULER, RUMOURS;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Cause of(int number) {
            return values()[Math.floorMod(number, values().length)];
        }
    }

    /** Wie fest ein Reich steht. */
    public enum Mood {
        FIRM, RESTLESS, BRITTLE, TORN;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Mood of(int number) {
            return values()[Mth.clamp(number, 0, values().length - 1)];
        }
    }

    private Hold() {}

    /** Wie fest es an seinem ersten Tag steht (folgt aus der Kennung). */
    private static int born(Realm realm) {
        return 62 + (int) Math.floorMod(realm.seed() * 31L + 17L, 20L);
    }

    public static int of(ServerLevel level, Realm realm) {
        return realm.great() ? 100 : Successions.book(level).hold.getOrDefault(realm, born(realm));
    }

    public static Mood mood(ServerLevel level, Realm realm) {
        if (Strifes.torn(level, realm)) {
            return Mood.TORN;
        }
        int hold = of(level, realm);
        return hold >= FIRM ? Mood.FIRM : hold >= BRITTLE ? Mood.RESTLESS : Mood.BRITTLE;
    }

    /** Woran es krankt (nur sinnvoll, wenn es wankt). */
    public static Cause trouble(ServerLevel level, Realm realm) {
        return Cause.of(Successions.book(level).trouble.getOrDefault(realm, (int) Math.floorMod(realm.seed(), 3L)));
    }

    /** „Die Ernte ist verdorben, und die Speicher sind leer.“ */
    public static Component reason(int cause) {
        return Component.translatable("fall.kingdomsatwar.cause." + Cause.of(cause).id());
    }

    /** Etwas zehrt an ihm. Ein großes Reich ficht das nicht an, und wer schon erobert ist, hat andere Sorgen. */
    public static void shake(ServerLevel level, Realm realm, int by, Cause cause) {
        if (realm.great() || Successions.gone(realm) || RealmState.of(level.getServer().overworld()).isConquered(realm)) {
            return;
        }
        Successions.Book book = Successions.book(level);
        int before = of(level, realm);
        int after = Mth.clamp(before - by, 0, 100);
        book.hold.put(realm, after);
        if (after < FIRM) {
            book.trouble.put(realm, cause.ordinal());
        }
        Successions.save(level);
        KingdomsAtWar.LOGGER.info("[Halt] {}: {} -> {} ({})", realm.id(), before, after, cause.id());
    }

    /** Etwas gibt ihm Halt. */
    public static void mend(ServerLevel level, Realm realm, int by) {
        if (realm.great() || Successions.gone(realm)) {
            return;
        }
        Successions.Book book = Successions.book(level);
        int after = Mth.clamp(of(level, realm) + by, 0, 100);
        book.hold.put(realm, after);
        if (after >= FIRM) {
            book.trouble.remove(realm);
        }
        Successions.save(level);
    }

    /** (für Prüfungen und Befehle) */
    public static void set(ServerLevel level, Realm realm, int hold, Cause cause) {
        Successions.book(level).hold.put(realm, Mth.clamp(hold, 0, 100));
        Successions.book(level).trouble.put(realm, cause.ordinal());
        Successions.save(level);
    }

    // =====================================================================================
    // Jeden Tag
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 200 != 91 || !server.tickRateManager().runsNormally() || !ModServerConfig.REALM_RAIDS.get()) {
            return;
        }
        ServerLevel level = server.overworld();
        Successions.Book book = Successions.book(level);
        long today = PlayerRealms.day(server);
        if (book.counted < 0L || book.counted > today) {
            book.counted = today;                                                              // (eine neue Welt – oder jemand hat die Uhr zurückgestellt)
            book.calm = today + CALM;
            Successions.save(level);
        } else if (book.counted < today && !(server instanceof net.minecraft.gametest.framework.GameTestServer)) {
            book.counted = today;
            day(level, today);
        }
        Strifes.watch(level);
    }

    /** Die kleineren Reiche in der Gegend der Spieler (nur dort geschieht etwas). */
    static List<Realm> around(ServerLevel level) {
        Set<Realm> out = new LinkedHashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.level().dimension() == Level.OVERWORLD) {
                RealmMap.around(level, player.blockPosition(), 2).forEach(site -> out.add(site.realm()));
            }
        }
        return new ArrayList<>(out);
    }

    /** Ein Tag vergeht. */
    static void day(ServerLevel level, long today) {
        Successions.Book book = Successions.book(level);
        RealmState state = RealmState.of(level);
        RandomSource random = level.getRandom();
        List<Realm> here = around(level);
        here.removeIf(realm -> state.isConquered(realm) || Strifes.torn(level, realm));
        for (Realm realm : here) {
            int hold = of(level, realm);
            int seals = Embargoes.against(level.getServer(), realm);
            if (seals > 0) {
                shake(level, realm, seals * SEALED, Cause.MARKETS);
            } else if (hold < BRITTLE && random.nextInt(5) < 3) {
                // wer wankt, den reißt es leicht weiter hinab
                shake(level, realm, 6 + random.nextInt(8), trouble(level, realm));
            } else if (hold < TOP) {
                mend(level, realm, HEALS + random.nextInt(2));
            }
        }
        if (today >= book.calm && !here.isEmpty() && random.nextInt(ODDS) == 0) {
            // irgendwo verdirbt die Ernte, steigen die Steuern oder streitet man ums Erbe
            List<Realm> firm = here.stream().filter(realm -> of(level, realm) > BRITTLE).toList();
            if (!firm.isEmpty()) {
                shake(level, firm.get(random.nextInt(firm.size())), BLOW + random.nextInt(10), Cause.of(random.nextInt(3)));
                book.calm = today + CALM;
            }
        }
        Successions.save(level);
    }
}
