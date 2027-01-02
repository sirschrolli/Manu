package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Geschenke an ein Reich (seit 2.0), zu überreichen beim Gesandten an seinem Hof: ein Beutel Münzen, das, was man sich dort gerade wünscht (jede Woche etwas anderes), oder eine Prunktruhe voller
 * Kostbarkeiten – die steht dann vor dem Gesandten, der Deckel geht auf, und der ganze Saal glänzt. Alle zwei Tage nimmt ein Reich ein Geschenk an.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Gifts {
    public static final int EVERY = 2;
    /** So viel Wohlwollen bringt ein Beutel Münzen, der Herzenswunsch und die Prunktruhe. */
    public static final int PURSE = 8;
    public static final int WISH = 18;
    public static final int CHEST = 26;
    /** So lange steht die Truhe da. */
    private static final int SHOWN = 96;

    /** Ein Herzenswunsch. */
    public record Wish(Item item, int count) {
        public ItemStack stack() {
            return new ItemStack(this.item, this.count);
        }
    }

    /** Die Truhen, die gerade vor einem Gesandten stehen, und seit wie vielen Ticks. */
    private static final Map<GiftChestEntity, Integer> SHOW = new HashMap<>();

    private Gifts() {}

    // =====================================================================================
    // Was sie kosten, und was sich ein Reich wünscht
    // =====================================================================================

    public static int pursePrice(Realm realm) {
        return 9 + 9 * Diplomacy.size(realm);
    }

    public static int chestPrice(Realm realm) {
        return 45 + 36 * Diplomacy.size(realm);
    }

    private static Wish wish(ItemLike item, int count) {
        return new Wish(item.asItem(), count);
    }

    /** Was sich dieses Reich diese Woche wünscht. */
    public static Wish wish(MinecraftServer server, Realm realm) {
        List<Wish> all = List.of(wish(Items.HONEY_BOTTLE, 4), wish(Items.BOOK, 4), wish(Items.LAPIS_LAZULI, 16), wish(Items.AMETHYST_SHARD, 10), wish(Items.GOLD_INGOT, 5), wish(Items.LEATHER, 14),
                wish(Items.WOOL.pick(realm.field()), 20), wish(Items.EMERALD, 4), wish(Items.QUARTZ, 20), wish(Items.SADDLE, 1), wish(Items.GLOW_BERRIES, 16), wish(Items.PUMPKIN_PIE, 6),
                wish(Items.CANDLE, 12), wish(Items.INK_SAC, 10), wish(ModItems.WINE.get(), 3), wish(ModItems.STEEL_INGOT.get(), 4), wish(Items.CAKE, 1), wish(Items.SPYGLASS, 1));
        long week = Math.floorDiv(PlayerRealms.day(server), 7L);
        long mix = (realm.id().hashCode() * 31L + week * 7919L) * 0x9E3779B97F4A7C15L;
        return all.get((int) Math.floorMod(mix >>> 17, (long) all.size()));
    }

    /** So viel davon trägt er bei sich. */
    static int count(ServerPlayer player, Item item) {
        int out = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            out += stack.is(item) ? stack.getCount() : 0;
        }
        return out;
    }

    static void take(ServerPlayer player, Item item, int count) {
        int left = count;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                int part = Math.min(left, stack.getCount());
                stack.shrink(part);
                left -= part;
            }
        }
        player.getInventory().setChanged();
    }

    // =====================================================================================
    // Die Angebote im Fenster des Gesandten
    // =====================================================================================

    /** Ob das Reich gerade ein Geschenk annimmt ({@code null}: ja), sonst der Grund. */
    private static @Nullable Component wait(ServerLevel level, UUID player, Realm realm) {
        long left = EmbassyBook.of(level.getServer()).gifts.getOrDefault(EmbassyBook.key(player, realm), Long.MIN_VALUE / 2) + EVERY - PlayerRealms.day(level.getServer());
        return left > 0L ? Component.translatable(left == 1L ? "gift.kingdomsatwar.wait.one" : "gift.kingdomsatwar.wait", left) : null;
    }

    /** Die drei Geschenke (im Frieden; was noch nicht geht, mit dem Grund). */
    public static void offers(ServerLevel level, ServerPlayer player, Realm realm, List<Diplomacy.Option> out) {
        Component wait = wait(level, player.getUUID(), realm);
        for (Diplomacy.Offer offer : List.of(Diplomacy.Offer.GIFT_PURSE, Diplomacy.Offer.GIFT_WISH, Diplomacy.Offer.GIFT_CHEST)) {
            Component why = wait;
            int price = 0;
            Component note;
            if (offer == Diplomacy.Offer.GIFT_WISH) {
                Wish wish = wish(level.getServer(), realm);
                note = Component.translatable("gift.kingdomsatwar.wish", wish.count(), wish.stack().getHoverName());
                if (why == null && !player.hasInfiniteMaterials() && count(player, wish.item()) < wish.count()) {
                    why = Component.translatable("gift.kingdomsatwar.wish.missing", wish.count(), wish.stack().getHoverName(), count(player, wish.item()));
                }
            } else {
                price = offer == Diplomacy.Offer.GIFT_PURSE ? pursePrice(realm) : chestPrice(realm);
                note = Component.translatable("gift.kingdomsatwar." + (offer == Diplomacy.Offer.GIFT_PURSE ? "purse" : "chest"));
                if (why == null && !Coins.canAfford(player, price)) {
                    why = Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(price));
                }
            }
            out.add(new Diplomacy.Option(offer, price, why == null, why != null ? why : note));
        }
    }

    /** Der Spieler überreicht eines. */
    public static Diplomacy.Result give(ServerLevel level, ServerPlayer player, Diplomacy.Partner envoy, Diplomacy.Option option) {
        Realm realm = envoy.realm();
        Component what;
        int by;
        if (option.offer() == Diplomacy.Offer.GIFT_WISH) {
            Wish wish = wish(level.getServer(), realm);
            if (!player.hasInfiniteMaterials()) {
                take(player, wish.item(), wish.count());
            }
            what = Component.translatable("gift.kingdomsatwar.done.wish", wish.stack().getHoverName());
            by = WISH;
        } else {
            if (!Coins.pay(player, option.price())) {
                return Diplomacy.Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(option.price())));
            }
            boolean chest = option.offer() == Diplomacy.Offer.GIFT_CHEST;
            what = Component.translatable("gift.kingdomsatwar.done." + (chest ? "chest" : "purse"));
            by = chest ? CHEST : PURSE;
            if (chest) {
                show(level, player, envoy.body());
                Achievements.grant(player, "kingdoms/gift_chest");
            }
        }
        EmbassyBook.of(level.getServer()).gifts.put(EmbassyBook.key(player.getUUID(), realm), PlayerRealms.day(level.getServer()));
        EmbassyBook.save(level.getServer());
        Goodwill.add(level, realm, player.getUUID(), by);
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.mend(level, realm, by / 3);                 // (was man ihm schenkt, hilft einem wankenden Reich wieder auf die Beine)
        envoy.bow();
        level.playSound(null, envoy.body().blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.3f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, envoy.body().getX(), envoy.body().getY() + 1.6, envoy.body().getZ(), 9, 0.45, 0.4, 0.45, 0.0);
        Achievements.grant(player, "kingdoms/gift");
        return Diplomacy.Result.ok(Component.translatable("gift.kingdomsatwar.thanks", what, Goodwill.mood(level, realm, player.getUUID()).displayName()));
    }

    // =====================================================================================
    // Die Truhe vor dem Gesandten
    // =====================================================================================

    private static void show(ServerLevel level, ServerPlayer player, Entity envoy) {
        Vec3 way = player.position().subtract(envoy.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 0.04 ? Vec3.directionFromRotation(0.0f, envoy.getYRot()) : way.normalize();
        Vec3 at = null;
        for (double d : new double[] {1.5, 1.2, 1.8, 1.0}) {
            Vec3 ground = Embassies.ground(level, envoy.position().add(way.scale(d)));
            if (at == null && ground != null && Math.abs(ground.y - envoy.getY()) < 1.2) {
                at = ground;
            }
        }
        if (at == null) {
            return;
        }
        // (die lange Seite liegt quer: Beide sehen hinein)
        float yaw = (float) (net.minecraft.util.Mth.atan2(way.z, way.x) * net.minecraft.util.Mth.RAD_TO_DEG);
        GiftChestEntity chest = Embassies.chest(level, at, yaw);
        if (chest != null) {
            SHOW.put(chest, 0);
            level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.3, at.z, 8, 0.4, 0.2, 0.4, 0.01);
            level.playSound(null, chest.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 1.0f, 0.65f);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!event.getServer().tickRateManager().runsNormally()) {
            return;
        }
        for (GiftChestEntity chest : new ArrayList<>(SHOW.keySet())) {
            int t = SHOW.merge(chest, 1, Integer::sum);
            if (chest.isRemoved() || !(chest.level() instanceof ServerLevel level)) {
                SHOW.remove(chest);
            } else if (t == 10) {
                chest.open(level);
            } else if (t == SHOWN) {
                chest.shut(level);
            } else if (t > SHOWN + 20) {
                level.sendParticles(ParticleTypes.POOF, chest.getX(), chest.getY() + 0.4, chest.getZ(), 8, 0.4, 0.2, 0.4, 0.01);
                chest.discard();
                SHOW.remove(chest);
            }
        }
    }

    static boolean knows(Entity chest) {
        return chest instanceof GiftChestEntity gift && SHOW.containsKey(gift);
    }

    /** Vergisst, wer wann etwas geschenkt hat. */
    public static void reset(MinecraftServer server) {
        SHOW.keySet().forEach(Entity::discard);
        SHOW.clear();
        EmbassyBook.of(server).gifts.clear();
        EmbassyBook.save(server);
    }
}
