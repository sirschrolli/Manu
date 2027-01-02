package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was die neuen Flüche der Dungeons (seit 3.2.10, {@link DungeonBane}) tun – die 49 für jeden. Die 13 für Gruppen stehen in
 * {@link DungeonGroupCurses}, was nur im Spiel des Spielers zu sehen oder zu hören ist (falsche Richtung, blindes Vertrauen, kein Sprint,
 * Misstrauen) in {@code client.dungeon.DungeonCurseClient}, und was am Bau hängt (Schlamm, Abgründe, Falltüren, Dornenranken, Hebel,
 * Priester, gepanzerte Gegner, die Wut der Wächter) in {@link DungeonFurnisher}. Wer den Talisman der Wahrheit trägt, den trifft auch
 * jeder neue Fluch nur halb.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonCurses {
    /** Wechselnde Flüche: so lange gilt einer (zehn Minuten). */
    static final long SHIFT = 12000L;
    /** Verlöschende Fackeln: so lange brennt eine Fackel, nachdem man sie zum ersten Mal sah (eine Minute). */
    static final long TORCH_LIFE = 1200L;
    /** Woran man die Totenpriester erkennt. */
    public static final String PRIEST_TAG = "kaw_death_priest";
    /** Woran man die Schatten im Rücken erkennt. */
    static final String SHADOW_TAG = "kaw_shadow_behind";
    /** Was eine Truhe schon bekam (hungrige Truhen, Blutpreis, mageres Erbe). */
    static final String FED = "kaw_chest_fed";
    static final String PAID = "kaw_chest_paid";
    static final String MEAGER = "kaw_chest_meager";

    /** Die Zeit der Oberwelt (für die wechselnden Flüche – sie gelten im ganzen Dungeon zugleich). */
    private static volatile long now;

    // ---- je Spieler
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Integer> SWINGS = new HashMap<>();
    private static final Map<UUID, Long> HELD = new HashMap<>();
    private record Meal(int food, float saturation) {}
    private static final Map<UUID, Meal> MEALS = new HashMap<>();
    private static final Map<UUID, Integer> ROOM = new HashMap<>();
    private static final Map<UUID, Long> HEXED = new HashMap<>();
    // ---- in der Welt
    private static final Map<ResourceKey<Level>, Map<Long, Long>> TORCHES = new HashMap<>();
    private record Shadow(Mob mob, UUID owner, long until) {}
    private static final List<Shadow> SHADOWS = new ArrayList<>();
    private static final List<Flood> FLOODS = new ArrayList<>();
    private static final Set<Long> FLOODED = new HashSet<>();

    private DungeonCurses() {}

    /** Die laufende Spanne der wechselnden Flüche. */
    static long epoch() {
        return now / SHIFT;
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Steht dieser Spieler (kein Kreativ-, kein Zuschauermodus) gerade an einem Ort unter diesem Fluch? */
    private static boolean cursed(Entity entity, DungeonBane bane) {
        return entity instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator() && DungeonBaneEvents.hasAt(player, bane);
    }

    private static List<DungeonBane> curses(ServerPlayer player) {
        return player.isCreative() || player.isSpectator() ? List.of() : DungeonBaneEvents.banesAt(player);
    }

    private static boolean truth(Entity entity) {
        return SpoilsEvents.truth(entity);
    }

    private static void say(ServerPlayer player, String key, ChatFormatting color, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon." + key, args).withStyle(color));
    }

    /** Ein Laut, den nur dieser Spieler hört (an der Stelle {@code at}). */
    private static void whisper(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, Vec3 at, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.HOSTILE, at.x, at.y, at.z,
                volume, pitch, player.getRandom().nextLong()));
    }

    /** Setzt (oder nimmt) eine Veränderung eines Werts unter der Kennung dieses Fluchs. */
    private static void modify(LivingEntity entity, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, DungeonBane bane, double amount) {
        AttributeInstance instance = entity.getAttribute(attribute);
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

    // =====================================================================================
    // Hinein, darin, hinaus (aus DungeonBane)
    // =====================================================================================

    /** Beim Betreten (und wenn der wechselnde Fluch wechselt): das Zubehör neu (verfluchte Ringe nehmen ihm seine Werte). */
    static void enter(ServerPlayer player, List<DungeonBane> banes) {
        io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.apply(player);
    }

    /** Beim Hinausgehen (oder Sterben): was nur im Dungeon galt, vergessen; das Zubehör wirkt wieder. */
    static void forget(ServerPlayer player) {
        UUID id = player.getUUID();
        LAST.remove(id);
        SWINGS.remove(id);
        HELD.remove(id);
        MEALS.remove(id);
        ROOM.remove(id);
        HEXED.remove(id);
        modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.BONE_HANDS, 0.0);
        modify(player, Attributes.JUMP_STRENGTH, DungeonBane.BONE_HANDS, 0.0);
        modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.TOUGH_MUD, 0.0);
        io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.apply(player);
    }

    /** Wechselnde Flüche: Der Fluch hat gewechselt – man spürt es, welcher es ist, sagt niemand. */
    static void shifted(ServerPlayer player) {
        say(player, "shifting", ChatFormatting.DARK_PURPLE);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 0.6f, 0.6f);
    }

    /** Alle zehn Ticks, solange der Spieler im Dungeon ist ({@link DungeonBane#tick}). */
    static void tick(DungeonBane bane, ServerPlayer player, long inside) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        UUID id = player.getUUID();
        switch (bane) {
            case FEVER_DREAM -> {
                if (!player.hasEffect(MobEffects.NAUSEA) && random.nextInt(240) == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false, true));
                }
            }
            case DUSTY_THROAT -> {
                Vec3 last = LAST.put(id, player.position());
                if (last != null && player.isSprinting()) {
                    double distance = Math.sqrt(player.position().subtract(last).horizontalDistanceSqr());
                    if (distance < 8.0) {
                        // (Sprinten kostet je Block 0,1 Erschöpfung; der Fluch legt das Doppelte drauf – dreimal so hungrig)
                        player.causeFoodExhaustion((float) distance * 0.2f);
                    }
                }
            }
            case NO_SPRINT -> {
                if (player.isSprinting()) {
                    player.setSprinting(false);
                }
            }
            case TOUGH_MUD -> {
                boolean mud = level.getBlockState(player.getOnPos()).is(Blocks.MUD) && player.onGround();
                modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.TOUGH_MUD, mud ? (truth(player) ? -0.25 : -0.45) : 0.0);
            }
            case DYING_TORCHES -> torches(player);
            case SHADOW_BEHIND -> {
                if (random.nextInt(90) == 0 && SHADOWS.stream().noneMatch(s -> s.owner().equals(id))) {
                    shadow(player);
                }
            }
            case BONE_HANDS -> bones(player, random);
            case CURSED_GOLD -> {
                if (inside > 0 && inside % 1200 < 10) {
                    burn(player);
                }
            }
            case FLOOD -> flood(player);
            default -> { }
        }
    }

    // =====================================================================================
    // Leib und Leben
    // =====================================================================================

    /** Bleiches Blut: Heiltränke, goldene Äpfel (Regeneration) und Quellen heilen halb (was man von selbst heilt, bleibt). */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && cursed(player, DungeonBane.PALE_BLOOD)
                && (event.getAmount() > 1.0f || player.hasEffect(MobEffects.REGENERATION))) {
            event.setAmount(event.getAmount() * (truth(player) ? 0.75f : 0.5f));
        }
    }

    /** Pestbeulen: Wen ein Untoter trifft, der ist vergiftet. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker.typeHolder().is(EntityTypeTags.UNDEAD) && cursed(player, DungeonBane.PLAGUE_BOILS)) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, truth(player) ? 50 : 100, 0), attacker);
        }
    }

    /** Sterblichkeit: Das Totem bleibt kalt. */
    @SubscribeEvent
    static void onTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && cursed(player, DungeonBane.MORTALITY)) {
            event.setCanceled(true);
            say(player, "mortality", ChatFormatting.DARK_RED);
        }
    }

    // =====================================================================================
    // Kampf
    // =====================================================================================

    /** Feiger Arm: keine kritischen Treffer (mit dem Talisman jeder zweite doch). */
    @SubscribeEvent
    static void onCritical(CriticalHitEvent event) {
        if (event.isCriticalHit() && cursed(event.getEntity(), DungeonBane.COWARDS_ARM)
                && !(truth(event.getEntity()) && event.getEntity().getRandom().nextBoolean())) {
            event.setCriticalHit(false);
        }
    }

    /** Glücklose Hand: jeder fünfte Schlag geht ins Leere. Ermüdung: jeder Schlag kostet Hunger. */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // (ein Schatten im Rücken ist nicht da – wer nach ihm schlägt, trifft Luft, und er zerfließt)
        if (event.getTarget() instanceof Mob mob && mob.entityTags().contains(SHADOW_TAG)) {
            event.setCanceled(true);
            vanish(mob);
            return;
        }
        List<DungeonBane> banes = curses(player);
        if (banes.isEmpty()) {
            return;
        }
        if (banes.contains(DungeonBane.LUCKLESS_HAND)) {
            int swings = SWINGS.merge(player.getUUID(), 1, Integer::sum);
            if (swings % 5 == 0 && !(truth(player) && player.getRandom().nextBoolean())) {
                event.setCanceled(true);
                player.resetAttackStrengthTicker();
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1.0f, 0.7f);
                player.level().sendParticles(ParticleTypes.POOF, event.getTarget().getX(), event.getTarget().getY(0.6), event.getTarget().getZ(), 4,
                        0.2, 0.2, 0.2, 0.01);
                say(player, "luckless", ChatFormatting.GRAY);
                return;
            }
        }
        if (banes.contains(DungeonBane.FATIGUE)) {
            player.causeFoodExhaustion(truth(player) ? 0.3f : 0.6f);
        }
    }

    /** Stumpfe Klingen, Rückschlag (Treffer eines Spielers); Rostige Rüstung, Brüchige Schätze (Treffer gegen ihn). */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        float amount = event.getInflictedDamage();
        if (amount <= 0.0f) {
            return;
        }
        if (!(target instanceof Player) && event.getSource().getEntity() instanceof ServerPlayer player && event.getSource().getDirectEntity() == player) {
            List<DungeonBane> banes = curses(player);
            if (banes.contains(DungeonBane.DULL_BLADES)) {
                ItemStack weapon = player.getMainHandItem();
                if (weapon.isDamageableItem()) {
                    weapon.hurtAndBreak(truth(player) ? 1 : 2, player, EquipmentSlot.MAINHAND);
                }
            }
            if (banes.contains(DungeonBane.RECOIL) && player.isAlive()) {
                player.hurtServer(player.level(), player.damageSources().thorns(target), amount * (truth(player) ? 0.125f : 0.25f));
            }
        }
        if (target instanceof ServerPlayer player) {
            List<DungeonBane> banes = curses(player);
            if (banes.contains(DungeonBane.RUSTY_ARMOR) && !event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
                int extra = Math.max(1, (int) (amount / 4.0f)) * (truth(player) ? 1 : 2);
                for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack piece = player.getItemBySlot(slot);
                    if (piece.isDamageableItem()) {
                        piece.hurtAndBreak(extra, player, slot);
                    }
                }
            }
            if (banes.contains(DungeonBane.BRITTLE_TREASURES) && amount >= 6.0f && player.getRandom().nextInt(truth(player) ? 8 : 4) == 0) {
                crumble(player);
            }
        }
    }

    /** Stumpfe Klingen: auch der Bogen leidet dreimal so sehr. */
    @SubscribeEvent
    static void onArrow(ArrowLooseEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.hasAmmo() && cursed(player, DungeonBane.DULL_BLADES)) {
            ItemStack bow = event.getBow();
            if (bow.isDamageableItem()) {
                bow.hurtAndBreak(truth(player) ? 1 : 2, player, player.getOffhandItem() == bow ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);
            }
        }
    }

    // =====================================================================================
    // Sinne
    // =====================================================================================

    /** Geisterlicht: Gegner im Dungeon leuchten nicht auf (kein Seelenglöckchen, kein Leuchtpfeil). */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect().is(MobEffects.GLOWING) && event.getEntity() instanceof Mob mob
                && DungeonBaneEvents.hasAt(mob, DungeonBane.GHOST_LIGHT)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Verlöschende Fackeln: Was man zum ersten Mal brennen sieht, erlischt eine Minute später. */
    private static void torches(ServerPlayer player) {
        ServerLevel level = player.level();
        Map<Long, Long> seen = TORCHES.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        long time = level.getGameTime();
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 4, 6))) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TorchBlock)) {
                continue;
            }
            Long first = seen.putIfAbsent(pos.asLong(), time);
            if (first != null && time - first >= TORCH_LIFE) {
                seen.remove(pos.asLong());
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.1, 0.15, 0.1, 0.01);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.3f);
            }
        }
        if (seen.size() > 2048) {
            seen.values().removeIf(at -> time - at > TORCH_LIFE * 4);
        }
    }

    /** Schatten im Rücken: Für einen Augenblick steht hinter dem Spieler ein Gegner – dreht er sich um, zerfließt er. */
    private static void shadow(ServerPlayer player) {
        ServerLevel level = player.level();
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (look.lengthSqr() < 1.0e-4) {
            return;
        }
        Vec3 back = player.position().subtract(look.normalize().scale(2.3));
        BlockPos at = BlockPos.containing(back.x, player.getY() + 0.2, back.z);
        if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                || level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) {
            return;
        }
        // (die eigenen Wesen der Mod – Vanilla-Wesen würden beim Erscheinen gegen sie getauscht)
        EntityType<? extends Mob> type = switch (dungeon.theme()) {
            case CRYPT -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get();
            case FORGE -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.WITHER_SKELETON.get();
            case ICE -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.STRAY.get();
            case SUNKEN -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.DROWNED.get();
            case TOMB -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.HUSK.get();
            case NEST -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SPIDER.get();
            case FUNGAL -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.SHROOM_WALKER.get();
            case CLOCKWORK -> io.github.sirschrolli.kingdomsatwar.registry.ModEntities.CLOCKWORK_SOLDIER.get();
        };
        Mob mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) {
            return;
        }
        // (er steht dicht hinter ihm, den Blick auf seinen Rücken)
        mob.snapTo(back.x, at.getY(), back.z, player.getYRot(), 0.0f);
        mob.setYHeadRot(player.getYRot());
        mob.setYBodyRot(player.getYRot());
        mob.setNoAi(true);
        mob.setPermanentlyInvulnerable(true);
        mob.setSilent(true);
        mob.addTag(SHADOW_TAG);
        level.addFreshEntity(mob);
        SHADOWS.add(new Shadow(mob, player.getUUID(), level.getGameTime() + 30));
        whisper(player, SoundEvents.ZOMBIE_AMBIENT, mob.position(), 0.7f, 0.6f);
    }

    private static void vanish(Mob mob) {
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY(0.5), mob.getZ(), 16, 0.25, 0.5, 0.25, 0.02);
            level.playSound(null, mob.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.8f, 0.6f);
        }
        mob.discard();
    }

    /**
     * Trügerische Zeichen: wo das Fallenfinder-Amulett Fallen zeigt, die es nicht gibt – an festen Stellen (sie flackern nicht hin und
     * her), etwa so viele wie echte. Die Farben wie die der echten.
     */
    public static List<DungeonTraps.Mark> fakeTraps(DungeonWorlds.Dungeon dungeon, ServerPlayer player, double radius) {
        List<DungeonTraps.Mark> out = new ArrayList<>();
        ServerLevel level = player.level();
        int r = (int) Math.ceil(radius);
        int[] colors = {0xC03030, 0xD08020, 0x8040C0, 0x30A0C0};
        int y0 = DungeonRealm.floorY(Math.max(0, DungeonRealm.floorOf(player.getY())));
        for (int gx = Math.floorDiv(player.getBlockX() - r, 5); gx <= Math.floorDiv(player.getBlockX() + r, 5); gx++) {
            for (int gz = Math.floorDiv(player.getBlockZ() - r, 5); gz <= Math.floorDiv(player.getBlockZ() + r, 5); gz++) {
                long hash = net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(dungeon.seed() ^ (long) gx * 0x9E3779B97F4A7C15L
                        ^ (long) gz * 0xC2B2AE3D27D4EB4FL ^ y0);
                if (Math.floorMod(hash, 7) != 0) {
                    continue;
                }
                int x = gx * 5 + (int) Math.floorMod(hash >>> 8, 5L);
                int z = gz * 5 + (int) Math.floorMod(hash >>> 16, 5L);
                BlockPos pos = new BlockPos(x, y0, z);
                if (pos.distToCenterSqr(player.position()) > radius * radius || !level.getBlockState(pos).isAir()
                        || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                    continue;
                }
                out.add(new DungeonTraps.Mark(new Vec3(x + 0.5, y0 + 0.05, z + 0.5), colors[(int) Math.floorMod(hash >>> 24, 4L)]));
            }
        }
        return out;
    }

    // =====================================================================================
    // Magie, Tränke, Essen
    // =====================================================================================

    /** Die Wirkungen, die ein saurer Trank stattdessen hat. */
    private static final List<Holder<MobEffect>> SOUR = List.of(MobEffects.SLOWNESS, MobEffects.WEAKNESS, MobEffects.NAUSEA, MobEffects.BLINDNESS,
            MobEffects.POISON, MobEffects.HUNGER, MobEffects.LEVITATION, MobEffects.SPEED, MobEffects.STRENGTH, MobEffects.REGENERATION,
            MobEffects.JUMP_BOOST, MobEffects.FIRE_RESISTANCE, MobEffects.INVISIBILITY, MobEffects.NIGHT_VISION, MobEffects.WATER_BREATHING,
            MobEffects.GLOWING);

    /** Leerer Magen: Wie satt war er, bevor er zu essen begann? */
    @SubscribeEvent
    static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().has(DataComponents.FOOD) && cursed(player, DungeonBane.EMPTY_STOMACH)) {
            MEALS.put(player.getUUID(), new Meal(player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
        }
    }

    /** Leerer Magen: Vom Essen bleibt die Hälfte. Saure Tränke: Jeder zweite wirkt anders. */
    @SubscribeEvent
    static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        List<DungeonBane> banes = curses(player);
        if (banes.isEmpty()) {
            return;
        }
        ItemStack used = event.getItem();
        if (banes.contains(DungeonBane.EMPTY_STOMACH) && used.has(DataComponents.FOOD)) {
            Meal before = MEALS.remove(player.getUUID());
            if (before != null) {
                FoodData food = player.getFoodData();
                float share = truth(player) ? 0.25f : 0.5f;
                int gained = food.getFoodLevel() - before.food();
                float filled = food.getSaturationLevel() - before.saturation();
                if (gained > 0) {
                    food.setFoodLevel(food.getFoodLevel() - Math.round(gained * share));
                }
                if (filled > 0.0f) {
                    food.setSaturation(food.getSaturationLevel() - filled * share);
                }
            }
        }
        if (banes.contains(DungeonBane.SOUR_POTIONS) && used.getItem() instanceof PotionItem
                && player.getRandom().nextInt(truth(player) ? 4 : 2) == 0) {
            sour(player, used.get(DataComponents.POTION_CONTENTS));
        }
    }

    /** Saure Tränke: Was der Trank tat, ist fort; er tut etwas anderes (Heilung schadet, Schaden heilt). */
    private static void sour(ServerPlayer player, @Nullable PotionContents contents) {
        if (contents == null) {
            return;
        }
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        boolean any = false;
        for (MobEffectInstance effect : contents.getAllEffects()) {
            Holder<MobEffect> type = effect.getEffect();
            if (type.value().isInstantaneous()) {
                Holder<MobEffect> other = type.is(MobEffects.INSTANT_HEALTH) ? MobEffects.INSTANT_DAMAGE : MobEffects.INSTANT_HEALTH;
                other.value().applyInstantaneousEffect(level, null, player, player, effect.getAmplifier(), 1.0);
            } else {
                player.removeEffect(type);
                Holder<MobEffect> swap = SOUR.get(random.nextInt(SOUR.size()));
                if (swap.is(type)) {
                    swap = SOUR.get((SOUR.indexOf(swap) + 1) % SOUR.size());
                }
                // (was schadet, schadet nicht lange – ein saurer Trank soll ärgern, nicht töten)
                int duration = swap.value().isBeneficial() ? effect.getDuration() : Math.min(effect.getDuration(), 200);
                player.addEffect(new MobEffectInstance(swap, Math.max(60, duration), 0));
            }
            any = true;
        }
        if (any) {
            say(player, "sour_potion", ChatFormatting.DARK_GREEN);
            level.playSound(null, player.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.8f, 0.6f);
        }
    }

    /** Stumme Glocken: Seelenglöckchen, Hörner und Kriegshörner bleiben stumm. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SoulChimeItem
                || stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.item.DragonHornItem
                || stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.item.sea.TideHornItem || stack.is(Items.GOAT_HORN))) {
            return;
        }
        Player player = event.getEntity();
        if (player.isCreative() || player.isSpectator() || !DungeonBane.under(player, DungeonBane.MUTE_BELLS)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (player instanceof ServerPlayer server) {
            server.level().playSound(null, server.blockPosition(), SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.8f, 0.5f);
            say(server, "mute_bells", ChatFormatting.GRAY);
        }
    }

    // =====================================================================================
    // Gegner
    // =====================================================================================

    /** Rachsucht (fällt ein Gegner, rasen die anderen im Raum) und Untote Wächter (der Wächter steht einmal wieder auf). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !DungeonWorlds.isRealm(level)) {
            return;
        }
        if (mob.entityTags().contains(DungeonFurnisher.BOSS_TAG) && !mob.entityTags().contains(DungeonBaneEvents.RISEN)) {
            DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(mob.getX()));
            int floor = DungeonWorlds.floorOf(mob);
            if (dungeon != null && dungeon.has(DungeonBane.UNDEAD_GUARDIANS) && floor >= 0 && floor < dungeon.plan().floors - 1) {
                event.setCanceled(true);
                mob.addTag(DungeonBaneEvents.RISEN);
                mob.removeAllEffects();
                mob.setHealth(mob.getMaxHealth() * 0.5f);
                level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY(0.5), mob.getZ(), 40, 0.5, 0.9, 0.5, 0.04);
                level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY(0.8), mob.getZ(), 12, 0.4, 0.6, 0.4, 0.02);
                level.playSound(null, mob.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 1.2f, 0.5f);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(40.0))) {
                    say(player, "undead_guardian", ChatFormatting.DARK_RED);
                }
                return;
            }
        }
        if (mob.entityTags().contains(DungeonFurnisher.MOB_TAG) && DungeonBaneEvents.hasAt(mob, DungeonBane.VENGEANCE)) {
            boolean any = false;
            for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(10.0, 4.0, 10.0),
                    m -> m != mob && m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG))) {
                MobEffectInstance strength = other.getEffect(MobEffects.STRENGTH);
                MobEffectInstance speed = other.getEffect(MobEffects.SPEED);
                other.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, strength == null ? 0 : Math.min(2, strength.getAmplifier() + 1), false, true));
                other.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, speed == null ? 0 : Math.min(1, speed.getAmplifier() + 1), false, true));
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, other.getX(), other.getY(1.1), other.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
                any = true;
            }
            if (any) {
                level.playSound(null, mob.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.5f, 1.4f);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(16.0))) {
                    say(player, "vengeance", ChatFormatting.RED);
                }
            }
        }
        // Verschlossene Treppe: War das der letzte Gegner einer Ebene, deren Wächter schon fiel?
        if (mob.entityTags().contains(DungeonFurnisher.MOB_TAG) && !mob.entityTags().contains(DungeonFurnisher.BOSS_TAG)) {
            DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).byIndex(DungeonRealm.index(mob.getX()));
            if (dungeon != null && dungeon.has(DungeonBane.LOCKED_STAIRS)) {
                DungeonWorlds.recheckStairs(level, dungeon, DungeonRealm.floorOf(mob.getY()));
            }
        }
    }

    /** Ein Biss (Lebendige Fässer und Töpfe): Schaden, ein Stoß zurück. */
    private static void bite(ServerPlayer player, BlockPos pos, String message) {
        ServerLevel level = player.level();
        level.playSound(null, pos, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.0f, 0.9f);
        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.2);
        player.hurtServer(level, DungeonTraps.trap(level), truth(player) ? 2.0f : 4.0f);
        Vec3 push = player.position().subtract(Vec3.atCenterOf(pos)).multiply(1.0, 0.0, 1.0);
        push = push.lengthSqr() < 1.0e-4 ? Vec3.ZERO : push.normalize().scale(0.6);
        player.setDeltaMovement(push.add(0.0, 0.3, 0.0));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        say(player, message, ChatFormatting.DARK_RED);
    }

    // =====================================================================================
    // Truhen, Fässer, Töpfe, Hebel
    // =====================================================================================

    /** Eine noch volle Truhe des Dungeons (nicht die verschlossene Schatztruhe). */
    private static boolean full(RandomizableContainerBlockEntity chest) {
        return chest.getLootTable() != null && chest.getLootTable() != io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.DUNGEON_LOCKED;
    }

    /** Hungrige Truhen, Blutpreis, Lebendige Fässer, Vertauschte Hebel – bevor sich etwas öffnet. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        List<DungeonBane> banes = curses(player);
        if (banes.isEmpty()) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos pos = event.getPos();
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof ChestBlockEntity chest && full(chest)) {
            CompoundTag data = chest.getPersistentData();
            if (banes.contains(DungeonBane.HUNGRY_CHESTS) && !data.getBooleanOr(FED, false)) {
                ItemStack food = player.getMainHandItem();
                if (!food.has(DataComponents.FOOD)) {
                    event.setCanceled(true);
                    level.playSound(null, pos, SoundEvents.HOGLIN_ANGRY, SoundSource.BLOCKS, 0.7f, 0.6f);
                    level.blockEvent(pos, level.getBlockState(pos).getBlock(), 1, 1);
                    say(player, "hungry_chest", ChatFormatting.GOLD);
                    return;
                }
                food.consume(1, player);
                data.putBoolean(FED, true);
                chest.setChanged();
                level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 1.0f, 0.6f);
                level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, food.isEmpty() ? Items.BREAD : food.getItem()),
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.05);
                say(player, "hungry_chest_fed", ChatFormatting.GOLD);
            }
            if (banes.contains(DungeonBane.BLOOD_PRICE) && !data.getBooleanOr(PAID, false)) {
                float price = truth(player) ? 1.0f : 2.0f;
                if (player.getHealth() <= price + 0.5f) {
                    event.setCanceled(true);
                    say(player, "blood_price_weak", ChatFormatting.DARK_RED);
                    return;
                }
                data.putBoolean(PAID, true);
                chest.setChanged();
                player.hurtServer(level, player.damageSources().magic(), price);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.1);
                say(player, "blood_price", ChatFormatting.DARK_RED);
            }
        } else if (entity instanceof BarrelBlockEntity barrel && banes.contains(DungeonBane.LIVING_BARRELS) && DungeonBaneEvents.mimic(pos)
                && !barrel.getPersistentData().getBooleanOr(DungeonBaneEvents.BITTEN, false)) {
            barrel.getPersistentData().putBoolean(DungeonBaneEvents.BITTEN, true);
            barrel.setChanged();
            event.setCanceled(true);
            bite(player, pos, "living_barrel");
        } else if (level.getBlockState(pos).is(Blocks.LEVER) && banes.contains(DungeonBane.SWAPPED_LEVERS)) {
            lever(player, pos);
        }
    }

    /** Mageres Erbe: Wird eine volle Truhe geöffnet, ist die Hälfte darin fort (zuletzt, nach allen anderen). */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onOpenLast(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !cursed(player, DungeonBane.MEAGER_INHERITANCE)) {
            return;
        }
        if (!(player.level().getBlockEntity(event.getPos()) instanceof ChestBlockEntity chest)) {
            return;
        }
        CompoundTag data = chest.getPersistentData();
        if (data.getBooleanOr(MEAGER, false) || !(full(chest) || data.getBooleanOr(DungeonBaneEvents.RICH, false))) {
            return;
        }
        data.putBoolean(MEAGER, true);
        if (chest.getLootTable() != null) {
            chest.unpackLootTable(player);
        }
        halve(chest, event.getPos().asLong(), truth(player));
    }

    /** Nimmt einer Truhe die Hälfte ihrer Stapel (mit dem Talisman ein Viertel) – welche, entscheidet der Ort. */
    public static void halve(net.minecraft.world.Container chest, long seed, boolean weak) {
        List<Integer> full = new ArrayList<>();
        for (int k = 0; k < chest.getContainerSize(); k++) {
            if (!chest.getItem(k).isEmpty()) {
                full.add(k);
            }
        }
        net.minecraft.util.Util.shuffle(full, RandomSource.create(seed ^ 0x3EA6E1L));
        int gone = weak ? full.size() / 4 : full.size() / 2;
        for (int k = 0; k < gone; k++) {
            chest.setItem(full.get(k), ItemStack.EMPTY);
        }
        chest.setChanged();
    }

    /** Lebendige Töpfe: Wer einen Topf zerschlägt, den beißt mancher. */
    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (event.getState().is(Blocks.DECORATED_POT) && event.getBreaker() instanceof ServerPlayer player && DungeonBaneEvents.mimic(event.getPos())
                && cursed(player, DungeonBane.LIVING_BARRELS)) {
            bite(player, event.getPos(), "living_pot");
        }
    }

    /** Vertauschte Hebel: Ein Hebel öffnet (oder schließt) die Tür im nächsten Raum mit einem Hebel – nie die eigene. */
    private static void lever(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        Room here = DungeonRealm.room(plan, dungeon.index(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (here == null) {
            return;
        }
        List<Room> rooms = new ArrayList<>();
        for (Room room : plan.rooms(here.floor)) {
            if (DungeonFurnisher.leverRoom(room)) {
                rooms.add(room);
            }
        }
        int k = rooms.indexOf(here);
        if (k < 0 || rooms.isEmpty()) {
            return;
        }
        Room target = rooms.get((k + 1) % rooms.size());
        BlockPos door = nicheDoor(level, dungeon, target);
        if (door == null) {
            return;
        }
        BlockState state = level.getBlockState(door);
        if (state.getBlock() instanceof DoorBlock block) {
            block.setOpen(null, level, state, door, !block.isOpen(state));
            level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.7f);
            level.sendParticles(ParticleTypes.ENCHANT, door.getX() + 0.5, door.getY() + 1.2, door.getZ() + 0.5, 30, 0.4, 0.8, 0.4, 0.5);
        }
        whisper(player, SoundEvents.IRON_DOOR_OPEN, player.position().add(player.getLookAngle().scale(-6.0)), 0.5f, 0.6f);
        say(player, target == here ? "swapped_lever_self" : "swapped_lever", ChatFormatting.GRAY);
    }

    /** Die eiserne Tür der Nische eines Raums (Fuß der Tür) – oder {@code null}, wenn der Raum noch nicht steht. */
    public static @Nullable BlockPos nicheDoor(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        for (int x = DungeonBuilder.x0(room); x <= DungeonBuilder.x1(room); x++) {
            for (int z = DungeonBuilder.z0(room); z <= DungeonBuilder.z1(room); z++) {
                boolean edge = x == DungeonBuilder.x0(room) || x == DungeonBuilder.x1(room) || z == DungeonBuilder.z0(room) || z == DungeonBuilder.z1(room);
                if (!edge) {
                    continue;
                }
                BlockPos pos = new BlockPos(corner.getX() + x, y0, corner.getZ() + z);
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.IRON_DOOR) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    return pos;
                }
            }
        }
        return null;
    }

    // =====================================================================================
    // Beute
    // =====================================================================================

    /** Ist das Gold (Barren, Nuggets, Blöcke, Münzen, Vergoldetes)? */
    static boolean gold(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("gold");
    }

    /** Verfluchtes Gold: Wer Gold aus den Truhen trägt, den brennt es einmal je Minute. */
    private static void burn(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        boolean any = false;
        for (int k = 0; k < inventory.getContainerSize() && !any; k++) {
            ItemStack stack = inventory.getItem(k);
            any = gold(stack) && DungeonLoot.marked(stack);
        }
        if (!any) {
            return;
        }
        ServerLevel level = player.level();
        // (ein Zauber, kein Feuer: Feuerschutz hilft nicht, und es brennt auch, wo Feuer keinen Schaden tut)
        player.hurtServer(level, player.damageSources().magic(), truth(player) ? 1.0f : 2.0f);
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(0.5), player.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        level.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY(0.6), player.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
        say(player, "cursed_gold", ChatFormatting.GOLD);
    }

    /** Brüchige Schätze: ein Stück der Beute aus dem Dungeon zerfällt. */
    private static void crumble(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<Integer> loot = new ArrayList<>();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (DungeonLoot.marked(stack) && !SpoilsEvents.graveRest(stack)) {
                loot.add(k);
            }
        }
        if (loot.isEmpty()) {
            return;
        }
        ItemStack stack = inventory.getItem(loot.get(player.getRandom().nextInt(loot.size())));
        Component name = stack.getHoverName();
        ServerLevel level = player.level();
        level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), player.getX(), player.getY(0.7),
                player.getZ(), 12, 0.25, 0.25, 0.25, 0.05);
        stack.shrink(1);
        level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
        say(player, "brittle", ChatFormatting.GRAY, name);
    }

    /** Katzengold (beim Hinausgehen, bevor die Beute ihm gehört): Die Hälfte der Goldbarren aus den Truhen war Kupfer. */
    public static void foolsGold(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int copper = 0;
        RandomSource random = player.getRandom();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.is(Items.GOLD_INGOT) && DungeonLoot.marked(stack)) {
                int fake = stack.getCount() / 2 + (stack.getCount() % 2 == 1 && random.nextBoolean() ? 1 : 0);
                stack.shrink(fake);
                copper += fake;
            }
        }
        if (copper > 0) {
            ItemStack bars = new ItemStack(Items.COPPER_INGOT, copper);
            if (!inventory.add(bars)) {
                player.spawnAtLocation(player.level(), bars);
            }
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.fools_gold", copper).withStyle(ChatFormatting.GOLD));
        }
    }

    // =====================================================================================
    // Knochenhände, Sanduhr
    // =====================================================================================

    /** Knochenhände: Ab und zu greifen Hände aus dem Boden und halten fest (zweieinhalb Sekunden, mit dem Talisman halb so lang). */
    private static void bones(ServerPlayer player, RandomSource random) {
        UUID id = player.getUUID();
        ServerLevel level = player.level();
        long time = level.getGameTime();
        Long until = HELD.get(id);
        BlockParticleOption bone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
        if (until != null) {
            if (time >= until) {
                HELD.remove(id);
                modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.BONE_HANDS, 0.0);
                modify(player, Attributes.JUMP_STRENGTH, DungeonBane.BONE_HANDS, 0.0);
                level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_STEP, SoundSource.HOSTILE, 0.8f, 0.6f);
            } else {
                level.sendParticles(bone, player.getX(), player.getY() + 0.2, player.getZ(), 6, 0.3, 0.15, 0.3, 0.05);
            }
            return;
        }
        if (player.onGround() && !player.isInWater() && player.getDeltaMovement().horizontalDistanceSqr() > 1.0e-3 && random.nextInt(60) == 0) {
            HELD.put(id, time + (truth(player) ? 25 : 50));
            modify(player, Attributes.MOVEMENT_SPEED, DungeonBane.BONE_HANDS, -1.0);
            modify(player, Attributes.JUMP_STRENGTH, DungeonBane.BONE_HANDS, -1.0);
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            level.sendParticles(bone, player.getX(), player.getY() + 0.1, player.getZ(), 30, 0.4, 0.1, 0.4, 0.15);
            level.sendParticles(ParticleTypes.WHITE_ASH, player.getX(), player.getY() + 0.3, player.getZ(), 20, 0.4, 0.3, 0.4, 0.02);
            level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.HOSTILE, 1.0f, 0.5f);
            level.playSound(null, player.blockPosition(), SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 1.0f, 0.7f);
            say(player, "bone_hands", ChatFormatting.WHITE);
        }
    }

    // =====================================================================================
    // Jeden Tick: Falltüren, verhexte Türen
    // =====================================================================================

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        if (DungeonBane.under(player, DungeonBane.TRAPDOORS)) {
            trapdoor(player);
        }
        if (DungeonBane.under(player, DungeonBane.HEXED_DOORS)) {
            hex(player);
        }
    }

    /** Falltüren: Wer auf eine Falltür im Boden tritt, unter dem klappt sie weg – und alle, die zu ihr gehören. */
    private static void trapdoor(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos below = player.getOnPos();
        BlockState state = level.getBlockState(below);
        if (!state.is(Blocks.IRON_TRAPDOOR) || state.getValue(TrapDoorBlock.OPEN)) {
            return;
        }
        // die ganze Falle (alle eisernen Falltüren, die aneinanderliegen)
        List<BlockPos> open = new ArrayList<>();
        List<BlockPos> todo = new ArrayList<>(List.of(below.immutable()));
        Set<Long> seen = new HashSet<>();
        while (!todo.isEmpty() && open.size() < 16) {
            BlockPos pos = todo.removeLast();
            if (!seen.add(pos.asLong())) {
                continue;
            }
            BlockState at = level.getBlockState(pos);
            if (!at.is(Blocks.IRON_TRAPDOOR) || at.getValue(TrapDoorBlock.OPEN)) {
                continue;
            }
            open.add(pos);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                todo.add(pos.relative(dir));
            }
        }
        for (BlockPos pos : open) {
            level.setBlock(pos, level.getBlockState(pos).setValue(TrapDoorBlock.OPEN, true), Block.UPDATE_ALL);
        }
        level.playSound(null, below, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.2f, 0.6f);
        level.playSound(null, below, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8f, 0.7f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), below.getX() + 0.5, below.getY() + 1.0,
                below.getZ() + 0.5, 20, 0.6, 0.1, 0.6, 0.1);
    }

    /**
     * Verhexte Türen: Geht der Spieler durch einen verhexten Bogen (jeder dritte, nach seinem Ort), steht er nicht im Nachbarraum, sondern in
     * einem ganz anderen Raum derselben Ebene. Danach ist er eine halbe Minute lang vor dem nächsten Hexenwerk sicher.
     */
    private static void hex(ServerPlayer player) {
        ServerLevel level = player.level();
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        Room room = DungeonRealm.room(plan, dungeon.index(), player.getX(), player.getY() + 0.1, player.getZ());
        UUID id = player.getUUID();
        Integer before = room == null ? null : ROOM.put(id, room.id);
        if (room == null || before == null || before == room.id) {
            return;
        }
        Room from = before >= 0 && before < plan.rooms().size() ? plan.rooms().get(before) : null;
        Long cool = HEXED.get(id);
        long time = level.getGameTime();
        if (from == null || from.floor != room.floor || cool != null && time - cool < 600 || !hexed(plan, from, room)) {
            return;
        }
        List<Room> targets = new ArrayList<>();
        for (Room other : plan.rooms(room.floor)) {
            if (other != room && other != from && dungeon.built(other) && (other.kind == Kind.CHAMBER || other.kind == Kind.GUARD
                    || other.kind == Kind.HALL || other.kind == Kind.PASSAGE || other.kind == Kind.TRAP || other.kind == Kind.TREASURE
                    || other.kind == Kind.SHRINE)) {
                targets.add(other);
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        Room target = targets.get(player.getRandom().nextInt(targets.size()));
        BlockPos spot = DungeonGroupCurses.spot(level, dungeon, target);
        if (spot == null) {
            return;
        }
        HEXED.put(id, time);
        ROOM.put(id, target.id);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(1.0), player.getZ(), 30, 0.3, 0.8, 0.3, 0.1);
        player.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        player.resetFallDistance();
        level.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.5f);
        say(player, "hexed_door", ChatFormatting.LIGHT_PURPLE);
    }

    /** Ist der Bogen zwischen diesen beiden Räumen verhext (jeder dritte, nach seinem Ort; nie zur Halle eines Wächters)? */
    static boolean hexed(DungeonPlan plan, Room a, Room b) {
        if (a.kind == Kind.LAIR || b.kind == Kind.LAIR || a.kind == Kind.BOSS || b.kind == Kind.BOSS || a.kind == Kind.STAIRS || b.kind == Kind.STAIRS
                || a.kind == Kind.LANDING || b.kind == Kind.LANDING || a.kind == Kind.START || b.kind == Kind.START) {
            return false;
        }
        for (int i = a.i0; i <= a.i1; i++) {
            for (int j = a.j0; j <= a.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int ni = i + dir.getStepX();
                    int nj = j + dir.getStepZ();
                    if (b.covers(ni, nj) && plan.link(a.floor, i, j, dir) == Link.ARCH) {
                        int key = Math.min(i, ni) * 131 + Math.min(j, nj) * 31 + (dir.getAxis() == Direction.Axis.X ? 7 : 0) + a.floor * 977;
                        return Math.floorMod(key * 0x9E3779B1, 3) == 0;
                    }
                }
            }
        }
        return false;
    }

    // =====================================================================================
    // Flut
    // =====================================================================================

    /** Eine Flut in einem Raum: zuerst fallen Gitter in die Bögen, dann steigt das Wasser zwei Blöcke hoch, später fließt es ab. */
    private static final class Flood {
        final ServerLevel level;
        final DungeonWorlds.Dungeon dungeon;
        final Room room;
        final long start;
        int stage;

        Flood(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room, long start) {
            this.level = level;
            this.dungeon = dungeon;
            this.room = room;
            this.start = start;
        }
    }

    /** Läuft dieser Raum voll (jeder dritte Raum mit Gegnern oder Fallen; nicht auf Inseln über dem Abgrund)? */
    static boolean floodRoom(DungeonPlan plan, Room room) {
        return plan.shape != DungeonShape.ISLANDS && (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.HALL
                || room.kind == Kind.TRAP || room.kind == Kind.TREASURE) && Math.floorMod(room.id * 7 + 2, 3) == 0;
    }

    private static void flood(ServerPlayer player) {
        ServerLevel level = player.level();
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(level.getServer()).at(player);
        if (dungeon == null) {
            return;
        }
        Room room = DungeonRealm.room(dungeon.plan(), dungeon.index(), player.getX(), player.getY() + 0.1, player.getZ());
        if (room == null || !floodRoom(dungeon.plan(), room) || !inside(dungeon, room).contains(player.position())) {
            return;
        }
        long key = (long) dungeon.index() << 20 | room.id;
        if (!FLOODED.add(key)) {
            return;
        }
        FLOODS.add(new Flood(level, dungeon, room, level.getGameTime()));
    }

    /** Der Innenraum (Weltkoordinaten, ohne die Mauern). */
    private static AABB inside(DungeonWorlds.Dungeon dungeon, Room room) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int y0 = DungeonRealm.floorY(room.floor);
        return new AABB(corner.getX() + DungeonBuilder.x0(room) + 1, y0 - 1, corner.getZ() + DungeonBuilder.z0(room) + 1,
                corner.getX() + DungeonBuilder.x1(room), y0 + DungeonBuilder.height(room), corner.getZ() + DungeonBuilder.z1(room));
    }

    /** Die Öffnungen aller Bögen des Raums (Weltkoordinaten). */
    private static List<List<BlockPos>> arches(DungeonWorlds.Dungeon dungeon, Room room) {
        DungeonPlan plan = dungeon.plan();
        List<List<BlockPos>> out = new ArrayList<>();
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && plan.link(room.floor, i, j, dir) == Link.ARCH) {
                        out.add(DungeonBuilder.opening(dungeon.index(), room.floor, i, j, dir, Link.ARCH));
                    }
                }
            }
        }
        return out;
    }

    /** Ein Schritt der Fluten (jeden Tick): Gitter, Wasser, Wasser, Abfluss. Gibt zurück, ob sie vorbei ist. */
    private static boolean step(Flood flood) {
        ServerLevel level = flood.level;
        long age = level.getGameTime() - flood.start;
        Room room = flood.room;
        AABB box = inside(flood.dungeon, room);
        int y0 = DungeonRealm.floorY(room.floor);
        switch (flood.stage) {
            case 0 -> {
                for (List<BlockPos> hole : arches(flood.dungeon, room)) {
                    for (BlockPos pos : hole) {
                        if (level.getBlockState(pos).isAir() && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                            level.setBlock(pos, Block.updateFromNeighbourShapes(Blocks.IRON_BARS.defaultBlockState(), level, pos), Block.UPDATE_ALL);
                        }
                    }
                }
                BlockPos middle = BlockPos.containing(box.getCenter());
                level.playSound(null, middle, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.4f, 0.6f);
                level.playSound(null, middle, SoundEvents.AMBIENT_UNDERWATER_ENTER, SoundSource.BLOCKS, 1.4f, 0.6f);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box)) {
                    say(player, "flood", ChatFormatting.AQUA);
                }
                flood.stage = 1;
            }
            case 1, 2 -> {
                if (age >= (flood.stage == 1 ? 60 : 140)) {
                    int lowest = flood.stage == 1 ? y0 - 3 : y0 + 1;
                    int highest = flood.stage == 1 ? y0 : y0 + 1;
                    fill(level, box, lowest, highest);
                    level.playSound(null, BlockPos.containing(box.getCenter()), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.5f, 0.5f);
                    flood.stage++;
                }
            }
            default -> {
                if (age >= 740) {
                    drain(flood);
                    return true;
                }
            }
        }
        return false;
    }

    /** Das Wasser fließt ab, die Gitter heben sich. */
    private static void drain(Flood flood) {
        ServerLevel level = flood.level;
        AABB box = inside(flood.dungeon, flood.room);
        int y0 = DungeonRealm.floorY(flood.room.floor);
        for (BlockPos pos : BlockPos.betweenClosed((int) box.minX, y0 - 3, (int) box.minZ, (int) box.maxX - 1, y0 + 1, (int) box.maxZ - 1)) {
            if (level.getBlockState(pos).is(Blocks.WATER)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (List<BlockPos> hole : arches(flood.dungeon, flood.room)) {
            for (BlockPos pos : hole) {
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.IRON_BARS)) {
                    level.levelEvent(2001, pos, Block.getId(state));
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        BlockPos middle = BlockPos.containing(box.getCenter());
        level.playSound(null, middle, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4f, 0.7f);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box.inflate(4.0))) {
            say(player, "flood_drained", ChatFormatting.AQUA);
        }
    }

    /**
     * Bevor die Welt schließt (seit 1.0 Beta 16): Jede laufende Flut fließt gleich ab. Sonst stünde das Wasser beim nächsten Laden für
     * immer im Raum, und wer darin war, käme durch die Gitter nicht mehr hinaus.
     */
    @SubscribeEvent
    static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        FLOODS.removeIf(flood -> {
            drain(flood);
            return true;
        });
    }

    /** Für die Spieltests: Die Fluten dieses Dungeons fließen sofort ab (wie beim Schließen der Welt). */
    public static void drainNow(DungeonWorlds.Dungeon dungeon) {
        FLOODS.removeIf(flood -> {
            if (flood.dungeon.index() != dungeon.index()) {
                return false;
            }
            drain(flood);
            return true;
        });
    }

    /** Wasser in jede Luft des Innenraums von {@code lowest} bis {@code highest} (ohne Nachbarn zu wecken: es fließt nicht fort). */
    private static void fill(ServerLevel level, AABB box, int lowest, int highest) {
        for (BlockPos pos : BlockPos.betweenClosed((int) box.minX, lowest, (int) box.minZ, (int) box.maxX - 1, highest, (int) box.maxZ - 1)) {
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    // =====================================================================================
    // Der Takt des Servers
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        now = event.getServer().overworld().getGameTime();
        if (!SHADOWS.isEmpty()) {
            Iterator<Shadow> it = SHADOWS.iterator();
            while (it.hasNext()) {
                Shadow shadow = it.next();
                Mob mob = shadow.mob();
                ServerPlayer owner = event.getServer().getPlayerList().getPlayer(shadow.owner());
                boolean seen = false;
                if (owner != null && owner.level() == mob.level()) {
                    Vec3 to = mob.position().add(0.0, 1.0, 0.0).subtract(owner.getEyePosition());
                    seen = to.lengthSqr() > 1.0e-4 && owner.getLookAngle().dot(to.normalize()) > 0.55;
                }
                if (mob.isRemoved() || seen || mob.level().getGameTime() >= shadow.until() || owner == null) {
                    if (!mob.isRemoved()) {
                        vanish(mob);
                    }
                    it.remove();
                }
            }
        }
        if (!FLOODS.isEmpty()) {
            FLOODS.removeIf(DungeonCurses::step);
        }
        // die Totenpriester heilen alle zwei Sekunden, wer um sie steht
        if (event.getServer().getTickCount() % 40 == 0) {
            priests(event.getServer());
        }
    }

    /** Totenpriester: Jeder heilt die Gegner um sich (acht Blöcke) – sichtbar, ein Faden aus Seelenlicht zu jedem. */
    private static void priests(net.minecraft.server.MinecraftServer server) {
        Set<Mob> done = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level) || !DungeonWorlds.isRealm(level) || !DungeonBaneEvents.hasAt(player, DungeonBane.DEATH_PRIEST)) {
                continue;
            }
            for (Mob priest : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0),
                    m -> m.isAlive() && m.entityTags().contains(PRIEST_TAG))) {
                if (!done.add(priest)) {
                    continue;
                }
                boolean any = false;
                for (Mob other : level.getEntitiesOfClass(Mob.class, priest.getBoundingBox().inflate(8.0),
                        m -> m != priest && m.isAlive() && m.entityTags().contains(DungeonFurnisher.MOB_TAG) && m.getHealth() < m.getMaxHealth())) {
                    other.heal(3.0f);
                    Vec3 from = priest.position().add(0.0, priest.getBbHeight() * 0.8, 0.0);
                    Vec3 to = other.position().add(0.0, other.getBbHeight() * 0.6, 0.0);
                    // (dicht genug, dass es ein Faden ist – vier Flämmchen je Block)
                    int parts = Math.max(8, (int) Math.ceil(from.distanceTo(to) * 4.0));
                    for (int k = 1; k < parts; k++) {
                        Vec3 at = from.lerp(to, k / (double) parts);
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
                    }
                    level.sendParticles(ParticleTypes.HEART, to.x, to.y + 0.4, to.z, 1, 0.2, 0.1, 0.2, 0.0);
                    any = true;
                }
                if (any) {
                    level.playSound(null, priest.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 0.6f, 0.7f);
                }
            }
        }
    }

    /** Für die Spieltests: alles vergessen, was in den Fluten und Schatten noch läuft. */
    public static void reset() {
        FLOODS.clear();
        FLOODED.clear();
        SHADOWS.clear();
    }

    /** Für die Spieltests: Flut sofort in diesem Raum (statt erst, wenn jemand hineingeht). */
    public static void floodNow(ServerLevel level, DungeonWorlds.Dungeon dungeon, Room room) {
        FLOODED.add((long) dungeon.index() << 20 | room.id);
        FLOODS.add(new Flood(level, dungeon, room, level.getGameTime()));
    }

    /** Für die Spieltests: wie viele Fluten laufen. */
    public static int floods() {
        return FLOODS.size();
    }

    /** Für die Spieltests: das verfluchte Gold brennt jetzt (sonst einmal je Minute). */
    public static void burnNow(ServerPlayer player) {
        burn(player);
    }

    /** Für die Spieltests: ein Stück Beute zerfällt jetzt (sonst bei manchem harten Treffer). */
    public static void crumbleNow(ServerPlayer player) {
        crumble(player);
    }

    /** Für die Spieltests: Der Sand der Sanduhr ist jetzt verronnen (seit 3.2.13 für den ganzen Dungeon: er stürzt ein). */
    public static void expireNow(ServerPlayer player) {
        DungeonWorlds worlds = DungeonWorlds.of(player.level().getServer());
        DungeonWorlds.Dungeon dungeon = worlds.at(player);
        if (dungeon != null) {
            DungeonCollapse.close(player.level(), worlds, dungeon);
        }
    }
}
