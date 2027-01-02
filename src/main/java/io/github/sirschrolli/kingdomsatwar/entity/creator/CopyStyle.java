package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Wie Schrolli mit der Waffe ficht, die er dir nachgebildet hat (seit 2.0): so, wie man mit ihr kämpft. */
enum CopyStyle {
    /** Klingen: weite Hiebe, jeder zweite schickt eine Sichel aus Licht voraus. */
    CUTS,
    /** Äxte: Die Hiebe reißen Risse in den Boden. */
    SPLITS,
    /** Hämmer und Streitkolben: Jeder Schlag schickt einen Ring über den Boden. */
    CRUSHES,
    /** Speere und Dreizacke: schmale Stöße, die viel weiter reichen. */
    STABS,
    /** Bogen und Armbrust: Fächer aus Lichtpfeilen. */
    SHOOTS,
    /** Zauberstäbe: Lichtbälle, die aus der Spitze fahren. */
    CASTS;

    static CopyStyle of(ItemStack stack) {
        if (stack.getItem() instanceof ProjectileWeaponItem || stack.is(ItemTags.BOW_ENCHANTABLE) || stack.is(ItemTags.CROSSBOW_ENCHANTABLE)
                || stack.is(ModTags.Items.MOVES_GUN) || stack.is(ModTags.Items.MOVES_BLOWPIPE)) {
            return SHOOTS;
        }
        if (stack.is(ModTags.Items.MOVES_MAGIC)) {
            return CASTS;
        }
        if (stack.is(ItemTags.AXES)) {
            return SPLITS;
        }
        if (stack.is(ModTags.Items.MOVES_HAMMER) || stack.is(ModTags.Items.MOVES_CLUB) || stack.is(ItemTags.MACE_ENCHANTABLE)) {
            return CRUSHES;
        }
        if (stack.is(ItemTags.SPEARS) || stack.is(ItemTags.TRIDENT_ENCHANTABLE) || stack.is(ModTags.Items.MOVES_RAPIER)) {
            return STABS;
        }
        return CUTS;
    }

    private static int light(SchrolliEntity boss) {
        return boss.isAlmighty() ? DivineFx.EMBER : boss.isTrueForm() ? DivineFx.COSMIC : DivineFx.GOLD;
    }

    /** Der {@code i}-te Hieb (gerade: von rechts oben, ungerade: von links unten). */
    void swing(SchrolliEntity boss, ServerLevel level, @Nullable LivingEntity target, int i, double reach, float damage) {
        double yaw = boss.getYRot();
        boolean down = i % 2 == 0;
        if (this != SHOOTS) {
            SchrolliAttacks.slashArc(boss, level, yaw, down ? 75.0 : -75.0, down ? -75.0 : 75.0, reach * 0.95, down ? 4.4 : 1.0, down ? 1.0 : 4.2);
            boss.sound(level, ModSounds.SCHROLLI_SLASH.get(), 2.8f, 0.9f);
        }
        switch (this) {
            case CUTS -> {
                SchrolliAttacks.cut(boss, level, yaw, reach, 75.0, damage, false, 0.8, 0.3);
                if (!down) {
                    crescent(boss, level, yaw, 6.5f, damage * 0.8f);
                }
            }
            case SPLITS -> {
                SchrolliAttacks.cut(boss, level, yaw, reach * 0.95, 70.0, damage, false, 0.9, 0.35);
                Vec3 from = boss.ground(boss.position().add(boss.forward().scale(reach * 0.5)));
                for (int side = -1; side <= 1; side++) {
                    double at = yaw + side * 20.0;
                    DivineFx.fx(level, SpellFxEntity.Kind.FISSURE, from.add(0.0, 0.05, 0.0), light(boss), 40, 1.1f).param(0.0f).end(from.add(DivineFx.dir(at).scale(13.0))).spawn();
                    for (int k = 1; k <= 3; k++) {
                        SchrolliAttacks.warnPillar(boss, level, boss.ground(from.add(DivineFx.dir(at).scale(k * 4.2))), 1.7f, 8 + k * 3, damage * 0.8f, light(boss), 8.0f);
                    }
                }
            }
            case CRUSHES -> {
                SchrolliAttacks.cut(boss, level, yaw, reach * 0.9, 60.0, damage * 1.15f, false, 1.2, 0.5);
                Vec3 g = boss.ground(boss.position().add(boss.forward().scale(reach * 0.6)));
                Set<UUID> hit = new HashSet<>();
                DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.1, 0.0), light(boss), 24, 1.2f).param(0.62f)
                        .onTick(fx -> SchrolliAttacks.ringHits(boss, level, fx, g.y, damage * 0.7f, false, hit)).spawn();
                SchrolliAttacks.dust(boss, level, g, 2.6, 14);
                SchrolliWonders.quake(level, g, 0.5f, 8, 26.0);
                DivineFx.sound(level, g, ModSounds.SCHROLLI_IMPACT.get(), 3.0f, 1.0f);
            }
            case STABS -> {
                SchrolliAttacks.cut(boss, level, yaw, reach * 1.7, 15.0, damage * 1.1f, false, 1.0, 0.25);
                Vec3 a = boss.position().add(0.0, 2.2 * boss.getScale(), 0.0).add(boss.forward().scale(reach * 0.5));
                DivineFx.fx(level, SpellFxEntity.Kind.BEAM, a, light(boss), 6, 0.5f).end(a.add(boss.forward().scale(reach * 1.2))).spawn();
            }
            case SHOOTS -> {
                Vec3 from = boss.position().add(0.0, 2.9 * boss.getScale(), 0.0).add(boss.forward().scale(1.6 * boss.getScale()));
                Vec3 to = target == null ? from.add(boss.forward().scale(20.0)) : target.position().add(0.0, 1.0, 0.0).add(target.getDeltaMovement().multiply(5.0, 0.0, 5.0));
                Vec3 dir = to.subtract(from).normalize();
                int half = boss.isTrueForm() ? 3 : 2;
                for (int k = -half; k <= half; k++) {
                    DivineShotEntity.bolt(level, boss, from, dir.yRot((float) Math.toRadians(k * (down ? 7.0 : 12.0))), 1.9, damage * 0.8f);
                }
                boss.sound(level, ModSounds.SCHROLLI_SPEAR.get(), 3.0f, 1.1f);
                DivineFx.flash(level, from, DivineFx.WHITE);
            }
            case CASTS -> {
                Vec3 from = boss.position().add(0.0, 4.4 * boss.getScale(), 0.0).add(boss.forward().scale(1.8 * boss.getScale()));
                Vec3 mark = target == null ? boss.ground(from.add(boss.forward().scale(16.0))) : boss.ground(target.position().add(target.getDeltaMovement().multiply(8.0, 0.0, 8.0)));
                for (int k = -1; k <= 1; k++) {
                    Vec3 at = boss.ground(mark.add(DivineFx.dir(yaw + 90.0).scale(k * 4.5)));
                    SchrolliAttacks.warnPillar(boss, level, at, 2.3f, 15, damage * 0.9f, light(boss), 10.0f);
                }
                DivineFx.fx(level, SpellFxEntity.Kind.ARC, from, light(boss), 8, 0.4f).end(mark).spawn();
                boss.sound(level, ModSounds.SCHROLLI_ORB.get(), 3.0f, 1.2f);
            }
        }
    }

    private static void crescent(SchrolliEntity boss, ServerLevel level, double yaw, float wide, float damage) {
        Set<UUID> hit = new HashSet<>();
        DivineFx.fx(level, SpellFxEntity.Kind.CRESCENT, boss.ground(boss.position().add(boss.forward().scale(4.0))).add(0.0, 0.1, 0.0), light(boss), 26, wide).param(0.95f)
                .facing((float) yaw).onTick(fx -> SchrolliAttacks.crescentHits(boss, level, fx, hit, damage)).spawn();
    }
}
