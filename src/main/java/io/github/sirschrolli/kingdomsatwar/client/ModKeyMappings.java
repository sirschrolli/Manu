package io.github.sirschrolli.kingdomsatwar.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.network.DragonBreathPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Tastenbelegung der Mod (änderbar unter Optionen → Steuerung → Tastenbelegung). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ModKeyMappings {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(KingdomsAtWar.id("dragons"));
    /** Drachenodem beim Reiten (Standard: R). */
    public static final KeyMapping DRAGON_BREATH = new KeyMapping("key.kingdomsatwar.dragon_breath", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_R, CATEGORY);
    public static final KeyMapping.Category MAGIC = new KeyMapping.Category(KingdomsAtWar.id("magic"));
    /** Zauberkreis: gedrückt halten, Zauber mit der Maus wählen, loslassen (Standard: V). */
    public static final KeyMapping SPELL_WHEEL = new KeyMapping("key.kingdomsatwar.spell_wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_V, MAGIC);

    public static final KeyMapping.Category HERO = new KeyMapping.Category(KingdomsAtWar.id("hero"));
    /**
     * Der Talentbaum (Standard: K) – seit 3.9.1 direkt, für Helden wie für Vampire; der Charakter und der Blutpfad sind Knöpfe unten
     * im Baum (Name und Kennung der Taste bleiben, damit eine eigene Belegung erhalten bleibt).
     */
    public static final KeyMapping CHARACTER = new KeyMapping("key.kingdomsatwar.character", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_K, HERO);
    /** Streicheln, die Belohnung der Legende: das Wesen vor einem (Standard: G; gedrückt halten streichelt weiter). */
    public static final KeyMapping PAT = new KeyMapping("key.kingdomsatwar.pat", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_G, HERO);
    /** Die Chronik des Siegels aufschlagen – seit 0.79 ohne Buch im Gepäck (Standard: J). */
    public static final KeyMapping CHRONICLE = new KeyMapping("key.kingdomsatwar.chronicle", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_J, HERO);

    /** Das Fischbuch aufschlagen (Standard: H). */
    public static final KeyMapping FISH_BOOK = new KeyMapping("key.kingdomsatwar.fish_book", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_H, HERO);

    /**
     * Die gewählte Heldenfähigkeit einsetzen; gehalten öffnet sie das Fähigkeitenrad (seit 1.11, Standard: die Taste links
     * unten neben der Umschalttaste – Z, auf deutschen Tastaturen Y).
     */
    public static final KeyMapping ABILITY = new KeyMapping("key.kingdomsatwar.ability", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, HERO);

    /** Das Zubehörfenster: Rücken, Amulette, Ringe, Armreife, Gürtel (seit 2.0, Standard: I). */
    public static final KeyMapping ACCESSORIES = new KeyMapping("key.kingdomsatwar.accessories", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_I, HERO);
    /** Den Rucksack auf dem Rücken öffnen (seit 2.0, Standard: B). */
    public static final KeyMapping BACKPACK = new KeyMapping("key.kingdomsatwar.backpack", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_B, HERO);

    /** Vampire: in eine Fledermaus verwandeln und zurück (seit 2.1.1, Standard: N). */
    public static final KeyMapping BAT_FORM = new KeyMapping("key.kingdomsatwar.bat_form", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_N, HERO);

    /** Das Gruppenfenster: Freunde einladen, Truppen verleihen (seit 1.0 Beta 18, Standard: O). */
    public static final KeyMapping GROUP = new KeyMapping("key.kingdomsatwar.group", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_O, HERO);

    private ModKeyMappings() {}

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(DRAGON_BREATH);
        event.registerCategory(MAGIC);
        event.register(SPELL_WHEEL);
        event.registerCategory(HERO);
        event.register(CHARACTER);
        event.register(PAT);
        event.register(CHRONICLE);
        event.register(FISH_BOOK);
        event.register(ABILITY);
        event.register(ACCESSORIES);
        event.register(BACKPACK);
        event.register(BAT_FORM);
        event.register(GROUP);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (GROUP.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                minecraft.gui.setScreen(new io.github.sirschrolli.kingdomsatwar.client.group.GroupScreen());
            }
        }
        while (CHARACTER.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                // seit 3.9.1 nur noch der Talentbaum – für alle; unten darin führen Knöpfe zum Charakterfenster und, für Vampire, zum
                // Blutpfad (bis 3.9.0 kam zuerst das Charakterfenster, für Vampire der Blutpfad)
                minecraft.gui.setScreen(new io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen());
            }
        }
        while (CHRONICLE.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                ClientPacketDistributor.sendToServer(io.github.sirschrolli.kingdomsatwar.network.RequestChroniclePayload.INSTANCE);
            }
        }
        while (FISH_BOOK.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                ClientPacketDistributor.sendToServer(io.github.sirschrolli.kingdomsatwar.network.RequestFishBookPayload.INSTANCE);
            }
        }
        while (ACCESSORIES.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                ClientPacketDistributor.sendToServer(new io.github.sirschrolli.kingdomsatwar.network.AccessoryPayload(
                        io.github.sirschrolli.kingdomsatwar.network.AccessoryPayload.OPEN));
            }
        }
        while (BACKPACK.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                ClientPacketDistributor.sendToServer(new io.github.sirschrolli.kingdomsatwar.network.AccessoryPayload(
                        io.github.sirschrolli.kingdomsatwar.network.AccessoryPayload.BACKPACK));
            }
        }
        while (BAT_FORM.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) {
                if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(minecraft.player)) {
                    ClientPacketDistributor.sendToServer(io.github.sirschrolli.kingdomsatwar.network.BatFormPayload.INSTANCE);
                } else {
                    minecraft.player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.kingdomsatwar.bat.not_vampire")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            }
        }
        while (DRAGON_BREATH.consumeClick()) {
            if (minecraft.player != null && minecraft.player.getVehicle() instanceof DragonEntity dragon
                    && dragon.getControllingPassenger() == minecraft.player) {
                ClientPacketDistributor.sendToServer(DragonBreathPayload.INSTANCE);
            }
        }
    }
}
