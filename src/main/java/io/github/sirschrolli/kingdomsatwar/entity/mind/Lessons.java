package io.github.sirschrolli.kingdomsatwar.entity.mind;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/**
 * Auch Bosse lernen im laufenden Kampf (seit 2.0): Womit sie treffen, das versuchen sie öfter; was immer wieder ins Leere geht, seltener. Ganz lassen sie
 * nichts sein, und nach dem Kampf fangen sie von vorn an. Dazu setzen sie nach, wenn ihr Gegner isst oder trinkt.
 */
public final class Lessons {
    private static final float MORE = 1.3f;
    private static final float LESS = 0.8f;
    private static final float MOST = 2.0f;
    private static final float LEAST = 0.45f;
    /** So lange (Ticks) nach dem letzten Angriff haben sie es vergessen. */
    private static final long FORGET = 1200L;
    /** So oft höchstens (Ticks) nutzen sie, dass er isst oder trinkt. */
    private static final long POUNCE_REST = 160L;

    /** Tests: Sonst lernt auf dem Testserver keiner (die anderen Tests rechnen mit den gewohnten Zufällen). */
    public static boolean inTests;

    private static final Map<Mob, Lessons> ALL = new WeakHashMap<>();
    /** Angriffe, die schon einmal jemanden getroffen haben (nur bei denen heißt „nicht getroffen“ auch „danebengegangen“; ein Ruf nach Dienern trifft nie). */
    private static final Set<String> STRIKES = new HashSet<>();

    private final Map<Object, Float> liking = new HashMap<>();
    private @Nullable Object running;
    private long since;
    private long pounced = -10000L;
    private boolean landed;

    private Lessons() {}

    static void clear() {
        ALL.clear();
    }

    private static boolean learns(Mob boss) {
        return boss.level().getServer() instanceof GameTestServer ? inTests : Minds.awake(boss.level());
    }

    private static String name(Mob boss, Object attack) {
        return boss.getClass().getName() + "/" + attack;
    }

    /** Wie gern er diesen Angriff gerade wählt (1: wie immer). Für Bosse, die ihre Angriffe mit Gewichten wählen. */
    public static float liking(Mob boss, Object attack) {
        Lessons lessons = learns(boss) ? ALL.get(boss) : null;
        return lessons == null ? 1.0f : lessons.liking.getOrDefault(attack, 1.0f);
    }

    /** Er beginnt diesen Angriff: Der vorige ist damit ausgewertet. */
    public static void begin(Mob boss, Object attack) {
        if (!learns(boss)) {
            return;
        }
        Lessons lessons = ALL.computeIfAbsent(boss, b -> new Lessons());
        long now = boss.level().getGameTime();
        if (now - lessons.since > FORGET) {
            lessons.liking.clear();
        } else if (lessons.running != null && (lessons.landed || STRIKES.contains(name(boss, lessons.running)))) {
            float was = lessons.liking.getOrDefault(lessons.running, 1.0f);
            lessons.liking.put(lessons.running, lessons.landed ? Math.min(MOST, was * MORE) : Math.max(LEAST, was * LESS));
        }
        lessons.running = attack;
        lessons.landed = false;
        lessons.since = now;
    }

    /** Er hat einen Spieler getroffen. */
    public static void hit(Mob boss, float damage) {
        Lessons lessons = ALL.get(boss);
        if (lessons != null && lessons.running != null && damage > 0.0f) {
            lessons.landed = true;
            STRIKES.add(name(boss, lessons.running));
        }
    }

    /**
     * Wählt einen der möglichen Angriffe und beginnt ihn: wie gewohnt zufällig (wer mehrmals in der Liste steht, ist öfter an der Reihe), aber mit dem, was
     * er in diesem Kampf gelernt hat.
     */
    public static <T> T pick(Mob boss, List<T> options) {
        if (!learns(boss)) {
            return options.get(boss.getRandom().nextInt(options.size()));
        }
        float total = 0.0f;
        for (T option : options) {
            total += liking(boss, option);
        }
        float roll = boss.getRandom().nextFloat() * total;
        T chosen = options.getLast();
        for (T option : options) {
            roll -= liking(boss, option);
            if (roll < 0.0f) {
                chosen = option;
                break;
            }
        }
        begin(boss, chosen);
        return chosen;
    }

    /** Isst oder trinkt sein Gegner gerade in Reichweite? Dann wartet er nicht länger (höchstens alle acht Sekunden einmal). */
    public static boolean pounces(Mob boss, @Nullable LivingEntity target) {
        if (!(target instanceof ServerPlayer player) || !learns(boss) || !Mind.heals(player) || boss.distanceToSqr(player) > 24.0 * 24.0) {
            return false;
        }
        Lessons lessons = ALL.computeIfAbsent(boss, b -> new Lessons());
        long now = boss.level().getGameTime();
        if (now - lessons.pounced < POUNCE_REST) {
            return false;
        }
        lessons.pounced = now;
        return true;
    }
}
