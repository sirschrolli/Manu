package io.github.sirschrolli.kingdomsatwar.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.Gestures;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.DivineFx;
import io.github.sirschrolli.kingdomsatwar.item.ThrownGear;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.item.creator.HeavenSpearItem;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.rules.WeaponPower;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Die Künste der beiden Waffen Schrollis in der Hand eines Spielers (seit 2.0): Wirbel, Ansturm und Wurf des Himmelsspeers, Lichtsichel und Weltenklinge. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class CreatorArts {
    /** Ein laufender Ansturm: wo er beim letzten Mal war und wen er schon traf. */
    private static final class Dash {
        private final ItemStack weapon;
        private final Set<UUID> hit = new HashSet<>();
        private Vec3 last;
        private int ticks;

        private Dash(ItemStack weapon, Vec3 from) {
            this.weapon = weapon;
            this.last = from;
        }
    }

    /** Eine erhobene Weltenklinge. */
    private record Cut(ItemStack weapon, long since) {}

    private static final Map<UUID, Dash> DASHES = new HashMap<>();
    private static final Map<UUID, Cut> CUTS = new HashMap<>();
    /** Je Spieler: wann er zuletzt voll traf und der wievielte Hieb in Folge es war. */
    private static final Map<UUID, long[]> COMBO = new HashMap<>();

    private CreatorArts() {}

    // ------------------------------------------------------------------ Gemeinsames

    /** Trifft mit der Kraft der Waffe (ihre Verzauberungen verstärken es). */
    public static boolean hit(ServerLevel level, LivingEntity user, ItemStack weapon, LivingEntity victim, float damage) {
        DamageSource source = level.damageSources().indirectMagic(user, user);
        return victim.hurtServer(level, source, WeaponPower.ability(level, weapon, victim, source, damage));
    }

    public static List<LivingEntity> foes(ServerLevel level, LivingEntity user, AABB box) {
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> ArmoryCombat.isEnemy(user, e));
    }

    /** Stößt ein Wesen von {@code from} fort (wer fest steht, wankt weniger). */
    public static void push(Vec3 from, LivingEntity who, double away, double up) {
        Vec3 dir = who.position().subtract(from).multiply(1.0, 0.0, 1.0);
        dir = dir.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : dir.normalize();
        double k = 1.0 - Mth.clamp(who.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
        who.push(dir.x * away * k, up * k, dir.z * away * k);
        who.needsSync = true;
    }

    /** Der Boden unter (oder dicht über) einer Stelle; gibt es keinen, die Stelle selbst. */
    public static Vec3 floor(Level level, Vec3 at) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0.0, 2.2, 0.0), at.add(0.0, -7.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? at : hit.getLocation();
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, DivineFx.soft(pitch));
    }

    // ------------------------------------------------------------------ Himmelsspeer

    /** Ein Tick des Wirbels ({@code turned}: seit wie vielen Ticks er kreist). Gibt zurück, wie viele Geschosse abprallten. */
    public static int whirl(ServerLevel level, LivingEntity user, ItemStack stack, int turned) {
        Vec3 at = user.position();
        if (turned % 6 == 1) {
            sound(level, at, ModSounds.STAFF_WHIRL.get(), 0.9f, turned % 12 == 1 ? 0.8f : 0.86f);
        }
        double a = turned * Math.PI * 2.0 / 6.0;
        for (int i = 0; i < 2; i++) {
            double b = a + i * Math.PI;
            level.sendParticles(ModParticles.DIVINE_SPARK.get(), at.x + Math.cos(b) * 2.8, at.y + 2.15, at.z + Math.sin(b) * 2.8, 1, 0.05, 0.05, 0.05, 0.0);
        }
        if (turned % HeavenSpearItem.BEAT == 4) {
            // (der Ring beginnt erst ein Stück vor ihm: Aus der eigenen Sicht stünde man sonst mitten im Licht)
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, floor(level, at).add(0.0, 0.1, 0.0), DivineFx.GOLD, 9, 2.5f).param(0.26f).spawn();
            for (LivingEntity e : foes(level, user, user.getBoundingBox().inflate(HeavenSpearItem.WHIRL_RADIUS, 1.6, HeavenSpearItem.WHIRL_RADIUS))) {
                if (DivineFx.flat(e.position(), at) <= HeavenSpearItem.WHIRL_RADIUS + e.getBbWidth() * 0.5 && hit(level, user, stack, e, HeavenSpearItem.WHIRL_DAMAGE)) {
                    push(at, e, 0.55, 0.18);
                }
            }
        }
        // Geschosse von allen Seiten
        int turnedAway = 0;
        Vec3 middle = at.add(0.0, user.getBbHeight() * 0.5, 0.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, user.getBoundingBox().inflate(3.6), Entity::isAlive)) {
            Vec3 motion = shot.getDeltaMovement();
            if (shot.getOwner() == user || motion.lengthSqr() < 0.02 || motion.dot(middle.subtract(shot.position())) <= 0.0) {
                continue;
            }
            Entity owner = ThrownGear.isWeapon(shot) ? shot.getOwner() : user;
            shot.deflect(ProjectileDeflection.REVERSE, user, EntityReference.of(owner), true, Math.max(0.9, motion.length()));
            Vec3 p = shot.position();
            DivineFx.sparks(level, p, 8, 0.15, 0.12);
            level.playSound(null, p.x, p.y, p.z, ModSounds.STAFF_DEFLECT.get(), SoundSource.PLAYERS, 1.0f, 1.1f);
            turnedAway++;
        }
        return turnedAway;
    }

    /** Der Ansturm: Auf beiden Seiten gerufen – der eigene Spieler fliegt sofort los, der Server trifft, was im Weg steht. */
    public static void dash(Player player, ItemStack stack) {
        Vec3 look = player.getLookAngle();
        Vec3 way = new Vec3(look.x, Mth.clamp(look.y, -0.5, 0.5), look.z).normalize();
        player.setDeltaMovement(way.scale(HeavenSpearItem.DASH_SPEED).add(0.0, player.onGround() ? 0.14 : 0.04, 0.0));
        Gestures.show(player, Gestures.DASH);
        if (player.level() instanceof ServerLevel level) {
            DASHES.put(player.getUUID(), new Dash(stack, player.position()));
            Vec3 at = player.position().add(0.0, 1.0, 0.0);
            sound(level, at, ModSounds.SCHROLLI_DASH.get(), 1.0f, 1.1f);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.3, 0.5, 0.3, 0.12);
            level.sendParticles(ModParticles.DIVINE_FEATHER.get(), at.x, at.y, at.z, 8, 0.5, 0.5, 0.5, 0.08);
        }
    }

    /** Ein Tick des Ansturms ({@code false}: vorbei). */
    static boolean tickDash(ServerLevel level, LivingEntity user, Dash dash) {
        Vec3 now = user.position();
        Vec3 from = dash.last.add(0.0, 0.9, 0.0);
        Vec3 to = now.add(0.0, 0.9, 0.0);
        if (from.distanceToSqr(to) < 25.0) {
            Vec3 way = to.subtract(from);
            for (LivingEntity e : foes(level, user, new AABB(from, to).inflate(2.4, 1.4, 2.4))) {
                Vec3 middle = e.position().add(0.0, Math.min(e.getBbHeight() * 0.5, 1.2), 0.0);
                if (DivineFx.distanceToSegment(middle, from, to) < 1.7 + e.getBbWidth() * 0.5 && dash.hit.add(e.getUUID())
                        && hit(level, user, dash.weapon, e, HeavenSpearItem.DASH_DAMAGE)) {
                    push(from.subtract(way), e, 1.0, 0.35);
                    DivineFx.sparks(level, middle, 16, 0.4, 0.25);
                    sound(level, middle, ModSounds.SCHROLLI_SLASH.get(), 0.9f, 1.1f);
                }
            }
            DivineFx.line(level, ModParticles.DIVINE_SPARK.get(), from, to, 0.35);
            DivineFx.line(level, ParticleTypes.END_ROD, from, to, 0.8);
        }
        dash.last = now;
        user.resetFallDistance();
        return ++dash.ticks < HeavenSpearItem.DASH_TICKS;
    }

    /** Der Wurf: Er fliegt, wohin man schaut, zerbirst am ersten Feind oder an der Wand in Licht und kehrt zurück. */
    public static void hurl(Player player, ItemStack stack) {
        Gestures.show(player, Gestures.HURL);
        stack.set(ModDataComponents.HURLED_UNTIL.get(), player.level().getGameTime() + HeavenSpearItem.AWAY);
        player.getCooldowns().addCooldown(stack, 12);
        if (player.level() instanceof ServerLevel level) {
            Vec3 dir = player.getLookAngle();
            Vec3 at = player.getEyePosition().add(dir.scale(0.8)).add(0.0, -0.1, 0.0);
            CreatorShotEntity.spear(level, player, at, dir, stack);
            sound(level, at, ModSounds.SCHROLLI_SPEAR.get(), 1.0f, 0.95f);
        }
    }

    // ------------------------------------------------------------------ Lichtklinge

    /** Zählt einen vollen Hieb mit der Lichtklinge; wahr beim dritten in Folge. */
    public static boolean third(Player player) {
        long now = player.level().getGameTime();
        long[] combo = COMBO.computeIfAbsent(player.getUUID(), id -> new long[] {now, 0});
        combo[1] = now - combo[0] <= LightBladeItem.COMBO_WINDOW ? combo[1] + 1 : 1;
        combo[0] = now;
        if (combo[1] < 3) {
            return false;
        }
        combo[1] = 0;
        return true;
    }

    /** Eine Lichtsichel in Blickrichtung ({@code drawn}: mit eigener Bewegung, sonst wirft der Hieb selbst sie). */
    public static void sickle(Player player, ItemStack stack, boolean drawn) {
        if (drawn) {
            Gestures.show(player, Gestures.SICKLE);
        }
        if (player.level() instanceof ServerLevel level) {
            Vec3 dir = player.getLookAngle();
            Vec3 at = player.getEyePosition().add(dir.scale(0.9)).add(0.0, -0.45, 0.0);
            CreatorShotEntity.sickle(level, player, at, dir, stack, drawn ? -8.0f : 24.0f);
            sound(level, at, ModSounds.SCHROLLI_SWING.get(), 0.9f, 1.15f);
        }
    }

    /** Hebt die Weltenklinge: Sie wächst, bis sie fällt (siehe {@link #tickCut}). */
    public static void raiseWorldBlade(Player player, ItemStack stack) {
        Gestures.show(player, Gestures.WORLD_BLADE);
        long now = player.level().getGameTime();
        stack.set(ModDataComponents.SWELLS_SINCE.get(), now);
        if (player.level() instanceof ServerLevel level) {
            CUTS.put(player.getUUID(), new Cut(stack, now));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LightBladeItem.WORLD_FALLS + 2, 2, false, false, false));
            sound(level, player.position(), ModSounds.SCHROLLI_BLADE.get(), 1.0f, 0.8f);
        }
    }

    /** Ein Tick der erhobenen Klinge ({@code false}: vorbei). */
    static boolean tickCut(ServerLevel level, Player player, Cut cut) {
        long t = level.getGameTime() - cut.since;
        ItemStack held = player.getMainHandItem();
        if (!held.is(CreatorBlocks.LIGHT_BLADE.get()) || !player.isAlive() || t < 0 || t >= LightBladeItem.WORLD_ENDS) {
            cut.weapon.remove(ModDataComponents.SWELLS_SINCE.get());
            held.remove(ModDataComponents.SWELLS_SINCE.get());
            return false;
        }
        if (t < LightBladeItem.WORLD_FALLS && t % 2 == 0) {
            DivineFx.gather(level, player.position().add(0.0, 3.0 + t * 0.35, 0.0), 2.4, 4);
        }
        if (t == LightBladeItem.WORLD_FALLS) {
            worldCut(level, player, held);
        } else if (t == LightBladeItem.WORLD_FALLS + 7) {
            erupt(level, player, held);
        }
        return true;
    }

    /** Die Klinge fällt: alles in ihrer Bahn wird getroffen und fortgeschleudert, der Boden reißt auf. */
    public static int worldCut(ServerLevel level, LivingEntity user, ItemStack weapon) {
        Vec3 a = user.position();
        Vec3 way = Vec3.directionFromRotation(0.0f, user.getYRot());
        Vec3 b = a.add(way.scale(LightBladeItem.WORLD_LENGTH));
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        int struck = 0;
        for (LivingEntity e : foes(level, user, new AABB(a, b).inflate(LightBladeItem.WORLD_WIDTH, 5.0, LightBladeItem.WORLD_WIDTH))) {
            Vec3 rel = new Vec3(e.getX(), a.y, e.getZ());
            if (DivineFx.distanceToSegment(rel, a, b) <= LightBladeItem.WORLD_WIDTH * 0.5 + e.getBbWidth() * 0.5 && hit(level, user, weapon, e, LightBladeItem.WORLD_DAMAGE)) {
                double left = Math.signum(e.position().subtract(a).dot(side));
                e.push(side.x * (left == 0.0 ? 1.0 : left) * 0.7, 0.5, side.z * (left == 0.0 ? 1.0 : left) * 0.7);
                e.needsSync = true;
                struck++;
            }
        }
        DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, floor(level, a.add(way.scale(1.4))).add(0.0, 0.05, 0.0), DivineFx.HOLY, 50, 1.3f).param(7.0f)
                .end(floor(level, b)).spawn();
        for (double d = 3.0; d <= LightBladeItem.WORLD_LENGTH; d += 3.5) {
            DivineFx.sparks(level, floor(level, a.add(way.scale(d))).add(0.0, 0.4, 0.0), 12, 0.6, 0.25);
        }
        Vec3 tip = floor(level, a.add(way.scale(8.0))).add(0.0, 1.0, 0.0);
        DivineFx.flash(level, tip, DivineFx.WHITE);
        sound(level, tip, ModSounds.SCHROLLI_SLASH.get(), 1.4f, 0.8f);
        sound(level, tip, ModSounds.SCHROLLI_IMPACT.get(), 1.4f, 0.8f);
        return struck;
    }

    /** Ein Augenblick später bricht Licht aus dem Riss. */
    public static void erupt(ServerLevel level, LivingEntity user, ItemStack weapon) {
        Vec3 a = user.position();
        Vec3 way = Vec3.directionFromRotation(0.0f, user.getYRot());
        Set<UUID> hit = new HashSet<>();
        for (double d = 2.6; d <= LightBladeItem.WORLD_LENGTH; d += 2.2) {
            Vec3 p = floor(level, a.add(way.scale(d)));
            DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, p, DivineFx.HOLY, 14, 0.9f).param(5.5f).spawn();
            for (LivingEntity e : foes(level, user, new AABB(p, p).inflate(1.5, 4.0, 1.5))) {
                if (hit.add(e.getUUID())) {
                    hit(level, user, weapon, e, LightBladeItem.WORLD_DAMAGE * 0.3f);
                }
            }
        }
        sound(level, a.add(way.scale(6.0)), ModSounds.SCHROLLI_PILLAR.get(), 1.0f, 1.1f);
    }

    // ------------------------------------------------------------------ Ablauf

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /** Was gerade an diesem Spieler läuft (für Prüfungen auch von Hand gerufen). */
    public static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        Dash dash = DASHES.get(player.getUUID());
        if (dash != null && (!player.isAlive() || !tickDash(level, player, dash))) {
            DASHES.remove(player.getUUID());
        }
        Cut cut = CUTS.get(player.getUUID());
        if (cut != null && !tickCut(level, player, cut)) {
            CUTS.remove(player.getUUID());
        }
    }

    /** Durch den Wirbel kommt nur ein Teil eines Hiebs. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() != null && HeavenSpearItem.whirling(event.getEntity())) {
            event.setAmount(event.getAmount() * HeavenSpearItem.GUARD);
        }
    }
}
