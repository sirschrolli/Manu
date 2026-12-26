package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jspecify.annotations.Nullable;

/**
 * Die Funde der Welten (seit 1.0 Beta 11): Wer in einer Welt eine Truhe öffnet (jede Beute-Tabelle {@code …:chests/…}, die der eigenen
 * Bauwerke wie die von Minecraft – nur nicht die der Dungeons), findet darin mit der Wahrscheinlichkeit {@code chance} eines der
 * Zubehörteile, die es nur dort gibt ({@link AccessoryOrigin#FOUND} dieser Welt).
 */
public class RealmJewelLootModifier extends LootModifier {
    public static final MapCodec<RealmJewelLootModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).and(
            Codec.floatRange(0.0f, 1.0f).fieldOf("chance").forGetter(m -> m.chance)
    ).apply(i, RealmJewelLootModifier::new));

    private final float chance;

    public RealmJewelLootModifier(Optional<Holder<LootItemCondition>> condition, int priority, float chance) {
        super(condition, priority);
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        if (id == null || !id.getPath().startsWith("chests/") || id.getPath().startsWith("chests/site/dungeon_")) {
            return loot;
        }
        SiteKind.World world = worldOf(context.getLevel().dimension());
        if (world == null || context.getRandom().nextFloat() >= this.chance) {
            return loot;
        }
        List<Accessory> finds = finds(world);
        if (!finds.isEmpty()) {
            loot.add(new ItemStack(AccessoryItems.get(finds.get(context.getRandom().nextInt(finds.size())))));
        }
        return loot;
    }

    /** Die Funde dieser Welt. */
    public static List<Accessory> finds(SiteKind.World world) {
        List<Accessory> list = new ArrayList<>();
        for (Accessory accessory : Accessory.values()) {
            if (accessory.origin() == AccessoryOrigin.FOUND && accessory.world() == world) {
                list.add(accessory);
            }
        }
        return list;
    }

    /** Zu welcher Welt diese Dimension gehört (null: zu keiner – Dungeons, Arena, Spiegelreich …). */
    public static SiteKind.@Nullable World worldOf(ResourceKey<Level> dimension) {
        if (dimension == Level.OVERWORLD) {
            return SiteKind.World.OVERWORLD;
        }
        if (dimension == Level.NETHER) {
            return SiteKind.World.NETHER;
        }
        if (dimension == Level.END) {
            return SiteKind.World.END;
        }
        if (dimension == io.github.sirschrolli.kingdomsatwar.world.ShadowGate.SHADOW_WORLD) {
            return SiteKind.World.SHADOW;
        }
        if (dimension == io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate.THE_VOID) {
            return SiteKind.World.VOID;
        }
        if (dimension == io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate.THE_ABYSS) {
            return SiteKind.World.ABYSS;
        }
        if (dimension == io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension.LEVEL) {
            return SiteKind.World.URMEER;
        }
        if (dimension == io.github.sirschrolli.kingdomsatwar.fae.FaeGate.FAE_REALM) {
            return SiteKind.World.FAE;
        }
        return null;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ModLootModifiers.REALM_JEWELS.get();
    }
}
