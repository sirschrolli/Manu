package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.arena.StormTridentEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import io.github.sirschrolli.kingdomsatwar.entity.monster.WerewolfEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.fae.Mondhain;
import io.github.sirschrolli.kingdomsatwar.fae.Mondsteinbruch;
import io.github.sirschrolli.kingdomsatwar.fae.MystikStage;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellProjectile;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/** Kunststücke: auf besondere Weise gesiegt, tief gefallen, weit gereist – was keine Statistik zählt (seit 1.0 Beta 17). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Feats {
    public static final double LONG_SHOT = 40.0;
    public static final double SNIPER_SHOT = 80.0;
    public static final double GREAT_FALL = 60.0;
    /** So tief unter dem Meeresspiegel (Blöcke): fast bis auf den Grund der Tiefsee. */
    public static final int DEEP_DIVE = 25;
    public static final float BIG_HIT = 50.0f;
    public static final float HUGE_HIT = 150.0f;
    /** So viele Ticks nach einem Sturz muss man noch leben. */
    private static final int LANDED = 20;
    /** Unter diesem Namen merkt sich ein Boss, wer gegen ihn kämpft – so gilt es auch nach dem Neuladen noch. */
    private static final String DUELS = "kaw_duels";

    /** Was ein Spieler in den letzten Augenblicken getan hat. */
    private static final class Moves {
        /** Wann (Spielzeit) die letzten zehn Ungeheuer fielen. */
        final long[] kills = new long[10];
        int next;
        int fellAt = -1;

        Moves() {
            Arrays.fill(this.kills, Long.MIN_VALUE / 2);
        }
    }

    private static final Map<UUID, Moves> MOVES = new HashMap<>();

    private Feats() {}

    private static Moves moves(ServerPlayer player) {
        return MOVES.computeIfAbsent(player.getUUID(), id -> new Moves());
    }

    static void forget(UUID player) {
        MOVES.remove(player);
    }

    private static boolean monster(LivingEntity entity) {
        return entity instanceof Enemy || entity.getType().getCategory() == MobCategory.MONSTER || boss(entity);
    }

    private static boolean boss(Entity entity) {
        return BossParty.isBoss(entity) || entity.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES);
    }

    // =====================================================================================
    // Siege
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !monster(victim)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity blow = source.getEntity();
        if (blow instanceof ServerPlayer player) {
            strike(level, player, victim, source);
        } else if (blow instanceof SoldierEntity soldier && soldier.getOwner() instanceof ServerPlayer lord) {
            Collector.give(lord, "hunt/soldier");
        } else if (blow instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner) {
            Collector.give(owner, "hunt/companion");
        } else if (source.is(DamageTypeTags.IS_FALL) && victim.getKillCredit() instanceof ServerPlayer player) {
            Collector.give(player, "hunt/fall");
        }
        // Verbrennt, ertrinkt oder stürzt es nach seinem Hieb, schreibt Minecraft den Sieg nicht der Art zu (nur „Monster getötet“) – hier
        // zählt er. Bei Bossen sorgt BossParty#honour dafür.
        if (!BossParty.isBoss(victim) && victim.getKillCredit() instanceof ServerPlayer slayer && slayer != blow) {
            slayer.awardStat(Stats.ENTITY_KILLED.get(victim.getType()));
        }
        List<UUID> party = BossParty.isBoss(victim) ? BossParty.members(victim) : List.of();
        if (party.size() >= 2) {
            for (UUID id : party) {
                ServerPlayer member = level.getServer().getPlayerList().getPlayer(id);
                if (member != null && member.level() == level && member.distanceToSqr(victim) <= BossParty.REWARD_RANGE * BossParty.REWARD_RANGE) {
                    Collector.give(member, "settlement/group_boss");
                }
            }
        }
    }

    /** Der Spieler selbst hat das Ungeheuer erlegt – aber wie? */
    private static void strike(ServerLevel level, ServerPlayer player, LivingEntity victim, DamageSource source) {
        Entity direct = source.getDirectEntity();
        boolean weapon = direct instanceof ThrownWeaponEntity || direct instanceof StormTridentEntity || direct instanceof ThrownTrident;
        if (weapon) {
            Collector.give(player, "hunt/thrown");
        } else if (direct instanceof AbstractArrow) {
            Collector.give(player, "hunt/arrow");
            double range = player.distanceTo(victim);
            if (range >= LONG_SHOT) {
                Collector.give(player, "hunt/long_shot");
            }
            if (range >= SNIPER_SHOT) {
                Collector.give(player, "hunt/sniper");
            }
            if (victim instanceof AbstractSkeleton) {
                Collector.give(player, "hunt/own_medicine");
            }
        } else if (direct instanceof SpellProjectile || direct == player && source.is(DamageTypes.INDIRECT_MAGIC)) {
            Collector.give(player, "hunt/spell");
        } else if (direct == player && player.getMainHandItem().isEmpty() && source.is(DamageTypes.PLAYER_ATTACK)) {
            Collector.give(player, "hunt/fist");
        }
        if (victim.isOnFire()) {
            Collector.give(player, "hunt/fire");
        }
        if (player.getVehicle() instanceof LivingEntity) {
            Collector.give(player, "hunt/saddle");
        }
        if (player.isFallFlying()) {
            Collector.give(player, "hunt/gliding");
        }
        if (player.isUnderWater() && victim.isUnderWater()) {
            Collector.give(player, "hunt/diving");
        }
        if (player.getHealth() < 2.0f) {
            Collector.give(player, "hunt/last_heart");
        }
        if (victim instanceof WerewolfEntity && !level.isBrightOutside()
                && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, victim.position()) == MoonPhase.FULL_MOON) {
            Collector.give(player, "hunt/full_moon");
        }
        Moves moves = moves(player);
        long now = level.getGameTime();
        moves.kills[moves.next] = now;
        moves.next = (moves.next + 1) % moves.kills.length;
        if (now - ago(moves, 3) <= 20) {
            Collector.give(player, "hunt/triple");
        }
        if (now - ago(moves, 10) <= 200) {
            Collector.give(player, "hunt/rampage");
        }
        if (boss(victim)) {
            if (!victim.getPersistentData().getCompoundOrEmpty(DUELS).getCompoundOrEmpty(player.getStringUUID()).getBooleanOr("hurt", false)) {
                Collector.give(player, "hunt/untouched_boss");
            }
            boolean naked = true;
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                naked &= player.getItemBySlot(slot).isEmpty();
            }
            if (naked) {
                Collector.give(player, "hunt/naked_boss");
            }
        }
    }

    /** Wann der {@code n}-letzte Sieg war. */
    private static long ago(Moves moves, int n) {
        return moves.kills[Math.floorMod(moves.next - n, moves.kills.length)];
    }

    /**
     * Ein Schlagabtausch zwischen Spieler und Boss, vermerkt im Boss: Ob der Boss ihn in diesem Kampf schon getroffen hat. Nach einer langen
     * Pause (wie bei {@link BossParty}) beginnt ein neuer Kampf, und der alte Treffer ist vergessen.
     */
    private static void duel(LivingEntity boss, ServerPlayer player, boolean hurt) {
        long now = boss.level().getGameTime();
        CompoundTag duels = boss.getPersistentData().getCompoundOrEmpty(DUELS);
        CompoundTag duel = duels.getCompoundOrEmpty(player.getStringUUID());
        boolean before = duel.getBooleanOr("hurt", false) && now - duel.getLongOr("last", 0L) <= BossParty.FORGET_TICKS;
        duel.putBoolean("hurt", hurt || before);
        duel.putLong("last", now);
        duels.put(player.getStringUUID(), duel);
        boss.getPersistentData().put(DUELS, duels);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        if (event.getInflictedDamage() <= 0.0f) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (source.getEntity() instanceof LivingEntity foe && boss(foe)) {
                duel(foe, player, true);
            }
            return;
        }
        if (source.getEntity() instanceof ServerPlayer player && boss(event.getEntity())) {
            duel(event.getEntity(), player, false);
        }
        if (source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player && !source.is(DamageTypes.INDIRECT_MAGIC)) {
            float dealt = event.getInflictedDamage();
            if (dealt >= BIG_HIT) {
                Collector.give(player, "hunt/big_hit");
            }
            if (dealt >= HUGE_HIT) {
                Collector.give(player, "hunt/huge_hit");
            }
        }
    }

    // =====================================================================================
    // Stürze und weite Wege
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onFall(LivingFallEvent event) {
        if (event.getDistance() >= GREAT_FALL && event.getEntity() instanceof ServerPlayer player) {
            moves(player).fellAt = player.tickCount;
        }
    }

    /** Wer eine Sekunde nach einem tiefen Sturz noch lebt, hat ihn überstanden. */
    static void tick(ServerPlayer player) {
        Moves moves = MOVES.get(player.getUUID());
        if (moves == null || moves.fellAt < 0) {
            return;
        }
        int since = player.tickCount - moves.fellAt;
        if (since < 0) {
            moves.fellAt = -1;   // gestorben und neu erschienen
        } else if (since >= LANDED) {
            moves.fellAt = -1;
            if (player.isAlive()) {
                Collector.give(player, "explorer/free_fall");
            }
        }
    }

    /** Die Enden der Oberwelt: ganz oben, ganz unten, weit weg. Und die Lichtungen des Feenreichs, die keine Bauwerke sind. */
    static void travel(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        if (level.dimension() == FaeGate.FAE_REALM) {
            glades(player, level.getSeed(), pos.getX(), pos.getZ());
        }
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (pos.getY() > 250) {
            Collector.give(player, "explorer/height");
        }
        if (pos.getY() <= level.getMinY() + 5) {
            Collector.give(player, "explorer/bottom");
        }
        if (player.isUnderWater() && pos.getY() <= level.getSeaLevel() - DEEP_DIVE && level.canSeeSkyFromBelowWater(pos)) {
            Collector.give(player, "explorer/deep_dive");
        }
        BlockPos spawn = level.getRespawnData().pos();
        double x = pos.getX() - spawn.getX();
        double z = pos.getZ() - spawn.getZ();
        double far = Math.sqrt(x * x + z * z);
        if (far >= 10_000.0) {
            Collector.give(player, "explorer/far_out");
        }
        if (far >= 50_000.0) {
            Collector.give(player, "explorer/very_far");
        }
    }

    /** Mondhain, Mondsteinbruch und Zauberbühne: Wo sie liegen, folgt aus dem Startwert der Welt. */
    public static void glades(ServerPlayer player, long seed, int x, int z) {
        if (!Collector.has(player, "explorer/place_mondhain") && Mondhain.near(seed, x, z, Mondhain.CLEARING)) {
            Collector.give(player, "explorer/place_mondhain");
        }
        if (!Collector.has(player, "explorer/place_mondsteinbruch") && Mondsteinbruch.near(seed, x, z, Mondsteinbruch.CLEARING)) {
            Collector.give(player, "explorer/place_mondsteinbruch");
        }
        if (!Collector.has(player, "explorer/place_zauberbuehne") && MystikStage.near(seed, x, z, MystikStage.CLEARING)) {
            Collector.give(player, "explorer/place_zauberbuehne");
        }
    }
}
