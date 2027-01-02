package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Kleinode des Talentbaums (seit 1.0 Beta 4): Am Ende seines längsten Seitenstrangs trägt jeder der zwanzig Äste ein Kleinod – ein
 * Punkt, offen erst, wenn der Strang davor voll ist, und ab einer hohen Heldenstufe. Jedes ist eine Fähigkeit, die von selbst wirkt, im
 * passenden Augenblick und mit Licht und Klang (keine Taste – das Fähigkeitenrad bleibt bei seinen acht):
 *
 * <ul>
 *   <li><b>Schattentanz</b> (Waldläufer): Mitunter weicht der Held einem Hieb oder Geschoss ganz aus, ein Schatten bleibt zurück – und
 *       sein nächster Treffer sitzt.</li>
 *   <li><b>Hinrichtung</b> (Krieger): Ein Hieb, der einen Feind unter 15 % seiner Lebenspunkte brächte, fällt ihn (keine Bosse).</li>
 *   <li><b>Unerschütterlich</b> (Wächter): Ein riesiger Treffer prallt zur Hälfte ab; danach wirft den Helden eine Weile nichts zurück.</li>
 *   <li><b>Runenmal</b> (Runenritter): Jeder fünfte Hieb brennt eine Rune ein, die zerbirst – Schaden ringsum, Mana zurück.</li>
 *   <li><b>Sturmstoß</b> (Sturmrufer): Ein Hieb aus dem Sprint entlädt einen Windstoß.</li>
 *   <li><b>Zauberecho</b> (Mystiker): Mitunter wirkt ein Zauber aus dem Stab ein zweites Mal, ohne Mana ({@link #echo}).</li>
 *   <li><b>Sternenkranz</b> (Sterndeuter): Nachts kreisen Sterne um den Helden und fahren auf, wer ihn trifft.</li>
 *   <li><b>Glückstreffer</b> (Glücksritter): Mitunter trifft ein Hieb oder Pfeil dreifach.</li>
 *   <li><b>Unheilswolke</b> (Alchemist): Wer unter einer schädlichen Wirkung fällt, hinterlässt eine Wolke damit.</li>
 *   <li><b>Spiegelbann</b> (Verzauberer): Mitunter prallen Geschosse ab und fliegen zu ihrem Schützen zurück.</li>
 *   <li><b>Ambossschlag</b> (Schmied): Mitunter trifft ein Hieb wie ein Schmiedehammer und betäubt.</li>
 *   <li><b>Felsbrecher</b> (Bergmann): Eine Spitzhacke bricht drei mal drei.</li>
 *   <li><b>Neues Grün</b> (Holzfäller): Wo ein Baum fällt, pflanzt sich sein Setzling.</li>
 *   <li><b>Pfefferwolke</b> (Koch): Wer den satten Helden schlägt, muss niesen.</li>
 *   <li><b>Sturmritt</b> (Hirte): Im Galopp rennt der Held Feinde um, und sein Reittier fällt sanft.</li>
 *   <li><b>Goldene Ernte</b> (Bauer): Beim Ernten wächst mitunter Gold mit.</li>
 *   <li><b>Wurzelgriff</b> (Druide): Wer den Helden schlägt, wird mitunter von Wurzeln gepackt.</li>
 *   <li><b>Sog der Tiefe</b> (Angler): Wer den Helden im Wasser angreift, wird in die Tiefe gezogen.</li>
 *   <li><b>Unzertrennlich</b> (Tierbändiger): Die eigenen Tiere und Drachen überleben einen tödlichen Schlag.</li>
 *   <li><b>Jagdfieber</b> (Jäger): Jede Beute macht schneller und stärker.</li>
 * </ul>
 *
 * <p>Was ein Kleinod selbst trifft oder abbaut, löst kein anderes Kleinod und keine Krone aus ({@link #quietly}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroJewels {
    // ---------------------------------------------------------------- was die Kleinode bringen
    /** Schattentanz: die Aussicht auszuweichen, die Ruhe danach (Ticks), wie lange der Gegenschlag bereit ist und wie viel härter er trifft. */
    public static final float DODGE_CHANCE = 0.2f;
    public static final int DODGE_REST = 80;
    public static final int COUNTER_TICKS = 60;
    public static final float COUNTER_BONUS = 0.5f;
    /** Hinrichtung: unter diesem Anteil seiner Lebenspunkte fällt ein Feind. */
    public static final float EXECUTE_SHARE = 0.15f;
    /** Unerschütterlich: ab diesem Anteil der Lebenspunkte prallt ein Treffer ab, so viel davon; so lange kein Rückstoß; die Ruhe. */
    public static final float UNSHAKEN_SHARE = 0.25f;
    public static final float UNSHAKEN_BLOCK = 0.5f;
    public static final int UNSHAKEN_TICKS = 100;
    public static final int UNSHAKEN_REST = 600;
    /** Runenmal: jeder so vielte Hieb, Schaden, Halbmesser, Mana zurück, so viele Ticks bis die Rune zerbirst. */
    public static final int RUNE_EVERY = 5;
    public static final float RUNE_DAMAGE = 8.0f;
    public static final double RUNE_RADIUS = 3.0;
    public static final float RUNE_MANA = 10.0f;
    public static final int RUNE_DELAY = 12;
    /** Sturmstoß: Schaden für die anderen, Halbmesser, Langsamkeit (Ticks), Ruhe. */
    public static final float STORM_DAMAGE = 4.0f;
    public static final double STORM_RADIUS = 3.0;
    public static final int STORM_SLOW = 40;
    public static final int STORM_REST = 60;
    /** Zauberecho: die Aussicht, so viele Ticks später. */
    public static final float ECHO_CHANCE = 0.2f;
    public static final int ECHO_DELAY = 12;
    /** Sternenkranz: so viele Sterne, so lange (Ticks), bis ein neuer wächst, Schaden. */
    public static final int WREATH_STARS = 3;
    public static final int WREATH_GROW = 300;
    public static final float WREATH_DAMAGE = 8.0f;
    /** Glückstreffer: die Aussicht, wie viel härter (gegen Bosse und Drachen), die Aussicht auf eine Münze. */
    public static final float LUCKY_CHANCE = 0.08f;
    public static final float LUCKY_FACTOR = 3.0f;
    public static final float LUCKY_BOSS = 2.0f;
    public static final float LUCKY_COIN = 0.25f;
    /** Unheilswolke: Halbmesser, so lange (Ticks) schwebt sie, so lange wirkt jede Wirkung aus ihr höchstens. */
    public static final double BANE_RADIUS = 3.0;
    public static final int BANE_TICKS = 100;
    public static final int BANE_EFFECT = 100;
    /** Spiegelbann: die Aussicht. */
    public static final float MIRROR_CHANCE = 0.25f;
    /** Ambossschlag: die Aussicht, wie viel härter, wie lange (Ticks) betäubt. */
    public static final float ANVIL_CHANCE = 0.12f;
    public static final float ANVIL_FACTOR = 1.5f;
    public static final int ANVIL_STUN = 40;
    /** Felsbrecher: so viele Blöcke um die Mitte (1: drei mal drei). */
    public static final int ROCK_RADIUS = 1;
    /** Goldene Ernte: die Aussicht auf Gold, die Aussicht auf einen goldenen Apfel. */
    public static final float GOLD_CHANCE = 0.05f;
    public static final float APPLE_CHANCE = 0.005f;
    /** Pfefferwolke: Halbmesser, so lange (Ticks), Ruhe, ab so viel Nahrung ist der Held satt. */
    public static final double PEPPER_RADIUS = 4.0;
    public static final int PEPPER_TICKS = 60;
    public static final int PEPPER_REST = 300;
    public static final int PEPPER_FULL = 18;
    /** Sturmritt: ab diesem Tempo (Blöcke je Tick) galoppiert das Reittier; Schaden; so oft (Ticks) denselben Feind. */
    public static final double TRAMPLE_SPEED = 0.25;
    public static final float TRAMPLE_DAMAGE = 5.0f;
    public static final int TRAMPLE_REST = 20;
    /** Wurzelgriff: die Aussicht, so lange (Ticks), Ruhe. */
    public static final float ROOT_CHANCE = 0.3f;
    public static final int ROOT_TICKS = 40;
    public static final int ROOT_REST = 160;
    /** Sog der Tiefe: so lange (Ticks), Ruhe. */
    public static final int UNDERTOW_TICKS = 60;
    public static final int UNDERTOW_REST = 200;
    /** Unzertrennlich: so viele Lebenspunkte bleiben, so lange (Ticks) Schutz, so lange (Ticks) ruht es je Tier. */
    public static final float BOND_HEALTH = 4.0f;
    public static final int BOND_WARD = 200;
    public static final int BOND_REST = 6000;
    /** Jagdfieber: so lange (Ticks), so viel mehr Schaden je Stufe, höchstens so viele Stufen. */
    public static final int FEVER_TICKS = 160;
    public static final float FEVER_BONUS = 0.1f;
    public static final int FEVER_MAX = 3;

    /** Nur für Vorführungen: Was vom Zufall oder von der Nacht abhängt, gelingt immer. */
    public static volatile boolean devAlways;
    /** Nur für Tests: Für diese Helden gelingt, was vom Zufall oder von der Nacht abhängt, immer (ohne die anderen Tests zu stören). */
    public static final java.util.Set<UUID> ALWAYS = new java.util.HashSet<>();
    /** Für Tests: wie viele Zauberechos schon erklungen sind. */
    public static int echoes;

    // ---------------------------------------------------------------- was sich die Kleinode merken (nur auf dem Server, Spielzeit)
    private static final Map<UUID, Long> DODGE_READY = new HashMap<>();
    private static final Map<UUID, Long> COUNTER_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> UNSHAKEN_READY = new HashMap<>();
    private static final Map<UUID, Long> UNSHAKEN_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> RUNE_HITS = new HashMap<>();
    private static final Map<UUID, Long> STORM_READY = new HashMap<>();
    /** Sternenkranz je Held: {Sterne, Ticks bis der nächste wächst}. */
    private static final Map<UUID, int[]> WREATH = new HashMap<>();
    private static final Map<UUID, Long> PEPPER_READY = new HashMap<>();
    private static final Map<UUID, Long> ROOT_READY = new HashMap<>();
    private static final Map<UUID, Long> UNDERTOW_READY = new HashMap<>();
    /** Unzertrennlich und Sturmritt: je Tier und je umgerannten Feind (nicht je Held). */
    private static final Map<UUID, Long> BOND_READY = new HashMap<>();
    private static final Map<UUID, Long> TRAMPLED = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_MOUNT = new HashMap<>();
    private static final Map<UUID, Fever> FEVER = new HashMap<>();
    private static final List<Later> LATER = new ArrayList<>();
    private static final List<Cloud> CLOUDS = new ArrayList<>();
    private static final List<Pull> PULLS = new ArrayList<>();
    private static final List<Pull> STUNS = new ArrayList<>();
    /** Ambossschlag: das Ziel, das gerade getroffen wird (betäubt wird es erst, wenn der Treffer Schaden tat). */
    private static @Nullable LivingEntity anvilTarget;
    /** Solange ein Kleinod selbst trifft, abbaut oder zaubert. */
    private static boolean busy;

    private record Fever(int stacks, long until) {}

    private record Later(ServerLevel level, long at, Runnable run) {}

    private record Cloud(ServerLevel level, Vec3 at, UUID owner, List<MobEffectInstance> effects, int[] colors, int[] left) {}

    private record Pull(ServerLevel level, LivingEntity entity, long until) {}

    private HeroJewels() {}

    private static boolean has(Player player, HeroSkill jewel) {
        return HeroLevel.of(player).rank(jewel) > 0;
    }

    private static boolean always(Player player) {
        return devAlways || ALWAYS.contains(player.getUUID());
    }

    private static boolean roll(Player player, float chance) {
        return always(player) || player.getRandom().nextFloat() < chance;
    }

    private static boolean ready(Map<UUID, Long> rest, UUID id, long now) {
        Long next = rest.get(id);
        return next == null || now >= next || next - now > 100000L;
    }

    private static void later(ServerLevel level, int ticks, Runnable run) {
        LATER.add(new Later(level, level.getGameTime() + ticks, run));
    }

    /** Was ein Kleinod selbst tut, löst kein anderes Kleinod und keine Krone aus. */
    private static void quietly(Runnable run) {
        boolean crowns = HeroCrowns.busy;
        busy = true;
        HeroCrowns.busy = true;
        try {
            run.run();
        } finally {
            busy = false;
            HeroCrowns.busy = crowns;
        }
    }

    /** Ein Feind, den ein Kleinod treffen darf: nicht der Held, kein Spieler, nichts von ihm – ein Monster oder wer gerade mit ihm kämpft. */
    private static boolean foe(ServerPlayer player, LivingEntity entity) {
        return entity.isAlive() && entity != player && !(entity instanceof Player) && !(entity instanceof ArmorStand)
                && !(entity instanceof OwnableEntity pet && pet.getOwner() == player)
                && (entity instanceof Enemy || entity == player.getLastHurtMob() || entity.getLastHurtByMob() == player
                        || entity instanceof Mob mob && mob.getTarget() == player);
    }

    private static List<LivingEntity> foes(ServerPlayer player, AABB box) {
        return player.level().getEntitiesOfClass(LivingEntity.class, box, e -> foe(player, e));
    }

    // ------------------------------------------------------------------------------------------------ errungen

    /** Ein Kleinod ist errungen: ein Ring aus Licht in der Farbe des Asts, sechs Funken wie die Kanten eines Edelsteins, ein heller Klang. */
    static void won(ServerPlayer player, HeroSkill jewel) {
        ServerLevel level = player.level();
        int color = jewel.color() & 0xFFFFFF;
        Component branch = Component.translatable(jewel.branch().translationKey()).withColor(color);
        Component name = Component.translatable(jewel.translationKey()).withColor(color).withStyle(ChatFormatting.BOLD);
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.jewel.won", branch, name).withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(Component.translatable(jewel.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.3f);
        level.playSound(null, x, y, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.5f);
        level.playSound(null, x, y, z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 1.2f);
        DustParticleOptions dust = new DustParticleOptions(color, 1.4f);
        for (int i = 0; i < 36; i++) {
            double a = i * Mth.TWO_PI / 36.0;
            level.sendParticles(dust, x + Math.cos(a) * 1.6, y + 0.1, z + Math.sin(a) * 1.6, 1, 0.0, 0.0, 0.0, 0.0);
        }
        DustColorTransitionOptions spark = new DustColorTransitionOptions(color, 0xFFFFFF, 1.1f);
        for (int k = 0; k < 6; k++) {
            double a = k * Mth.TWO_PI / 6.0;
            for (int s = 0; s < 8; s++) {
                double t = s / 8.0;
                double r = 1.1 - 0.6 * t;
                level.sendParticles(spark, x + Math.cos(a + t) * r, y + 0.2 + t * 2.2, z + Math.sin(a + t) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, x, y + 1.2, z, 16, 0.3, 0.6, 0.3, 0.04);
    }

    // ------------------------------------------------------------------------------------------------ Treffer des Helden

    /**
     * Ein Treffer des Helden, bevor er zählt (aus {@link HeroSkills}): der Gegenschlag nach dem Schattentanz, das Jagdfieber, der
     * Glückstreffer und der Ambossschlag. Gibt den neuen Schaden zurück.
     */
    static float attack(ServerPlayer player, HeroLevel.Hero hero, LivingEntity target, DamageSource source, boolean melee, float amount) {
        anvilTarget = null;
        if (busy || HeroCrowns.busy) {
            return amount;
        }
        boolean projectile = source.getDirectEntity() instanceof Projectile;
        if (!melee && !projectile && !HeroSkills.spell(source)) {
            return amount;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        float bonus = 0.0f;
        Long counter = COUNTER_UNTIL.remove(id);
        if (counter != null && now <= counter && hero.rank(HeroSkill.SHADOW_DANCE) > 0) {
            bonus += COUNTER_BONUS;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(new DustParticleOptions(0x3A2A5A, 1.3f), target.getX(), target.getY(0.6), target.getZ(), 14, 0.35, 0.45, 0.35, 0.0);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.9f, 0.7f);
        }
        Fever fever = FEVER.get(id);
        if (fever != null && now <= fever.until() && hero.rank(HeroSkill.HUNTING_FEVER) > 0) {
            bonus += FEVER_BONUS * fever.stacks();
        }
        float factor = 1.0f + bonus;
        if ((melee || projectile) && hero.rank(HeroSkill.LUCKY_STRIKE) > 0 && roll(player, LUCKY_CHANCE)) {
            factor *= HeroSkills.mighty(target) ? LUCKY_BOSS : LUCKY_FACTOR;
            lucky(player, target);
        }
        if (melee && hero.rank(HeroSkill.ANVIL_BLOW) > 0 && roll(player, ANVIL_CHANCE)) {
            factor *= ANVIL_FACTOR;
            anvilTarget = target;
        }
        return amount * factor;
    }

    /** Glückstreffer: Goldfunken, ein Glöckchen – und mitunter springt eine Münze heraus. */
    private static void lucky(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        double x = target.getX();
        double y = target.getY(0.7);
        double z = target.getZ();
        level.sendParticles(ParticleTypes.WAX_ON, x, y, z, 16, 0.4, 0.5, 0.4, 0.5);
        level.sendParticles(new DustParticleOptions(0xFFD84A, 1.3f), x, y, z, 18, 0.45, 0.5, 0.45, 0.0);
        level.sendParticles(ParticleTypes.CRIT, x, y, z, 10, 0.3, 0.3, 0.3, 0.4);
        level.playSound(null, x, y, z, SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, 1.0f, 1.6f);
        level.playSound(null, x, y, z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        if (player.getRandom().nextFloat() < LUCKY_COIN) {
            ItemEntity coin = new ItemEntity(level, x, y, z, new ItemStack(io.github.sirschrolli.kingdomsatwar.economy.Coin.BRONZE.item()));
            coin.setDeltaMovement((player.getRandom().nextDouble() - 0.5) * 0.2, 0.3, (player.getRandom().nextDouble() - 0.5) * 0.2);
            coin.setDefaultPickUpDelay();
            level.addFreshEntity(coin);
        }
    }

    /** Ein Treffer des Helden hat Schaden getan (aus {@link HeroSkills}): Ambossschlag betäubt, Runenmal zählt mit, Sturmstoß. */
    static void hit(ServerPlayer player, HeroLevel.Hero hero, LivingEntity target, boolean melee) {
        LivingEntity anvil = anvilTarget;
        anvilTarget = null;
        if (busy || HeroCrowns.busy) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        if (anvil == target && target.isAlive()) {
            stun(level, target);
        }
        if (melee && hero.rank(HeroSkill.RUNE_MARK) > 0) {
            int hits = RUNE_HITS.merge(id, 1, Integer::sum);
            if (hits >= RUNE_EVERY) {
                RUNE_HITS.put(id, 0);
                rune(player, target);
            }
        }
        if (melee && hero.rank(HeroSkill.STORM_BURST) > 0 && player.isSprinting() && ready(STORM_READY, id, now)) {
            STORM_READY.put(id, now + STORM_REST);
            storm(player, target);
        }
    }

    /** Ambossschlag: Funken wie unter dem Hammer, ein Klang wie auf dem Amboss – der Feind ist zwei Sekunden lang wie betäubt. */
    private static void stun(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ANVIL_STUN, 3));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ANVIL_STUN, 1));
        double x = target.getX();
        double y = target.getY(0.6);
        double z = target.getZ();
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 6, 0.2, 0.2, 0.2, 0.0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 16, 0.3, 0.3, 0.3, 0.25);
        level.sendParticles(new DustParticleOptions(0xFF8A2A, 1.1f), x, y, z, 12, 0.3, 0.3, 0.3, 0.0);
        level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.35f);
        STUNS.add(new Pull(level, target, level.getGameTime() + ANVIL_STUN));
    }

    /** Runenmal: ein Runenkreis unter dem Ziel, der sich füllt – dann zerbirst die Rune. */
    private static void rune(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        Vec3 at = target.position();
        int color = HeroSkill.Branch.RUNEKNIGHT.color() & 0xFFFFFF;
        SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.05, 0.0), null, color, RUNE_DELAY, (float) RUNE_RADIUS).spawn();
        level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 1.0, at.z, 30, 0.6, 0.8, 0.6, 0.6);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.7f, 1.4f);
        UUID owner = player.getUUID();
        later(level, RUNE_DELAY, () -> runeBurst(level, owner, at, color));
    }

    private static void runeBurst(ServerLevel level, UUID owner, Vec3 at, int color) {
        level.sendParticles(new DustColorTransitionOptions(color, 0xFFFFFF, 1.5f), at.x, at.y + 0.6, at.z, 40, RUNE_RADIUS * 0.5, 0.5,
                RUNE_RADIUS * 0.5, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.4, at.z, 20, 0.3, 0.2, 0.3, 0.12);
        level.sendParticles(ParticleTypes.GLOW, at.x, at.y + 0.8, at.z, 12, 0.8, 0.5, 0.8, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.7f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.6f, 0.6f);
        if (!(level.getPlayerByUUID(owner) instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        quietly(() -> {
            for (LivingEntity hit : foes(player, new AABB(at, at).inflate(RUNE_RADIUS, 2.0, RUNE_RADIUS))) {
                hit.hurtServer(level, player.damageSources().indirectMagic(player, player), RUNE_DAMAGE);
            }
        });
        Mana.set(player, Math.min(Mana.maxFor(player), Mana.get(player) + RUNE_MANA));
    }

    /** Sturmstoß: ein Windstoß vom Ziel aus – es und alle Feinde bis drei Blöcke darum fliegen zurück und werden langsam. */
    private static void storm(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        Vec3 at = target.position();
        Vec3 dir = at.subtract(player.position()).multiply(1.0, 0.0, 1.0);
        Vec3 ahead = dir.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, player.getYRot()) : dir.normalize();
        // ein Ring aus Wind läuft vom Ziel über den Boden, Wolken stieben nach außen, kleine Wirbel drehen sich darum
        SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, new Vec3(at.x, at.y + 0.05, at.z), null, 0xBFE6FF, 10, 0.6f).param(0.32f)
                .spawn();
        for (int k = 0; k < 14; k++) {
            double a = k * Mth.TWO_PI / 14.0;
            level.sendParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * 0.5, target.getY(0.25), at.z + Math.sin(a) * 0.5, 0, Math.cos(a), 0.06,
                    Math.sin(a), 0.32);
        }
        for (int k = 0; k < 5; k++) {
            double a = k * Mth.TWO_PI / 5.0 + 0.3;
            level.sendParticles(ParticleTypes.SMALL_GUST, at.x + Math.cos(a) * 0.9, target.getY(0.45), at.z + Math.sin(a) * 0.9, 1, 0.0, 0.0, 0.0,
                    0.0);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 1.0f, 1.1f);
        List<LivingEntity> blown = new ArrayList<>(foes(player, target.getBoundingBox().inflate(STORM_RADIUS)));
        if (!blown.contains(target) && target.isAlive()) {
            blown.add(target);
        }
        quietly(() -> {
            for (LivingEntity e : blown) {
                if (e != target) {
                    e.hurtServer(level, player.damageSources().indirectMagic(player, player), STORM_DAMAGE);
                }
                Vec3 away = e.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 1.0e-4 ? ahead : away.normalize();
                e.push(away.x * 1.1, 0.35, away.z * 1.1);
                e.needsSync = true;
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STORM_SLOW, 1), player);
            }
        });
    }

    /** Hinrichtung (vor dem Schaden, nach Rüstung): Ein Hieb, der einen Feind unter 15 % brächte, fällt ihn. Unerschütterlich. */
    @SubscribeEvent
    static void onDamagePre(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        float damage = event.getNewDamage();
        if (damage <= 0.0f || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (!busy && source.getEntity() instanceof ServerPlayer player && player != target && HeroSkills.melee(source) && !(target instanceof Player)
                && !HeroSkills.mighty(target) && has(player, HeroSkill.EXECUTION)) {
            float left = target.getHealth() + target.getAbsorptionAmount() - damage;
            if (left > 0.0f && left <= target.getMaxHealth() * EXECUTE_SHARE) {
                event.setNewDamage(target.getHealth() + target.getAbsorptionAmount() + 1.0f);
                execute(level, target);
            }
        }
        if (target instanceof ServerPlayer player && damage > player.getMaxHealth() * UNSHAKEN_SHARE && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && has(player, HeroSkill.UNSHAKEN)) {
            long now = level.getGameTime();
            UUID id = player.getUUID();
            if (ready(UNSHAKEN_READY, id, now)) {
                UNSHAKEN_READY.put(id, now + UNSHAKEN_REST);
                UNSHAKEN_UNTIL.put(id, now + UNSHAKEN_TICKS);
                event.setNewDamage(damage * (1.0f - UNSHAKEN_BLOCK));
                unshaken(player);
            }
        }
    }

    /** Hinrichtung: ein roter Schnitt quer über den Feind, ein dumpfer Schlag. */
    private static void execute(ServerLevel level, LivingEntity target) {
        double x = target.getX();
        double y = target.getY(0.6);
        double z = target.getZ();
        DustParticleOptions blood = new DustParticleOptions(0xB01020, 1.4f);
        float yaw = target.getYRot() * Mth.DEG_TO_RAD + Mth.HALF_PI;
        for (int i = -6; i <= 6; i++) {
            double t = i / 6.0;
            level.sendParticles(blood, x + Math.cos(yaw) * t * 0.9, y + t * 0.6, z + Math.sin(yaw) * t * 0.9, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.CRIT, x, y, z, 16, 0.3, 0.4, 0.3, 0.4);
        level.playSound(null, x, y, z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 0.6f, 1.3f);
        level.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 0.6f);
    }

    /** Unerschütterlich: Funken stieben, ein heller Klang wie auf Stahl, ein Ring am Boden. */
    private static void unshaken(ServerPlayer player) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.0, z, 24, 0.4, 0.6, 0.4, 0.3);
        level.sendParticles(ParticleTypes.CRIT, x, y + 1.0, z, 12, 0.4, 0.5, 0.4, 0.3);
        SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, new Vec3(x, y + 0.05, z), null, 0xC8D4E0, 10, 0.6f).param(0.25f).spawn();
        level.playSound(null, x, y, z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 0.8f);
        level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.7f);
    }

    /** Unerschütterlich: eine Weile wirft den Helden nichts zurück. */
    @SubscribeEvent
    static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Long until = UNSHAKEN_UNTIL.get(player.getUUID());
            if (until != null && player.level().getGameTime() <= until) {
                event.setCanceled(true);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Treffer gegen den Helden

    /**
     * Bevor ein Hieb oder Geschoss den Helden erreicht (aus {@link HeroSkills}): Schattentanz (er weicht aus – dann gibt es {@code true}
     * zurück, der Treffer ist abgesagt), Sternenkranz, Pfefferwolke, Wurzelgriff und Sog der Tiefe.
     */
    static boolean defend(LivingIncomingDamageEvent event, ServerPlayer player, DamageSource source) {
        if (busy || !(source.getEntity() instanceof LivingEntity attacker) || attacker == player) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        boolean close = direct == attacker;
        boolean shot = direct instanceof Projectile;
        if (!close && !shot) {
            return false;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        if (hero.rank(HeroSkill.SHADOW_DANCE) > 0 && ready(DODGE_READY, id, now) && roll(player, DODGE_CHANCE)) {
            DODGE_READY.put(id, now + DODGE_REST);
            COUNTER_UNTIL.put(id, now + COUNTER_TICKS);
            dodge(player, direct != null ? direct : attacker);
            event.setCanceled(true);
            return true;
        }
        boolean hostile = attacker.isAlive() && !(attacker instanceof Player) && !(attacker instanceof OwnableEntity pet && pet.getOwner() == player);
        if (!hostile) {
            return false;
        }
        int[] wreath = WREATH.get(id);
        if (hero.rank(HeroSkill.STAR_WREATH) > 0 && wreath != null && wreath[0] > 0) {
            wreath[0]--;
            later(level, 3, () -> strike(player, attacker));
        }
        if (close && hero.rank(HeroSkill.PEPPER_CLOUD) > 0 && player.getFoodData().getFoodLevel() >= PEPPER_FULL && ready(PEPPER_READY, id, now)) {
            PEPPER_READY.put(id, now + PEPPER_REST);
            pepper(player);
        }
        if (close && hero.rank(HeroSkill.ROOT_GRASP) > 0 && ready(ROOT_READY, id, now) && roll(player, ROOT_CHANCE)) {
            ROOT_READY.put(id, now + ROOT_REST);
            root(player, attacker);
        }
        if (hero.rank(HeroSkill.UNDERTOW) > 0 && attacker.isInWater() && ready(UNDERTOW_READY, id, now)) {
            UNDERTOW_READY.put(id, now + UNDERTOW_REST);
            undertow(player, attacker);
        }
        return false;
    }

    /** Schattentanz: Der Held gleitet zur Seite, wo er stand, bleibt ein Schatten aus Rauch und Tinte zurück. */
    private static void dodge(ServerPlayer player, Entity from) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        Vec3 towards = from.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        Vec3 side = towards.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-towards.z, 0.0, towards.x).normalize();
        if (player.getRandom().nextBoolean()) {
            side = side.scale(-1.0);
        }
        player.push(side.x * 0.55, 0.12, side.z * 0.55);
        player.needsSync = true;
        // der Schatten: eine dunkle Gestalt aus Rauch und Tinte, so groß wie der Held, an der Stelle, wo er eben stand
        DustParticleOptions shade = new DustParticleOptions(0x2A1F44, 1.8f);
        for (int i = 0; i < 9; i++) {
            double h = 0.1 + i * 0.21;
            double r = i >= 6 ? 0.14 : 0.2;   // oben der Kopf, schmaler
            level.sendParticles(shade, x, y + h, z, 4, r, 0.05, r, 0.0);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 1.0, z, 8, 0.25, 0.5, 0.25, 0.01);
        level.sendParticles(ParticleTypes.SQUID_INK, x, y + 1.0, z, 8, 0.25, 0.55, 0.25, 0.02);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 1.0, z, 12, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, x, y, z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.6f, 1.6f);
        level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.25f, 1.8f);
    }

    /** Sternenkranz: Ein Stern fährt vom Helden auf den Angreifer nieder – ein Strahl aus Licht, Funken, und er leuchtet. */
    private static void strike(ServerPlayer player, LivingEntity attacker) {
        if (!attacker.isAlive() || !player.isAlive() || attacker.level() != player.level()) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 from = player.position().add(0.0, 2.0, 0.0);
        Vec3 to = attacker.position().add(0.0, attacker.getBbHeight() * 0.6, 0.0);
        SpellFxEntity.create(level, SpellFxEntity.Kind.BEAM, from, null, 0xFFF0B0, 8, 0.2f).end(to).spawn();
        level.sendParticles(ParticleTypes.FIREWORK, to.x, to.y, to.z, 24, 0.2, 0.2, 0.2, 0.12);
        level.sendParticles(new DustParticleOptions(0xFFF0B0, 1.3f), to.x, to.y, to.z, 14, 0.3, 0.3, 0.3, 0.0);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.9f, 1.3f);
        quietly(() -> attacker.hurtServer(level, player.damageSources().indirectMagic(player, player), WREATH_DAMAGE));
        attacker.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false), player);
    }

    /** Pfefferwolke: Eine Wolke aus Pfeffer stiebt um den Helden – alle Feinde ringsum müssen niesen. */
    private static void pepper(ServerPlayer player) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        level.sendParticles(new DustParticleOptions(0xB5651D, 1.6f), x, y + 1.0, z, 40, 1.6, 0.6, 1.6, 0.0);
        level.sendParticles(new DustParticleOptions(0xD9442B, 1.2f), x, y + 1.0, z, 24, 1.4, 0.5, 1.4, 0.0);
        level.sendParticles(ParticleTypes.POOF, x, y + 1.0, z, 10, 0.8, 0.4, 0.8, 0.02);
        level.playSound(null, x, y, z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
        for (LivingEntity e : foes(player, player.getBoundingBox().inflate(PEPPER_RADIUS))) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, PEPPER_TICKS, 0), player);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PEPPER_TICKS, 1), player);
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PEPPER_TICKS, 0), player);
            level.sendParticles(ParticleTypes.SNEEZE, e.getX(), e.getEyeY(), e.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
            level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PANDA_SNEEZE, SoundSource.HOSTILE, 0.8f,
                    0.85f + player.getRandom().nextFloat() * 0.5f);
        }
    }

    /** Wurzelgriff: Ranken peitschen aus dem Boden und halten den Angreifer fest. */
    private static void root(ServerPlayer player, LivingEntity attacker) {
        ServerLevel level = player.level();
        attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ROOT_TICKS, 6), player);
        attacker.setDeltaMovement(0.0, Math.min(0.0, attacker.getDeltaMovement().y), 0.0);
        attacker.needsSync = true;
        // drei Ranken rings um seine Füße
        double turn = player.getRandom().nextDouble() * Mth.TWO_PI;
        double reach = attacker.getBbWidth() * 0.5 + 0.2;
        for (int k = 0; k < 3; k++) {
            double a = turn + k * Mth.TWO_PI / 3.0;
            Vec3 at = attacker.position().add(Math.cos(a) * reach, 0.0, Math.sin(a) * reach);
            SpellFxEntity.create(level, SpellFxEntity.Kind.VINE, at, DragonType.NATURE, ROOT_TICKS, 0.8f).param(0.35f + 0.15f * k).spawn();
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), attacker.getX(),
                attacker.getY() + 0.2, attacker.getZ(), 20, 0.4, 0.1, 0.4, 0.05);
        level.sendParticles(ParticleTypes.COMPOSTER, attacker.getX(), attacker.getY() + 0.5, attacker.getZ(), 8, 0.3, 0.4, 0.3, 0.0);
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.0f, 0.6f);
    }

    /** Sog der Tiefe: Eine Blase aus Strömung packt den Angreifer und zieht ihn drei Sekunden lang hinab. */
    private static void undertow(ServerPlayer player, LivingEntity attacker) {
        ServerLevel level = player.level();
        PULLS.add(new Pull(level, attacker, level.getGameTime() + UNDERTOW_TICKS));
        SpellFxEntity.create(level, SpellFxEntity.Kind.BUBBLE, attacker.position(), DragonType.WATER, UNDERTOW_TICKS, attacker.getBbWidth() + 1.2f)
                .anchor(attacker).spawn();
        level.sendParticles(ParticleTypes.BUBBLE, attacker.getX(), attacker.getY(0.5), attacker.getZ(), 24, 0.5, 0.6, 0.5, 0.05);
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.PLAYERS,
                1.0f, 0.8f);
    }

    // ------------------------------------------------------------------------------------------------ Spiegelbann

    /** Spiegelbann: Ein Geschoss, das den Helden träfe, prallt mitunter ab und fliegt zu seinem Schützen zurück. */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide() || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player) || projectile instanceof ShulkerBullet || projectile.getOwner() == player
                || busy || !has(player, HeroSkill.SPELL_MIRROR) || !roll(player, MIRROR_CHANCE)) {
            return;
        }
        mirror(projectile, player);
        event.setCanceled(true);
    }

    /** Spiegelbann (für Tests öffentlich): das Geschoss prallt am Helden ab und fliegt zu seinem Schützen zurück – oder dorthin, woher es kam. */
    public static void mirror(Projectile projectile, ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 motion = projectile.getDeltaMovement();
        double speed = Math.max(0.6, motion.length());
        Entity shooter = projectile.getOwner();
        Vec3 dir;
        if (shooter != null && shooter.isAlive() && shooter.level() == level && shooter.distanceToSqr(player) < 64.0 * 64.0) {
            dir = shooter.getEyePosition().subtract(projectile.position());
            dir = dir.add(0.0, dir.horizontalDistance() * 0.06, 0.0);   // Pfeile sinken unterwegs ein wenig
        } else {
            dir = motion.scale(-1.0);
        }
        dir = dir.lengthSqr() < 1.0e-6 ? new Vec3(0.0, 1.0, 0.0) : dir.normalize();
        projectile.setPos(projectile.position().add(dir.scale(0.8)));
        projectile.setDeltaMovement(dir.scale(speed));
        io.github.sirschrolli.kingdomsatwar.item.ThrownGear.turnedBy(projectile, player);
        projectile.needsSync = true;
        double x = projectile.getX();
        double y = projectile.getY();
        double z = projectile.getZ();
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, x, y, z, 12, 0.2, 0.2, 0.2, 0.3);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 6, 0.1, 0.1, 0.1, 0.06);
        level.sendParticles(new DustParticleOptions(HeroSkill.Branch.ENCHANTER.color() & 0xFFFFFF, 1.2f), x, y, z, 10, 0.25, 0.25, 0.25, 0.0);
        level.playSound(null, x, y, z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.4f);
        level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0f, 1.6f);
    }

    // ------------------------------------------------------------------------------------------------ Zauberecho

    /**
     * Zauberecho (aus dem Aetherit-Stab, nach einem gelungenen Zauber): Mitunter hallt er nach – einen Atemzug später wirkt er noch
     * einmal, ohne Mana und ohne Abklingzeit.
     */
    public static void echo(ServerLevel level, Player caster, Spell spell, int spellLevel, float power) {
        if (busy || !(caster instanceof ServerPlayer player) || !has(player, HeroSkill.SPELL_ECHO) || !roll(player, ECHO_CHANCE)) {
            return;
        }
        UUID id = player.getUUID();
        later(level, ECHO_DELAY, () -> {
            ServerPlayer now = level.getServer().getPlayerList().getPlayer(id);
            if (now == null || !now.isAlive() || now.level() != level || !spell.canCast(level, now, spellLevel)) {
                return;
            }
            boolean cast;
            busy = true;
            try {
                cast = spell.cast(level, now, spellLevel, power);
            } finally {
                busy = false;
            }
            if (!cast) {
                return;
            }
            echoes++;
            SpellFxEntity.create(level, SpellFxEntity.Kind.ECHO, now.position().add(0.0, 0.05, 0.0), null, HeroSkill.Branch.MYSTIC.color() & 0xFFFFFF,
                    20, 0.4f).param(0.18f).spawn();
            level.sendParticles(ParticleTypes.SOUL, now.getX(), now.getY(1.0), now.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
            level.playSound(null, now.getX(), now.getY(), now.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9f, 0.7f);
        });
    }

    // ------------------------------------------------------------------------------------------------ Tod

    /** Unzertrennlich (vor allen anderen): Ein eigenes Tier oder ein Drache, der fallen würde, bleibt mit zwei Herzen stehen. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeathFirst(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead instanceof OwnableEntity pet) || !(pet.getOwner() instanceof ServerPlayer owner) || !(dead.level() instanceof ServerLevel level)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !has(owner, HeroSkill.INSEPARABLE)) {
            return;
        }
        long now = level.getGameTime();
        if (!ready(BOND_READY, dead.getUUID(), now)) {
            return;
        }
        BOND_READY.put(dead.getUUID(), now + BOND_REST);
        event.setCanceled(true);
        dead.setHealth(Math.min(dead.getMaxHealth(), BOND_HEALTH));
        dead.clearFire();
        for (MobEffectInstance effect : List.copyOf(dead.getActiveEffects())) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                dead.removeEffect(effect.getEffect());
            }
        }
        dead.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BOND_WARD, 2));
        dead.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        level.sendParticles(ParticleTypes.HEART, dead.getX(), dead.getY(0.9), dead.getZ(), 10, 0.4, 0.4, 0.4, 0.1);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, dead.getX(), dead.getY(0.6), dead.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        level.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.5f, 1.4f);
        owner.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.jewel.bond", dead.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Wen der Held erlegt: Unheilswolke und Jagdfieber. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || dead == player || !player.isAlive()
                || !(dead.level() instanceof ServerLevel level) || dead instanceof Player) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        if (hero.rank(HeroSkill.BANE_CLOUD) > 0) {
            List<MobEffectInstance> bane = new ArrayList<>();
            for (MobEffectInstance effect : dead.getActiveEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && !effect.getEffect().value().isInstantaneous()) {
                    bane.add(new MobEffectInstance(effect.getEffect(), Math.min(BANE_EFFECT, Math.max(40, effect.getDuration())), effect.getAmplifier()));
                }
            }
            if (!bane.isEmpty()) {
                cloud(level, player, dead.position(), bane);
            }
        }
        if (hero.rank(HeroSkill.HUNTING_FEVER) > 0 && (dead instanceof Enemy || dead instanceof Animal && !(dead instanceof OwnableEntity pet
                && pet.getOwner() != null))) {
            fever(player);
        }
    }

    /** Unheilswolke: Über dem Gefallenen platzt eine Wolke in den Farben seiner Wirkungen. */
    private static void cloud(ServerLevel level, ServerPlayer player, Vec3 at, List<MobEffectInstance> effects) {
        int[] colors = new int[effects.size()];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = effects.get(i).getEffect().value().getColor();
        }
        CLOUDS.add(new Cloud(level, at, player.getUUID(), effects, colors, new int[] {BANE_TICKS}));
        for (int i = 0; i < 24; i++) {
            double a = i * Mth.TWO_PI / 24.0;
            level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, ARGB.color(255, colors[i % colors.length])),
                    at.x + Math.cos(a) * BANE_RADIUS, at.y + 0.3, at.z + Math.sin(a) * BANE_RADIUS, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.9f, 0.8f);
    }

    /** Jagdfieber: schneller und stärker, bis dreifach – das Herz schlägt hörbar, ein roter Wirbel. */
    private static void fever(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        Fever old = FEVER.get(id);
        int stacks = old != null && now <= old.until() ? Math.min(FEVER_MAX, old.stacks() + 1) : 1;
        FEVER.put(id, new Fever(stacks, now + FEVER_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, FEVER_TICKS, stacks - 1, false, false, true));
        DustColorTransitionOptions heat = new DustColorTransitionOptions(0xFF3A1A, 0xFFB030, 1.2f);
        for (int i = 0; i < 8 * stacks; i++) {
            double a = i * Mth.TWO_PI / 8.0;
            double t = i / (8.0 * stacks);
            level.sendParticles(heat, player.getX() + Math.cos(a) * 0.9, player.getY() + 0.2 + t * 1.6, player.getZ() + Math.sin(a) * 0.9, 1, 0.0,
                    0.0, 0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(0.5), player.getZ(), 4, 0.3, 0.4, 0.3, 0.01);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.7f,
                1.3f + 0.15f * stacks);
    }

    /** Für Tests: die Stufen des Jagdfiebers (0: keins). */
    public static int feverStacks(Player player) {
        Fever fever = FEVER.get(player.getUUID());
        return fever == null || player.level().getGameTime() > fever.until() ? 0 : fever.stacks();
    }

    // ------------------------------------------------------------------------------------------------ Abbauen und Ernten

    /**
     * Neues Grün – vor dem Baumfäller (der den ganzen Baum fällt): Ob ein gewachsener Baum fällt, lässt sich nur sehen, solange er
     * noch steht.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBreakEarly(BreakBlockEvent event) {
        if (busy || HeroCrowns.busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isSpectator()
                || !(event.getLevel() instanceof ServerLevel level) || !event.getState().is(BlockTags.LOGS)) {
            return;
        }
        if (has(player, HeroSkill.REGROWTH)) {
            regrow(level, event.getPos(), event.getState());
        }
    }

    /** Felsbrecher und Goldene Ernte. */
    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (busy || HeroCrowns.busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isSpectator()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        BlockState state = event.getState();
        BlockPos pos = event.getPos();
        ItemStack tool = player.getMainHandItem();
        if (hero.rank(HeroSkill.GOLDEN_HARVEST) > 0 && (HeroCraft.ripe(state) || state.is(Blocks.MELON))) {
            golden(level, player, pos, state);
        }
        if (hero.rank(HeroSkill.ROCK_BREAKER) > 0 && !player.isCrouching() && tool.is(ItemTags.PICKAXES) && state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && player.hasCorrectToolForDrops(state) && !(state.is(Tags.Blocks.ORES) && hero.rank(HeroSkill.ORE_VEIN) > 0)) {
            rocks(level, player, pos, state, tool);
        }
    }

    /** Felsbrecher: die acht Blöcke um den abgebauten – quer zum Blick (nach oben oder unten geschaut: waagrecht). */
    private static void rocks(ServerLevel level, ServerPlayer player, BlockPos origin, BlockState state, ItemStack tool) {
        float hardness = state.getDestroySpeed(level, origin);
        Direction.Axis axis = Math.abs(player.getXRot()) > 50.0f ? Direction.Axis.Y : player.getDirection().getAxis();
        List<BlockPos> more = new ArrayList<>();
        for (int a = -ROCK_RADIUS; a <= ROCK_RADIUS; a++) {
            for (int b = -ROCK_RADIUS; b <= ROCK_RADIUS; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                BlockPos pos = switch (axis) {
                    case Y -> origin.offset(a, 0, b);
                    case X -> origin.offset(0, a, b);
                    case Z -> origin.offset(a, b, 0);
                };
                BlockState other = level.getBlockState(pos);
                float hard = other.getDestroySpeed(level, pos);
                if (other.isAir() || hard < 0.0f || hard > hardness + 1.5f || other.hasBlockEntity() || !other.is(BlockTags.MINEABLE_WITH_PICKAXE)
                        || !player.hasCorrectToolForDrops(other)) {
                    continue;
                }
                more.add(pos);
            }
        }
        if (more.isEmpty()) {
            return;
        }
        Item item = tool.getItem();
        quietly(() -> {
            for (BlockPos pos : more) {
                if (player.getMainHandItem().isEmpty() || player.getMainHandItem().getItem() != item) {
                    break;   // die Spitzhacke ist zerbrochen
                }
                player.gameMode.destroyBlock(pos);
            }
        });
    }

    /** Neues Grün: Fällt ein gewachsener Baum, keimt an seinem Fuß gleich sein Setzling (sobald der Fuß frei ist). */
    private static void regrow(ServerLevel level, BlockPos pos, BlockState state) {
        Block sapling = sapling(state.getBlock());
        if (sapling == null) {
            return;
        }
        BlockPos base = pos;
        while (level.getBlockState(base.below()).is(BlockTags.LOGS) && pos.getY() - base.getY() < 32) {
            base = base.below();
        }
        // (in 26.3 gehört Gras nicht mehr zu #dirt – alles, worauf Pflanzen wachsen, steht in #supports_vegetation)
        if (!level.getBlockState(base.below()).is(BlockTags.SUPPORTS_VEGETATION)
                || !HeroCrowns.natural(level, pos, HeroCrowns.connected(level, pos, s -> s.is(BlockTags.LOGS), HeroCrowns.TIMBER_MAX, true))) {
            return;
        }
        BlockPos at = base.immutable();
        later(level, 3, () -> {
            BlockState young = sapling.defaultBlockState();
            if (!level.getBlockState(at).isAir() || !young.canSurvive(level, at)) {
                return;
            }
            level.setBlockAndUpdate(at, young);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 12, 0.35, 0.3, 0.35, 0.0);
            level.sendParticles(ParticleTypes.COMPOSTER, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.0);
            level.playSound(null, at, SoundEvents.AZALEA_PLACE, SoundSource.BLOCKS, 1.0f, 1.1f);
            level.playSound(null, at, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        });
    }

    /** Der Setzling zu einem Stamm – aus seinem Namen (oak_log: oak_sapling, auch für die Bäume der Mod); die Mangrove keimt als Keimling. */
    public static @Nullable Block sapling(Block log) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(log);
        String path = id.getPath();
        if (path.startsWith("stripped_") || !path.endsWith("_log")) {
            return null;
        }
        String name = path.substring(0, path.length() - "_log".length());
        Identifier target = Identifier.fromNamespaceAndPath(id.getNamespace(), name.equals("mangrove") ? "mangrove_propagule" : name + "_sapling");
        return BuiltInRegistries.BLOCK.getOptional(target).orElse(null);
    }

    /** Goldene Ernte: Karotten werden golden, Melonen glitzern, anderes lässt Goldklumpen fallen – und ganz selten ein goldener Apfel. */
    private static void golden(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        boolean gold = roll(player, GOLD_CHANCE);
        boolean apple = always(player) || player.getRandom().nextFloat() < APPLE_CHANCE;
        if (!gold && !apple) {
            return;
        }
        if (gold) {
            ItemStack drop = state.is(Blocks.CARROTS) ? new ItemStack(Items.GOLDEN_CARROT)
                    : state.is(Blocks.MELON) ? new ItemStack(Items.GLISTERING_MELON_SLICE, 1 + player.getRandom().nextInt(2))
                    : new ItemStack(Items.GOLD_NUGGET, 2 + player.getRandom().nextInt(3));
            Block.popResource(level, pos, drop);
        }
        if (apple) {
            Block.popResource(level, pos, new ItemStack(Items.GOLDEN_APPLE));
            player.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.jewel.apple").withStyle(ChatFormatting.GOLD));
        }
        level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.5);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.03);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.5f);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    // ------------------------------------------------------------------------------------------------ Sturmritt

    /** Sturmritt (für Tests öffentlich): Galoppiert das Reittier, rennt es Feinde vor sich um. Gibt zurück, wie viele es trifft. */
    public static int trample(ServerPlayer player, LivingEntity mount, Vec3 motion) {
        double speed = motion.horizontalDistance();
        if (speed < TRAMPLE_SPEED || speed > 3.0) {
            return 0;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Vec3 dir = motion.multiply(1.0, 0.0, 1.0).normalize();
        AABB box = mount.getBoundingBox().inflate(0.4).move(dir.scale(0.6));
        int hits = 0;
        for (LivingEntity e : foes(player, box)) {
            if (e == mount || mount.hasPassenger(e) || !ready(TRAMPLED, e.getUUID(), now)) {
                continue;
            }
            TRAMPLED.put(e.getUUID(), now + TRAMPLE_REST);
            hits++;
            quietly(() -> e.hurtServer(level, player.damageSources().playerAttack(player), TRAMPLE_DAMAGE));
            e.push(dir.x * 1.2, 0.4, dir.z * 1.2);
            e.needsSync = true;
            BlockState ground = level.getBlockState(e.blockPosition().below());
            if (!ground.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), e.getX(), e.getY() + 0.1, e.getZ(), 14, 0.4, 0.1, 0.4, 0.1);
            }
            level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.6), e.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
            level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0f, 0.8f);
        }
        return hits;
    }

    /** Sturmritt: Das Reittier eines Helden mit dem Kleinod fällt sanft. */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        LivingEntity mount = event.getEntity();
        if (mount.level().isClientSide()) {
            return;
        }
        for (Entity rider : mount.getPassengers()) {
            if (rider instanceof ServerPlayer player && has(player, HeroSkill.TRAMPLE)) {
                event.setDamageMultiplier(0.0f);
                return;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ jeden Tick

    /** Sternenkranz, Sturmritt – und was eine Weile nachglüht (Unerschütterlich, Jagdfieber). */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        if (hero.rank(HeroSkill.STAR_WREATH) > 0) {
            wreath(player, now);
        } else {
            WREATH.remove(id);
        }
        if (hero.rank(HeroSkill.TRAMPLE) > 0 && player.getVehicle() instanceof LivingEntity mount && mount.isAlive()) {
            Vec3 at = mount.position();
            Vec3 last = LAST_MOUNT.put(id, at);
            if (last != null) {
                trample(player, mount, at.subtract(last));
            }
        } else {
            LAST_MOUNT.remove(id);
        }
        if (player.tickCount % 5 == 0) {
            Long until = UNSHAKEN_UNTIL.get(id);
            if (until != null && now <= until) {
                for (int k = 0; k < 4; k++) {
                    double a = now * 0.2 + k * Mth.HALF_PI;
                    level.sendParticles(new DustParticleOptions(0xB8C4D0, 1.0f), player.getX() + Math.cos(a) * 0.7, player.getY() + 0.08,
                            player.getZ() + Math.sin(a) * 0.7, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        if (player.tickCount % 6 == 0 && feverStacks(player) > 0) {
            level.sendParticles(new DustParticleOptions(0xFF4A2A, 0.9f), player.getX(), player.getY(0.4), player.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
        }
    }

    /**
     * Sternenkranz: nachts bis zu drei Sterne, die um den Helden kreisen (bei Einbruch der Nacht sind alle da, jeder verbrauchte wächst
     * nach einer Weile nach). Die anderen sehen sie um die Brust, er selbst etwas tiefer und weiter draußen (vor den Augen flögen sie
     * sonst vorbei).
     */
    private static void wreath(ServerPlayer player, long now) {
        UUID id = player.getUUID();
        if (!always(player) && !HeroSkills.night(player)) {
            WREATH.remove(id);
            return;
        }
        int[] wreath = WREATH.computeIfAbsent(id, k -> new int[] {WREATH_STARS, WREATH_GROW});
        ServerLevel level = player.level();
        if (wreath[0] < WREATH_STARS && --wreath[1] <= 0) {
            wreath[0]++;
            wreath[1] = WREATH_GROW;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
        if (wreath[0] <= 0 || player.tickCount % 2 != 0) {
            return;
        }
        DustParticleOptions star = new DustParticleOptions(0xFFF0B0, 1.0f);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(player) > 48.0 * 48.0) {
                continue;
            }
            boolean self = viewer == player && !HeroCrowns.devSelf;
            double r = self ? 1.3 : 1.0;
            double h = self ? 0.4 : 1.2;
            for (int k = 0; k < wreath[0]; k++) {
                double a = now * 0.15 + k * Mth.TWO_PI / WREATH_STARS;
                double px = player.getX() + Math.cos(a) * r;
                double py = player.getY() + h + 0.12 * Math.sin(now * 0.2 + k * 2.0);
                double pz = player.getZ() + Math.sin(a) * r;
                level.sendParticles(viewer, star, false, false, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
                if (now % 4 == k) {
                    level.sendParticles(viewer, ParticleTypes.END_ROD, false, false, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    /** Für Tests: so viele Sterne kreisen gerade um den Helden. */
    public static int stars(Player player) {
        int[] wreath = WREATH.get(player.getUUID());
        return wreath == null ? 0 : wreath[0];
    }

    /** Was später geschieht (Rune, Stern, Echo, Setzling), die Wolken, der Sog und die Sterne vor den Augen der Betäubten. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!event.getServer().tickRateManager().runsNormally()) {
            return;   // die Zeit steht still (/tick freeze): auch Runen, Wolken und Sog warten
        }
        if (!LATER.isEmpty()) {
            for (Later later : List.copyOf(LATER)) {
                if (later.level().getGameTime() >= later.at()) {
                    LATER.remove(later);
                    later.run().run();
                }
            }
        }
        if (!CLOUDS.isEmpty()) {
            CLOUDS.removeIf(HeroJewels::drift);
        }
        if (!PULLS.isEmpty()) {
            PULLS.removeIf(HeroJewels::pull);
        }
        if (!STUNS.isEmpty()) {
            STUNS.removeIf(HeroJewels::dazed);
        }
        if (event.getServer().getTickCount() % 1200 == 0) {
            long now = event.getServer().overworld().getGameTime();
            TRAMPLED.values().removeIf(next -> next < now);
            BOND_READY.values().removeIf(next -> next < now);
        }
    }

    /** Eine Wolke schwebt: alle zwei Ticks Funken in ihren Farben, alle zehn trifft sie die Feinde darin. Gibt zurück, ob sie vergangen ist. */
    private static boolean drift(Cloud cloud) {
        int left = --cloud.left()[0];
        ServerLevel level = cloud.level();
        Vec3 at = cloud.at();
        if (left % 2 == 0) {
            for (int i = 0; i < 10; i++) {
                double a = level.getRandom().nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(level.getRandom().nextDouble()) * BANE_RADIUS;
                int color = cloud.colors()[i % cloud.colors().length];
                level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, ARGB.color(220, color)), at.x + Math.cos(a) * r,
                        at.y + 0.2 + level.getRandom().nextDouble() * 0.8, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (left % 10 == 0 && level.getPlayerByUUID(cloud.owner()) instanceof ServerPlayer owner && owner.level() == level) {
            for (LivingEntity e : foes(owner, new AABB(at, at).inflate(BANE_RADIUS, 1.5, BANE_RADIUS))) {
                for (MobEffectInstance effect : cloud.effects()) {
                    e.addEffect(new MobEffectInstance(effect), owner);
                }
            }
        }
        return left <= 0;
    }

    /** Für Tests: Zieht der Sog der Tiefe gerade an diesem Wesen? */
    public static boolean pulling(LivingEntity entity) {
        for (Pull pull : PULLS) {
            if (pull.entity() == entity) {
                return true;
            }
        }
        return false;
    }

    /** Der Sog zieht hinab, solange er wirkt und der Gepackte im Wasser ist. Gibt zurück, ob er vorbei ist. */
    private static boolean pull(Pull pull) {
        LivingEntity e = pull.entity();
        ServerLevel level = pull.level();
        if (!e.isAlive() || e.level() != level || !e.isInWater() || level.getGameTime() > pull.until()) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, e.getX(), e.getY(0.5), e.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
            return true;
        }
        Vec3 motion = e.getDeltaMovement();
        e.setDeltaMovement(motion.x * 0.3, -0.25, motion.z * 0.3);
        e.needsSync = true;
        if (level.getGameTime() % 2 == 0) {
            for (int k = 0; k < 4; k++) {
                double a = level.getGameTime() * 0.5 + k * Mth.HALF_PI;
                level.sendParticles(ParticleTypes.CURRENT_DOWN, e.getX() + Math.cos(a) * 0.8, e.getY() + e.getBbHeight(), e.getZ() + Math.sin(a) * 0.8, 1,
                        0.0, 0.0, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.BUBBLE, e.getX(), e.getY(0.5), e.getZ(), 3, 0.4, 0.4, 0.4, 0.02);
        }
        return false;
    }

    /** Wie betäubt: kleine goldene Sterne kreisen über dem Kopf. Gibt zurück, ob es vorbei ist. */
    private static boolean dazed(Pull stun) {
        LivingEntity e = stun.entity();
        ServerLevel level = stun.level();
        long now = level.getGameTime();
        if (!e.isAlive() || e.level() != level || now > stun.until()) {
            return true;
        }
        if (now % 3 == 0) {
            for (int k = 0; k < 3; k++) {
                double a = now * 0.35 + k * Mth.TWO_PI / 3.0;
                level.sendParticles(new DustParticleOptions(0xFFE066, 0.7f), e.getX() + Math.cos(a) * 0.45, e.getY() + e.getBbHeight() + 0.25,
                        e.getZ() + Math.sin(a) * 0.45, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ aufräumen

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        for (Map<UUID, ?> map : List.<Map<UUID, ?>>of(DODGE_READY, COUNTER_UNTIL, UNSHAKEN_READY, UNSHAKEN_UNTIL, RUNE_HITS, STORM_READY, WREATH,
                PEPPER_READY, ROOT_READY, UNDERTOW_READY, LAST_MOUNT, FEVER)) {
            map.remove(id);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        for (Map<UUID, ?> map : List.<Map<UUID, ?>>of(DODGE_READY, COUNTER_UNTIL, UNSHAKEN_READY, UNSHAKEN_UNTIL, RUNE_HITS, STORM_READY, WREATH,
                PEPPER_READY, ROOT_READY, UNDERTOW_READY, BOND_READY, TRAMPLED, LAST_MOUNT, FEVER)) {
            map.clear();
        }
        LATER.clear();
        CLOUDS.clear();
        PULLS.clear();
        STUNS.clear();
        ALWAYS.clear();
        anvilTarget = null;
        busy = false;
    }
}
