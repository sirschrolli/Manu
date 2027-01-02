package io.github.sirschrolli.kingdomsatwar.client.curse;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.curse.Curses;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Die verfluchten Gegenstände im Client (seit 3.6.3): der Priester und das Fluchmal – eine kleine violette Flamme oben rechts im Fach
 * jedes Stücks, auf dem ein Fluch liegt (sie flackert leise). Ein gelöster Fluch trägt kein Mal.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CurseClient {
    private static final Identifier MARK = KingdomsAtWar.id("curse/mark");

    private CurseClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Cursed.PRIEST.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
    }

    /** Für alle Gegenstände angemeldet (welche einen Fluch tragen können, ließe sich hier noch nicht fragen); ohne Fluch tut es nichts. */
    @SubscribeEvent
    static void registerDecorations(RegisterItemDecorationsEvent event) {
        IItemDecorator mark = CurseClient::mark;
        for (Item item : BuiltInRegistries.ITEM) {
            event.register(item, mark);
        }
    }

    /**
     * Ein violetter Hauch steigt von der Hand auf, die eine verfluchte Waffe führt – bei jedem Spieler in der Nähe; beim eigenen nur, wenn
     * man ihn von außen sieht (in der Ich-Sicht stünden die Funken sonst groß vor den Augen).
     */
    @SubscribeEvent
    static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        net.minecraft.client.multiplayer.ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
        net.minecraft.util.RandomSource random = level.getRandom();
        for (net.minecraft.client.player.AbstractClientPlayer player : level.players()) {
            ItemStack hand = player.getMainHandItem();
            if (!Curses.cursed(hand) || !Curses.weapon(hand) || player.isInvisible() || player.distanceToSqr(minecraft.player) > 1024.0
                    || (player == minecraft.player && firstPerson) || random.nextInt(4) != 0) {
                continue;
            }
            float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
            double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0 : -1.0;
            // (−cos, −sin) zeigt nach rechts, (−sin, cos) nach vorn
            double x = player.getX() - Mth.cos(yaw) * 0.38 * side - Mth.sin(yaw) * 0.15;
            double z = player.getZ() - Mth.sin(yaw) * 0.38 * side + Mth.cos(yaw) * 0.15;
            double y = player.getY() + (player.isCrouching() ? 0.5 : 0.72) + random.nextDouble() * 0.6;
            if (random.nextInt(5) == 0) {
                level.addParticle(net.minecraft.core.particles.ParticleTypes.WITCH, x, y, z, 0.0, 0.0, 0.0);
            } else {
                level.addParticle(WISP, x + (random.nextDouble() - 0.5) * 0.18, y, z + (random.nextDouble() - 0.5) * 0.18, 0.0, 0.02, 0.0);
            }
        }
    }

    private static final net.minecraft.core.particles.DustParticleOptions WISP = new net.minecraft.core.particles.DustParticleOptions(0x9B3FD8, 0.6f);

    private static boolean mark(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        if (!Curses.cursed(stack)) {
            return false;
        }
        float flicker = 0.78f + 0.22f * Mth.sin((Util.getMillis() % 100000L) / 170.0f + x * 0.7f + y * 0.3f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, MARK, x + 10, y, 6, 8, ARGB.white(flicker));
        return false;
    }
}
