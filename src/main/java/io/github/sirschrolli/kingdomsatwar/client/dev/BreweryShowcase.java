package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKind;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlockEntity;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vorführung der Brauerei (2.2, {@code brauerei}): eine kleine Brauerei unter einem Dach – zwei Braukessel über Lagerfeuern
 * (Bierwürze und Traubenmost), die Brennblase mit ihrem Kühlfass, drei Gärfässer –, der Kessel aus der Nähe mit seiner
 * Anzeige, der Sud von oben, das Gärfass offen mit Sud und Getränken, die Flaschen im Inventar mit ihren Sternen. Vor jedem
 * Bild der Welt verschwindet der Rauch der Lagerfeuer (er verhüllte sonst alles).
 */
final class BreweryShowcase {
    private static final int X = 60;
    private static final int Z = 2700;

    private BreweryShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void brewery(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 13000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // die ganze Brauerei
        steps.add(look(X - 4.5, 0.6, Z - 5.5, X + 2.0, 0.8, Z + 1.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(60));
        shot(steps, "brauerei_1_ueberblick");
        // der Kessel aus der Nähe, mit seiner Anzeige
        steps.add(look(X - 1.3, 0.9, Z - 2.0, X + 0.5, 1.2, Z + 0.5));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            if (level.getBlockEntity(kettlePos()) instanceof BrewKettleBlockEntity kettle) {
                player(level).sendOverlayMessage(kettle.status());
            }
        }));
        steps.add(Step.waitTicks(20));
        shot(steps, "brauerei_2_kessel");
        // von oben: der Sud in den Kesseln (erst hinauf, dann fliegen – am Boden setzt das Spiel das Fliegen gleich zurück)
        steps.add(Step.hud(false));
        steps.add(look(X - 1.0, 2.3, Z - 2.6, X - 1.0, 1.05, Z + 0.2));
        steps.add(Step.waitTicks(2));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getAbilities().flying = true;
            minecraft.player.onUpdateAbilities();
        }));
        steps.add(look(X - 1.0, 2.3, Z - 2.6, X - 1.0, 1.05, Z + 0.2));
        steps.add(Step.waitTicks(20));
        shot(steps, "brauerei_2b_sud");
        // die Brennblase mit dem Kühlfass
        steps.add(look(X + 2.7, 1.3, Z - 2.0, X + 2.1, 0.9, Z + 0.4));
        steps.add(Step.waitTicks(40));
        shot(steps, "brauerei_3_brennblase");
        // das Gärfass offen, im Inventar die Flaschen
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            Object[][] bottles = {
                    {Brewery.BRANDY.get(), 5, 2}, {ModItems.ALE.get(), 4, 0}, {Brewery.WHEAT_BEER.get(), 3, 0}, {Brewery.DARK_BEER.get(), 5, 0},
                    {ModItems.WINE.get(), 4, 1}, {Brewery.CIDER.get(), 3, 0}, {Brewery.BERRY_WINE.get(), 2, 0}, {Brewery.GRAIN_SPIRIT.get(), 4, 0},
                    {Brewery.HONEY_SPIRIT.get(), 3, 0}, {Brewery.FRUIT_SPIRIT.get(), 3, 0}, {Brewery.CANE_WINE.get(), 3, 0},
                    {ModItems.MEAD.get(), 4, 0}, {Cuisine.RUM.get(), 5, 1},
            };
            for (int i = 0; i < bottles.length; i++) {
                player.getInventory().setItem(i, Brew.drink((Item) bottles[i][0], (Integer) bottles[i][1], (Integer) bottles[i][2]));
            }
            player.getInventory().setItem(13, new ItemStack(Brewery.ROASTED_BARLEY.get(), 12));
            player.getInventory().setItem(14, new ItemStack(ModItems.BARLEY.get(), 24));
            player.getInventory().setItem(15, new ItemStack(ModItems.HOPS.get(), 8));
            if (level.getBlockEntity(barrelPos(0)) instanceof FermentingBarrelBlockEntity barrel) {
                player.openMenu(barrel);
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        // die Bierwürze (gärt noch), der reifende Wein, der Weinbrand im Inventar
        steps.add(Step.once(minecraft -> hover(minecraft, -72, -40)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("brauerei_4_gaerfass"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72 + 18 * 3, -40)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("brauerei_5_gaerfass_wein"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72, 49)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("brauerei_6_weinbrand"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
    }

    /** Ein Bild der Welt: vorher den Rauch fort. */
    private static void shot(Deque<Step> steps, String name) {
        steps.add(Step.once(minecraft -> minecraft.particleEngine.clearParticles()));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot(name));
    }

    private static BlockPos kettlePos() {
        return new BlockPos(X, Showcase.ground + 1, Z);
    }

    private static BlockPos winePos() {
        return new BlockPos(X - 2, Showcase.ground + 1, Z);
    }

    private static BlockPos stillPos() {
        return new BlockPos(X + 2, Showcase.ground + 1, Z);
    }

    private static BlockPos barrelPos(int i) {
        return new BlockPos(X - 2 + i * 2, Showcase.ground, Z + 3);
    }

    private static void stage(ServerLevel level, int g) {
        // Boden, Rückwand, ein Dach aus Balken
        Showcase.fill(level, new BlockPos(X - 9, g - 1, Z - 9), new BlockPos(X + 9, g - 1, Z + 8), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, Z - 9), new BlockPos(X + 9, g + 8, Z + 8), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g - 1, Z - 2), new BlockPos(X + 5, g - 1, Z + 5), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g, Z + 5), new BlockPos(X + 5, g + 4, Z + 5), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g, Z - 2), new BlockPos(X - 5, g + 4, Z + 5), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g + 5, Z - 2), new BlockPos(X + 5, g + 5, Z + 5), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x = X - 4; x <= X + 4; x += 4) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z - 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int y = 0; y <= 4; y++) {
            level.setBlockAndUpdate(new BlockPos(X + 5, g + y, Z - 2), Blocks.SPRUCE_LOG.defaultBlockState());
        }
        // zwei Kessel und die Brennblase über Lagerfeuern
        BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        for (BlockPos pos : new BlockPos[] {kettlePos(), winePos(), stillPos()}) {
            level.setBlockAndUpdate(pos.below(), fire);
        }
        // Bierwürze, fast gar
        level.setBlockAndUpdate(kettlePos(), Brewery.BREW_KETTLE.get().defaultBlockState().setValue(BrewKettleBlock.LEVEL, 3)
                .setValue(BrewKettleBlock.LOW, true));
        if (level.getBlockEntity(kettlePos()) instanceof BrewKettleBlockEntity kettle) {
            Map<Item, Integer> ale = new LinkedHashMap<>();
            ale.put(ModItems.BARLEY.get(), 4);
            ale.put(ModItems.HOPS.get(), 1);
            kettle.setForTest(ale, Math.round(BrewKind.ALE.cookTicks() * 0.95f));
        }
        // Traubenmost, zu einem Drittel abgefüllt
        level.setBlockAndUpdate(winePos(), Brewery.BREW_KETTLE.get().defaultBlockState().setValue(BrewKettleBlock.LEVEL, 2)
                .setValue(BrewKettleBlock.LOW, true));
        if (level.getBlockEntity(winePos()) instanceof BrewKettleBlockEntity kettle) {
            kettle.setForTest(new LinkedHashMap<>(Map.of(ModItems.GRAPES.get(), 6)), 200);
        }
        // die Brennblase mit zwei Bier darin (sie brennt)
        level.setBlockAndUpdate(stillPos(), Brewery.STILL.get().defaultBlockState().setValue(StillBlock.FACING, Direction.NORTH)
                .setValue(StillBlock.LOW, true));
        if (level.getBlockEntity(stillPos()) instanceof StillBlockEntity still) {
            ServerPlayer player = player(level);
            for (Item beer : new Item[] {ModItems.ALE.get(), Brewery.DARK_BEER.get()}) {
                ItemStack held = player.getMainHandItem().copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, Brew.drink(beer, 4, 0));
                still.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
            }
        }
        // drei Gärfässer an der Rückwand, im ersten Sud und Getränke
        for (int i = 0; i < 3; i++) {
            level.setBlockAndUpdate(barrelPos(i), Brewery.FERMENTING_BARREL.get().defaultBlockState()
                    .setValue(FermentingBarrelBlock.FACING, Direction.NORTH));
        }
        if (level.getBlockEntity(barrelPos(0)) instanceof FermentingBarrelBlockEntity barrel) {
            // reifender Wein und Weinbrand, dann ein Traubenmost, dann die Bierwürze (verschieden weit gegoren)
            barrel.setItem(3, Brew.drink(ModItems.WINE.get(), 4, 1));
            barrel.setItem(4, Brew.drink(Brewery.BRANDY.get(), 3, 0));
            barrel.advance(level, 20000);
            barrel.setItem(1, Brew.must(BrewKind.WINE, 4));
            barrel.advance(level, 6000);
            ItemStack wort = Brew.must(BrewKind.ALE, 5);
            wort.setCount(3);
            barrel.setItem(0, wort);
            barrel.advance(level, 9000);
            barrel.setItem(2, Brew.must(BrewKind.CIDER, 3));
            ItemStack mead = Brew.drink(ModItems.MEAD.get(), 5, 2);
            mead.setCount(2);
            barrel.setItem(5, mead);
        }
        // ein Fass, Heu und ein Kessel als Vorrat
        level.setBlockAndUpdate(new BlockPos(X - 4, g, Z + 1), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 4, g, Z + 2), Blocks.HAY_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 4, g + 1, Z + 2), Blocks.HAY_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 3), Blocks.CAULDRON.defaultBlockState());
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
}
