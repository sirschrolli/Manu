package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Klügere Monster (seit 2.0): Jeder Gegner bekommt einen Kopf ({@link Mind}). Er hört, sieht Licht, riecht Blut und folgt Spuren ({@link Senses},
 * {@link Prey}), sucht und lauert, umzingelt den Spieler, stellt sich auf Schild, Flucht und hohe Verstecke ein ({@link PressGoal}) und lernt im laufenden
 * Kampf dazu ({@link Habits}). Leben und Schaden bleiben, wie sie sind, und kein Block wird verändert. Hier hängen die Köpfe an den Monstern.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Minds {
    private static final Map<Mob, Mind> MINDS = new WeakHashMap<>();
    /** Tests: Wird gemessen, was die Köpfe an Rechenzeit kosten, steht hier, wie viele Nanosekunden es für wie viele Ticks waren. */
    public static boolean measured;
    public static long spent;
    public static long beats;

    private Minds() {}

    // =====================================================================================
    // Öffentlich (auch für Tests und Vorführungen)
    // =====================================================================================

    public static @Nullable Mind of(@Nullable Entity entity) {
        return entity instanceof Mob mob ? MINDS.get(mob) : null;
    }

    /** Was es gerade umtreibt ({@code CALM}, wenn es keinen Kopf hat). */
    public static Mind.Mood mood(Mob mob) {
        Mind mind = MINDS.get(mob);
        return mind == null ? Mind.Mood.CALM : mind.mood();
    }

    /** Wie es sich gerade auf den Spieler einstellt ({@code null}: gar nicht, es schlägt zu wie gewohnt). */
    public static PressGoal.@Nullable Step step(Mob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof PressGoal press) {
                return wrapped.isRunning() ? press.step() : null;
            }
        }
        return null;
    }

    /** Tests: Dieses Monster bekommt einen Kopf (auf dem Testserver haben sie sonst keinen), und nur dieser Spieler kümmert es. */
    public static Mind wake(Mob mob, @Nullable UUID only) {
        Mind mind = attach(mob);
        if (mind == null) {
            throw new IllegalStateException(mob + " hat keinen Kopf");
        }
        mind.only = only;
        return mind;
    }

    /** Kommt es schon eine Weile nicht an den Spieler heran, den es jagt? */
    public static boolean stuck(Mob mob) {
        Mind mind = MINDS.get(mob);
        return mind != null && mind.stuck >= Mind.STUCK;
    }

    /** Tests: Es legt sich auf jeden Fall auf die Lauer, wenn es ihn nicht findet. */
    public static void sly(Mob mob) {
        Mind mind = MINDS.get(mob);
        if (mind != null) {
            mind.sly = true;
        }
    }

    /** Für die Tests: warum es seine Spur (nicht) aufnimmt. */
    public static String nose(Mob mob, ServerPlayer player) {
        Mind mind = MINDS.get(mob);
        return mind == null ? "ohne Kopf" : mind.nose(player);
    }

    /** Heilt er sich gerade, isst oder trinkt er? Dann bedrängen ihn alle zugleich. */
    public static boolean opening(LivingEntity target) {
        return target instanceof ServerPlayer player && awake(player.level()) && Prey.of(player).opening > player.level().getGameTime();
    }

    /** Tests und Vorführungen: Es lauert hier auf diesen Spieler und sieht dorthin. */
    public static void lurk(Mob mob, ServerPlayer player, Vec3 spot, Vec3 watch) {
        wake(mob, null).lurkAt(player, spot, watch, false);
    }

    /** Läuft es am Boden und schlägt oder schießt es (hat es also im Kampf einen Kopf)? */
    public static boolean fights(Mob mob) {
        Wits wits = Wits.read(mob);
        return wits.walks() && (wits.melee() || wits.ranged());
    }

    /** Für die Fehlersuche: der Kreis um diesen Spieler. */
    public static String ring(ServerPlayer player) {
        return Prey.of(player).ring.state(player, player.level().getGameTime());
    }

    /** Was sie über die Kniffe dieses Spielers wissen. */
    public static Habits habits(Player player) {
        return Prey.of(player).habits;
    }

    // =====================================================================================
    // Köpfe
    // =====================================================================================

    /** Denken sie in dieser Welt überhaupt? (In den Tests nur, wer eigens geweckt wurde.) */
    static boolean awake(Level level) {
        return level.getServer() instanceof GameTestServer ? !MINDS.isEmpty() : ModServerConfig.CLEVER_MONSTERS.get();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob && !(level.getServer() instanceof GameTestServer)
                && ModServerConfig.CLEVER_MONSTERS.get()) {
            attach(mob);
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && !event.getLevel().isClientSide()) {
            MINDS.remove(mob);
        }
    }

    private static @Nullable Mind attach(Mob mob) {
        Mind present = MINDS.get(mob);
        if (present != null) {
            return present;
        }
        if (!Hardness.isEnemy(mob)) {
            return null;
        }
        Mind mind = new Mind(mob);
        MINDS.put(mob, mind);
        mob.goalSelector.addGoal(0, new Ticker(mind));
        if (!Wits.mighty(mob)) {
            mob.goalSelector.addGoal(0, new PressGoal(mind));
            mob.goalSelector.addGoal(4, new SeekGoal(mind));
        }
        return mind;
    }

    /** Alle Köpfe in diesem Umkreis. */
    static List<Mind> around(ServerLevel level, Vec3 at, double reach) {
        List<Mind> found = new ArrayList<>();
        double high = Math.min(reach, 24.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(reach, high, reach))) {
            Mind mind = MINDS.get(mob);
            if (mind != null) {
                found.add(mind);
            }
        }
        return found;
    }

    static boolean seeks(Mob mob) {
        Mind mind = MINDS.get(mob);
        return mind != null && mind.underway();
    }

    /** Wie viele schon hinter diesem Spieler her sind: die ihn suchen und die ihn jagen. */
    static int after(ServerPlayer player) {
        int count = Prey.of(player).seekers();
        for (Mind mind : around(player.level(), player.position(), 32.0)) {
            if (mind.hunted() == player) {
                count++;
            }
        }
        return count;
    }

    /** Wie viele in der Nähe dieses Spielers gerade auf ihn lauern. */
    static int lurkers(ServerPlayer player) {
        int count = 0;
        for (Mind mind : around(player.level(), player.position(), 56.0)) {
            if (mind.mood() == Mind.Mood.LURKING) {
                count++;
            }
        }
        return count;
    }

    // =====================================================================================
    // Der Spieler
    // =====================================================================================

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && awake(player.level())) {
            Prey.of(player).tick(player.level(), player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Prey.drop(event.getEntity());
    }


    /** Dunkelheit und hohes Gras verbergen ihn vor den Monstern, Licht und Blut verraten ihn. */
    @SubscribeEvent
    static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && awake(player.level()) && of(event.getLookingEntity()) != null && !Wits.mighty((Mob) event.getLookingEntity())) {
            float seen = Prey.of(player).visibility();
            if (seen != 1.0f) {
                event.modifyVisibility(seen);
            }
        }
    }

    // =====================================================================================
    // Der Kampf
    // =====================================================================================

    /** Wer auf der Lauer liegt, verrät sich nicht, nur weil er ihn sieht. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player) {
            Mind mind = of(event.getEntity());
            // (eine Spinne, die an der Decke lauert, wartet, bis er unter ihr steht – außer er hat sie getroffen)
            boolean waits = event.getEntity() instanceof Mob mob && Crawls.lurks(mob) && mob.getLastHurtByMob() != player;
            if (waits || mind != null && mind.holdsBack(player)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !awake(level)) {
            return;
        }
        DamageSource source = event.getSource();
        if (victim instanceof ServerPlayer player) {
            Senses.noise(level, player, player.position(), 10.0f);
            if (source.getEntity() instanceof Mob mob) {
                Lessons.hit(mob, event.getHealthDamage());
                if (source.getDirectEntity() == mob) {
                    Prey.of(player).ring.struck(mob, level.getGameTime());
                }
            }
            return;
        }
        if (source.getEntity() instanceof ServerPlayer player && of(victim) != null && !source.is(DamageTypes.THORNS)) {
            Senses.noise(level, player, victim.position(), 13.0f);
            Prey.of(player).ring.provoke((Mob) victim, level.getGameTime());
            Entity direct = source.getDirectEntity();
            if (direct instanceof AbstractArrow) {
                learn(level, player, victim, Habits.Trick.ARROWS);
            } else if (direct instanceof Projectile || direct != player || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
                learn(level, player, victim, Habits.Trick.SPELLS);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCritical(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer player && of(event.getTarget()) != null && !player.onGround()) {
            learn(player.level(), player, event.getTarget(), Habits.Trick.LEAPS);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlock(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getEntity() instanceof ServerPlayer player && of(event.getDamageSource().getEntity()) != null) {
            Entity attacker = event.getDamageSource().getEntity();
            if (event.getDamageSource().getDirectEntity() == attacker) {
                Prey.of(player).ring.struck((Mob) attacker, player.level().getGameTime());
                learn(player.level(), player, attacker, Habits.Trick.SHIELD);
            }
        }
    }

    private static void learn(ServerLevel level, ServerPlayer player, Entity witness, Habits.Trick trick) {
        if (!awake(level) || !Prey.fair(player)) {
            return;
        }
        Prey prey = Prey.of(player);
        prey.hunted = Math.max(prey.hunted, level.getGameTime() - 200L);
        if (prey.habits.saw(player, trick, level.getGameTime()) && witness instanceof Mob mob) {
            prey.signed = 0L;
            Signs.show(level, mob, prey, ModParticles.SIGN_LEARNED.get());
        }
    }

    // =====================================================================================

    /** Treibt den Kopf jeden Tick an (läuft immer mit, sperrt nichts). */
    private static final class Ticker extends Goal {
        private final Mind mind;

        Ticker(Mind mind) {
            this.mind = mind;
            this.setFlags(EnumSet.noneOf(Goal.Flag.class));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Mob mob = this.mind.mob();
            if (mob.tickCount % 40 == 0 && MINDS.get(mob) != this.mind) {
                MINDS.put(mob, this.mind);           // (seine Gegend war kurz außer Sicht und kam wieder, ohne dass es neu geladen wurde)
            }
            if (!measured) {
                this.mind.tick();
                return;
            }
            long from = System.nanoTime();
            this.mind.tick();
            spent += System.nanoTime() - from;
            beats++;
        }
    }
}
