package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Getränke der Brauerei und was sie bewirken (seit 2.2) – und der Rausch: Jedes Getränk mit Alkohol hebt den Pegel (Bier
 * um 1, Wein, Most und Met um 2, ein Brand um 4); er sinkt alle {@value #SOBER_TICKS} Ticks um 1. Ab 3 dreht sich die Welt
 * ein wenig, ab 6 auch schwankend und langsam, ab 10 kommen Schwäche und ein kurzer Filmriss hinzu, ab 14 eine
 * Alkoholvergiftung.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Drinks {
    /** So lange (Ticks) dauert es, bis der Pegel um 1 sinkt. */
    public static final int SOBER_TICKS = 600;

    /** Ein Getränk: wie stark es ist (Pegel) und was es bewirkt (bei drei Sternen). */
    public record Drink(int strength, List<MobEffectInstance> effects) {
    }

    /** Der Pegel eines Spielers und wann er zuletzt gerechnet wurde. */
    public record Tipsy(float level, long at) {
        public static final Tipsy NONE = new Tipsy(0.0f, 0L);
        public static final com.mojang.serialization.Codec<Tipsy> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.FLOAT.fieldOf("level").forGetter(Tipsy::level),
                com.mojang.serialization.Codec.LONG.fieldOf("at").forGetter(Tipsy::at)).apply(i, Tipsy::new));

        /** Der Pegel jetzt (er sinkt mit der Zeit). */
        public float now(long time) {
            return Math.max(0.0f, this.level - Math.max(0L, time - this.at) / (float) SOBER_TICKS);
        }
    }

    private static @Nullable Map<Item, Drink> table;

    private Drinks() {}

    // Die Wirkungen bei drei Sternen (auch die gefundener und gekaufter Flaschen)
    static final List<MobEffectInstance> WHEAT_BEER = List.of(new MobEffectInstance(MobEffects.HASTE, 1200, 0));
    static final List<MobEffectInstance> DARK_BEER = List.of(new MobEffectInstance(MobEffects.RESISTANCE, 900, 0));
    static final List<MobEffectInstance> CIDER = List.of(new MobEffectInstance(MobEffects.SPEED, 1200, 0));
    static final List<MobEffectInstance> BERRY_WINE = List.of(new MobEffectInstance(MobEffects.LUCK, 2400, 0));
    static final List<MobEffectInstance> CANE_WINE = List.of(new MobEffectInstance(MobEffects.JUMP_BOOST, 900, 0));
    static final List<MobEffectInstance> GRAIN_SPIRIT = List.of(new MobEffectInstance(MobEffects.STRENGTH, 600, 1));
    static final List<MobEffectInstance> BRANDY = List.of(new MobEffectInstance(MobEffects.REGENERATION, 300, 1));
    static final List<MobEffectInstance> FRUIT_SPIRIT = List.of(new MobEffectInstance(MobEffects.SPEED, 900, 1));
    static final List<MobEffectInstance> HONEY_SPIRIT = List.of(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 1));

    /** Die Wirkungen eines neuen Getränks (für sein Register). */
    public static List<MobEffectInstance> effects(String name) {
        return switch (name) {
            case "wheat_beer" -> WHEAT_BEER;
            case "dark_beer" -> DARK_BEER;
            case "cider" -> CIDER;
            case "berry_wine" -> BERRY_WINE;
            case "cane_wine" -> CANE_WINE;
            case "grain_spirit" -> GRAIN_SPIRIT;
            case "brandy" -> BRANDY;
            case "fruit_spirit" -> FRUIT_SPIRIT;
            case "honey_spirit" -> HONEY_SPIRIT;
            default -> List.of();
        };
    }

    /** Steigt das zu Kopf (Bier, Wein, Met, Schnaps)? */
    public static boolean strong(net.minecraft.world.item.ItemStack stack) {
        Drink drink = stack.isEmpty() ? null : of(stack.getItem());
        return drink != null && drink.strength() > 0;
    }

    /** Das Getränk dieses Gegenstands (oder keins). */
    public static @Nullable Drink of(Item item) {
        if (table == null) {
            Map<Item, Drink> map = new HashMap<>();
            map.put(ModItems.ALE.get(), new Drink(1, List.of(new MobEffectInstance(MobEffects.STRENGTH, 900, 0))));
            map.put(Brewery.WHEAT_BEER.get(), new Drink(1, WHEAT_BEER));
            map.put(Brewery.DARK_BEER.get(), new Drink(1, DARK_BEER));
            map.put(Brewery.CIDER.get(), new Drink(1, CIDER));
            map.put(ModItems.WINE.get(), new Drink(2, List.of(new MobEffectInstance(MobEffects.REGENERATION, 240, 0))));
            map.put(ModItems.MEAD.get(), new Drink(2, List.of(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0))));
            map.put(Brewery.BERRY_WINE.get(), new Drink(2, BERRY_WINE));
            map.put(Brewery.CANE_WINE.get(), new Drink(2, CANE_WINE));
            map.put(Brewery.GRAIN_SPIRIT.get(), new Drink(4, GRAIN_SPIRIT));
            map.put(Brewery.BRANDY.get(), new Drink(4, BRANDY));
            map.put(Brewery.FRUIT_SPIRIT.get(), new Drink(4, FRUIT_SPIRIT));
            map.put(Brewery.HONEY_SPIRIT.get(), new Drink(4, HONEY_SPIRIT));
            map.put(Cuisine.RUM.get(), new Drink(4, List.of(new MobEffectInstance(MobEffects.RESISTANCE, 900, 0))));
            table = map;
        }
        return table.get(item);
    }

    /** Ist das ein Brand (aus der Brennblase)? */
    public static boolean isSpirit(Item item) {
        for (BrewKind.Family family : BrewKind.Family.values()) {
            if (family.spirit() == item) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Der Rausch
    // =====================================================================================

    @SubscribeEvent
    static void onDrink(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Drink drink = of(event.getItem().getItem());
            if (drink != null) {
                drank(player, drink.strength());
            } else if (event.getItem().getItem() instanceof io.github.sirschrolli.kingdomsatwar.kitchen.DishItem dish && dish.dish().strong() > 0) {
                // Starkbier, Kräuterbier und die gewürzten Weine der Burgküche (2.0)
                drank(player, dish.dish().strong());
            }
            if (event.getItem().is(io.github.sirschrolli.kingdomsatwar.registry.Pantry.ROLLMOPS.get())) {
                hangoverCure(player);
            }
        }
    }

    /**
     * Der Rollmops gegen den Kater (seit 2.2): Der Pegel sinkt um {@value #ROLLMOPS_CURE}, Übelkeit, Langsamkeit, Schwäche und
     * Blindheit vergehen.
     */
    public static void hangoverCure(ServerPlayer player) {
        long now = player.level().getGameTime();
        float before = player.getData(ModAttachments.TIPSY).now(now);
        player.setData(ModAttachments.TIPSY, new Tipsy(Math.max(0.0f, before - ROLLMOPS_CURE), now));
        boolean eased = player.removeEffect(MobEffects.NAUSEA) | player.removeEffect(MobEffects.SLOWNESS)
                | player.removeEffect(MobEffects.WEAKNESS) | player.removeEffect(MobEffects.BLINDNESS);
        if (before >= 1.0f || eased) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.tipsy.cured").withStyle(ChatFormatting.GREEN));
        }
        if (before >= 6.0f) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/hangover");
        }
    }

    /** So viel nimmt der Rollmops vom Pegel. */
    public static final int ROLLMOPS_CURE = 6;

    /** Hebt den Pegel und lässt ihn spüren, wie weit er schon ist (auch für Tests). */
    public static float drank(ServerPlayer player, int strength) {
        long now = player.level().getGameTime();
        float level = player.getData(ModAttachments.TIPSY).now(now) + strength;
        player.setData(ModAttachments.TIPSY, new Tipsy(level, now));
        if (level >= 3.0f) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, level >= 10.0f ? 600 : level >= 6.0f ? 400 : 160, 0));
        }
        if (level >= 6.0f) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, level >= 10.0f ? 1 : 0));
        }
        if (level >= 10.0f) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
        }
        if (level >= 14.0f) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        }
        String stage = level >= 14.0f ? "poisoned" : level >= 10.0f ? "wasted" : level >= 6.0f ? "drunk" : level >= 3.0f ? "tipsy" : null;
        if (stage != null) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.tipsy." + stage)
                    .withStyle(level >= 10.0f ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        return level;
    }

    /** Der Pegel eines Spielers jetzt. */
    public static float level(ServerPlayer player) {
        return player.getData(ModAttachments.TIPSY).now(player.level().getGameTime());
    }
}
