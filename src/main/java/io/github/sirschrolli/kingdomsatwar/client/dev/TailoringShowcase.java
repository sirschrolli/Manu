package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableBlock;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

/**
 * Vorführung der Schneiderei (2.2, {@code schneiderei}): die Werkstatt mit dem Schneidertisch und Bannern an der Wand; der
 * Held in Kapuze, Wappenrock und Umhang von vorn und von hinten, dann als Ritter in Rüstung; das Fenster des Schneidertischs
 * mit der Vorschau des Wappens; das Zubehörfenster mit den drei neuen Plätzen; der Umhang in der Hand.
 */
final class TailoringShowcase {
    private static final int X = 180;
    private static final int Z = 2700;

    private TailoringShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Ein Banner mit Wappen: Grund und Muster (je Muster eine Farbe). */
    private static ItemStack banner(ServerLevel level, DyeColor base, Object... layers) {
        var lookup = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder builder = new BannerPatternLayers.Builder();
        for (int i = 0; i < layers.length; i += 2) {
            @SuppressWarnings("unchecked")
            Holder<BannerPattern> pattern = lookup.getOrThrow((ResourceKey<BannerPattern>) layers[i]);
            builder.add(pattern, (DyeColor) layers[i + 1]);
        }
        ItemStack stack = new ItemStack(Items.BANNER.pick(base));
        stack.set(DataComponents.BANNER_PATTERNS, builder.build());
        return stack;
    }

    /** Die Wappen der Vorführung: ein Kreuzfahrer-Rock und ein blauer Umhang mit goldener Rose. */
    static ItemStack tabardArms(ServerLevel level) {
        return banner(level, DyeColor.WHITE, BannerPatterns.STRAIGHT_CROSS, DyeColor.RED);
    }

    static ItemStack cloakArms(ServerLevel level) {
        return banner(level, DyeColor.BLUE, BannerPatterns.FLOWER, DyeColor.YELLOW, BannerPatterns.BORDER, DyeColor.YELLOW);
    }

    static void tailor(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.server(TailoringShowcase::dress));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // die Werkstatt
        steps.add(look(X + 0.5, 0.2, Z - 2.2, X + 0.5, 1.2, Z + 3.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("schneiderei_1_werkstatt"));
        // der Held von vorn und von hinten (er schaut nach Norden, die Kamera steht vor ihm)
        steps.add(Step.command(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 180 0", X + 0.5, Showcase.ground, Z - 1.5)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schneiderei_2_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schneiderei_3_hinten"));
        // als Ritter: Rüstung darunter (ohne Helm – die Kapuze bleibt)
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        }));
        steps.add(Step.command(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 200 0", X + 0.5, Showcase.ground, Z - 1.5)));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schneiderei_4_ritter"));
        steps.add(Step.command(String.format(Locale.ROOT, "tp @s %.2f %d %.2f 150 0", X + 0.5, Showcase.ground, Z - 1.5)));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schneiderei_5_ritter_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        // das Fenster des Schneidertischs: ein Wappenrock und das Banner des Kreuzfahrers
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setItem(9, new ItemStack(Tailoring.get(Garment.HOOD).get()));
            player.getInventory().setItem(10, new ItemStack(Tailoring.get(Garment.CLOAK).get()));
            player.getInventory().setItem(11, cloakArms(level));
            player.getInventory().setItem(12, new ItemStack(Items.WOOL.pick(DyeColor.RED), 12));
            player.getInventory().setItem(13, new ItemStack(Items.DYE.pick(DyeColor.BLUE), 5));
            BlockPos table = new BlockPos(X + 2, Showcase.ground, Z + 2);
            player.openMenu(level.getBlockState(table).getMenuProvider(level, table));
            if (player.containerMenu instanceof TailorTableMenu menu) {
                menu.getSlot(TailorTableMenu.GARMENT).set(new ItemStack(Tailoring.get(Garment.TABARD).get()));
                menu.getSlot(TailorTableMenu.BANNER).set(tabardArms(level));
                menu.broadcastChanges();
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("schneiderei_6_tisch"));
        steps.add(Step.screen(minecraft -> null));
        // das Zubehörfenster mit den neuen Plätzen
        steps.add(Step.server(level -> AccessoryMenu.open(player(level))));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("schneiderei_7_zubehoer"));
        steps.add(Step.screen(minecraft -> null));
        // der Umhang in der Hand
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            ItemStack cloak = new ItemStack(Tailoring.get(Garment.CLOAK).get());
            cloak = TailorTableMenu.tailor(cloak, cloakArms(level));
            player.setItemInHand(InteractionHand.MAIN_HAND, cloak);
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(look(X + 0.5, 0.0, Z - 1.0, X + 0.5, 1.4, Z + 3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schneiderei_8_hand"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
    }

    /** Kapuze, Wappenrock und Umhang (mit Wappen) auf die Zubehörplätze des Spielers. */
    private static void dress(ServerLevel level) {
        ServerPlayer player = player(level);
        ItemStack hood = new ItemStack(Tailoring.get(Garment.HOOD).get());
        ItemStack tabard = TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.TABARD).get()), tabardArms(level));
        ItemStack cloak = TailorTableMenu.tailor(new ItemStack(Tailoring.get(Garment.CLOAK).get()), cloakArms(level));
        WornAccessories.set(player, WornAccessories.of(player).with(AccessorySlot.HOOD.first(), hood).with(AccessorySlot.TABARD.first(), tabard)
                .with(AccessorySlot.CLOAK.first(), cloak));
    }

    private static void stage(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 9, g - 1, Z - 9), new BlockPos(X + 9, g - 1, Z + 8), Blocks.GRASS_BLOCK.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, Z - 9), new BlockPos(X + 9, g + 8, Z + 8), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g - 1, Z - 3), new BlockPos(X + 5, g - 1, Z + 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z + 4), new BlockPos(X + 5, g + 4, Z + 4), io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.WHITE_PLASTER.base().get().defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z - 3), new BlockPos(X - 4, g + 4, Z + 4), io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.WHITE_PLASTER.base().get().defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 5, g, Z - 3), new BlockPos(X + 5, g + 4, Z + 4), io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.WHITE_PLASTER.base().get().defaultBlockState());
        for (int x = X - 4; x <= X + 5; x += 3) {
            for (int y = 0; y <= 4; y++) {
                level.setBlockAndUpdate(new BlockPos(x, g + y, Z + 4), Blocks.DARK_OAK_LOG.defaultBlockState());
            }
        }
        Showcase.fill(level, new BlockPos(X - 4, g + 5, Z - 3), new BlockPos(X + 5, g + 5, Z + 4), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 2, X + 3}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // der Schneidertisch, daneben Wolle und ein Webstuhl
        level.setBlockAndUpdate(new BlockPos(X + 2, g, Z + 2), Tailoring.TAILOR_TABLE.get().defaultBlockState().setValue(TailorTableBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(new BlockPos(X + 3, g, Z + 3), Blocks.LOOM.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 3), Blocks.WOOL.pick(DyeColor.RED).defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g + 1, Z + 3), Blocks.WOOL.pick(DyeColor.BLUE).defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 2), Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 3), Blocks.BARREL.defaultBlockState());
        // Banner an der Rückwand: die Wappen der Kleidung
        ItemStack[] arms = {tabardArms(level), cloakArms(level), banner(level, DyeColor.BLACK, BannerPatterns.HALF_HORIZONTAL, DyeColor.YELLOW)};
        int[] xs = {X - 2, X, X + 1};
        for (int i = 0; i < arms.length; i++) {
            BlockPos pos = new BlockPos(xs[i] + (i == 2 ? 0 : 0), g + 3, Z + 3);
            DyeColor base = ((net.minecraft.world.item.BannerItem) arms[i].getItem()).getColor();
            level.setBlockAndUpdate(pos, Blocks.WALL_BANNER.pick(base).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH));
            if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                banner.applyComponentsFromItemStack(arms[i]);
                banner.setChanged();
                level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
            }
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
