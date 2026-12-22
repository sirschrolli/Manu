package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.group.GroupScreen;
import io.github.sirschrolli.kingdomsatwar.client.group.LobbyClient;
import io.github.sirschrolli.kingdomsatwar.client.group.LobbyScreen;
import io.github.sirschrolli.kingdomsatwar.client.group.StartChoiceScreen;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScreen;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des gemeinsamen Starts (seit 1.0 Beta 17): die Frage „allein oder gemeinsam“ (auch in kleinen Fenstern und wie auf einem eigenen
 * Server), der Warteraum mit einem, drei und acht Spielern, die Nachfrage beim Start, der Countdown und die Einstellung im Gruppenfenster.
 */
final class LobbyShowcase {
    private static final String[] NAMES = {"Alina", "Bruno", "Cedric", "Dorothea", "Emil", "Frieda", "Gustav_derGrosse"};

    private LobbyShowcase() {}

    static void together(Deque<Step> steps) {
        List<ServerPlayer> guests = new ArrayList<>();
        steps.add(scale(2));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("time set 1000"));
        steps.add(Step.hud(true));
        steps.add(Showcase.tp(0.5, 0.0, -39.5, 180, 8));
        steps.add(Step.waitForChunks(200));

        // die Frage: erst nichts ausgewählt, dann die eine und die andere Karte
        steps.add(Step.server(level -> Lobby.ask(first(level), Lobby.Ask.WORLD)));
        steps.add(Step.until(() -> screen() instanceof StartChoiceScreen, 200));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_1_frage"));
        steps.add(focus(0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_2_frage_allein"));
        steps.add(focus(1));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_3_frage_gemeinsam"));
        steps.add(scale(4));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_4_frage_klein"));
        steps.add(scale(2));

        // der Warteraum: allein, zu dritt, zu acht
        steps.add(Step.once(minecraft -> {
            if (screen() instanceof StartChoiceScreen choice) {
                choice.choose(true);
            }
        }));
        steps.add(Step.until(() -> screen() instanceof LobbyScreen, 400));
        steps.add(Step.until(() -> LobbyClient.lobby().port() > 0, 400));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gemeinsam_5_warteraum_1"));
        steps.add(Step.server(level -> join(level, guests, 2)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.server(level -> {
            say(level, guests.get(0), "Bin da! Wartet ihr noch auf Bruno?");
            say(level, first(level), "Der kommt gerade. Ich hab schon Fackeln.");
            say(level, guests.get(1), "Hallo zusammen, ich hol mir nur noch etwas zu trinken.");
            Lobby.act(guests.get(0), new LobbyActionPayload(Action.READY, true));
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gemeinsam_6_warteraum_3"));
        steps.add(Step.once(minecraft -> {
            if (screen() instanceof LobbyScreen lobby) {
                lobby.pressStart();
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("gemeinsam_7_nachfrage"));
        steps.add(Step.server(level -> join(level, guests, NAMES.length)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.server(level -> {
            for (int i = 1; i < guests.size(); i += 2) {
                Lobby.act(guests.get(i), new LobbyActionPayload(Action.READY, true));
            }
        }));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gemeinsam_8_warteraum_8"));
        steps.add(scale(4));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_9_warteraum_klein"));
        steps.add(scale(2));
        steps.add(Step.server(level -> guests.forEach(guest -> Lobby.act(guest, new LobbyActionPayload(Action.READY, true)))));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gemeinsam_10_alle_bereit"));

        // drei, zwei, eins – und los (mit Intro)
        steps.add(Step.once(minecraft -> {
            if (screen() instanceof LobbyScreen lobby) {
                lobby.pressStart();
            }
        }));
        steps.add(Step.until(() -> LobbyClient.countdown() >= 0.0f && LobbyClient.countdown() < 2.75f, 200));
        steps.add(Step.screenshot("gemeinsam_11_drei"));
        steps.add(Step.until(() -> LobbyClient.countdown() < 1.7f, 200));
        steps.add(Step.screenshot("gemeinsam_12_zwei"));
        steps.add(Step.until(() -> screen() instanceof IntroScreen intro && intro.elapsed() > 8.0, 1200));
        steps.add(Step.screenshot("gemeinsam_13_intro"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("gemeinsam_14_gruppe"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new GroupScreen())));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("gemeinsam_15_gruppenfenster"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));

        // so sieht ein Gast den Warteraum auf einem eigenen Server (nur fürs Bild – der Server hier weiß von keinem)
        steps.add(Step.server(level -> {
            List<LobbyPayload.Entry> players = new ArrayList<>();
            for (ServerPlayer player : List.of(guests.get(0), first(level), guests.get(2), guests.get(3))) {
                players.add(new LobbyPayload.Entry(player.getUUID(), player.getGameProfile().name(), player != first(level)));
            }
            ModNetwork.send(first(level), new LobbyPayload(LobbyPayload.Phase.ROOM, "", guests.get(0).getUUID(), players, true, -1, "", 0, false, false, ""));
        }));
        steps.add(Step.until(() -> screen() instanceof LobbyScreen, 200));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("gemeinsam_16_warteraum_gast"));
        steps.add(Step.server(level -> ModNetwork.send(first(level), LobbyPayload.none(true, ""))));
        steps.add(Step.until(() -> screen() == null, 200));

        // dieselbe Frage auf einem eigenen Server
        steps.add(Step.server(level -> {
            for (ServerPlayer guest : guests) {
                Groups.leave(guest);
                ShowcaseGuest.leave(level, guest);
            }
            guests.clear();
            Lobby.ask(first(level), Lobby.Ask.SERVER);
        }));
        steps.add(Step.until(() -> screen() instanceof StartChoiceScreen, 200));
        steps.add(focus(1));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gemeinsam_17_frage_server"));
        steps.add(Step.once(minecraft -> LobbyClient.send(Action.ALONE, false)));
        steps.add(Step.until(() -> screen() == null, 200));
        steps.add(Step.server(level -> Lobby.reset()));
        steps.add(Step.waitTicks(10));
    }

    private static net.minecraft.client.gui.screens.Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private static Step scale(int scale) {
        return Step.once(minecraft -> {
            minecraft.options.guiScale().set(scale);
            minecraft.resizeGui();
        });
    }

    /** Wählt die {@code index}-te Karte so aus, wie es die Tabulatortaste täte (eine Maus gibt es hier nicht). */
    private static Step focus(int index) {
        return Step.once(minecraft -> {
            if (screen() instanceof StartChoiceScreen choice) {
                minecraft.setLastInputType(InputType.KEYBOARD_TAB);
                GuiEventListener card = choice.children().get(index);
                choice.setFocused(card);
            }
        });
    }

    private static void join(ServerLevel level, List<ServerPlayer> guests, int count) {
        while (guests.size() < count) {
            int i = guests.size();
            ServerPlayer guest = ShowcaseGuest.join(level, NAMES[i], new Vec3(-4.5 + 1.6 * i, Showcase.ground, -44.5), 0.0f, ItemStack.EMPTY,
                    GameType.SURVIVAL);
            guest.connection.markClientLoaded();
            if (i % 3 == 0) {
                guest.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                guest.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            } else if (i % 3 == 1) {
                guest.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
                guest.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
            }
            guests.add(guest);
        }
    }

    private static void say(ServerLevel level, ServerPlayer who, String text) {
        Component line = Component.empty().append(Component.literal("<" + who.getGameProfile().name() + "> ").withStyle(ChatFormatting.GRAY)).append(text);
        level.getServer().getPlayerList().broadcastSystemMessage(line, false);
    }

    private static ServerPlayer first(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }
}
