package io.github.sirschrolli.kingdomsatwar.client.fletching;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fletching.ArrowKind;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fletching;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Die Pfeile des Pfeilmachers im Flug (seit 3.7.5): gebaut wie die Pfeile von Minecraft, je mit eigenem Bild – der schlanke Stahlbolzen
 * mit Rabenfedern, die blanke Silberspitze mit Schwanenfedern, die Spitze mit Widerhaken und roten Federn, der Brandpfeil mit dem
 * Wergbündel hinter der Spitze (brennend zeigt ihn Minecraft selbst in Flammen).
 */
public class CraftedArrowRenderer extends ArrowRenderer<CraftedArrowEntity, CraftedArrowRenderer.State> {
    private static final Map<ArrowKind, Identifier> TEXTURES = new EnumMap<>(ArrowKind.class);

    static {
        for (ArrowKind kind : ArrowKind.values()) {
            TEXTURES.put(kind, KingdomsAtWar.id("textures/entity/projectiles/" + kind.id() + ".png"));
        }
    }

    public CraftedArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Was der Renderer vom Pfeil braucht: dazu seine Art. */
    public static class State extends ArrowRenderState {
        public ArrowKind kind = ArrowKind.STEEL;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CraftedArrowEntity arrow, State state, float partialTicks) {
        super.extractRenderState(arrow, state, partialTicks);
        state.kind = arrow.kind();
    }

    @Override
    protected Identifier getTextureLocation(State state) {
        return TEXTURES.get(state.kind);
    }

    @EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(Fletching.CRAFTED_ARROW.get(), CraftedArrowRenderer::new);
        }
    }
}
