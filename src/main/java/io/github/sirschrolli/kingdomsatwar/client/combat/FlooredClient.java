package io.github.sirschrolli.kingdomsatwar.client.combat;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.group.GroupClient;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Floored;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Umgeworfen (seit 2.0): Die eigene Haltung rechnet das eigene Spiel – also legt sich hier auch der eigene Spieler hin, solange {@link Floored} es sagt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class FlooredClient {
    /** Haben wir ihn hingelegt (und nicht das Aufhelfen der Gruppe)? */
    private static boolean laid;

    private FlooredClient() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Player self = Minecraft.getInstance().player;
        if (self == null) {
            laid = false;
            return;
        }
        boolean down = Floored.is(self) && self.isAlive();
        if (down && self.getForcedPose() == null) {
            self.setForcedPose(Pose.SWIMMING);
            laid = true;
        } else if (!down && laid) {
            laid = false;
            if (self.getForcedPose() == Pose.SWIMMING && GroupClient.down(self.getUUID()) == null) {
                self.setForcedPose(null);
            }
        }
    }
}
