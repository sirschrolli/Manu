package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die neuen Flüche für Gruppen (seit 3.2.10, {@link DungeonBane}): nur gewürfelt, wenn beim Entstehen eines Dungeons mehrere spielen, und
 * nur wirksam, solange mindestens zwei darin sind – Geteiltes Leid, der Auserwählte, der Schlüsselträger, getrennte Wege, die
 * Spiegelbande, neidische Truhen, die gemeinsame Schleife, das Seelenpfand, zusammengekettet, Misstrauen (im Spiel des Spielers),
 * der Lastesel, ungleiche Kräfte und die gemeinsame Heimkehr. Wer welche Rolle hat (Auserwählter, Schlüsselträger, Lastesel, stark und
 * schwach), entscheidet der Samen des Dungeons – nach der Reihe der Spieler, die gerade darin sind.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonGroupCurses {
    /** Zusammengekettet: höchstens so weit voneinander. */
    static final double CHAIN = 6.0;

    /** Auf welcher Ebene jeder zuletzt war (für die Ansagen: der Auserwählte, ungleiche Kräfte). */
    private static final Map<UUID, Integer> FLOOR = new HashMap<>();
    private static final Map<UUID, Integer> POWERS_FLOOR = new HashMap<>();
    /** Wem schon gesagt wurde, wer Schlüsselträger und Lastesel ist (Spieler und Dungeon). */
    private static final Set<String> TOLD = new HashSet<>();
    /** Die Spiegelbande: in welchen Hallen sie schon kam (Dungeon und Raum). */
    private static final Set<Long> HALLS = new HashSet<>();
    /** Die gemeinsame Schleife: wo jeder in den letzten Sekunden stand. */
    private static final Map<UUID, ArrayDeque<Vec3>> TRAIL = new HashMap<>();
    /** Geteiltes Leid: wer gerade vom Feuer eines Gefährten brennt (bis wann) – der trägt es nicht weiter. */
    private static final Map<UUID, Long> CAUGHT = new HashMap<>();
    /** Verschlossene Treppe: wann zuletzt gesagt wurde, wie viele Gegner noch stehen (Dungeon und Ebene). */
    private static final Map<Long, Long> LOCKED_TOLD = new HashMap<>();

    private DungeonGroupCurses() {}

    static void forget(ServerPlayer player) {
        FLOOR.remove(player.getUUID());
        POWERS_FLOOR.remove(player.getUUID());
        TRAIL.remove(player.getUUID());
        CAUGHT.remove(player.getUUID());
        TOLD.removeIf(key -> key.startsWith(player.getUUID().toString()));
        AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.removeModifier(DungeonBane.UNEQUAL_POWERS.modifier());
        }
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(DungeonBane.PACK_MULE.modifier());
        }
    }

    // =====================================================================================
    // Rollen
    // =====================================================================================

    /** Die Spieler in fester Reihe (nach ihrer Kennung) – so hat jeder auf jedem Rechner dieselbe Rolle. */
    private static List<ServerPlayer> sorted(List<ServerPlayer> party) {
        List<ServerPlayer> list = new ArrayList<>(party);
        list.sort(Comparator.comparing(ServerPlayer::getUUID));
        return list;
    }

    private static int pick(long seed, long salt, int size) {
        return (int) Math.floorMod(net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed ^ salt), (long) size);
    }

    /** Der Auserwählte dieser Ebene (er allein öffnet Truhen). */
    static @Nullable ServerPlayer chosen(DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, int floor) {
        List<ServerPlayer> list = sorted(party);
        return list.isEmpty() ? null : list.get(pick(dungeon.seed(), 0xC405E00L + floor * 0x9E37L, list.size()));
    }

    /** Der Schlüsselträger (er allein öffnet Türen, Gitter, Falltore). */
    static @Nullable ServerPlayer keyBearer(DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party) {
        List<ServerPlayer> list = sorted(party);
        return list.isEmpty() ? null : list.get(pick(dungeon.seed(), 0x6E7B3A1L, list.size()));
    }

    /** Der Lastesel (er allein nimmt aus Truhen und trägt für alle). */
    static @Nullable ServerPlayer mule(DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party) {
        List<ServerPlayer> list = sorted(party);
        return list.isEmpty() ? null : list.get(pick(dungeon.seed(), 0x3E1E5A7L, list.size()));
    }

    /** Ungleiche Kräfte auf dieser Ebene: {stark, schwach} (zwei verschiedene) – oder {@code null}, wenn keine zwei da sind. */
    static ServerPlayer @Nullable [] unequal(DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, int floor) {
        List<ServerPlayer> list = sorted(party);
        if (list.size() < 2) {
            return null;
        }
        int strong = pick(dungeon.seed(), 0x5747E00L + floor * 0x51L, list.size());
        int weak = (strong + 1 + pick(dungeon.seed(), 0x3EA4L + floor * 0x77L, list.size() - 1)) % list.size();
        return new ServerPlayer[] {list.get(strong), list.get(weak)};
    }

    private static int floorOf(ServerPlayer player) {
        return Math.max(0, DungeonRealm.floorOf(player.getY()));
    }

    private static void say(ServerPlayer player, String key, ChatFormatting color, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon." + key, args).withStyle(color));
    }

    // =====================================================================================
    // Der Takt (alle zehn Ticks je Dungeon, aus DungeonWorlds)
    // =====================================================================================

    static void tick(ServerLevel realm, DungeonWorlds.Dungeon dungeon, DungeonBane bane, List<ServerPlayer> party) {
        if (party.size() < 2) {
            // allein ruht der Gruppenfluch – und wer stark oder Lastesel war, ist es nicht mehr
            for (ServerPlayer player : party) {
                forgetRoles(player);
            }
            return;
        }
        long now = realm.getGameTime();
        switch (bane) {
            case SHARED_SUFFERING -> suffering(party, now);
            case THE_CHOSEN -> {
                for (ServerPlayer player : party) {
                    int floor = floorOf(player);
                    Integer before = FLOOR.put(player.getUUID(), floor);
                    ServerPlayer chosen = chosen(dungeon, party, floor);
                    if ((before == null || before != floor) && chosen != null) {
                        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.the_chosen", chosen.getName())
                                .withStyle(ChatFormatting.GOLD));
                    }
                }
            }
            case KEY_BEARER, PACK_MULE -> {
                ServerPlayer role = bane == DungeonBane.KEY_BEARER ? keyBearer(dungeon, party) : mule(dungeon, party);
                for (ServerPlayer player : party) {
                    String key = player.getUUID() + ":" + dungeon.index() + ":" + bane.id() + ":" + (role != null ? role.getUUID() : "-");
                    if (role != null && TOLD.add(key)) {
                        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon." + bane.id(), role.getName())
                                .withStyle(ChatFormatting.GOLD));
                    }
                    if (bane == DungeonBane.PACK_MULE) {
                        modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.PACK_MULE, player == role ? -0.12 : 0.0);
                    }
                }
            }
            case MIRROR_GANG -> mirrorGang(realm, dungeon, party);
            case SHARED_LOOP -> loop(realm, party, now);
            case CHAINED -> chained(realm, party);
            case UNEQUAL_POWERS -> {
                for (ServerPlayer player : party) {
                    int floor = floorOf(player);
                    ServerPlayer[] roles = unequal(dungeon, party, floor);
                    double amount = roles == null ? 0.0 : player == roles[0] ? 0.3 : player == roles[1] ? -0.3 : 0.0;
                    modify(player, Attributes.ATTACK_DAMAGE, DungeonBane.UNEQUAL_POWERS, amount);
                    Integer before = POWERS_FLOOR.put(player.getUUID(), floor);
                    if (roles != null && (before == null || before != floor)) {
                        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.unequal_powers", roles[0].getName(),
                                roles[1].getName()).withStyle(ChatFormatting.GOLD));
                    }
                }
            }
            default -> { }
        }
    }

    private static void forgetRoles(ServerPlayer player) {
        modify(player, Attributes.ATTACK_DAMAGE, DungeonBane.UNEQUAL_POWERS, 0.0);
        modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.PACK_MULE, 0.0);
    }

    private static void modify(ServerPlayer player, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, DungeonBane bane, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier current = instance.getModifier(bane.modifier());
        if (amount == 0.0) {
            if (current != null) {
                instance.removeModifier(bane.modifier());
            }
        } else if (current == null || current.amount() != amount) {
            instance.removeModifier(bane.modifier());
            instance.addTransientModifier(new AttributeModifier(bane.modifier(), amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Geteiltes Leid: Gift und Verlangsamung springen auf Gefährten in vier Blöcken über (nicht weiter), Feuer ebenso. */
    private static void suffering(List<ServerPlayer> party, long now) {
        CAUGHT.values().removeIf(until -> until < now);
        for (ServerPlayer player : party) {
            for (Holder<MobEffect> type : List.of(MobEffects.POISON, MobEffects.SLOWNESS)) {
                MobEffectInstance effect = player.getEffect(type);
                // (übergesprungen ist „schwach“ – es springt nicht weiter)
                if (effect == null || effect.isAmbient()) {
                    continue;
                }
                for (ServerPlayer mate : party) {
                    if (mate != player && mate.distanceToSqr(player) < 16.0 && !mate.hasEffect(type)) {
                        mate.addEffect(new MobEffectInstance(type, Math.min(effect.getDuration(), 100), 0, true, true));
                        mate.level().sendParticles(ParticleTypes.WITCH, mate.getX(), mate.getY(1.0), mate.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
                    }
                }
            }
            if (player.getRemainingFireTicks() > 0 && !CAUGHT.containsKey(player.getUUID())) {
                for (ServerPlayer mate : party) {
                    if (mate != player && mate.distanceToSqr(player) < 16.0 && mate.getRemainingFireTicks() <= 0 && !mate.fireImmune()) {
                        mate.igniteForSeconds(3.0f);
                        CAUGHT.put(mate.getUUID(), now + 100);
                    }
                }
            }
        }
    }

    /** Die Spiegelbande: Betritt einer zum ersten Mal einen großen Saal, tritt jedem in der Gruppe dort sein Doppelgänger entgegen. */
    private static void mirrorGang(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party) {
        DungeonPlan plan = dungeon.plan();
        for (ServerPlayer player : party) {
            Room room = DungeonRealm.room(plan, dungeon.index(), player.getX(), player.getY() + 0.1, player.getZ());
            if (room == null || room.kind != Kind.HALL || !HALLS.add((long) dungeon.index() << 20 | room.id)) {
                continue;
            }
            BlockPos corner = DungeonRealm.corner(dungeon.index());
            int y0 = DungeonRealm.floorY(room.floor);
            Vec3 center = new Vec3(corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2.0 + 0.5, y0,
                    corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2.0 + 0.5);
            Vec3 away = new Vec3(center.x - player.getX(), 0.0, center.z - player.getZ());
            Vec3 far = away.lengthSqr() < 1.0 ? center : center.add(away.normalize().scale(4.0));
            int k = 0;
            for (ServerPlayer owner : party) {
                Vec3 at = far.add(new Vec3(1.6 * (k - (party.size() - 1) / 2.0), 0.0, 0.0).yRot((float) Math.atan2(away.x, away.z)));
                k++;
                BlockPos pos = BlockPos.containing(at);
                if (!free(realm, pos)) {
                    pos = BlockPos.containing(center);
                    if (!free(realm, pos)) {
                        continue;
                    }
                }
                MirrorImageEntity shade = ModEntities.MIRROR_IMAGE.get().create(realm, EntitySpawnReason.EVENT);
                if (shade == null) {
                    continue;
                }
                float yaw = (float) (Mth.atan2(owner.getZ() - pos.getZ() - 0.5, owner.getX() - pos.getX() - 0.5) * Mth.RAD_TO_DEG) - 90.0f;
                shade.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
                shade.mirror(owner, owner.getMainHandItem(), -1);
                shade.makeShade(owner);
                shade.addTag(DungeonFurnisher.MOB_TAG);
                shade.setTarget(owner);
                realm.addFreshEntity(shade);
                realm.sendParticles(ParticleTypes.SQUID_INK, shade.getX(), shade.getY(0.5), shade.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
            }
            realm.playSound(null, BlockPos.containing(center), SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.0f, 0.6f);
            for (ServerPlayer mate : party) {
                say(mate, "mirror_gang", ChatFormatting.DARK_PURPLE);
            }
        }
    }

    /** Kann dort jemand stehen? */
    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                && !(level.getBlockState(pos.below()).getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock);
    }

    /** Die gemeinsame Schleife: Alle zwei Minuten stehen alle zugleich wieder dort, wo sie vor zwanzig Sekunden standen. */
    private static void loop(ServerLevel realm, List<ServerPlayer> party, long now) {
        for (ServerPlayer player : party) {
            ArrayDeque<Vec3> trail = TRAIL.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
            if (now % 20 < 10) {
                trail.addLast(player.position());
                while (trail.size() > 21) {
                    trail.removeFirst();
                }
            }
        }
        if (now % 2400 >= 10) {
            return;
        }
        for (ServerPlayer player : party) {
            ArrayDeque<Vec3> trail = TRAIL.get(player.getUUID());
            if (trail == null || trail.size() < 20) {
                continue;
            }
            Vec3 back = trail.peekFirst();
            realm.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
            player.teleportTo(back.x, back.y, back.z);
            player.resetFallDistance();
            realm.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.5f);
            say(player, "shared_loop", ChatFormatting.LIGHT_PURPLE);
            trail.clear();
        }
    }

    /**
     * Zusammengekettet: je zwei (nach der Reihe der Spieler; bleibt einer übrig, hängt er am ersten). Weiter als sechs Blöcke auseinander,
     * zieht die Kette beide zueinander; reißt es sie weit auseinander (ein Sturz, ein Sprung durch ein Tor), holt sie den zweiten zum ersten.
     */
    private static void chained(ServerLevel realm, List<ServerPlayer> party) {
        List<ServerPlayer> list = sorted(party);
        for (int k = 0; k < list.size(); k += 2) {
            ServerPlayer a = list.get(k);
            ServerPlayer b = k + 1 < list.size() ? list.get(k + 1) : list.getFirst();
            if (a == b) {
                continue;
            }
            Vec3 between = b.position().subtract(a.position());
            double distance = between.length();
            // die Kette ist zu sehen: Glieder aus Eisen von Hüfte zu Hüfte
            Vec3 from = a.position().add(0.0, 0.9, 0.0);
            Vec3 to = b.position().add(0.0, 0.9, 0.0);
            int links = Math.min(24, (int) (distance * 2.0));
            for (int n = 1; n < links; n++) {
                Vec3 at = from.lerp(to, n / (double) links);
                realm.sendParticles(new DustParticleOptions(0x6E6E78, 0.7f), at.x, at.y - Math.sin(Math.PI * n / links) * 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (distance > 16.0) {
                b.teleportTo(a.getX(), a.getY(), a.getZ());
                b.resetFallDistance();
                realm.playSound(null, b.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8f, 0.8f);
                say(b, "chained", ChatFormatting.GRAY, a.getName());
            } else if (distance > CHAIN) {
                double pull = Math.min(0.8, (distance - CHAIN) * 0.18);
                Vec3 dir = between.normalize();
                a.setDeltaMovement(a.getDeltaMovement().add(dir.scale(pull)));
                b.setDeltaMovement(b.getDeltaMovement().add(dir.scale(-pull)));
                a.connection.send(new ClientboundSetEntityMotionPacket(a));
                b.connection.send(new ClientboundSetEntityMotionPacket(b));
                if (distance > CHAIN + 1.0) {
                    realm.playSound(null, a.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5f, 0.8f);
                }
            }
        }
    }

    // =====================================================================================
    // Truhen und Türen
    // =====================================================================================

    /** Der Auserwählte, der Lastesel, der Schlüsselträger: Wer nicht an der Reihe ist, dem bleibt zu, was er öffnen will. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        DungeonGroupBanes.Group group = DungeonGroupBanes.group(player);
        if (group == null || group.party().size() < 2) {
            return;
        }
        BlockState state = player.level().getBlockState(event.getPos());
        BlockEntity entity = player.level().getBlockEntity(event.getPos());
        if (entity instanceof ChestBlockEntity) {
            if (group.has(DungeonBane.THE_CHOSEN)) {
                ServerPlayer chosen = chosen(group.dungeon(), group.party(), floorOf(player));
                if (chosen != null && chosen != player) {
                    event.setCanceled(true);
                    say(player, "the_chosen_only", ChatFormatting.GOLD, chosen.getName());
                    return;
                }
            }
            if (group.has(DungeonBane.PACK_MULE)) {
                ServerPlayer mule = mule(group.dungeon(), group.party());
                if (mule != null && mule != player) {
                    event.setCanceled(true);
                    say(player, "pack_mule_only", ChatFormatting.GOLD, mule.getName());
                    return;
                }
            }
        }
        if (group.has(DungeonBane.KEY_BEARER) && (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock
                || state.getBlock() instanceof FenceGateBlock || state.getBlock() instanceof LeverBlock || state.getBlock() instanceof ButtonBlock)) {
            ServerPlayer bearer = keyBearer(group.dungeon(), group.party());
            if (bearer != null && bearer != player) {
                event.setCanceled(true);
                say(player, "key_bearer_only", ChatFormatting.GOLD, bearer.getName());
            }
        }
    }

    /** Neidische Truhen: Öffnet einer eine Truhe zum ersten Mal, trifft jeden anderen ein kurzer Fluch (zuletzt – wenn sie wirklich aufgeht). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onOpened(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        if (!(player.level().getBlockEntity(event.getPos()) instanceof ChestBlockEntity chest)) {
            return;
        }
        DungeonGroupBanes.Group group = DungeonGroupBanes.group(player);
        if (group == null || !group.has(DungeonBane.ENVIOUS_CHESTS) || group.party().size() < 2 || chest.getPersistentData().getBooleanOr("kaw_envied", false)) {
            return;
        }
        chest.getPersistentData().putBoolean("kaw_envied", true);
        chest.setChanged();
        List<MobEffectInstance> curses = List.of(new MobEffectInstance(MobEffects.SLOWNESS, 200, 1), new MobEffectInstance(MobEffects.WEAKNESS, 200, 0),
                new MobEffectInstance(MobEffects.MINING_FATIGUE, 300, 1), new MobEffectInstance(MobEffects.BLINDNESS, 60, 0),
                new MobEffectInstance(MobEffects.HUNGER, 200, 1), new MobEffectInstance(MobEffects.NAUSEA, 120, 0));
        for (ServerPlayer mate : group.mates(player)) {
            MobEffectInstance curse = curses.get(mate.getRandom().nextInt(curses.size()));
            mate.addEffect(new MobEffectInstance(curse));
            mate.level().sendParticles(ParticleTypes.ANGRY_VILLAGER, mate.getX(), mate.getY(1.1), mate.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
            say(mate, "envious_chests", ChatFormatting.DARK_GREEN, player.getName());
        }
    }

    // =====================================================================================
    // Tod, Ankunft, Heimkehr, Treppe
    // =====================================================================================

    /** Seelenpfand: Stirbt einer, verlieren alle anderen ihre Beute aus dem Dungeon. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer dead) || dead.isCreative() || dead.isSpectator()) {
            return;
        }
        DungeonGroupBanes.Group group = DungeonGroupBanes.group(dead);
        if (group == null || !group.has(DungeonBane.SOUL_PLEDGE)) {
            return;
        }
        for (ServerPlayer mate : group.mates(dead)) {
            DungeonLoot.forfeit(mate);
            mate.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.soul_pledge", dead.getName()).withStyle(ChatFormatting.DARK_RED));
            mate.level().playSound(null, mate.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0f, 0.5f);
        }
    }

    /** Getrennte Wege: Wer zu den anderen in den Dungeon stößt, landet in einem anderen Raum der Ebene als jeder von ihnen. */
    static void arrive(ServerLevel realm, DungeonWorlds.Dungeon dungeon, ServerPlayer player) {
        List<ServerPlayer> others = new ArrayList<>(DungeonGroupBanes.party(realm, dungeon.index()));
        others.remove(player);
        if (others.isEmpty()) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        Set<Integer> taken = new HashSet<>();
        for (ServerPlayer other : others) {
            Room room = DungeonRealm.room(plan, dungeon.index(), other.getX(), other.getY() + 0.1, other.getZ());
            if (room != null) {
                taken.add(room.id);
            }
        }
        List<Room> rooms = new ArrayList<>();
        for (Room room : plan.rooms(0)) {
            if (!taken.contains(room.id) && dungeon.built(room) && (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.HALL
                    || room.kind == Kind.PASSAGE || room.kind == Kind.SHRINE)) {
                rooms.add(room);
            }
        }
        if (rooms.isEmpty()) {
            return;
        }
        Room room = rooms.get(player.getRandom().nextInt(rooms.size()));
        BlockPos spot = spot(realm, dungeon, room);
        if (spot == null) {
            return;
        }
        player.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        player.resetFallDistance();
        say(player, "separate_ways", ChatFormatting.DARK_AQUA);
    }

    /** Eine Stelle in diesem Raum, an der man stehen kann, möglichst nah seiner Mitte – oder {@code null}. */
    static @Nullable BlockPos spot(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        int cx = corner.getX() + (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2;
        int cz = corner.getZ() + (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2;
        for (int r = 0; r <= 5; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy : new int[] {0, 1, -1, 2}) {
                        BlockPos pos = new BlockPos(cx + dx, y0 + dy, cz + dz);
                        if (free(level, pos) && level.getBlockState(pos).getFluidState().isEmpty()) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Gemeinsame Heimkehr (die Schriftrolle der Heimkehr): Wer mitkommt – alle anderen im Dungeon, wenn sie in zehn Blöcken stehen; steht
     * einer weiter fort, geht niemand ({@code null}, die Schriftrolle bleibt). Ohne den Fluch: niemand mit.
     */
    public static @Nullable List<ServerPlayer> homecoming(ServerPlayer player) {
        DungeonGroupBanes.Group group = DungeonGroupBanes.group(player);
        if (group == null || !group.has(DungeonBane.SHARED_HOMECOMING) || group.party().size() < 2) {
            return List.of();
        }
        List<ServerPlayer> mates = group.mates(player);
        List<Component> missing = new ArrayList<>();
        for (ServerPlayer mate : mates) {
            if (mate.distanceToSqr(player) > 10.0 * 10.0) {
                missing.add(mate.getName());
            }
        }
        if (!missing.isEmpty()) {
            say(player, "homecoming_missing", ChatFormatting.RED, ComponentUtils.formatList(missing, Component.literal(", ")));
            return null;
        }
        for (ServerPlayer mate : mates) {
            mate.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.homecoming_along", player.getName()).withStyle(ChatFormatting.GOLD));
        }
        return mates;
    }

    /** Verschlossene Treppe: wie viele Gegner auf dieser Ebene noch stehen (die geladen sind; ohne den Wächter). */
    static int foesOnFloor(ServerLevel realm, DungeonWorlds.Dungeon dungeon, int floor) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(floor);
        int size = dungeon.plan().grid * DungeonRealm.CELL + 1;
        AABB box = new AABB(corner.getX(), y0 - 2, corner.getZ(), corner.getX() + size, y0 + DungeonRealm.FLOOR_PITCH - 2, corner.getZ() + size);
        return realm.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG)
                && !m.entityTags().contains(DungeonFurnisher.BOSS_TAG)).size();
    }

    /** Verschlossene Treppe: Das Gitter bleibt unten – gesagt (höchstens alle zehn Sekunden), und die übrigen Gegner leuchten kurz auf. */
    static void stairsLocked(ServerLevel realm, DungeonWorlds.Dungeon dungeon, int floor, int foes) {
        long key = (long) dungeon.index() << 8 | floor;
        long now = realm.getGameTime();
        Long last = LOCKED_TOLD.get(key);
        if (last != null && now - last < 200 && now >= last) {
            return;
        }
        LOCKED_TOLD.put(key, now);
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(floor);
        int size = dungeon.plan().grid * DungeonRealm.CELL + 1;
        AABB box = new AABB(corner.getX(), y0 - 2, corner.getZ(), corner.getX() + size, y0 + DungeonRealm.FLOOR_PITCH - 2, corner.getZ() + size);
        for (Mob mob : realm.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
        }
        for (ServerPlayer player : realm.getEntitiesOfClass(ServerPlayer.class, box)) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.locked_stairs", foes).withStyle(ChatFormatting.RED));
        }
    }

    /** Für die Spieltests: Ist er auf seiner Ebene der Auserwählte? */
    public static boolean isChosen(DungeonWorlds.Dungeon dungeon, List<ServerPlayer> party, ServerPlayer player) {
        return chosen(dungeon, party, floorOf(player)) == player;
    }

    /** Für die Spieltests: ein Takt dieses Gruppenfluchs (sonst alle zehn Ticks aus DungeonWorlds). */
    public static void tickFor(ServerLevel realm, DungeonWorlds.Dungeon dungeon, DungeonBane bane, List<ServerPlayer> party) {
        tick(realm, dungeon, bane, party);
    }

    /** Für die Spieltests: was nur im Dungeon galt, vergessen (die Hallen der Spiegelbande, die Ansagen). */
    public static void reset() {
        HALLS.clear();
        TOLD.clear();
        FLOOR.clear();
        POWERS_FLOOR.clear();
        LOCKED_TOLD.clear();
    }
}
