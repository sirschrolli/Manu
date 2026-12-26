package io.github.sirschrolli.kingdomsatwar.world.sandstorm;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Sandstürme (seit 3.3.8): In der Wüste und auf den Tafelbergen regnet es nie – wenn es anderswo regnet, weht dort der Sand. Die
 * Sicht reicht dann nur ein paar Blöcke weit (der gelbe Nebel, die treibenden Körner und Schwaden zeichnet der Client, siehe
 * {@code SandstormClient}), und die Wesen verirren sich: Sie spüren nur noch ein Viertel so weit wie sonst, verlieren die Spur von
 * allem, was weiter als {@value #LOSE_SIGHT} Blöcke weg ist, und Tiere wie Monster irren mit dem Wind umher (zahme Tiere, Reittiere
 * und Leute nicht). Legt sich der Sturm, sind die Dünen gewandert ({@link DuneShift}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Sandstorm {
    /** Kennung der Minderung der Spürweite im Sturm. */
    public static final Identifier BLIND = KingdomsAtWar.id("sandstorm");
    /** So viel der Spürweite fehlt im Sturm. */
    public static final double BLINDNESS = -0.75;
    /** Wie weit ein Wesen im Sturm noch sieht, bevor es die Spur verliert. */
    public static final double LOSE_SIGHT = 8.0;
    /** Wer so viel Leben hat (Wächter, Endgegner, Golems), verirrt sich nicht. */
    static final float BOSS_HEALTH = 80.0f;
    /** Wie weit um jeden Spieler sich die Wesen verirren (waagerecht). */
    static final double REACH = 48.0;
    /** So lange nach einem Sturm werden die Wesen noch nachgesehen (dann haben alle ihre Spürweite zurück). */
    private static final long AFTERMATH = 2400L;

    private static final Map<ServerLevel, Boolean> RAINING = new WeakHashMap<>();
    private static final Map<ServerLevel, Long> LAST_STORM = new WeakHashMap<>();

    private Sandstorm() {}

    /** Stürmt es gerade (es regnet in der Oberwelt)? */
    public static boolean raging(Level level) {
        return level.dimension() == Level.OVERWORLD && level.isRaining();
    }

    /** Tobt an dieser Stelle ein Sandsturm? Es regnet, die Stelle liegt im Freien (nicht tief unter Dach oder Fels), in Wüste oder Tafelbergen. */
    public static boolean at(Level level, BlockPos pos) {
        return raging(level) && pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - 3
                && level.getBiome(pos).is(ModTags.Biomes.HAS_SANDSTORMS);
    }

    /**
     * Wohin der Wind bläst (Bogenmaß; 0 = nach Osten, π/2 = nach Süden): an jedem Tag aus einer anderen Richtung, über den Tag sanft
     * dorthin gedreht. Server und Client rechnen ihn gleich aus der Uhr der Welt.
     */
    public static double wind(long time) {
        double t = time / 24000.0;
        long day = (long) Math.floor(t);
        double f = t - day;
        f = f * f * (3.0 - 2.0 * f);
        double a = dayAngle(day);
        double d = Math.IEEEremainder(dayAngle(day + 1) - a, Math.PI * 2.0);
        return a + d * f;
    }

    private static double dayAngle(long day) {
        long h = (day + 0x5A1DL) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 11) / (double) (1L << 53) * Math.PI * 2.0;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        boolean raining = level.getWeatherData().isRaining();
        Boolean was = RAINING.put(level, raining);
        if (Boolean.TRUE.equals(was) && !raining) {
            // der Sturm legt sich: Die Dünen sind gewandert (noch im Dunst, der sich erst langsam lichtet)
            DuneShift.afterStorm(level);
        }
        long time = level.getGameTime();
        if (level.isRaining()) {
            LAST_STORM.put(level, time);
        }
        if (time % 20L == 7L && time - LAST_STORM.getOrDefault(level, Long.MIN_VALUE / 2) <= AFTERMATH) {
            lost(level);
        }
    }

    /** Einmal je Sekunde: die Wesen um die Spieler – im Sturm verirrt, draußen wieder bei Sinnen. */
    static void lost(ServerLevel level) {
        Set<Mob> seen = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(REACH, 24.0, REACH))) {
                if (seen.add(mob)) {
                    lose(level, mob, at(level, mob.blockPosition()));
                }
            }
        }
    }

    /**
     * Ein Wesen im Sturm ({@code storm}) oder wieder draußen: Im Sturm spürt es nur ein Viertel so weit, verliert ein Ziel, das weiter
     * als {@value #LOSE_SIGHT} Blöcke weg ist, und irrt (wenn es ein Tier oder Monster ist, kein zahmes und keines an der Leine) mit
     * dem Wind umher; draußen hat es seine Spürweite zurück. Endgegner kümmert der Sand nicht.
     */
    public static void lose(ServerLevel level, Mob mob, boolean storm) {
        // Endgegner und Wächter (auch die der Mod: Drachen, Magier, alles mit viel Leben) kümmert der Sand nicht
        boolean boss = mob.typeHolder().is(Tags.EntityTypes.BOSSES) || mob instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.PartyBoss
                || mob.getMaxHealth() >= BOSS_HEALTH;
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            boolean blind = range.hasModifier(BLIND);
            if (storm && !boss && !blind) {
                range.addTransientModifier(new AttributeModifier(BLIND, BLINDNESS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if ((!storm || boss) && blind) {
                range.removeModifier(BLIND);
            }
        }
        if (!storm || boss) {
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target != null && mob.distanceToSqr(target) > LOSE_SIGHT * LOSE_SIGHT) {
            mob.setTarget(null);
            target = null;
        }
        if (mob.isNoAi()) {
            return;
        }
        boolean wanders = mob instanceof Enemy || mob instanceof Animal;
        boolean kept = mob.isLeashed() || mob.isPassenger() || mob.isVehicle() || mob instanceof TamableAnimal pet && pet.isTame()
                || mob instanceof AbstractHorse horse && horse.isTamed();
        if (target == null && wanders && !kept && mob instanceof PathfinderMob walker && level.getRandom().nextInt(3) == 0) {
            double angle = wind(level.getGameTime()) + (level.getRandom().nextDouble() - 0.5) * 2.2;
            double distance = 4.0 + level.getRandom().nextDouble() * 6.0;
            BlockPos to = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(mob.getX() + Math.cos(angle) * distance,
                    mob.getY(), mob.getZ() + Math.sin(angle) * distance));
            walker.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
        }
    }
}
