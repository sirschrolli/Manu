package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Karge Truhen: In allen Truhen (Beute-Tabellen {@code …:chests/…} – die der eigenen Bauwerke, Dörfer und Türme wie die
 * der Vanilla-Bauwerke, die es noch gibt) bleibt nur ein Teil dessen liegen, was gezogen wurde (seit 1.3 – seltenere
 * Schätze – noch weniger). Jeder Stapel fällt mit der Wahrscheinlichkeit {@code drop} ganz
 * weg, Wertvolles (Diamanten, Smaragde, Gold, Netherit, Edelsteine, verzauberte und seltene Dinge, Ausrüstung) noch öfter
 * ({@code drop_valuable}); die übrigen Stapel schrumpfen auf {@code keep} ihrer Größe. Ganz leer bleibt keine Truhe, und
 * was man für den Fortgang braucht, wird nie genommen: das Herz des Meeres, die Netherit- und die Abyssit-Vorlage, der
 * Drachenkompass, die Zaubertafeln, die Prüfungsschlüssel, die Herz- und Manakristalle, (seit 2.6.0) die Rätselkarten und
 * (seit 1.0 Beta 17.2) die Schatzkarten mit rotem Kreuz – die sind kein Schatz, sondern erst der Weg zu einem.
 *
 * <p>Glück hilft (seit 2.0, siehe {@link LuckLoot}): Wer Glück hat, findet die Truhe voller – mitunter greift er ein zweites
 * Mal hinein, die Kargheit trifft ihn milder, und manchmal liegt ein Glücksfund obendrauf.
 */
public class LeanLootModifier extends LootModifier {
    public static final MapCodec<LeanLootModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).and(i.group(
            Codec.floatRange(0.0f, 1.0f).fieldOf("drop").forGetter(m -> m.drop),
            Codec.floatRange(0.0f, 1.0f).fieldOf("drop_valuable").forGetter(m -> m.dropValuable),
            Codec.floatRange(0.0f, 1.0f).fieldOf("keep").forGetter(m -> m.keep),
            Codec.STRING.fieldOf("prefix").forGetter(m -> m.prefix)
    )).apply(i, LeanLootModifier::new));

    private final float drop;
    private final float dropValuable;
    private final float keep;
    private final String prefix;

    public LeanLootModifier(Optional<Holder<LootItemCondition>> condition, int priority, float drop, float dropValuable, float keep, String prefix) {
        super(condition, priority);
        this.drop = drop;
        this.dropValuable = dropValuable;
        this.keep = keep;
        this.prefix = prefix;
    }

    /**
     * Schätze, die sich niemand nebenbei holt, bleiben, wie sie sind: seit 3.2.2 der Schatz einer Spiegelinsel (die alten Spiegel
     * sind sehr selten, und man muss erst die eigenen Spiegelbilder besiegen), seit 3.3.10 Aldrics Truhe am Ende der Spur der
     * verschollenen Expedition.
     */
    private static final java.util.Set<String> EARNED = java.util.Set.of("chests/site/mirror_treasure", "chests/site/dungeon_vault",
            "chests/site/dungeon_locked", "chests/site/expedition_last");

    /**
     * Seit 3.2.5: Was aus einer Truhe eines Dungeons kommt (auch ein Glücksfund obendrauf), trägt das Zeichen der Dungeonbeute – wer im
     * Dungeon stirbt, verliert es.
     */
    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        this.mastery(loot, context);
        // den Kompass von Minecraft gibt es in dieser Mod nicht mehr (kein Rezept, keins braucht ihn): Aus dessen Tabellen kommt der Wegkompass
        loot.replaceAll(stack -> stack.is(Items.COMPASS) ? new ItemStack(ModItems.WAYSTONE_COMPASS.get(), stack.getCount()) : stack);
        ObjectArrayList<ItemStack> result = this.lean(loot, context);
        Identifier id = context.getQueriedLootTableId();
        if (id != null && id.getPath().startsWith("chests/site/dungeon_")) {
            for (ItemStack stack : result) {
                stack.set(io.github.sirschrolli.kingdomsatwar.registry.Dungeons.DUNGEON_LOOT.get(), net.minecraft.util.Unit.INSTANCE);
            }
        }
        return result;
    }

    /**
     * Seit 3.2.8: In einem Dungeon, den Manuel schwerer gemacht hat, greift man je Stufe mit zwei Fünfteln Wahrscheinlichkeit ein weiteres
     * Mal in die Truhe (ihre Tabelle noch einmal gezogen; was man für den Fortgang braucht, kommt nicht doppelt).
     */
    private void mastery(ObjectArrayList<ItemStack> loot, LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        int stage = masteryAt(context);
        if (id == null || stage <= 0 || !id.getPath().startsWith("chests/site/dungeon_")) {
            return;
        }
        RandomSource random = context.getRandom();
        ServerLevel level = context.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        for (int k = 0; k < stage; k++) {
            if (random.nextFloat() < io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery.EXTRA_ROLL) {
                table.getRandomItemsRaw(context, LootTable.createStackSplitter(level, stack -> {
                    if (!needed(stack)) {
                        loot.add(stack);
                    }
                }));
            }
        }
    }

    /** Die Stufe Manuels am Ort der Truhe (0: keine). */
    private static int masteryAt(LootContext context) {
        net.minecraft.world.phys.Vec3 origin = context.getOptional(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN);
        return origin == null ? 0 : io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery.at(context.getLevel(), origin);
    }

    private ObjectArrayList<ItemStack> lean(ObjectArrayList<ItemStack> loot, LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        if (id == null || !id.getPath().startsWith(this.prefix) || loot.isEmpty() || EARNED.contains(id.getPath())) {
            return loot;
        }
        RandomSource random = context.getRandom();
        ServerLevel level = context.getLevel();
        // Glück (seit 2.0, siehe LuckLoot): mitunter ein zweiter Griff in die Truhe – ihre Tabelle noch einmal gezogen
        float luck = Math.max(0.0f, context.getLuck());
        boolean second = false;
        if (luck > 0.0f && random.nextFloat() < LuckLoot.secondRoll(luck)) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            int before = loot.size();
            // (was man für den Fortgang braucht – Herz- und Manakristalle, Zaubertafeln, Schlüssel – bringt er nicht)
            table.getRandomItemsRaw(context, LootTable.createStackSplitter(level, stack -> {
                if (!needed(stack)) {
                    loot.add(stack);
                }
            }));
            second = loot.size() > before;
        }
        // ... und die Kargheit gemildert: weniger fällt weg, die Stapel schrumpfen weniger – mit Glück, und (seit 3.2.7) in den Dungeons
        // Etage für Etage: zuunterst bleibt das meiste liegen
        float mild = Math.min(1.0f, LuckLoot.share(luck) + depthMildness(context));
        float drop = this.drop * (1.0f - mild);
        float dropValuable = this.dropValuable * (1.0f - mild);
        float keep = this.keep + (1.0f - this.keep) * mild;
        ObjectArrayList<ItemStack> kept = new ObjectArrayList<>();
        for (ItemStack stack : loot) {
            if (needed(stack)) {
                kept.add(stack);
                continue;
            }
            if (random.nextFloat() < (valuable(stack) ? dropValuable : drop)) {
                continue;
            }
            if (stack.getCount() > 1) {
                stack.setCount(Math.max(1, Math.round(stack.getCount() * keep)));
            }
            kept.add(stack);
        }
        if (kept.isEmpty()) {
            // nie ganz leer: das Bescheidenste bleibt, und zwar nur eines
            ItemStack least = loot.stream().filter(s -> !valuable(s)).findFirst().orElse(loot.getFirst()).copy();
            least.setCount(1);
            kept.add(least);
        }
        // ein Glücksfund obendrauf (der bleibt immer liegen)
        boolean found = false;
        if (luck > 0.0f && random.nextFloat() < LuckLoot.luckyFind(luck)) {
            int before = kept.size();
            level.getServer().reloadableRegistries().getLootTable(ModLootTables.LUCKY_FIND)
                    .getRandomItemsRaw(context, LootTable.createStackSplitter(level, kept::add));
            found = kept.size() > before;
        }
        LuckLoot.announce(context, second, found);
        return kept;
    }

    /** Seit 3.2.7: So viel milder je Ebene eines Dungeons (die oberste ist so karg wie bisher). */
    public static final float DEPTH_MILDNESS = 0.1f;

    /** Wie viel milder die Kargheit für diese Truhe ist: in einem Dungeon je Ebene unter der obersten ein Zehntel. */
    static float depthMildness(LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        net.minecraft.world.phys.Vec3 origin = context.getOptional(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN);
        if (id == null || origin == null || !id.getPath().startsWith("chests/site/dungeon_")) {
            return 0.0f;
        }
        // (seit 3.2.8 dazu je Stufe Manuels etwas milder)
        return DEPTH_MILDNESS * Math.max(0, DungeonDepthCondition.floor(context.getLevel(), origin))
                + io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery.MILDNESS * masteryAt(context);
    }

    /** Was man für den Fortgang braucht und anders kaum bekommt. */
    public static boolean needed(ItemStack stack) {
        if (stack.is(Items.HEART_OF_THE_SEA) || stack.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) || stack.is(Items.TRIAL_KEY)
                || stack.is(Items.OMINOUS_TRIAL_KEY) || stack.is(ModItems.DRAGON_COMPASS.get())
                || stack.is(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_UPGRADE_SMITHING_TEMPLATE.get())
                || stack.is(ModItems.HEART_CRYSTAL.get()) || stack.is(ModItems.MANA_CRYSTAL.get())
                || stack.is(io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_MAP.get()) || stack.is(Items.BURIED_TREASURE_MAP)
                || io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.isSpoil(stack)) {
            return true;
        }
        for (var tablet : ModItems.SPELL_TABLETS.values()) {
            if (stack.is(tablet.get())) {
                return true;
            }
        }
        return false;
    }

    /** Wertvoll: Edelsteine und Edelmetall, Verzaubertes, Seltenes, Ausrüstung und (seit 1.3) Schatzkarten. */
    public static boolean valuable(ItemStack stack) {
        return stack.is(Items.DIAMOND) || stack.is(Items.EMERALD) || stack.is(Items.GOLD_INGOT) || stack.is(Items.GOLD_BLOCK)
                || stack.is(Items.FILLED_MAP)
                || stack.is(Items.NETHERITE_SCRAP) || stack.is(Items.NETHERITE_INGOT) || stack.is(Items.ENCHANTED_BOOK)
                || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.DIAMOND_BLOCK) || stack.is(Items.EMERALD_BLOCK) || stack.is(ModItems.GEMSTONE.get())
                || stack.isEnchanted() || stack.isDamageableItem() || stack.getRarity() != Rarity.COMMON
                || stack.has(DataComponents.STORED_ENCHANTMENTS);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ModLootModifiers.LEAN.get();
    }
}
