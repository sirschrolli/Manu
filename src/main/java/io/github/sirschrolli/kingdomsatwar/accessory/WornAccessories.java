package io.github.sirschrolli.kingdomsatwar.accessory;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Das getragene Zubehör (seit 2.0): Anlegen, Wirkungen, Tod.
 *
 * <ul>
 *     <li><b>Werte</b> – jede Wirkung mit einem Wert des Spielers (Schaden, Leben, Tempo …) wird als dauerhafte Steigerung
 *     gesetzt, sobald sich das Zubehör ändert, beim Anmelden, Wiedererscheinen und Weltenwechsel und vorsichtshalber jede
 *     Sekunde (dauerhaft, damit die zusätzlichen Herzen das Abmelden überstehen).</li>
 *     <li><b>Sonderwirkungen</b> – Nachtsicht (unsichtbar, ohne Symbol), Heilung (ein Herz alle acht Sekunden), Magnet
 *     (zieht liegende Gegenstände heran; beim Schleichen nicht), Feuerschutz, Lebensraub und Dornen.</li>
 *     <li><b>Tod</b> – das Zubehör fällt wie das Inventar zu Boden (mit „keepInventory“ bleibt es). In einer Kampfdimension
 *     gilt, was dort für das Inventar gilt: verloren – oder, beim Unsterblichen, behalten.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WornAccessories {
    /** Wie viel Lebensraub höchstens je Treffer heilt (ein Herz). */
    public static final float LIFESTEAL_MAX = 2.0f;
    /** Wie viel das Herzamulett heilt (ein Herz) und wie oft (alle acht Sekunden). */
    public static final float REGENERATION_AMOUNT = 2.0f;
    public static final int REGENERATION_TICKS = 160;

    private WornAccessories() {}

    public static Worn of(Player player) {
        return player.getData(ModAttachments.ACCESSORIES);
    }

    /** Trägt der Spieler dieses Teil (an irgendeinem Platz)? Seit 3.2.10: Unter dem Fluch der verfluchten Ringe wirkt keines. */
    public static boolean wears(Player player, Accessory accessory) {
        if (cursed(player)) {
            return false;
        }
        for (ItemStack stack : of(player).stacks()) {
            if (stack.getItem() instanceof AccessoryItem item && item.accessory() == accessory) {
                return true;
            }
        }
        return false;
    }

    /** Seit 3.2.10: Steht der Spieler im Dungeon unter dem Fluch der verfluchten Ringe (dann wirkt kein Zubehör – weder Werte noch Kräfte)? */
    public static boolean cursed(Player player) {
        return io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane.under(player, io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane.CURSED_RINGS);
    }

    /** Setzt das Zubehör (wird an alle verschickt, die den Spieler sehen) und passt auf dem Server die Werte an. */
    public static void set(Player player, Worn worn) {
        boolean hadBackpack = back(player).getItem() instanceof io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
        player.setData(ModAttachments.ACCESSORIES, worn);
        if (player instanceof ServerPlayer server) {
            apply(server);
            // eben aufgesetzt: wie man ihn öffnet (Taste B oder der Knopf im Inventar)
            if (!hadBackpack && back(player).getItem() instanceof io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem) {
                server.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.kingdomsatwar.backpack.worn",
                        net.minecraft.network.chat.Component.keybind("key.kingdomsatwar.backpack")
                                .withStyle(net.minecraft.ChatFormatting.GOLD)).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }
    }

    /** Was auf dem Rücken hängt (ein Rucksack oder nichts). */
    public static ItemStack back(Player player) {
        return of(player).get(AccessorySlot.BACK.first());
    }

    /** Nimmt alles Zubehör weg (etwa beim Verlust aller Habe in einer Kampfdimension). */
    public static void clear(Player player) {
        if (!of(player).isEmpty()) {
            set(player, Worn.EMPTY);
        }
    }

    /** Ist das eine Kampfdimension (Arkane Sphäre oder Bossarena)? Dort gilt für das Zubehör, was für das Inventar gilt. */
    public static boolean combatDimension(ServerLevel level) {
        return io.github.sirschrolli.kingdomsatwar.arena.ArcaneSphere.is(level) || io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.isArena(level);
    }

    /**
     * Legt an, was der Spieler in der Hand hält: auf den ersten freien Platz seiner Art; sind alle belegt, tauscht es mit dem
     * ersten (das alte Teil kommt in die Hand). Gibt zurück, ob etwas angelegt wurde.
     */
    public static boolean equipFromHand(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        AccessorySlot type = AccessorySlot.of(held);
        if (type == null) {
            return false;
        }
        Worn worn = of(player);
        int target = -1;
        for (int i = type.first(); i < type.first() + type.count(); i++) {
            if (worn.get(i).isEmpty()) {
                target = i;
                break;
            }
        }
        boolean swap = target < 0;
        if (swap) {
            target = type.first();
        }
        ItemStack old = worn.get(target);
        ItemStack piece = player.hasInfiniteMaterials() ? held.copyWithCount(1) : held.split(1);
        set(player, worn.with(target, piece));
        if (swap && !old.isEmpty()) {
            if (held.isEmpty()) {
                player.setItemInHand(hand, old);
            } else if (!player.getInventory().add(old)) {
                player.drop(old, false, Prediction.SERVER_ONLY);
            }
        }
        sound(player, type);
        return true;
    }

    /** Der Klang des Anlegens: Leder für Gürtel und Rucksack, Metall für Schmuck. */
    public static void sound(Player player, AccessorySlot type) {
        Holder<SoundEvent> sound = type == AccessorySlot.BELT || type == AccessorySlot.BACK ? SoundEvents.ARMOR_EQUIP_LEATHER : SoundEvents.ARMOR_EQUIP_GOLD;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound.value(), SoundSource.PLAYERS, 0.8f,
                1.0f + player.getRandom().nextFloat() * 0.2f);
    }

    // =====================================================================================
    // Werte
    // =====================================================================================

    /** Setzt die Steigerungen der Werte nach dem getragenen Zubehör (gleiche Teile zählen einmal). */
    public static void apply(ServerPlayer player) {
        Map<AccessoryStat, Double> totals = cursed(player) ? Map.of() : of(player).totals();
        for (AccessoryStat stat : AccessoryStat.values()) {
            Holder<Attribute> attribute = stat.attribute();
            AttributeModifier.Operation operation = stat.operation();
            if (attribute == null || operation == null) {
                continue;
            }
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            double amount = totals.getOrDefault(stat, 0.0);
            AttributeModifier current = instance.getModifier(stat.modifierId());
            if (Math.abs(amount) < 1e-9) {
                if (current != null) {
                    instance.removeModifier(stat.modifierId());
                }
            } else if (current == null || current.amount() != amount || current.operation() != operation) {
                instance.addOrReplacePermanentModifier(new AttributeModifier(stat.modifierId(), amount, operation));
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            apply(player);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            apply(player);
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            apply(player);
        }
    }

    // =====================================================================================
    // Sonderwirkungen
    // =====================================================================================

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) {
            tick(player);
        }
    }

    /** Ein Tick des Zubehörs: Magnet jeden Tick, Werte und Nachtsicht jede Sekunde, Heilung alle acht Sekunden. */
    public static void tick(ServerPlayer player) {
        Worn worn = of(player);
        if (player.tickCount % 20 == 7) {
            apply(player);
            nightVision(player, worn.total(AccessoryStat.NIGHT_VISION) > 0.0);
        }
        if (worn.isEmpty()) {
            return;
        }
        double magnet = worn.total(AccessoryStat.MAGNET);
        if (magnet > 0.0) {
            magnet(player, magnet);
        }
        if (player.tickCount % REGENERATION_TICKS == 0 && worn.total(AccessoryStat.REGENERATION) > 0.0
                && player.getHealth() < player.getMaxHealth()) {
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + REGENERATION_AMOUNT));
        }
    }

    /**
     * Das Mondamulett: Nachtsicht ohne Ende (im Inventar mit ∞), ohne Symbol und ohne Partikel – solange es getragen wird; wird
     * es abgelegt, endet sie gleich. (Ein Trank der Nachtsicht bleibt unberührt.)
     */
    private static void nightVision(ServerPlayer player, boolean on) {
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = current != null && current.isInfiniteDuration() && current.isAmbient() && !current.isVisible();
        if (on) {
            if (!ours) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false));
            }
        } else if (ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /**
     * Der Magnetreif: zieht liegende Gegenstände im Umkreis heran (nicht beim Schleichen und nicht, was gerade erst geworfen
     * wurde – das hat noch seine Aufhebe-Sperre).
     */
    static void magnet(ServerPlayer player, double radius) {
        if (player.isShiftKeyDown() || player.isSpectator()) {
            return;
        }
        Vec3 target = player.position().add(0.0, player.getBbHeight() * 0.4, 0.0);
        AABB box = player.getBoundingBox().inflate(radius);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !e.hasPickUpDelay())) {
            Vec3 delta = target.subtract(item.position());
            double distance = delta.length();
            if (distance > radius || distance < 0.25) {
                continue;
            }
            double power = 1.0 - distance / radius;
            item.setDeltaMovement(item.getDeltaMovement().scale(0.75).add(delta.normalize().scale(0.05 + power * power * 0.14)));
            item.needsSync = true;
        }
    }

    /** Das Glutamulett: weniger Schaden durch Feuer und Lava. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().is(DamageTypeTags.IS_FIRE)) {
            double fire = of(player).total(AccessoryStat.FIRE_DAMAGE);
            if (fire < 0.0) {
                event.setAmount((float) (event.getAmount() * Math.max(0.0, 1.0 + fire)));
            }
        }
    }

    /** Lebensraub (Ring des Vampirs) und Dornen (Dornenreif) – beides nur im Nahkampf. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        float dealt = event.getInflictedDamage();
        if (dealt <= 0.0f) {
            return;
        }
        DamageSource source = event.getSource();
        LivingEntity victim = event.getEntity();
        if (source.getEntity() instanceof ServerPlayer attacker && source.getDirectEntity() == attacker && victim != attacker && attacker.isAlive()) {
            double steal = of(attacker).total(AccessoryStat.LIFESTEAL);
            if (steal > 0.0) {
                float heal = (float) Math.min(LIFESTEAL_MAX, dealt * steal);
                if (heal > 0.01f) {
                    attacker.setHealth(Math.min(attacker.getMaxHealth(), attacker.getHealth() + heal));
                }
            }
        }
        if (victim instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker != player && attacker.isAlive() && !source.is(DamageTypes.THORNS) && player.level() instanceof ServerLevel level) {
            double thorns = of(player).total(AccessoryStat.THORNS);
            if (thorns > 0.0) {
                attacker.hurtServer(level, player.damageSources().thorns(player), (float) Math.max(1.0, dealt * thorns));
            }
        }
    }

    // =====================================================================================
    // Tod
    // =====================================================================================

    /** Beim Tod fällt das Zubehör mit dem Inventar zu Boden (außer mit „keepInventory“ und in Kampfdimensionen). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level && !keepsOnDeath(level)) {
            dropAll(player, event.getDrops());
        }
    }

    /**
     * Bleibt das Zubehör beim Tod hier am Spieler? Mit „keepInventory“ ja; in einer Kampfdimension entscheidet die
     * Kampfdimension (alles verloren, oder der Unsterbliche behält alles) – auch dann fällt nichts zu Boden.
     */
    public static boolean keepsOnDeath(ServerLevel level) {
        return level.getGameRules().get(GameRules.KEEP_INVENTORY) || combatDimension(level);
    }

    /** Wirft alles Zubehör ab (zu den Gegenständen, die beim Tod fallen) – danach trägt der Spieler nichts mehr. */
    public static void dropAll(ServerPlayer player, java.util.Collection<ItemEntity> drops) {
        Worn worn = of(player);
        if (worn.isEmpty()) {
            return;
        }
        for (ItemStack stack : worn.stacks()) {
            if (!stack.isEmpty()) {
                ItemEntity drop = player.createItemStackToDrop(stack.copy(), true, false);
                if (drop != null) {
                    drops.add(drop);
                }
            }
        }
        set(player, Worn.EMPTY);
    }
}
