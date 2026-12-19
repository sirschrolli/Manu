package io.github.sirschrolli.kingdomsatwar.campfire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Maps;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Sagen vom Lagerfeuer (seit 3.7.9): Ein {@link WandererEntity Wanderer} erzählt jedem, der sich nachts zu ihm ans Feuer setzt, eine
 * Sage – von einem Ort, den es wirklich gibt: einem Sternensturz, einem Hexenbaum, einer Trollhöhle … Die Sage sagt, in welcher Richtung
 * und wie weit, und der Wanderer zeichnet den Ort auf eine Sagenkarte. Wer dort ankommt, erfährt: Die Sage ist wahr. Jede Sage erzählt man
 * einem Spieler nur einmal; gibt es ringsum keinen Ort, von dem er noch nichts weiß, erzählt der Wanderer die Sage vom Drachensiegel.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Sagas {
    /** So weit (Blöcke) reicht, wovon ein Wanderer gehört hat. */
    public static final double REACH = 2500.0;
    /** So nah muss man dem Ort einer Sage kommen, um ihn gefunden zu haben (waagrecht). */
    public static final double FOUND = 48.0;
    /** So viele verschiedene Sagen machen „Sagenkundig“. */
    public static final int KEEPER = 7;
    /** Die Orte, von denen es eine Sage gibt (Kennungen wie bei {@code /kaw structure}), alle in der Oberwelt. */
    public static final List<String> SITES = List.of("sternensturz", "hexenbaum", "trollhoehle", "zwergenhalle", "gruft", "schlangentempel",
            "verschuettetes_kloster", "stille_kathedrale", "labyrinth", "frostgrotte", "versunkener_tempel", "seedrachengebeine", "geisterdorf",
            "basiliskenbrunnen", "raubritterburg", "schatzinsel", "totenacker");

    private Sagas() {}

    /** Eine erzählte Sage: von welchem Ort (Kennung), wo er liegt und ob der Spieler schon dort war. */
    public record Legend(String site, int x, int z, boolean found) {
        public static final Codec<Legend> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("site").forGetter(Legend::site),
                Codec.INT.fieldOf("x").forGetter(Legend::x),
                Codec.INT.fieldOf("z").forGetter(Legend::z),
                Codec.BOOL.optionalFieldOf("found", false).forGetter(Legend::found)).apply(instance, Legend::new));
    }

    /** Die Sagen, die der Spieler gehört hat. */
    public static List<Legend> legends(Player player) {
        return player.getData(ModAttachments.LEGENDS);
    }

    public static Component title(String site) {
        return Component.translatable("legend.kingdomsatwar." + site + ".title");
    }

    // =====================================================================================
    // Erzählen
    // =====================================================================================

    /**
     * Der Wanderer erzählt dem Spieler seine Sage: von einem Ort ringsum (bis {@link #REACH}), von dem der Spieler noch keine gehört hat –
     * zuerst von {@code prefer}, wenn es den gibt; sonst die vom Drachensiegel. @return die erzählte Sage (oder {@code null}: die vom Siegel)
     */
    public static @Nullable Legend tell(ServerPlayer player, Component teller, BlockPos from, RandomSource random, @Nullable String prefer) {
        ServerLevel overworld = player.level().getServer().overworld();
        List<String> known = new ArrayList<>();
        for (Legend legend : legends(player)) {
            known.add(legend.site());
        }
        List<String> ids = new ArrayList<>(SITES);
        ids.removeAll(known);
        List<String> order = new ArrayList<>();
        if (prefer != null && ids.remove(prefer)) {
            order.add(prefer);
        }
        while (!ids.isEmpty()) {
            order.add(ids.remove(random.nextInt(ids.size())));
        }
        // vier Orte werden versucht: der erste, den es in der Nähe gibt, ist seine Sage
        for (int attempt = 0; attempt < Math.min(4, order.size()); attempt++) {
            KawPlaces.Site site = KawPlaces.site(order.get(attempt));
            if (site == null || site.dimension() != Level.OVERWORLD) {
                continue;
            }
            KawPlaces.Spot spot = site.finder().find(overworld, from);
            if (spot == null || horizontal(from, spot.center()) > REACH) {
                continue;
            }
            return tell(player, teller, site.id(), spot.center(), from);
        }
        intro(player, teller);
        player.sendSystemMessage(Component.translatable("legend.kingdomsatwar.seal.title").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        player.sendSystemMessage(Component.translatable("legend.kingdomsatwar.seal").withStyle(ChatFormatting.GRAY));
        heard(player);
        return null;
    }

    /** Erzählt die Sage von {@code site}, das bei {@code target} liegt, (von {@code from} aus gesehen) und gibt die Sagenkarte. */
    public static Legend tell(ServerPlayer player, Component teller, String site, BlockPos target, BlockPos from) {
        ServerLevel overworld = player.level().getServer().overworld();
        intro(player, teller);
        player.sendSystemMessage(title(site).copy().withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        player.sendSystemMessage(Component.translatable("legend.kingdomsatwar." + site, VillageRumors.direction(from, target),
                VillageRumors.distance(from, target)).withStyle(ChatFormatting.GRAY));
        ItemStack map = Maps.explorerMap(overworld, target, "item.kingdomsatwar.legend_map");
        map.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.legend_map", Component.translatable("place.kingdomsatwar." + site)));
        map.set(DataComponents.LORE, new ItemLore(List.of(title(site).copy().withStyle(style -> style.withColor(0xA0A0A0).withItalic(true)))));
        player.getInventory().placeItemBackInInventory(map, Prediction.SERVER_ONLY);
        Legend legend = new Legend(site, target.getX(), target.getZ(), false);
        List<Legend> legends = new ArrayList<>(legends(player));
        legends.removeIf(old -> old.site().equals(site));
        legends.add(legend);
        player.setData(ModAttachments.LEGENDS, List.copyOf(legends));
        heard(player);
        if (legends.size() >= KEEPER) {
            Achievements.grant(player, "adventure/legend_keeper");
        }
        return legend;
    }

    private static void intro(ServerPlayer player, Component teller) {
        player.sendSystemMessage(Component.translatable("legend.kingdomsatwar.intro", teller).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static void heard(ServerPlayer player) {
        Achievements.grant(player, "adventure/campfire_tale");
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.9f);
    }

    // =====================================================================================
    // Gefunden
    // =====================================================================================

    /** Ist der Spieler an einem Ort, von dem ihm eine Sage erzählt hat? Dann weiß er: Die Sage ist wahr. */
    public static void check(ServerPlayer player) {
        List<Legend> legends = legends(player);
        for (int i = 0; i < legends.size(); i++) {
            Legend legend = legends.get(i);
            if (legend.found()) {
                continue;
            }
            double dx = player.getX() - (legend.x() + 0.5);
            double dz = player.getZ() - (legend.z() + 0.5);
            if (dx * dx + dz * dz > FOUND * FOUND) {
                continue;
            }
            List<Legend> updated = new ArrayList<>(legends);
            updated.set(i, new Legend(legend.site(), legend.x(), legend.z(), true));
            player.setData(ModAttachments.LEGENDS, List.copyOf(updated));
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.legend.true", title(legend.site()),
                    Component.translatable("place.kingdomsatwar." + legend.site())).withStyle(ChatFormatting.GOLD));
            Achievements.grant(player, "adventure/legend_true");
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 0.8f);
            return;
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 40 == 17 && player.level().dimension() == Level.OVERWORLD
                && !player.isSpectator() && !legends(player).isEmpty()) {
            check(player);
        }
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
