package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading.Offer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Die Tiere des Tierhändlers (seit 2.0): schon zahm, und sie gehören vom ersten Augenblick an dem, der sie bezahlt hat. Hund, Katze, Papagei, Esel und Pferd hat er immer; dazu jedes Mal eines,
 * das man sonst lange suchen muss.
 */
public final class Pets {
    /** So fängt die Kennung jedes Angebots an, hinter dem ein Tier steht. */
    public static final String OFFER = "pet:";

    private record Kind(String id, Supplier<? extends EntityType<? extends Mob>> type, String egg, int price) {}

    private static final List<Kind> COMMON = List.of(new Kind("dog", ModEntities.WOLF, "wolf", 95), new Kind("cat", ModEntities.CAT, "cat", 75), new Kind("parrot", ModEntities.PARROT, "parrot", 85),
            new Kind("donkey", ModEntities.FARM_DONKEY, "donkey", 110), new Kind("horse", ModEntities.FARM_HORSE, "horse", 190));
    private static final List<Kind> RARE = List.of(new Kind("bloodhound", Legends.BLOODHOUND, "bloodhound", 200), new Kind("pigeon", Legends.CARRIER_PIGEON, "carrier_pigeon", 120),
            new Kind("truffle_pig", Legends.TRUFFLE_PIG, "truffle_pig", 180));

    private Pets() {}

    static void offers(List<Offer> list, RandomSource random) {
        List<Kind> kinds = new ArrayList<>(COMMON);
        kinds.add(0, RARE.get(random.nextInt(RARE.size())));
        for (Kind kind : kinds) {
            ItemStack shown = new ItemStack(BuiltInRegistries.ITEM.getValue(KingdomsAtWar.id(kind.egg + "_spawn_egg")));
            shown.set(DataComponents.ITEM_NAME, Component.translatable("fair.kingdomsatwar.pet." + kind.id));
            shown.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                    Component.translatable("fair.kingdomsatwar.pet.hint").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
            list.add(Offer.special(OFFER + kind.id, shown, kind.price));
        }
        list.add(Offer.buy(Items.LEAD, 2, 8));
        list.add(Offer.buy(Items.SADDLE, 1, 60));
        list.add(Offer.buy(Items.BRUSH, 1, 12));
        list.add(Offer.sell(Items.HAY_BLOCK, 6, 6));
        list.add(Offer.sell(Items.BONE, 16, 5));
        list.add(Offer.sell(Items.WHEAT_SEEDS, 32, 3));
    }

    private static Kind of(String offer) {
        String id = offer.substring(OFFER.length());
        for (List<Kind> kinds : List.of(COMMON, RARE)) {
            for (Kind kind : kinds) {
                if (kind.id.equals(id)) {
                    return kind;
                }
            }
        }
        return COMMON.getFirst();
    }

    /** Das Tier springt aus der Bude und gehört von nun an dem Spieler. */
    public static boolean hand(ServerLevel level, ServerPlayer player, LivingEntity dealer, String offer) {
        Kind kind = of(offer);
        Mob animal = kind.type.get().create(level, EntitySpawnReason.EVENT);
        if (animal == null) {
            return false;
        }
        // vor die Theke, zwischen den Händler und den Käufer
        Vec3 to = player.position().subtract(dealer.position()).multiply(1.0, 0.0, 1.0);
        Vec3 wish = player.position().subtract(to.lengthSqr() < 0.01 ? Vec3.ZERO : to.normalize().scale(0.9));
        Vec3 at = Court.ground(level, wish, 2);
        if (at == null) {
            at = player.position();
        }
        animal.snapTo(at.x, at.y, at.z, player.getYRot() + 180.0f, 0.0f);
        animal.finalizeSpawn(level, level.getCurrentDifficultyAt(animal.blockPosition()), EntitySpawnReason.EVENT, null);
        switch (animal) {
            case TamableAnimal tamable -> tamable.tame(player);
            case AbstractHorse horse -> {
                horse.setBaby(false);
                horse.tameWithName(player);
                if (kind.id.equals("horse")) {
                    horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                }
            }
            default -> {}
        }
        animal.setPersistenceRequired();
        level.addFreshEntity(animal);
        level.sendParticles(ParticleTypes.HEART, at.x, at.y + animal.getBbHeight() + 0.2, at.z, 6, 0.3, 0.2, 0.3, 0.0);
        player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.pet.bought", Component.translatable("fair.kingdomsatwar.pet." + kind.id)).withStyle(ChatFormatting.GREEN));
        Achievements.grant(player, "adventure/fair_pet");
        return true;
    }
}
