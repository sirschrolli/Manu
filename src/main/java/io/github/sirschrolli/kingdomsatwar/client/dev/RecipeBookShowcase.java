package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Locks;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;

/**
 * Vorführung des Rezeptbuchs bei „Reparatur abschreiben“ (1.1.5, {@code rezeptbuch}), so wie es im Video des Nutzers schiefging: erst nur ein
 * Buch mit Schutz III (nicht machbar, der Klick zeigt, was fehlt, der Filter lässt nichts übrig), dann auch das mit Reparatur (machbar, der
 * Klick legt das richtige ein), am Ende das falsche von Hand (der Hinweis).
 */
final class RecipeBookShowcase {
    private RecipeBookShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static ItemStack book(ServerLevel level, ResourceKey<Enchantment> enchantment, int strength) {
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), strength);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    /** Klickt an diese Stelle, vom linken oberen Eck des aufgeklappten Rezeptbuchs aus. */
    private static void click(Minecraft minecraft, double dx, double dy) {
        Screen screen = minecraft.gui.screen();
        MouseButtonEvent event = new MouseButtonEvent((screen.width - 147) / 2 - 86 + dx, (screen.height - 166) / 2 + dy,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void hover(Deque<Step> steps, double dx, double dy) {
        for (int k = 0; k < 2; k++) {
            steps.add(Step.once(minecraft -> {
                double scale = minecraft.getWindow().getGuiScale();
                Screen screen = minecraft.gui.screen();
                try {
                    for (String name : new String[] {"xpos", "ypos"}) {
                        java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                        field.setAccessible(true);
                        field.setDouble(minecraft.mouseHandler, scale * (name.equals("xpos") ? (screen.width - 147) / 2 - 86 + dx : (screen.height - 166) / 2 + dy));
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }));
            steps.add(Step.waitTicks(4));
        }
    }

    static void book(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("recipe take @s *"));
        steps.add(Step.command("recipe give @s kingdomsatwar:mending_book_copy"));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
            minecraft.player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, true);
            minecraft.player.getRecipeBook().setFiltering(RecipeBookType.CRAFTING, false);
        }));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = (ServerLevel) player.level();
            player.getInventory().setItem(9, new ItemStack(Items.EXPERIENCE_BOTTLE, 32));
            player.getInventory().setItem(10, book(level, Enchantments.PROTECTION, 3));
            player.getInventory().setItem(11, new ItemStack(Locks.BLANK_ENCHANTED_BOOK.get(), 2));
            BlockPos table = new BlockPos(player.getBlockX() + 2, player.getBlockY(), player.getBlockZ());
            level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CraftingMenu(id, inventory, ContainerLevelAccess.create(level, table)),
                    Component.translatable("container.crafting")));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof CraftingScreen, 100));
        steps.add(Step.waitTicks(20));
        // nur Schutz III: rot hinterlegt
        steps.add(Step.screenshot("rezeptbuch_1_schutz"));
        // ein Klick zeigt, was fehlt: das Buch mit Reparatur
        steps.add(Step.once(minecraft -> click(minecraft, 23.0, 43.0)));
        steps.add(Step.waitTicks(10));
        hover(steps, 147.0 + 2.0 + 48.0 + 8.0, 17.0 + 8.0);
        steps.add(Step.screenshot("rezeptbuch_2_was_fehlt"));
        // „machbar“ eingeschaltet: nichts da
        hover(steps, 400.0, 300.0);
        steps.add(Step.once(minecraft -> click(minecraft, 123.0, 20.0)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("rezeptbuch_3_filter"));
        // jetzt auch das mit Reparatur: Es taucht auf, und ein Klick legt genau dieses ein
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getInventory().setItem(20, book((ServerLevel) player.level(), Enchantments.MENDING, 1));
            player.containerMenu.broadcastChanges();
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("rezeptbuch_4_machbar"));
        steps.add(Step.once(minecraft -> click(minecraft, 23.0, 43.0)));
        steps.add(Step.waitTicks(10));
        hover(steps, 147.0 + 2.0 + 48.0 + 8.0, 17.0 + 8.0);
        steps.add(Step.screenshot("rezeptbuch_5_ergebnis"));
        // von Hand das falsche: der Hinweis
        hover(steps, 400.0, 300.0);
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.containerMenu.getSlot(2).set(book((ServerLevel) player.level(), Enchantments.PROTECTION, 3));
            player.containerMenu.broadcastChanges();
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("rezeptbuch_6_hinweis"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(10));
    }
}
