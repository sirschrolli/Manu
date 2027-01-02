package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.story.Story;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress;
import io.github.sirschrolli.kingdomsatwar.world.SealState;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/**
 * Wer König werden kann: Wer Nyxar besiegt hat (seit 1.0 Beta 17 – vorher genügte das gebrochene Siegel), eine Stadt regiert, das höchste Ansehen genießt und die Königskrone trägt,
 * setzt sich im eigenen Thronsaal auf den Thron. Die Feier selbst (seit 2.0 mit Gästen, Umzug, Musik und Feuerwerk) ist in {@link Crownings}; danach geben die eigenen Bürger ihm alles
 * umsonst.
 */
public final class Coronation {
    /** Wem schon gesagt wurde, was ihm zur Krönung noch fehlt (seit es die Audienz gibt, sitzt man jeden Tag auf dem Thron). */
    private static final java.util.Set<UUID> TOLD = new java.util.HashSet<>();

    private Coronation() {}

    /** Welche Voraussetzungen erfüllt sind (Bits aus {@link TownView}). */
    public static int requirements(ServerPlayer player, Town town) {
        int bits = 0;
        // der Reihe nach: erst Nyxar, dann die Krone (ohne feste Reihenfolge genügt wie früher das gebrochene Siegel)
        if (Story.has(player, StoryProgress.Flag.NYXAR_DEFEATED)
                || !ModServerConfig.STORY_IN_ORDER.get() && SealState.of(player.level()).isBroken()) {
            bits |= TownView.CROWN_SEAL;
        }
        if (town.tier() == TownTier.CITY) {
            bits |= TownView.CROWN_CITY;
        }
        if (Reputation.rank(player) == Reputation.Rank.LEGENDARY) {
            bits |= TownView.CROWN_REPUTATION;
        }
        if (town.count(BuildingType.THRONE_HALL) > 0) {
            bits |= TownView.CROWN_HALL;
        }
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.GEMSTONE_CROWN.get())) {
            bits |= TownView.CROWN_CROWN;
        }
        if (town.crowned()) {
            bits |= TownView.CROWN_DONE;
        }
        return bits;
    }

    public static final int ALL = TownView.CROWN_SEAL | TownView.CROWN_CITY | TownView.CROWN_REPUTATION | TownView.CROWN_HALL
            | TownView.CROWN_CROWN;

    /** Ein Spieler hat sich auf einen Thron gesetzt. */
    public static void onSit(ServerPlayer player, BlockPos throne) {
        MinecraftServer server = player.level().getServer();
        Town town = Towns.of(server).byOwner(player.getUUID());
        if (town == null || !isOwnThrone(town, player.level(), throne)) {
            return;
        }
        if (town.crowned()) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.crown.already", title(town), Component.literal(town.name()))
                    .withStyle(ChatFormatting.GOLD));
            Crownings.invite(player);
            return;
        }
        int bits = requirements(player, town);
        if ((bits & ALL) != ALL) {
            if (!TOLD.add(player.getUUID())) {
                return;
            }
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.crown.missing").withStyle(ChatFormatting.GOLD));
            for (int bit : new int[] {TownView.CROWN_SEAL, TownView.CROWN_CITY, TownView.CROWN_REPUTATION, TownView.CROWN_HALL,
                    TownView.CROWN_CROWN}) {
                boolean ok = (bits & bit) != 0;
                player.sendSystemMessage(Component.literal(ok ? " ✔ " : " ✘ ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)
                        .append(Component.translatable("gui.kingdomsatwar.town.crown." + Integer.numberOfTrailingZeros(bit))
                                .withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.WHITE)));
            }
            return;
        }
        Crownings.begin(player, town, throne);
    }

    /** Wird dieser Spieler gerade gekrönt? */
    public static boolean running(UUID player) {
        return Crownings.running(player);
    }

    /** Der Thron im Thronsaal der eigenen Stadt? */
    static boolean isOwnThrone(Town town, ServerLevel level, BlockPos throne) {
        if (!level.dimension().equals(town.dimension())) {
            return false;
        }
        for (Town.Building b : town.buildings()) {
            if (b.type() == BuildingType.THRONE_HALL) {
                for (BlockPos mark : b.plan().marks()) {
                    if (b.world(mark).equals(throne)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static Component title(Town town) {
        return Component.translatable(town.queen() ? "message.kingdomsatwar.crown.queen" : "message.kingdomsatwar.crown.king");
    }

    /** Für Tests und Vorführungen: die Siedlung ohne Feier krönen (oder die Krone wieder nehmen). */
    public static void crownForTests(MinecraftServer server, Town town, boolean crowned) {
        town.setCrowned(crowned);
        Towns.of(server).save(server);
    }

    /** Die Krone sitzt: Ab jetzt ist er König. */
    public static void crown(ServerPlayer player, Town town, BlockPos throne) {
        MinecraftServer server = player.level().getServer();
        town.setCrowned(true);
        Towns.of(server).save(server);
        Reputation.add(player, Reputation.NYXAR);
        io.github.sirschrolli.kingdomsatwar.story.Story.onCrowned(player);
        io.github.sirschrolli.kingdomsatwar.court.Heralds.tell(server, player.getUUID(), "crown", Component.literal(town.name()));
        Component headline = Component.translatable(town.queen() ? "message.kingdomsatwar.crown.title_queen" : "message.kingdomsatwar.crown.title")
                .withStyle(ChatFormatting.GOLD);
        Component sub = Component.translatable("message.kingdomsatwar.crown.subtitle", player.getName(), Component.literal(town.name()));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // wer dabei ist, sieht den Titel; im ganzen Land wird nur ausgerufen, wenn der Server das so eingestellt hat
            if (p == player || p.level() == player.level() && p.distanceToSqr(player) < 96.0 * 96.0) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 100, 30));
                p.connection.send(new ClientboundSetTitleTextPacket(headline));
                p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            }
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(p, Component.translatable(town.queen() ? "message.kingdomsatwar.crown.announce_queen" : "message.kingdomsatwar.crown.announce",
                    player.getName(), Component.literal(town.name())).withStyle(ChatFormatting.GOLD));
        }
        player.level().playSound(null, throne, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
        player.level().sendParticles(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.CONFETTI.get(), player.getX(), player.getY() + 2.6, player.getZ(), 60, 1.1, 0.5, 1.1, 0.05);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.crown.free").withStyle(ChatFormatting.YELLOW));
    }

    /** Eine Rakete im Kreis um {@code throne} ({@code t}: die wievielte, bestimmt Farbe und Ort). */
    public static void launchFirework(ServerLevel level, BlockPos throne, int t) {
        launchFirework(level, throne, t, 2);
    }

    /** Wie oben; {@code flight}: wie hoch sie steigt (1: knapp über die Dächer). */
    public static void launchFirework(ServerLevel level, BlockPos throne, int t, int flight) {
        int[][] colors = {{0xF2C23A, 0xFFFFFF}, {0xC0392B, 0xF2C23A}, {0x2E5CB8, 0xFFFFFF}, {0x8E44AD, 0xF2C23A}};
        int[] pick = colors[(t / 12) % colors.length];
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        FireworkExplosion explosion = new FireworkExplosion(t % 24 == 0 ? FireworkExplosion.Shape.LARGE_BALL : FireworkExplosion.Shape.STAR,
                IntList.of(pick[0]), IntList.of(pick[1]), true, true);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(flight, List.of(explosion)));
        double a = t * 0.9;
        double x = throne.getX() + 0.5 + Mth.cos((float) a) * 8;
        double z = throne.getZ() + 0.5 + Mth.sin((float) a) * 8;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z);
        level.addFreshEntity(new FireworkRocketEntity(level, x, y + 0.5, z, rocket));
    }
}
