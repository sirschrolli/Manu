package io.github.sirschrolli.kingdomsatwar.client.iridia;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.BristleRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.FlitterRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.IridiaRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.LiftSwarmRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.PetalWhirlRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaCall;
import io.github.sirschrolli.kingdomsatwar.network.IridiaCallPayload;
import io.github.sirschrolli.kingdomsatwar.network.IridiaHexPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * Was man von Iridia mit eigenen Augen sieht (2.0): Ruft sie, schließen sich zuletzt zwei gläserne Flügel vor dem Bild und gehen auf ihrer Wiese wieder auf. Bannen einen die Augen
 * auf ihren Flügeln, zieht ein bunter Strudel vom Rand herein, und der Blick wandert von selbst zu ihr – wegdrehen hilft.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class IridiaClient {
    private static final Identifier WINDOW = KingdomsAtWar.id("textures/gui/iridia/fenster.png");
    private static final Identifier SPELL = KingdomsAtWar.id("textures/gui/iridia/bann.png");
    private static final Identifier LAYER = KingdomsAtWar.id("iridia");
    /** So lange (Ticks) schließen sich die Flügel, so lange bleiben sie drüben noch zu, so lange gehen sie auf. */
    private static final int CLOSES = 20;
    private static final int WAITS = 14;
    private static final int OPENS = 26;
    /** So weit (Grad je Tick) zieht der Bann den Blick. */
    private static final float DRAG = 1.5f;

    private enum Curtain {
        OPEN, CALLED, SHUT, OPENING
    }

    private static Curtain curtain = Curtain.OPEN;
    private static int ticks;
    private static int source = -1;
    private static float hexNow;
    private static float hexO;
    private static float hexWant;

    private IridiaClient() {}

    // =====================================================================================
    // Anmelden
    // =====================================================================================

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(IridiaHexPayload.TYPE, (payload, context) -> {
            source = payload.entity();
            hexWant = payload.hex();
        });
        event.register(IridiaCallPayload.TYPE, (payload, context) -> {
            ticks = 0;
            curtain = switch (payload.stage()) {
                case IridiaCallPayload.BEGIN -> Curtain.CALLED;
                case IridiaCallPayload.ARRIVED -> Curtain.SHUT;
                default -> curtain == Curtain.OPEN ? Curtain.OPEN : Curtain.OPENING;
            };
        });
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(LAYER, IridiaClient::render);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Iridia.IRIDIA.get(), IridiaRenderer::new);
        event.registerEntityRenderer(Iridia.FLITTER.get(), FlitterRenderer::new);
        event.registerEntityRenderer(Iridia.BRISTLE.get(), BristleRenderer::new);
        event.registerEntityRenderer(Iridia.WHIRL.get(), PetalWhirlRenderer::new);
        event.registerEntityRenderer(Iridia.SWARM.get(), LiftSwarmRenderer::new);
        event.registerEntityRenderer(Iridia.LITTLE_IRIDIA.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.LittleIridiaRenderer::new);
        event.registerEntityRenderer(Iridia.BLADE_FLITTER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.BladeFlitterRenderer::new);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        curtain = Curtain.OPEN;
        hexNow = hexO = hexWant = 0.0f;
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        ticks++;
        if (curtain == Curtain.SHUT && ticks >= WAITS) {
            curtain = Curtain.OPENING;
            ticks = 0;
        } else if (curtain == Curtain.OPENING && ticks >= OPENS || curtain == Curtain.CALLED && ticks > IridiaCall.TICKS + 200) {
            curtain = Curtain.OPEN;
        }
        hexO = hexNow;
        hexNow += (hexWant - hexNow) * 0.35f;
        LocalPlayer player = minecraft.player;
        if (player == null || player.level().dimension() != BossArenaKind.IRIDIA.level() && hexWant > 0.0f && !(player.level().getEntity(source) instanceof IridiaEntity)) {
            hexWant = 0.0f;
            return;
        }
        if (hexNow > 0.06f && player.level().getEntity(source) instanceof IridiaEntity iridia && !player.isSpectator()) {
            drag(player, iridia.position().add(0.0, IridiaEntity.FLOATS + 1.0, 0.0));
        }
    }

    /** Der Blick wandert zu ihr – aber nur, solange man noch ungefähr hinsieht. */
    private static void drag(LocalPlayer player, Vec3 eye) {
        Vec3 to = eye.subtract(player.getEyePosition());
        float yaw = Mth.wrapDegrees((float) (-Mth.atan2(to.x, to.z) * Mth.RAD_TO_DEG) - player.getYRot());
        float pitch = (float) (-Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG) - player.getXRot();
        if (Math.abs(yaw) > 64.0f) {
            return;
        }
        float most = DRAG * hexNow;
        player.turn(Mth.clamp(yaw * 0.2f, -most, most) / 0.15, Mth.clamp(pitch * 0.2f, -most, most) / 0.15);
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        float hex = Mth.lerp((float) event.getPartialTick(), hexO, hexNow);
        if (hex > 0.01f) {
            event.setFOV(event.getFOV() * (1.0f - 0.16f * hex));
        }
    }

    // =====================================================================================
    // Was vor dem Bild liegt
    // =====================================================================================

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float hex = Mth.lerp(partial, hexO, hexNow);
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (hex > 0.02f) {
            int size = (int) (Math.sqrt(w * w + h * h) * (1.25f - 0.2f * hex));
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0f, h / 2.0f);
            g.pose().rotate((ticks + partial) * 0.045f);
            g.blit(RenderPipelines.GUI_TEXTURED, SPELL, -size / 2, -size / 2, 0.0f, 0.0f, size, size, 256, 256, 256, 256, ARGB.color(Math.round(225.0f * hex), 0xFFFFFF));
            g.pose().popMatrix();
        }
        float shut = shut(partial);
        if (shut > 0.0f) {
            int half = w / 2 + 1;
            int off = Math.round(half * (1.0f - shut));
            g.fill(0, 0, w, h, ARGB.color(Math.round(150.0f * shut * shut), 0x06040C));
            g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, -off, 0, 0.0f, 0.0f, half, h, 256, 256, 512, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, w - half + off, 0, 256.0f, 0.0f, half, h, 256, 256, 512, 256);
        }
    }

    /** Wie weit die Flügel geschlossen sind (0 offen, 1 zu). */
    private static float shut(float partial) {
        float t = ticks + partial;
        return switch (curtain) {
            case OPEN -> 0.0f;
            case CALLED -> {
                float k = Mth.clamp((t - IridiaCall.TICKS + CLOSES + 4.0f) / CLOSES, 0.0f, 1.0f);
                yield k * k * k;
            }
            case SHUT -> 1.0f;
            case OPENING -> {
                float k = Mth.clamp(t / OPENS, 0.0f, 1.0f);
                yield 1.0f - k * k * (3.0f - 2.0f * k);
            }
        };
    }
}
