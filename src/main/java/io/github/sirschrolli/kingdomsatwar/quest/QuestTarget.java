package io.github.sirschrolli.kingdomsatwar.quest;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Wen ein Jagdauftrag (seit 2.0) meint: Monster einer Welt, Untote überall oder ein Mini-Boss. Das Bild im Auftragsfenster ist
 * ein Gegenstand, der zu der Welt passt.
 */
public enum QuestTarget {
    OVERWORLD("overworld", Level.OVERWORLD, () -> Items.IRON_SWORD),
    UNDEAD("undead", null, () -> Items.ROTTEN_FLESH),
    NETHER("nether", Level.NETHER, () -> Items.BLAZE_POWDER),
    END("end", Level.END, () -> Items.ENDER_EYE),
    SHADOW("shadow", io.github.sirschrolli.kingdomsatwar.world.ShadowGate.SHADOW_WORLD,
            () -> io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get()),
    FAE("fae", io.github.sirschrolli.kingdomsatwar.fae.FaeGate.FAE_REALM, () -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONSTONE.get()),
    VOID("void", io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate.THE_VOID,
            () -> io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get()),
    ABYSS("abyss", io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate.THE_ABYSS,
            () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get()),
    URMEER("urmeer", io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension.LEVEL,
            () -> io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get()),
    MINIBOSS("miniboss", null, () -> Items.WITHER_SKELETON_SKULL);

    private final String key;
    private final @Nullable ResourceKey<Level> dimension;
    private final Supplier<? extends ItemLike> icon;

    QuestTarget(String key, @Nullable ResourceKey<Level> dimension, Supplier<? extends ItemLike> icon) {
        this.key = key;
        this.dimension = dimension;
        this.icon = icon;
    }

    public String key() {
        return this.key;
    }

    /** Name der Beute für den Auftragstext ("Monster im Nether"). */
    public String translationKey() {
        return "quest.kingdomsatwar.target." + this.key;
    }

    public ItemStack icon() {
        return new ItemStack(this.icon.get());
    }

    /** Zählt dieses Wesen für den Auftrag? */
    public boolean matches(LivingEntity victim) {
        return switch (this) {
            case UNDEAD -> victim.is(EntityTypeTags.UNDEAD);
            case MINIBOSS -> victim instanceof io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
            default -> victim instanceof Enemy && victim.level().dimension() == this.dimension;
        };
    }
}
