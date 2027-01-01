package io.github.sirschrolli.kingdomsatwar.client.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.HorseshoeItem;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Auf dem Dorffest mitmachen (seit 2.0). Im Reigen führt das Spiel den eigenen Spieler im Takt der Musik im Kreis herum (umschauen kann er sich frei, Schleichen hört auf); im Sack kann er nur
 * springen, und je besser er den Takt trifft, desto weiter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class RevelClient {
    public static final Identifier LAYER = KingdomsAtWar.id("revel_hud");
    private static final ContextKey<Sack> SACK = new ContextKey<>(KingdomsAtWar.id("revel_sack"));
    /** So lange (Ticks) läuft der Zeiger von einem Ende zum anderen. */
    private static final float SWEEP = 14.0f;
    /** So weit (Blöcke) geht ein Hüpfer im schlechtesten Fall, so viel kommt im besten dazu, und so viel davon macht die Geschwindigkeit beim Absprung aus. */
    private static final double SHORT = 0.55;
    private static final double MORE = 1.15;
    private static final double CARRY = 7.2;
    /** So schnell (Blöcke je Tick) stellt er sich in den Kreis. */
    private static final double APPROACH = 0.30;

    private record Sack(ItemStackRenderState item, boolean flies) {}

    private static Revel last = Revel.NONE;
    private static @Nullable ClientInput own;
    private static @Nullable CameraType view;
    private static int age;
    private static boolean air;
    private static int landed;
    private static float hop = -1.0f;
    private static int hopped = 1000;
    private static double way;
    private static double speed;
    private static boolean music;
    /** Wo gerade getanzt wird, und seit wann ({@code null}: nirgends). */
    private static @Nullable Vec3 ring;
    private static long since;

    private RevelClient() {}

    /** Die Tasten, solange er mitmacht: Gehen kann er nicht, springen nur im Sack, schleichen (aufhören) immer. */
    private static final class Led extends KeyboardInput {
        Led(Options options) {
            super(options);
        }

        @Override
        public void tick() {
            super.tick();
            this.keyPresses = new Input(false, false, false, false, this.keyPresses.jump() && hops(), this.keyPresses.shift(), false);
            this.moveVector = Vec2.ZERO;
        }
    }

    private static boolean hops() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && last.is(Revel.Kind.SACK) && player.level().getGameTime() >= last.since();
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            last = Revel.NONE;
            own = null;
            view = null;
            music = false;
            ring = null;
            return;
        }
        Revel revel = Revel.of(player);
        if (revel.kind() != last.kind()) {
            begin(minecraft, player, revel);
        }
        last = revel;
        age++;
        hopped++;
        if (!revel.is(Revel.Kind.NONE) && !(player.input instanceof Led)) {
            own = player.input;
            player.input = new Led(minecraft.options);
        }
        if (minecraft.level.getGameTime() % 10 == 0) {
            var dancers = minecraft.level.getEntitiesOfClass(RevellerEntity.class, player.getBoundingBox().inflate(44.0, 20.0, 44.0), who -> who.loop().equals(RevellerEntity.DANCE) && who.ring() != null);
            boolean dance = !dancers.isEmpty();
            ring = dance ? dancers.getFirst().ring() : null;
            since = dance ? dancers.getFirst().since() : 0L;
            // (auch auf dem Jahrmarkt spielt jemand)
            music = dance || !minecraft.level.getEntitiesOfClass(RevellerEntity.class, player.getBoundingBox().inflate(30.0, 16.0, 30.0), who -> who.loop().startsWith("spielt_")).isEmpty();
        }
    }

    /** Schaut dieser hier beim Tanzen zu und klatscht im Takt? Dann, wie weit er im Klatschen ist (0 bis 1, zwei Schläge), sonst −1. */
    public static float claps(net.minecraft.world.entity.Entity who, float partialTicks) {
        Vec3 center = ring;
        if (center == null || (who.getUUID().hashCode() & 3) == 0 || who.position().distanceToSqr(center) > 81.0) {
            return -1.0f;
        }
        return (float) Mth.positiveModulo(Choreography.beat(who.level().getGameTime() - 1 + partialTicks - since) / 2.0, 1.0);
    }

    private static void begin(Minecraft minecraft, LocalPlayer player, Revel revel) {
        age = 0;
        air = false;
        landed = 0;
        hop = -1.0f;
        way = 0.0;
        speed = 0.0;
        if (revel.is(Revel.Kind.NONE)) {
            if (player.input instanceof Led) {
                player.input = own != null ? own : new KeyboardInput(minecraft.options);
            }
            own = null;
            if (view != null && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
                minecraft.options.setCameraType(view);
            }
            view = null;
        } else if ((revel.is(Revel.Kind.DANCE) || revel.is(Revel.Kind.SACK) || revel.is(Revel.Kind.BALL)) && minecraft.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            // (man will sich ja tanzen sehen; wer umschaltet, behält seine Sicht)
            view = minecraft.options.getCameraType();
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        Revel revel = Revel.of(player);
        switch (revel.kind()) {
            case DANCE -> dance(player, revel);
            case BALL -> ball(player, revel);
            case SACK -> hop(player, revel);
            case PIES -> player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            default -> {}
        }
    }

    private static void dance(LocalPlayer player, Revel revel) {
        double beat = Choreography.beat(player.level().getGameTime() - revel.since());
        double before = beat - Choreography.beat(1.0);
        Vec3 to = Choreography.spot(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
        Vec3 way = new Vec3(to.x - player.getX(), 0.0, to.z - player.getZ());
        double far = way.length();
        if (far > APPROACH) {
            way = way.scale(APPROACH / far);
        }
        player.setPos(player.getX() + way.x, player.getY(), player.getZ() + way.z);
        player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
        float yaw = Choreography.yaw(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
        if (age < 16) {
            player.setYRot(Mth.approachDegrees(player.getYRot(), yaw, 16.0f));
            player.setXRot(Mth.approach(player.getXRot(), 14.0f, 5.0f));
        } else {
            // die Kamera dreht sich mit dem Kreis, umschauen kann er sich trotzdem
            player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw - Choreography.yaw(revel.center(), revel.radius(), revel.slot(), revel.count(), before)));
        }
    }

    /** Auf dem Hofball: auf seinem Platz neben der Dame (oder dem Herrn); die Kamera folgt dem Paar, nicht jeder Drehung. */
    private static void ball(LocalPlayer player, Revel revel) {
        double ticks = player.level().getGameTime() - revel.since();
        BallDance.Step step = revel.step(ticks);
        Vec3 way = new Vec3(step.at().x - player.getX(), 0.0, step.at().z - player.getZ());
        double far = way.length();
        if (far > APPROACH) {
            way = way.scale(APPROACH / far);
        }
        player.setPos(player.getX() + way.x, player.getY(), player.getZ() + way.z);
        player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
        if (age < 16) {
            player.setYRot(Mth.approachDegrees(player.getYRot(), step.course(), 16.0f));
            player.setXRot(Mth.approach(player.getXRot(), 16.0f, 5.0f));
        } else {
            player.setYRot(player.getYRot() + Mth.wrapDegrees(step.course() - revel.step(ticks - 1.0).course()));
        }
    }

    /** Nach vorn rechnet das Fest (die Bahn ist eben und frei), nach oben und unten Minecraft: So schiebt ihn auch niemand aus der Bahn, der im Weg steht. */
    private static void hop(LocalPlayer player, Revel revel) {
        if (player.level().getGameTime() < revel.since()) {
            way = 0.0;
            speed = 0.0;
        }
        if (player.onGround()) {
            if (air) {
                air = false;
                landed = 0;
                player.playSound(SoundEvents.WOOL_FALL, 0.7f, 0.9f);
            } else {
                landed++;
            }
            speed = 0.0;
        } else {
            air = true;
            way += speed;
            speed *= 0.91;
        }
        Vec3 on = revel.center().add(revel.ahead().scale(way));
        player.setPos(on.x, player.getY(), on.z);
        player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
    }

    /** Wie weit er auf seiner Bahn ist (Blöcke). */
    public static double way() {
        return way;
    }

    /** Der Zeiger, so viele Ticks nach der Landung (−1 bis 1); in der Mitte springt man am weitesten. */
    private static float marker(float ticks) {
        float t = Mth.positiveModulo(ticks / SWEEP, 2.0f);
        return t < 1.0f ? t * 2.0f - 1.0f : 3.0f - t * 2.0f;
    }

    private static float power(float ticks) {
        return 1.0f - Math.abs(marker(ticks));
    }

    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player || !Revel.of(player).is(Revel.Kind.SACK)) {
            return;
        }
        float power = power(landed);
        hop = power;
        hopped = 0;
        speed = (SHORT + MORE * power) / CARRY;
        player.setDeltaMovement(0.0, player.getDeltaMovement().y * 0.9, 0.0);
        player.playSound(SoundEvents.WOOL_STEP, 0.8f, 0.8f + 0.5f * power);
    }

    /** Wo er im Bild steht und wohin er sich wendet ({@code HeroMoves}): im Reigen genau auf seinem Platz; und in Händen hält er dabei nichts. */
    public static void stand(LivingEntity entity, HumanoidRenderState state) {
        Revel revel = entity instanceof Player player ? Revel.of(player) : Revel.NONE;
        if (revel.is(Revel.Kind.NONE)) {
            if (state.getRenderData(SACK) != null) {
                state.setRenderData(SACK, null);
            }
            return;
        }
        float yaw;
        if (revel.is(Revel.Kind.DANCE)) {
            double beat = Choreography.beat(entity.level().getGameTime() - 1 + state.partialTick - revel.since());
            yaw = Choreography.yaw(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
            if (entity != Minecraft.getInstance().player) {
                Vec3 at = Choreography.spot(revel.center(), revel.radius(), revel.slot(), revel.count(), beat);
                if (Math.hypot(at.x - state.x, at.z - state.z) < 1.5) {
                    state.x = at.x;
                    state.z = at.z;
                }
            }
        } else if (revel.is(Revel.Kind.BALL)) {
            BallDance.Step step = revel.step(entity.level().getGameTime() - 1 + state.partialTick - revel.since());
            yaw = step.yaw();
            if (entity != Minecraft.getInstance().player && Math.hypot(step.at().x - state.x, step.at().z - state.z) < 1.5) {
                state.x = step.at().x;
                state.z = step.at().z;
            }
        } else {
            yaw = revel.is(Revel.Kind.SACK) ? 90.0f * revel.slot() : revel.radius();
        }
        float look = state.bodyRot + state.yRot;
        state.bodyRot = yaw;
        state.yRot = Mth.clamp(Mth.wrapDegrees(look - yaw), -65.0f, 65.0f);
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.setRenderData(SACK, revel.is(Revel.Kind.SACK)
                ? new Sack(FairParts.part(Minecraft.getInstance().getItemModelResolver(), "sack_worn", entity.level()), !entity.onGround()) : null);
    }

    // =====================================================================================
    // Der Sack
    // =====================================================================================

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new SackLayer(renderer));
            }
        }
    }

    private static final class SackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
        SackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            Sack sack = state.getRenderData(SACK);
            if (sack == null || sack.item().isEmpty() || state.isInvisible) {
                return;
            }
            poseStack.pushPose();
            // (im Rahmen des Modells ist oben unten, und die Füße stehen bei 1,5)
            poseStack.translate(0.0f, 1.501f - (sack.flies() ? 0.20f : 0.0f), 0.0f);
            poseStack.rotate(Axis.ZP.rotationDegrees(180.0f));
            poseStack.scale(1.0f, sack.flies() ? 0.84f : 1.0f, 1.0f);
            poseStack.translate(0.0f, 0.5f, 0.0f);
            sack.item().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    // =====================================================================================
    // Anzeige und Musik
    // =====================================================================================

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, LAYER, RevelClient::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gui.hud.isHidden() || player.isSpectator()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(true);
        Revel revel = Revel.of(player);
        if (revel.is(Revel.Kind.SACK)) {
            boolean runs = player.level().getGameTime() >= revel.since();
            bar(g, runs ? air ? hop < 0.0f ? 0.0f : 1.0f - hop : marker(landed + partial) : -1.0f, true, air || !runs, hopped + partial);
            return;
        }
        float power = HorseshoeItem.power(player, partial);
        if (power > 0.0f) {
            bar(g, power * 2.0f - 1.0f, false, false, 1000.0f);
        }
    }

    /** Ein schmaler Balken über der Schnellleiste: beim Sackhüpfen mit dem grünen Feld in der Mitte, beim Hufeisen füllt er sich. */
    private static void bar(GuiGraphicsExtractor g, float marker, boolean zones, boolean faded, float since) {
        int w = 122;
        int x = (g.guiWidth() - w) / 2;
        int y = g.guiHeight() - 92;
        g.fill(x - 3, y - 3, x + w + 3, y + 10, 0xFF1D140C);
        g.fill(x - 2, y - 2, x + w + 2, y + 9, 0xFFB98A3E);
        g.fill(x - 1, y - 1, x + w + 1, y + 8, 0xFF3A2716);
        if (zones) {
            for (int i = 0; i < w; i++) {
                float p = 1.0f - Math.abs((i + 0.5f) / w * 2.0f - 1.0f);
                int color = p > 0.82f ? 0xFF6DBE45 : p > 0.6f ? 0xFFA8B93C : p > 0.34f ? 0xFFD09A35 : 0xFFA24A2C;
                g.fill(x + i, y, x + i + 1, y + 7, faded ? dim(color) : color);
            }
        } else {
            int filled = Math.round((marker + 1.0f) / 2.0f * w);
            for (int i = 0; i < filled; i++) {
                float p = (i + 0.5f) / w;
                g.fill(x + i, y, x + i + 1, y + 7, p < 0.5f ? 0xFFE0C048 : p < 0.8f ? 0xFFE39A38 : 0xFFD4532E);
            }
            for (int i = 1; i < 4; i++) {
                g.fill(x + w * i / 4, y, x + w * i / 4 + 1, y + 7, 0x66000000);
            }
        }
        int at = x + Mth.clamp(Math.round((marker + 1.0f) / 2.0f * w), 0, w - 1);
        boolean flash = since < 5.0f;
        g.fill(at - 2, y - 3, at + 2, y + 10, 0xFF1D140C);
        g.fill(at - 1, y - 2, at + 1, y + 9, flash ? 0xFFFFFF9A : 0xFFFFF6DC);
    }

    private static int dim(int color) {
        return 0xFF000000 | (color >> 1 & 0x7F7F7F);
    }

    /** Solange getanzt wird, schweigt die Musik der Welt. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSelectMusic(SelectMusicEvent event) {
        if (music && Minecraft.getInstance().level != null) {
            event.overrideMusic(null);
        }
    }
}
