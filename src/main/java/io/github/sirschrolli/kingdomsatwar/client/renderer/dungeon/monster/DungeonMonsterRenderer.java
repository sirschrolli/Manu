package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;


import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.GlowLayer;

import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import net.minecraft.client.model.EntityModel;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import net.minecraft.resources.Identifier;


/**
 * Renderer der Dungeongegner (3.2.11): Textur und Leucht-Textur liegen unter {@code textures/entity/dungeon_monster/<art>/}; die
 * Leuchtstellen (Augen, Glut, Seelenfeuer) bleiben auch im Finstern hell. Die Spinnen unter ihnen zeichnet seit 2.0 der {@link
 * io.github.sirschrolli.kingdomsatwar.client.renderer.spider.DungeonSpiderRenderer}.
 */
public class DungeonMonsterRenderer<T extends DungeonMonster> extends MobRenderer<T, DungeonMonsterRenderState, EntityModel<DungeonMonsterRenderState>> {
    private final Identifier texture;
    private final float scale;

    public DungeonMonsterRenderer(EntityRendererProvider.Context context, EntityModel<DungeonMonsterRenderState> model, float shadow, String name) {
        this(context, model, shadow, name, 1.0f);
    }

    public DungeonMonsterRenderer(EntityRendererProvider.Context context, EntityModel<DungeonMonsterRenderState> model, float shadow, String name,
            float scale) {
        super(context, model, shadow * scale);
        this.texture = KingdomsAtWar.id("textures/entity/dungeon_monster/" + name + "/" + name + ".png");
        this.scale = scale;
        RenderType glow = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/dungeon_monster/" + name + "/" + name + "_glow.png"));
        this.addLayer(new GlowLayer<>(this, state -> glow));
    }

    @Override
    public Identifier getTextureLocation(DungeonMonsterRenderState state) {
        return this.texture;
    }

    @Override
    public DungeonMonsterRenderState createRenderState() {
        return new DungeonMonsterRenderState();
    }

    @Override
    public void extractRenderState(T entity, DungeonMonsterRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.attackAnimation);
        for (int i = 0; i < state.skills.length; i++) {
            state.skills[i].copyFrom(entity.skillAnimations[i]);
        }
        float moving = (float) Math.min(1.0, entity.getDeltaMovement().horizontalDistance() * 6.0);
        state.drift = Anim.follow(entity, 0, moving, state.ageInTicks, 4.0f);
        state.flag = entity.flag();
        state.flagBlend = Anim.follow(entity, 1, state.flag ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.climbing = entity.climbingWall();
        state.climb = Anim.follow(entity, 2, state.climbing ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.scale *= this.scale;
    }
}
