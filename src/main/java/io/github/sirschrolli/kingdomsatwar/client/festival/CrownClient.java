package io.github.sirschrolli.kingdomsatwar.client.festival;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.RoyalCrownLayer;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Rite;
import io.github.sirschrolli.kingdomsatwar.network.CrownScenePayload;
import io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Große Krönung auf dem eigenen Bildschirm (seit 2.0): die Musik, was der Herold sagt, der kleine Film für den, der gekrönt wird ({@link CrownScreen}), und die Krone – auf dem Kopf
 * eines Königs ist sie jetzt ein richtiges Stück Goldschmiedekunst, und solange sie noch auf dem Kissen liegt, ist sein Haupt bloß.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CrownClient {
    private static @Nullable Tune tune;
    private static @Nullable CrownScenePayload scene;

    private CrownClient() {}

    // =====================================================================================
    // Musik
    // =====================================================================================

    /** Ein Stück, das den ganzen Platz erfüllt: Leiser wird es erst, wenn man sich entfernt. */
    private static final class Tune extends AbstractTickableSoundInstance {
        private final int follow;
        private final float reach;
        private Vec3 at;
        private boolean ends;

        private Tune(SoundEvent sound, Vec3 at, int follow, float reach) {
            super(sound, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.follow = follow;
            this.reach = reach;
            this.at = at;
            this.looping = false;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = this.wish();
        }

        private float wish() {
            Minecraft minecraft = Minecraft.getInstance();
            if (this.ends || minecraft.player == null || minecraft.level == null) {
                return 0.0f;
            }
            Entity king = this.follow == 0 ? null : minecraft.level.getEntity(this.follow);
            if (king != null) {
                this.at = king.position();
            }
            double far = minecraft.player.position().distanceTo(this.at) / this.reach;
            return Mth.clamp((float) (1.35 - far * 1.35), 0.0f, 1.0f);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float wish = this.wish();
            this.volume += Mth.clamp(wish - this.volume, -0.045f, 0.08f);
            if (this.ends && this.volume <= 0.01f) {
                this.stop();
            }
        }
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(CrownTunePayload.TYPE, (payload, context) -> play(payload));
        event.register(CrownScenePayload.TYPE, (payload, context) -> begin(payload));
    }

    private static void play(CrownTunePayload payload) {
        if (tune != null) {
            tune.ends = true;
            tune = null;
        }
        SoundEvent sound = switch (payload.tune()) {
            case CrownTunePayload.RITE -> Crowning.RITE.get();
            case CrownTunePayload.MARCH -> Crowning.MARCH.get();
            case CrownTunePayload.NIGHT -> Crowning.NIGHT.get();
            case CrownTunePayload.BALL -> io.github.sirschrolli.kingdomsatwar.registry.Fairground.BALL_MUSIC.get();
            default -> null;
        };
        if (sound == null) {
            scene = null;
            return;
        }
        tune = new Tune(sound, new Vec3(payload.x(), payload.y(), payload.z()), payload.follow(), payload.reach());
        Minecraft.getInstance().getSoundManager().play(tune);
    }

    /** Solange sie spielt, schweigt die Musik der Welt. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSelectMusic(SelectMusicEvent event) {
        if (tune != null && !tune.isStopped() && Minecraft.getInstance().getSoundManager().isActive(tune) && tune.getVolume() > 0.02f) {
            event.overrideMusic(null);
        }
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        tune = null;
        scene = null;
    }

    // =====================================================================================
    // Was der Herold sagt
    // =====================================================================================

    /** Die Feier, die gerade in der Nähe läuft ({@code null}: keine). */
    public static @Nullable CrownScenePayload scene() {
        return scene;
    }

    private static void begin(CrownScenePayload payload) {
        scene = payload;
        Minecraft minecraft = Minecraft.getInstance();
        if (payload.king() && minecraft.player != null && !minecraft.player.isSpectator()) {
            minecraft.gui.setScreen(new CrownScreen(payload));
        }
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, KingdomsAtWar.id("crown_lines"), CrownClient::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (scene == null || minecraft.level == null || minecraft.gui.hud.isHidden()) {
            return;
        }
        float t = minecraft.level.getGameTime() - scene.start() + delta.getGameTimeDeltaPartialTick(true);
        if (t > Rite.OVER + 20) {
            scene = null;
            return;
        }
        line(g, minecraft.font, scene, t, g.guiWidth() / 2, g.guiHeight() - 78, 1.0f);
    }

    /** Die Zeile, die gerade zu lesen ist, weich ein- und ausgeblendet. */
    static void line(GuiGraphicsExtractor g, Font font, CrownScenePayload scene, float t, int x, int y, float scale) {
        for (int i = 0; i < Rite.LINES.length && i < scene.lines().size(); i++) {
            float from = Rite.LINES[i];
            float to = i == 4 ? Rite.CROWNED - 6.0f : i == 5 ? from + 130.0f : i == 3 ? from + 62.0f : Rite.LINES[i + 1] - 3.0f;
            float fade = Math.min(Mth.clamp((t - from) / 8.0f, 0.0f, 1.0f), Mth.clamp((to - t) / 8.0f, 0.0f, 1.0f));
            if (fade <= 0.03f) {
                continue;
            }
            Component text = scene.lines().get(i);
            var rows = font.split(text, (int) (g.guiWidth() * 0.84f / scale));
            g.pose().pushMatrix();
            g.pose().translate(x, y - rows.size() * 5.0f * scale);
            g.pose().scale(scale, scale);
            for (int k = 0; k < rows.size(); k++) {
                g.centeredText(font, rows.get(k), 0, k * 11, ARGB.color(fade, 0xFFFFE9C0));
            }
            g.pose().popMatrix();
        }
    }

    // =====================================================================================
    // Die Krone auf dem Kopf
    // =====================================================================================

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var player = event.getPlayerRenderer(skin);
            if (player != null) {
                player.addLayer(new RoyalCrownLayer(player));
            }
        }
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, CrownClient::crown);
    }

    private static void crown(LivingEntity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Player player) || !(state instanceof AvatarRenderState avatar)) {
            return;
        }
        boolean crowned = avatar.headEquipment.is(ModItems.GEMSTONE_CROWN.get());
        if (!crowned) {
            state.setRenderData(RoyalCrownLayer.CROWN, null);
            return;
        }
        // (das flache Bild auf dem Kopf weicht dem Modell)
        avatar.headEquipment = ItemStack.EMPTY;
        state.setRenderData(RoyalCrownLayer.CROWN, player.getData(Crowning.BARE) ? null : FairParts.part(Minecraft.getInstance().getItemModelResolver(), "crown", player.level()));
    }
}
