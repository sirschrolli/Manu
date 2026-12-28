package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.ToLongFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Wer an einem Gegner mitgekämpft hat (seit 1.1.2, gewünscht: „wenn Wachen von anderen ein Mob killen, obwohl eine Person auch Schaden
 * gemacht hat, bekommt diese keine XP“). Bis dahin zählte nur der letzte Schlag: Setzte ihn eine Wache, ein Soldat oder das Feuer, ging
 * leer aus, wer den Gegner fast allein besiegt hatte.
 *
 * <p>Jetzt gehört der Sieg jedem, der den Gegner in den letzten zwei Minuten <b>selbst</b> getroffen hat und noch in der Nähe ist: volle
 * Heldenerfahrung ({@link HeroLevel}), Erfahrung für seinen Zauberstab, wenn er mit ihm traf
 * ({@link io.github.sirschrolli.kingdomsatwar.magic.StaffMastery}), und es zählt für seine Jagden. Wessen Soldaten, Drachen oder Wölfe
 * mitkämpften, der bekommt das Viertel, das ihm auch für deren letzten Schlag zusteht. Bei Bossen teilt weiter {@link BossParty}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class KillCredit {
    /** So lange zählt ein Treffer (Ticks): zwei Minuten. */
    public static final int MEMORY = 2400;
    /** So weit weg darf man beim Tod des Gegners höchstens sein (weiter fliegt kein Pfeil). */
    public static final double REACH = 128.0;
    private static final long NEVER = -1L;

    /** Wann einer zuletzt traf: mit eigener Hand, durch einen seiner Getreuen, mit seinem Zauberstab ({@link #NEVER}: gar nicht). */
    private record Part(long own, long follower, long staff) {
        static final Part NONE = new Part(NEVER, NEVER, NEVER);
    }

    /** Gegner -> wer ihn traf. Verschwindet der Gegner, verschwindet auch das hier. */
    private static final Map<LivingEntity, Map<UUID, Part>> PARTS = new WeakHashMap<>();

    private KillCredit() {}

    // =====================================================================================
    // Merken
    // =====================================================================================

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (event.getInflictedDamage() <= 0.0f || victim instanceof Player || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Entity source = event.getSource().getEntity();
        if (source instanceof ServerPlayer player) {
            Part part = part(victim, player);
            note(victim, player, new Part(now, part.follower(), part.staff()));
        } else if (source instanceof OwnableEntity follower && follower.getOwner() instanceof ServerPlayer owner) {
            Part part = part(victim, owner);
            note(victim, owner, new Part(part.own(), now, part.staff()));
        }
    }

    /** {@code player} hat {@code victim} mit seinem Zauberstab getroffen. */
    public static void struckByStaff(LivingEntity victim, ServerPlayer player) {
        Part part = part(victim, player);
        note(victim, player, new Part(part.own(), part.follower(), player.level().getGameTime()));
    }

    private static Part part(LivingEntity victim, ServerPlayer player) {
        Map<UUID, Part> parts = PARTS.get(victim);
        return parts == null ? Part.NONE : parts.getOrDefault(player.getUUID(), Part.NONE);
    }

    private static void note(LivingEntity victim, ServerPlayer player, Part part) {
        PARTS.computeIfAbsent(victim, v -> new LinkedHashMap<>()).put(player.getUUID(), part);
    }

    // =====================================================================================
    // Fragen
    // =====================================================================================

    /** Wer diesen Sieg selbst errungen hat: wer den letzten Schlag setzte, und jeder, der davor mit eigener Hand traf. */
    public static List<ServerPlayer> victors(LivingDeathEvent event) {
        List<ServerPlayer> found = new ArrayList<>();
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            found.add(killer);
        }
        // (was /kill oder die Leere holt, hat niemand besiegt)
        if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            for (ServerPlayer fighter : present(event.getEntity(), Part::own)) {
                if (!found.contains(fighter)) {
                    found.add(fighter);
                }
            }
        }
        return found;
    }

    /** Wessen Soldaten, Drachen oder Wölfe mitkämpften (auch, wer selbst dabei war). */
    public static List<ServerPlayer> lords(LivingDeathEvent event) {
        return event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? List.of() : present(event.getEntity(), Part::follower);
    }

    /** Wer mit seinem Zauberstab traf. */
    public static List<ServerPlayer> mages(LivingDeathEvent event) {
        return event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? List.of() : present(event.getEntity(), Part::staff);
    }

    /** Hat {@code player} selbst mitgekämpft? */
    public static boolean fought(LivingEntity victim, ServerPlayer player) {
        return present(victim, Part::own).contains(player);
    }

    private static List<ServerPlayer> present(LivingEntity victim, ToLongFunction<Part> when) {
        Map<UUID, Part> parts = PARTS.get(victim);
        if (parts == null || !(victim.level() instanceof ServerLevel level)) {
            return List.of();
        }
        List<ServerPlayer> found = new ArrayList<>();
        long now = level.getGameTime();
        parts.forEach((id, part) -> {
            long at = when.applyAsLong(part);
            ServerPlayer player = at == NEVER || now - at > MEMORY ? null : level.getServer().getPlayerList().getPlayer(id);
            if (player != null && player != victim && player.isAlive() && !player.isSpectator() && player.level() == level
                    && player.distanceToSqr(victim) <= REACH * REACH) {
                found.add(player);
            }
        });
        return found;
    }

    /**
     * Minecraft selbst rechnet einen Treffer nur fünf Sekunden lang an: Danach fielen weder Erfahrungskugeln noch die Beute, die es nur für
     * Spieler gibt (es weiß dann noch, wer es war, zählt es aber nicht mehr). Wer mitgekämpft hat, dem gilt der Sieg auch hier: Setzt kein
     * Spieler den letzten Schlag, hat ihn, wer zuletzt selbst traf. (Bosse: {@link BossParty} weiß es selbst.)
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim instanceof Player || BossParty.isBoss(victim) || event.getSource().getEntity() instanceof ServerPlayer) {
            return;
        }
        ServerPlayer latest = null;
        for (ServerPlayer fighter : victors(event)) {
            if (latest == null || part(victim, fighter).own() > part(victim, latest).own()) {
                latest = fighter;
            }
        }
        if (latest != null) {
            victim.setLastHurtByPlayer(latest, 100);
        }
    }
}
