package io.github.sirschrolli.kingdomsatwar.client.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.DartEntity;
import io.github.sirschrolli.kingdomsatwar.arms.DragonArrowEntity;
import java.util.function.Function;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/** Die Geschosse der neuen Waffen (seit 2.0): Drachenpfeile, je Art ein Bild, und die Pfeile des Blasrohrs. */
public class HeroArrowRenderer<T extends AbstractArrow> extends ArrowRenderer<T, HeroArrowRenderer.State> {
    public static final class State extends ArrowRenderState {
        Identifier texture = texture("blow_dart");
    }

    private final Function<T, Identifier> look;

    private HeroArrowRenderer(EntityRendererProvider.Context context, Function<T, Identifier> look) {
        super(context);
        this.look = look;
    }

    public static HeroArrowRenderer<DragonArrowEntity> dragon(EntityRendererProvider.Context context) {
        return new HeroArrowRenderer<>(context, arrow -> texture("dragon_arrow_" + arrow.dragon().id()));
    }

    public static HeroArrowRenderer<DartEntity> dart(EntityRendererProvider.Context context) {
        return new HeroArrowRenderer<>(context, dart -> texture(switch (dart.kind()) {
            case PLAIN -> "blow_dart";
            case POISON -> "poison_dart";
            case SLEEP -> "sleep_dart";
        }));
    }

    private static Identifier texture(String name) {
        return KingdomsAtWar.id("textures/entity/projectiles/" + name + ".png");
    }

    @Override
    protected Identifier getTextureLocation(State state) {
        return state.texture;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T arrow, State state, float partialTicks) {
        super.extractRenderState(arrow, state, partialTicks);
        state.texture = this.look.apply(arrow);
    }
}
