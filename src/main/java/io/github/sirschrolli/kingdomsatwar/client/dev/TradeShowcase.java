package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlockEntity;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung des Marktstands (2.3, {@code markt}): ein kleiner Markt mit drei Ständen in Rot, Blau und Gelb vor einer
 * Häuserzeile, Dorfbewohner davor; ein Stand aus der Nähe und von hinten; ein Kunde, der kauft; das Fenster mit Auslage, Kasse
 * und Marktpreis; der Stand in der Hand (aus der eigenen Sicht und von vorn).
 */
final class TradeShowcase {
    private static final int X = 220;
    private static final int Z = 2700;
    private static final int[] STALLS = {X - 3, X, X + 3};
    private static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW};

    private TradeShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos stallPos(int i) {
        return new BlockPos(STALLS[i], Showcase.ground, Z + 2);
    }

    private static @Nullable MarketStallBlockEntity stall(ServerLevel level, int i) {
        return level.getBlockEntity(stallPos(i)) instanceof MarketStallBlockEntity stall ? stall : null;
    }

    static void market(Deque<Step> steps) {
        VillagerEntity[] customers = new VillagerEntity[5];
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 4500"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // der Markt: drei Stände, Leute davor
        steps.add(look(X + 0.5, 0.3, Z - 3.6, X + 0.5, 1.25, Z + 2.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            customers[0] = villager(level, VillageProfession.BAKER, 0, X - 1.0, g, Z + 2.4, 180.0f);
            customers[1] = villager(level, VillageProfession.FARMER, 1, X + 3.9, g, Z + 1.0, 35.0f);
            customers[2] = villager(level, VillageProfession.MERCHANT, 2, X + 2.0, g, Z + 2.5, 160.0f);
            customers[3] = villager(level, VillageProfession.SHEPHERD, 0, X - 4.6, g, Z + 1.9, 200.0f);
            customers[4] = villager(level, VillageProfession.FISHER, 1, X + 5.4, g, Z + 2.6, 150.0f);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("markt_1_platz"));
        // ein Stand aus der Nähe: Waren auf der Theke, das Tuch, die Markise
        steps.add(Step.server(level -> {
            customers[0].discard();
            customers[3].discard();
        }));
        steps.add(look(X - 2.9, 0.45, Z - 0.3, X - 2.5, 1.05, Z + 2.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("markt_2_stand"));
        // ein Kunde kauft am blauen Stand (von der Seite)
        steps.add(Step.server(level -> {
            customers[2].discard();
            customers[4].discard();
            customers[1].snapTo(X + 0.5, Showcase.ground, Z + 1.0, 0.0f, 15.0f);
            customers[1].setYHeadRot(0.0f);
            customers[1].setYBodyRot(0.0f);
        }));
        steps.add(look(X - 1.7, 0.4, Z - 0.1, X + 0.5, 1.3, Z + 1.7));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            MarketStallBlockEntity stall = stall(level, 1);
            if (stall != null) {
                stall.sellTo(level, customers[1]);
            }
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("markt_3_kauf"));
        steps.add(Step.server(level -> customers[1].discard()));
        // von hinten: Kiste, Sack und Fass
        steps.add(look(X - 1.2, 0.8, Z + 5.2, X - 3.0, 0.9, Z + 2.2));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("markt_4_hinten"));
        // das Fenster: Auslage, Kasse, Marktbericht, Preis unter der Maus
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(Items.CARROT, 33));
            player.getInventory().setItem(10, new ItemStack(Items.BEEF, 12));
            player.getInventory().setItem(11, new ItemStack(Items.WOOL.pick(DyeColor.WHITE), 20));
            player.getInventory().setItem(12, new ItemStack(Items.DIAMOND, 2));
            // Leute in der Nähe (hinter der Kamera), damit der Stand Kundschaft hat
            for (int i = 0; i < 3; i++) {
                customers[i] = villager(level, VillageProfession.PEASANT, i, X - 6.5 + i, Showcase.ground, Z - 9.5, 0.0f);
            }
            MarketStallBlockEntity stall = stall(level, 0);
            if (stall != null) {
                stall.setOwner(player);
                for (int i = 0; i < 4; i++) {
                    stall.sellTo(level, null);
                }
                // vorn liegt wieder ein voller Posten Weizen (für den Preis unter der Maus)
                stall.setItem(0, new ItemStack(Items.WHEAT, 40));
                player.openMenu(stall);
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> hover(minecraft, -72, -53)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("markt_5_fenster"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.server(level -> {
            for (int i = 0; i < 3; i++) {
                customers[i].discard();
            }
        }));
        // der Stand in der Hand – aus der eigenen Sicht und von vorn
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Trade.MARKET_STALL.get()));
            player.getInventory().setItem(1, new ItemStack(Items.WHEAT, 64));
            player.getInventory().setItem(2, new ItemStack(Items.DYE.pick(DyeColor.LIME), 8));
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(look(X + 0.5, 0.0, Z - 3.5, X + 0.5, 1.2, Z + 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("markt_6_hand"));
        steps.add(Step.command(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 160 5", X + 0.5, Showcase.ground, Z - 3.0)));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("markt_7_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("markt_8_hand_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.command("gamemode creative"));
    }

    /** Ein Dorfbewohner, der still steht und schaut (ohne eigenen Willen, damit das Bild ruhig bleibt). */
    private static VillagerEntity villager(ServerLevel level, VillageProfession profession, int variant, double x, int y, double z, float yaw) {
        VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        if (villager == null) {
            throw new IllegalStateException("Kein Dorfbewohner");
        }
        villager.setProfession(profession);
        villager.setVariant(variant);
        villager.snapTo(x, y, z, yaw, 0.0f);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        level.addFreshEntity(villager);
        return villager;
    }

    private static void stage(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 12, g - 1, Z - 12), new BlockPos(X + 12, g - 1, Z + 12), Blocks.GRASS_BLOCK.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 12, g, Z - 12), new BlockPos(X + 12, g + 10, Z + 12), Blocks.AIR.defaultBlockState());
        // der Marktplatz: Pflaster mit ein wenig Kies
        for (int x = X - 7; x <= X + 7; x++) {
            for (int z = Z - 6; z <= Z + 5; z++) {
                int h = (x * 31 + z * 17) & 7;
                BlockState floor = h == 0 ? Blocks.GRAVEL.defaultBlockState() : h < 3 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                        : Blocks.COBBLESTONE.defaultBlockState();
                level.setBlockAndUpdate(new BlockPos(x, g - 1, z), floor);
            }
        }
        // die Häuserzeile dahinter: Fachwerk mit Fenstern
        BlockState plaster = ModBlocks.WHITE_PLASTER.base().get().defaultBlockState();
        Showcase.fill(level, new BlockPos(X - 8, g, Z + 6), new BlockPos(X + 8, g + 4, Z + 6), plaster);
        for (int x = X - 8; x <= X + 8; x += 4) {
            Showcase.fill(level, new BlockPos(x, g, Z + 6), new BlockPos(x, g + 4, Z + 6), Blocks.DARK_OAK_LOG.defaultBlockState());
        }
        Showcase.fill(level, new BlockPos(X - 8, g + 2, Z + 6), new BlockPos(X + 8, g + 2, Z + 6), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 6, X - 2, X + 2, X + 6}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 3, Z + 6), Blocks.GLASS_PANE.defaultBlockState());
        }
        Showcase.fill(level, new BlockPos(X - 9, g + 5, Z + 6), new BlockPos(X + 9, g + 5, Z + 7), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 4, X + 4}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 1, Z + 5), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        // ein paar Fässer und Blumen am Rand
        level.setBlockAndUpdate(new BlockPos(X - 6, g, Z + 4), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 6, g + 1, Z + 4), Blocks.HAY_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 6, g, Z + 4), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 7, g, Z + 3), Blocks.POTTED_RED_TULIP.defaultBlockState());
        // die drei Stände mit ihren Waren
        List<List<ItemStack>> goods = List.of(
                List.of(new ItemStack(Items.WHEAT, 40), new ItemStack(Items.CARROT, 30), new ItemStack(Items.BREAD, 12), new ItemStack(Items.PUMPKIN, 6),
                        new ItemStack(Items.APPLE, 16), new ItemStack(Items.POTATO, 24)),
                List.of(new ItemStack(Pantry.SMOKED_HAM.get(), 8), new ItemStack(Pantry.SMOKED_FISH.get(), 12), new ItemStack(Pantry.SAUERKRAUT.get(), 4),
                        new ItemStack(Pantry.ROLLMOPS.get(), 4), new ItemStack(Pantry.SMOKED_SAUSAGE.get(), 10), new ItemStack(Items.COOKED_BEEF, 6)),
                List.of(new ItemStack(ModItems.ALE.get(), 6), new ItemStack(Brewery.WHEAT_BEER.get(), 6), new ItemStack(ModItems.WINE.get(), 4),
                        new ItemStack(Items.HONEY_BOTTLE, 8), new ItemStack(ModItems.MEAD.get(), 3), new ItemStack(Items.HAY_BLOCK, 3)));
        for (int i = 0; i < STALLS.length; i++) {
            BlockPos pos = stallPos(i);
            BlockState state = Trade.MARKET_STALL.get().defaultBlockState().setValue(MarketStallBlock.FACING, Direction.NORTH)
                    .setValue(MarketStallBlock.COLOR, COLORS[i]);
            level.setBlockAndUpdate(pos, state);
            level.setBlockAndUpdate(pos.above(), state.setValue(MarketStallBlock.HALF, DoubleBlockHalf.UPPER));
            if (level.getBlockEntity(pos) instanceof MarketStallBlockEntity stall) {
                for (int s = 0; s < goods.get(i).size(); s++) {
                    stall.setItem(s, goods.get(i).get(s).copy());
                }
            }
        }
    }

    /** Setzt die Maus (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
    private static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
        double scale = minecraft.getWindow().getGuiScale();
        double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
        double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Kamera mit den Füßen bei (x, ground + dy, z), Blick auf (tx, ground + tdy, tz). */
    private static Step look(double x, double dy, double z, double tx, double tdy, double tz) {
        return Step.once(minecraft -> {
            int g = Showcase.ground;
            double lx = tx - x;
            double ly = tdy - (dy + 1.62);
            double lz = tz - z;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, g + dy, z, yaw, pitch));
        });
    }
}
