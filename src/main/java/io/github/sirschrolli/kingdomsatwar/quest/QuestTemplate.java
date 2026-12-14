package io.github.sirschrolli.kingdomsatwar.quest;

import java.util.function.Supplier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/**
 * Die Aufträge der Gildenherolde (seit 2.0): Bringen ({@link Kind#COLLECT}: Waren abgeben) und Jagen ({@link Kind#HUNT}: Wesen
 * erlegen) in drei Stufen. Die erste gibt es von Anfang an, die zweite ab Heldenstufe {@value #TIER_2_LEVEL} (Nether, End,
 * Feenreich, Schattenwelt), die dritte ab {@value #TIER_3_LEVEL} (Urmeer, Leere, Abgrund, Mini-Bosse). Wie viel verlangt wird,
 * würfelt der Herold zwischen {@code min} und {@code max} aus – seit 2.2.4 anderthalbmal so viel wie zuvor (Aufträge sollen
 * Arbeit sein, wie der Rest der Beute karg).
 */
public enum QuestTemplate {
    // --- Stufe 1 ---
    HARVEST("harvest", 1, () -> Items.WHEAT, null, null, 48, 72),
    TIMBER("timber", 1, () -> Items.OAK_LOG, ItemTags.LOGS, null, 48, 72),
    COAL("coal", 1, () -> Items.COAL, null, null, 36, 48),
    BREAD("bread", 1, () -> Items.BREAD, null, null, 18, 24),
    WOOL("wool", 1, () -> net.minecraft.world.level.block.Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), ItemTags.WOOL, null, 18, 30),
    LEATHER("leather", 1, () -> Items.LEATHER, null, null, 12, 18),
    IRON("iron", 1, () -> Items.IRON_INGOT, null, null, 15, 24),
    SALT("salt", 1, () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get(), null, null, 18, 30),
    NIGHT_WATCH("night_watch", 1, null, null, QuestTarget.OVERWORLD, 15, 24),
    REST_FOR_THE_DEAD("rest_for_the_dead", 1, null, null, QuestTarget.UNDEAD, 12, 18),
    // --- Stufe 2 ---
    TREASURY("treasury", 2, () -> Items.GOLD_INGOT, null, null, 18, 27),
    CROWN_JEWELS("crown_jewels", 2, () -> Items.DIAMOND, null, null, 5, 8),
    MASTER_SMITH("master_smith", 2, () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_INGOT.get(), null, null, 6, 9),
    QUARTZ("quartz", 2, () -> Items.QUARTZ, null, null, 36, 48),
    ALCHEMIST("alchemist", 2, () -> Items.BLAZE_ROD, null, null, 9, 15),
    OBSERVATORY("observatory", 2, () -> Items.ENDER_PEARL, null, null, 9, 12),
    ENDERWOOD("enderwood", 2, () -> io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LOG.get(), null, null, 24, 36),
    ROSE_QUARTZ("rose_quartz", 2, () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get(), null, null, 6, 9),
    TRIAL_BY_FIRE("trial_by_fire", 2, null, null, QuestTarget.NETHER, 18, 24),
    SHADOW_HUNT("shadow_hunt", 2, null, null, QuestTarget.SHADOW, 15, 21),
    FAE_THORNS("fae_thorns", 2, null, null, QuestTarget.FAE, 12, 18),
    BEYOND_THE_END("beyond_the_end", 2, null, null, QuestTarget.END, 15, 21),
    // --- Stufe 3 ---
    SEA_SILVER("sea_silver", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_INGOT.get(), null, null, 8, 12),
    AQUAMARINE("aquamarine", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE.get(), null, null, 8, 12),
    DUSK_QUARTZ("dusk_quartz", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), null, null, 8, 12),
    SKY_IRON("sky_iron", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get(), null, null, 8, 12),
    CHAOS_IRON("chaos_iron", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_INGOT.get(), null, null, 5, 8),
    CLOCKMAKER("clockmaker", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get(), null, null, 5, 8),
    PHASIT("phasit", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get(), null, null, 5, 8),
    MOONSTONE("moonstone", 3, () -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOONSTONE.get(), null, null, 8, 12),
    VOID_WARDENS("void_wardens", 3, null, null, QuestTarget.VOID, 15, 21),
    INTO_CHAOS("into_chaos", 3, null, null, QuestTarget.ABYSS, 15, 21),
    DEEP_SEA_HUNT("deep_sea_hunt", 3, null, null, QuestTarget.URMEER, 15, 21),
    BOUNTY("bounty", 3, null, null, QuestTarget.MINIBOSS, 1, 1);

    /** Ab welcher Heldenstufe es Aufträge der zweiten und dritten Stufe gibt (seit 3.8.0 doppelt so hoch: die Stufen kommen doppelt so oft). */
    public static final int TIER_2_LEVEL = 30;
    public static final int TIER_3_LEVEL = 80;

    /** Bringen oder Jagen. */
    public enum Kind {
        COLLECT, HUNT
    }

    private final String id;
    private final int tier;
    private final @Nullable Supplier<? extends ItemLike> item;
    private final @Nullable TagKey<Item> tag;
    private final @Nullable QuestTarget target;
    private final int min;
    private final int max;

    QuestTemplate(String id, int tier, @Nullable Supplier<? extends ItemLike> item, @Nullable TagKey<Item> tag, @Nullable QuestTarget target,
                  int min, int max) {
        this.id = id;
        this.tier = tier;
        this.item = item;
        this.tag = tag;
        this.target = target;
        this.min = min;
        this.max = max;
    }

    public String id() {
        return this.id;
    }

    public int tier() {
        return this.tier;
    }

    public Kind kind() {
        return this.target != null ? Kind.HUNT : Kind.COLLECT;
    }

    public @Nullable QuestTarget target() {
        return this.target;
    }

    public int min() {
        return this.min;
    }

    public int max() {
        return this.max;
    }

    /** Der Titel ("Ernte für die Mühle"). */
    public String titleKey() {
        return "quest.kingdomsatwar." + this.id;
    }

    /** Was zu bringen ist (für Bild und Text; bei einer Gruppe wie „Stämme“ ein Beispiel). */
    public ItemStack item() {
        return this.item == null ? ItemStack.EMPTY : new ItemStack(this.item.get());
    }

    /** Das Bild im Auftragsfenster. */
    public ItemStack icon() {
        return this.target != null ? this.target.icon() : this.item();
    }

    /** Zählt dieser Gegenstand für einen Bring-Auftrag? */
    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || this.kind() != Kind.COLLECT) {
            return false;
        }
        if (this.tag != null) {
            return stack.is(this.tag);
        }
        return this.item != null && stack.is(this.item.get().asItem());
    }

    /** Ein Gruppenauftrag ("beliebige Stämme")? Dann nennt der Text die Gruppe, nicht das Beispiel. */
    public @Nullable String groupKey() {
        return this.tag == null ? null : "quest.kingdomsatwar.group." + this.id;
    }

    public static @Nullable QuestTemplate byId(String id) {
        for (QuestTemplate template : values()) {
            if (template.id.equals(id)) {
                return template;
            }
        }
        return null;
    }
}
