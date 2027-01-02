package io.github.sirschrolli.kingdomsatwar.item.creator;

import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.rules.AbilityWeapon;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Die Lichtklinge: Schrollis Klinge (Beute, seit 2.0) – ein goldener Griff mit Schwingen, darüber nur Licht. Sie hat ihre eigenen Kampfbewegungen und drei Künste:
 * <ul>
 *     <li><b>Jeder dritte volle Hieb</b> in Folge wirft von selbst eine Lichtsichel;</li>
 *     <li><b>Lichtsichel</b> (rechte Taste): Sie fliegt dorthin, wohin man schaut, und geht durch alle Gegner hindurch ({@value #SICKLE_DAMAGE} Schaden);</li>
 *     <li><b>Weltenklinge</b> (schleichend): Hoch erhoben wächst sie auf {@value #WORLD_LENGTH} Blöcke, dann fährt sie herab und reißt die Erde auf
 *     ({@value #WORLD_DAMAGE} Schaden für alles, was in ihrer Bahn steht).</li>
 * </ul>
 */
public class LightBladeItem extends Item implements AbilityWeapon {
    public static final double MELEE_DAMAGE = 20.0;
    public static final float SICKLE_DAMAGE = 18.0f;
    public static final float SICKLE_WIDTH = 5.6f;
    public static final int SICKLE_COOLDOWN = 18;
    public static final float WORLD_DAMAGE = 46.0f;
    public static final double WORLD_LENGTH = 14.0;
    public static final double WORLD_WIDTH = 2.6;
    public static final int WORLD_COOLDOWN = 200;
    /** Wann die Weltenklinge fällt (Ticks nach dem Heben) und wann sie wieder ihre alte Länge hat; beides steht auch in der Bewegung „licht_welt“. */
    public static final int WORLD_FALLS = 14;
    public static final int WORLD_ENDS = 26;
    /** So schnell müssen drei Hiebe aufeinander folgen (Ticks zwischen zweien). */
    public static final int COMBO_WINDOW = 45;

    public LightBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            CreatorArts.raiseWorldBlade(player, stack);
            player.getCooldowns().addCooldown(stack, WORLD_COOLDOWN);
        } else {
            CreatorArts.sickle(player, stack, true);
            player.getCooldowns().addCooldown(stack, SICKLE_COOLDOWN);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof Player player && !player.level().isClientSide() && ArmoryCombat.fullSwing(attacker) && CreatorArts.third(player)) {
            CreatorArts.sickle(player, stack, false);
        }
    }
}
