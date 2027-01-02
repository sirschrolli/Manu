package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Die Verkleidung (seit 3.7.7): Wer einen Wappenrock oder Umhang in Farbe und Wappen eines Reichs trägt (vom Schneidertisch, mit dem
 * Banner des Reichs als Vorlage), den halten dessen Krieger für einen der Ihren – auch wenn er mit dem Reich im Krieg liegt: Er zieht an
 * Turmwachen und Heerhaufen vorbei, über den Burghof und bis vor den Thron. Doch wer einer Wache zu lange zu nah ist, macht sie
 * misstrauisch ({@link #watch}: Ritter und Hauptleute schauen genauer hin, der Herrscher am genauesten, wer rennt, fällt auf), und wer
 * einen der Ihren angreift, ist sofort enttarnt. Enttarnt erkennt ihn das Reich einen Tag lang ({@value #BURNT} Takte) auch in seinen
 * Farben. Das Banner eines Reichs hängt in seinen Dörfern und Burgen – und der Hauptmann am Tor trägt es bei sich.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Disguise {
    private Disguise() {}

    /** So nah (Blöcke) mustert eine Wache einen genauer … */
    public static final double NEAR = 6.0;
    /** … so weit riecht ihn ein Hund (seit 2.0) … */
    public static final double NOSE = 8.0;
    /** … und so viel Misstrauen hält eine Verkleidung aus. */
    public static final int LIMIT = 12;
    /** So lange (Takte) erkennt ein Reich den Enttarnten auch in seinen Farben. */
    public static final long BURNT = 24000L;
    /** So nah muss man dem Herrscher kommen, um „Bis vor den Thron“ zu stehen. */
    public static final double THRONE = 5.0;
    /** So weit hören die Krieger den Alarm, wenn jemand enttarnt wird. */
    public static final double ALARM = 24.0;

    /** Das Misstrauen der Wachen je Spieler (nicht gespeichert; es verfliegt ohnehin bald). */
    private static final Map<UUID, Integer> SUSPICION = new HashMap<>();
    /** Wann ein Spieler zuletzt gesagt bekam, dass ihn ein Reich für einen der Seinen hält (Spielzeit). */
    private static final Map<UUID, Long> TOLD = new HashMap<>();

    // =====================================================================================
    // Die Farben
    // =====================================================================================

    /** Trägt er die Farben des Reichs – einen Wappenrock oder Umhang in Farbe und Wappen seines Banners? */
    public static boolean wears(ServerLevel level, Player player, Realm realm) {
        Worn worn = WornAccessories.of(player);
        BannerPatternLayers arms = null;
        for (AccessorySlot slot : new AccessorySlot[] {AccessorySlot.TABARD, AccessorySlot.CLOAK}) {
            ItemStack stack = worn.get(slot.first());
            if (!(stack.getItem() instanceof GarmentItem garment) || garment.garment() == Garment.HOOD
                    || GarmentItem.color(stack) != GarmentItem.rgb(realm.field())) {
                continue;
            }
            if (arms == null) {
                arms = realm.heraldry(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
            }
            if (GarmentItem.patterns(stack).equals(arms)) {
                return true;
            }
        }
        return false;
    }

    /** Hat ihn das Reich enttarnt (und erkennt ihn darum noch)? */
    public static boolean burnt(ServerLevel level, Player player, Realm realm) {
        Long until = player.getData(ModAttachments.DISGUISE_BURNT).get(realm.id());
        return until != null && level.getGameTime() < until;
    }

    /** Halten ihn die Krieger des Reichs für einen der Ihren? In seinen Farben – solange er nicht enttarnt ist. */
    public static boolean fools(ServerLevel level, Realm realm, Player player) {
        return !player.isSpectator() && wears(level, player, realm) && !burnt(level, player, realm);
    }

    /** Wie misstrauisch die Wachen gerade sind (0 bis {@link #LIMIT}). */
    public static int suspicion(Player player) {
        return SUSPICION.getOrDefault(player.getUUID(), 0);
    }

    /** Vergisst das Misstrauen der Wachen und wann er zuletzt gesagt bekam, dass sie ihn für einen der Ihren halten. */
    public static void calm(Player player) {
        SUSPICION.remove(player.getUUID());
        TOLD.remove(player.getUUID());
    }

    // =====================================================================================
    // Getäuscht, misstrauisch, enttarnt
    // =====================================================================================

    /**
     * Ein Krieger hätte ihn angegriffen, hält ihn aber für einen der Ihren: „Unter falscher Flagge“ – und (höchstens alle fünf Minuten)
     * die Meldung.
     */
    public static void fooled(ServerLevel level, ServerPlayer player, Realm realm) {
        Achievements.grant(player, "kingdoms/false_colors");
        long now = level.getGameTime();
        Long told = TOLD.get(player.getUUID());
        if (told == null || now - told > 6000L || now < told) {
            TOLD.put(player.getUUID(), now);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.disguise.fooled", realm.shortName())
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * Jede Sekunde: Mustert ihn eine Wache des Reichs, dessen Farben er trägt, aus der Nähe ({@link #NEAR}, mit freiem Blick), wächst das
     * Misstrauen – um 1 bei Fußknechten und Schützen, um 2 bei Rittern und Hauptleuten, um 3 beim Herrscher (es zählt der Genaueste),
     * um 1 mehr, wenn er rennt; sonst verfliegt es um 1. Bei {@link #LIMIT} ist er enttarnt.
     */
    public static void watch(ServerLevel level, ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            SUSPICION.remove(player.getUUID());
            return;
        }
        int gain = 0;
        Realm realm = null;
        boolean throne = false;
        for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class, player.getBoundingBox().inflate(NOSE),
                RealmWarriorEntity::isAlive)) {
            // seit 2.0: Ein Hund riecht ihn auch, ohne ihn zu sehen – außer er hat ihn heute gefüttert
            boolean hound = warrior instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity;
            double reach = hound ? NOSE : NEAR;
            if (warrior.distanceToSqr(player) > reach * reach || !hound && !warrior.hasLineOfSight(player) || !fools(level, warrior.realm(), player)
                    || warrior instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity dog && dog.befriended(player)) {
                continue;
            }
            int eye = switch (warrior.role()) {
                case KNIGHT, CAPTAIN -> 2;
                case LORD, HOUND -> 3;
                default -> 1;
            };
            if (eye > gain) {
                gain = eye;
                realm = warrior.realm();
            }
            if (warrior.role() == WarriorRole.LORD && warrior.distanceToSqr(player) < THRONE * THRONE
                    && RealmState.of(level).atWar(warrior.realm(), player.getUUID())) {
                throne = true;
            }
        }
        UUID id = player.getUUID();
        int before = SUSPICION.getOrDefault(id, 0);
        int now = realm == null ? Math.max(0, before - 1) : before + gain + (player.isSprinting() ? 1 : 0);
        if (realm != null && now >= LIMIT) {
            unmask(level, player, realm);
            return;
        }
        if (throne) {
            Achievements.grant(player, "kingdoms/throne_spy");
        }
        if (now == 0) {
            SUSPICION.remove(id);
        } else {
            SUSPICION.put(id, now);
        }
        if (now > 0 && (realm != null || before > 0)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.disguise.suspicion", meter(now)));
        }
    }

    /** Die Anzeige des Misstrauens: zwölf Kästchen, gelb, ab der Hälfte orange, kurz vor Schluss rot. */
    static MutableComponent meter(int suspicion) {
        ChatFormatting color = suspicion >= LIMIT * 3 / 4 ? ChatFormatting.RED : suspicion >= LIMIT / 2 ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
        return Component.literal("■".repeat(suspicion)).withStyle(color)
                .append(Component.literal("□".repeat(Math.max(0, LIMIT - suspicion))).withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * Enttarnt: Das Reich erkennt ihn einen Tag lang auch in seinen Farben; ein Horn ertönt, und die Krieger in der Nähe, die ihn nun
     * für einen Feind halten, gehen auf ihn los.
     */
    public static void unmask(ServerLevel level, ServerPlayer player, Realm realm) {
        Map<String, Long> burnt = new HashMap<>(player.getData(ModAttachments.DISGUISE_BURNT));
        burnt.entrySet().removeIf(entry -> entry.getValue() <= level.getGameTime());
        burnt.put(realm.id(), level.getGameTime() + BURNT);
        player.setData(ModAttachments.DISGUISE_BURNT, burnt);
        SUSPICION.remove(player.getUUID());
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.disguise.unmasked", realm.shortName())
                .withStyle(ChatFormatting.RED));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, 1.1f);
        for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class, player.getBoundingBox().inflate(ALARM),
                w -> w.isAlive() && w.realm() == realm && w.getTarget() == null)) {
            if (warrior.isIntruder(player)) {
                warrior.setTarget(player);
            }
        }
    }

    // =====================================================================================
    // Ereignisse
    // =====================================================================================

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 11 && player.level() instanceof ServerLevel level) {
            watch(level, player);
        }
    }

    /** Wer einen der Ihren angreift, ist enttarnt. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof RealmWarriorEntity warrior && event.getSource().getEntity() instanceof ServerPlayer player) {
            struck(player, warrior);
        }
    }

    /** Er hat nach einem der Ihren geschlagen (seit 2.0 auch, wenn der den Schlag abgefangen hat). */
    public static void struck(ServerPlayer player, RealmWarriorEntity warrior) {
        if (player.level() instanceof ServerLevel level && wears(level, player, warrior.realm()) && !burnt(level, player, warrior.realm())) {
            unmask(level, player, warrior.realm());
        }
    }

    /** Der Hauptmann trägt die Farben seines Reichs bei sich: Wer ihn besiegt, nimmt sein Banner mit. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof RealmWarriorEntity warrior && warrior.role() == WarriorRole.CAPTAIN
                && event.getSource().getEntity() instanceof Player && warrior.level() instanceof ServerLevel level) {
            event.getDrops().add(new ItemEntity(level, warrior.getX(), warrior.getY() + 0.5, warrior.getZ(),
                    warrior.realm().banner(level.registryAccess())));
        }
    }
}
