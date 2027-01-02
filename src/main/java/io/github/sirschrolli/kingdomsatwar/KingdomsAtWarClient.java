package io.github.sirschrolli.kingdomsatwar;

import io.github.sirschrolli.kingdomsatwar.enchant.ExactIngredients;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Nur im Spiel (nicht auf dem Server): Einstellungs-Knopf in der Mod-Liste. */
@Mod(value = KingdomsAtWar.MODID, dist = Dist.CLIENT)
public final class KingdomsAtWarClient {
    public KingdomsAtWarClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        ExactIngredients.atHand(KingdomsAtWarClient::atHand);
    }

    /** Was der Spieler bei sich und im offenen Feld hat: Damit vergleicht das Rezeptbuch, ob wirklich alles da ist. */
    private static List<ItemStack> atHand() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? List.of() : player.containerMenu.slots.stream().map(Slot::getItem).toList();
    }
}
