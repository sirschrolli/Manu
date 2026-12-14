package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Was die neuen Knoten des Talentbaums (seit 3.6.2) in der Welt bewirken, soweit sie nicht einfach Werte heben (Standhaft,
 * Leichtfuß und Seefahrer stehen in {@link HeroLevel#apply}) oder an ihrem Ort wirken (Manafluss beim Zaubern, Runenkunde an der
 * Runenschmiede, Feilschen beim Händler, Schmiedekunst und Meisterschmied am Amboss, Segensglück beim Öffnen eines Dungeons und
 * bei der Wahrsagerin, Förster beim Holzfällen):
 *
 * <ul>
 *   <li><b>Wuchtschlag:</b> Ein Hieb trifft mitunter anderthalbfach – mit Funken und einem dumpfen Klang.</li>
 *   <li><b>Vollstrecker:</b> Angeschlagene Gegner (unter einem Drittel ihrer Lebenspunkte) trifft ein Hieb härter.</li>
 *   <li><b>Blutrausch:</b> Wer ein Monster erschlägt, heilt ein wenig.</li>
 *   <li><b>Schatzsucher:</b> Erschlagene Monster lassen mitunter eine Münze fallen.</li>
 *   <li><b>Zimmermann:</b> Bretter und Stöcke geraten reichlicher.</li>
 *   <li><b>Hirte:</b> Beim Züchten kommen mitunter Zwillinge.</li>
 *   <li><b>Kochkunst:</b> Essen sättigt länger.</li>
 *   <li><b>Drachentöter</b> (seit 3.8.0): Bosse und Drachen trifft ein Hieb härter.</li>
 *   <li><b>Berserker</b> (seit 3.8.0): Unter der Hälfte der eigenen Lebenspunkte trifft ein Hieb härter.</li>
 *   <li><b>Manaschild</b> (seit 3.8.0): Einen Teil jedes Treffers zahlt das Mana statt des Lebens.</li>
 * </ul>
 * (Manaquell wirkt im Stab, Schatzangler über das Glück beim Angeln.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroSkills {
    private HeroSkills() {}

    private static int rank(Player player, HeroSkill skill) {
        return HeroLevel.of(player).rank(skill);
    }

    /** Wuchtschlag: die Aussicht, dass ein Hieb anderthalbfach trifft. */
    public static float critChance(Player player) {
        return HeroSkill.CRIT_CHANCE * rank(player, HeroSkill.CRITICAL);
    }

    /** Segensglück: um wie viel öfter ein Dungeon, den dieser Held öffnet, einen Segen statt eines Fluchs hat. */
    public static float blessing(Player player) {
        return HeroSkill.BLESSED_DUNGEON * rank(player, HeroSkill.BLESSED);
    }

    /** Segensglück bei der Wahrsagerin: die Aussicht, einen gezogenen Fluch zurückzulegen und neu zu ziehen. */
    public static float redraw(Player player) {
        return HeroSkill.BLESSED_TAROT * rank(player, HeroSkill.BLESSED);
    }

    /** Meisterschmied: die Aussicht, dass ein gelungenes Stück eine Güte besser wird. */
    public static float masterSmith(Player player) {
        return HeroSkill.MASTER_SMITH_CHANCE * rank(player, HeroSkill.MASTER_SMITH);
    }

    /** Förster: die Aussicht auf einen Setzling, wenn ein Stamm fällt. */
    public static float forester(Player player) {
        return HeroSkill.FORESTER_SAPLING * rank(player, HeroSkill.FORESTER);
    }

    /** Kochkunst: um welchen Anteil Essen mehr sättigt. */
    public static float cooking(Player player) {
        return HeroSkill.COOKING_SATURATION * rank(player, HeroSkill.COOKING);
    }

    /** Ein Hieb mit der Hand oder Nahkampfwaffe (kein Pfeil, kein Zauber, kein Dorn)? */
    static boolean melee(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof Player && source.getEntity() == source.getDirectEntity();
    }

    /** Vollstrecker: um welchen Anteil ein Hieb einen angeschlagenen Gegner härter trifft. */
    public static float execution(Player player) {
        return HeroSkill.EXECUTION_BONUS * rank(player, HeroSkill.EXECUTIONER);
    }

    /** Manaquell: die Aussicht, dass ein Zauber gar kein Mana kostet. */
    public static float wellspring(Player player) {
        return HeroSkill.WELLSPRING_CHANCE * rank(player, HeroSkill.WELLSPRING);
    }

    /** Schatzsucher: die Aussicht, dass ein erschlagenes Monster eine Münze fallen lässt. */
    public static float treasure(Player player) {
        return HeroSkill.TREASURE_COIN * rank(player, HeroSkill.TREASURE_HUNTER);
    }

    /** Zimmermann: um welchen Anteil Bretter und Stöcke reichlicher geraten. */
    public static float carpenter(Player player) {
        return HeroSkill.CARPENTER_BONUS * rank(player, HeroSkill.CARPENTER);
    }

    /** Hirte: die Aussicht auf Zwillinge beim Züchten. */
    public static float herder(Player player) {
        return HeroSkill.HERDER_TWINS * rank(player, HeroSkill.HERDER);
    }

    /** Drachentöter: um welchen Anteil ein Hieb Bosse und Drachen härter trifft. */
    public static float dragonslayer(Player player) {
        return HeroSkill.DRAGONSLAYER_BONUS * rank(player, HeroSkill.DRAGONSLAYER);
    }

    /** Berserker: um welchen Anteil ein Hieb härter trifft, solange der Held unter der Hälfte seiner Lebenspunkte ist. */
    public static float berserker(Player player) {
        if (player.getHealth() >= player.getMaxHealth() * HeroSkill.BERSERKER_THRESHOLD) {
            return 0.0f;
        }
        return HeroSkill.BERSERKER_BONUS * rank(player, HeroSkill.BERSERKER);
    }

    /** Ein Boss oder Drache (für den Drachentöter)? */
    static boolean mighty(LivingEntity target) {
        return target instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.ElementalBoss
                || target.typeHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
    }

    /** Manaschild: Einen Teil jedes Treffers (je Punkt 2 %) zahlt das Mana statt des Lebens – vier Mana je Lebenspunkt, solange es reicht. */
    @SubscribeEvent
    static void onShield(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0.0f
                || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        int rank = rank(player, HeroSkill.MANA_SHIELD);
        if (rank <= 0) {
            return;
        }
        float share = event.getAmount() * HeroSkill.MANA_SHIELD_SHARE * rank;
        float mana = io.github.sirschrolli.kingdomsatwar.magic.Mana.get(player);
        float absorbed = Math.min(share, mana / HeroSkill.MANA_SHIELD_COST);
        if (absorbed <= 0.01f) {
            return;
        }
        io.github.sirschrolli.kingdomsatwar.magic.Mana.set(player, mana - absorbed * HeroSkill.MANA_SHIELD_COST);
        event.setAmount(event.getAmount() - absorbed);
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1.0), player.getZ(), 6 + rank, 0.35, 0.5, 0.35, 0.6);
    }

    /** Vollstrecker, Drachentöter, Berserker und Wuchtschlag: Ein Hieb trifft härter und mitunter anderthalbfach. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!melee(source) || !(source.getEntity() instanceof ServerPlayer player) || event.getEntity() == player) {
            return;
        }
        LivingEntity target = event.getEntity();
        float execution = execution(player);
        if (execution > 0.0f && target.getHealth() < target.getMaxHealth() * HeroSkill.EXECUTION_THRESHOLD) {
            event.setAmount(event.getAmount() * (1.0f + execution));
        }
        float slayer = dragonslayer(player);
        if (slayer > 0.0f && mighty(target)) {
            event.setAmount(event.getAmount() * (1.0f + slayer));
        }
        float rage = berserker(player);
        if (rage > 0.0f) {
            event.setAmount(event.getAmount() * (1.0f + rage));
        }
        float chance = critChance(player);
        if (chance <= 0.0f || player.getRandom().nextFloat() >= chance) {
            return;
        }
        event.setAmount(event.getAmount() * HeroSkill.CRIT_FACTOR);
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 14, 0.35, 0.4, 0.35, 0.25);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.4);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 0.75f);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.35f, 1.4f);
    }

    /** Blutrausch: Wer ein Monster erschlägt, heilt je Punkt einen Lebenspunkt. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !(event.getEntity() instanceof Enemy) || !player.isAlive()) {
            return;
        }
        int rank = rank(player, HeroSkill.BLOODLUST);
        if (rank <= 0 || player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        player.heal(HeroSkill.BLOODLUST_HEAL * rank);
        player.level().sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xC8202A, 1.0f), player.getX(), player.getY(1.0),
                player.getZ(), 6 + rank * 2, 0.3, 0.4, 0.3, 0.0);
    }

    /** Schatzsucher: Ein Monster, das der Held erschlägt, lässt mitunter eine Münze fallen (meist Bronze, jede vierte Silber). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !(event.getEntity() instanceof Enemy)) {
            return;
        }
        float chance = treasure(player);
        if (chance <= 0.0f || player.getRandom().nextFloat() >= chance) {
            return;
        }
        LivingEntity dead = event.getEntity();
        io.github.sirschrolli.kingdomsatwar.economy.Coin coin = player.getRandom().nextInt(4) == 0
                ? io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER : io.github.sirschrolli.kingdomsatwar.economy.Coin.BRONZE;
        int count = coin == io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER ? 1 : 1 + player.getRandom().nextInt(3);
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(dead.level(), dead.getX(), dead.getY(0.5),
                dead.getZ(), new ItemStack(coin.item(), count));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    /** Zimmermann: Bretter und Stöcke geraten reichlicher (im Mittel um den Anteil, auch beim Herstellen vieler auf einmal). */
    @SubscribeEvent
    static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack made = event.getCrafting();
        float bonus = carpenter(player);
        if (bonus <= 0.0f || made.isEmpty() || !(made.is(ItemTags.PLANKS) || made.is(Items.STICK))) {
            return;
        }
        int extra = Mth.floor(made.getCount() * bonus + player.getRandom().nextFloat());
        if (extra > 0) {
            player.getInventory().placeItemBackInInventory(new ItemStack(made.getItem(), extra), net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Hirte: Beim Züchten kommen mitunter Zwillinge – ein zweites Junges neben dem ersten, mit Herzen. */
    @SubscribeEvent
    static void onBaby(BabyEntitySpawnEvent event) {
        if (!(event.getCausedByPlayer() instanceof ServerPlayer player) || !(event.getParentA() instanceof AgeableMob parent)
                || !(event.getParentB() instanceof AgeableMob partner) || event.getChild() == null) {
            return;
        }
        float chance = herder(player);
        if (chance <= 0.0f || player.getRandom().nextFloat() >= chance || !(parent.level() instanceof ServerLevel level)) {
            return;
        }
        AgeableMob twin = parent.getBreedOffspring(level, partner);
        if (twin == null) {
            return;
        }
        twin.setBaby(true);
        twin.snapTo(parent.getX(), parent.getY(), parent.getZ(), parent.getYRot(), 0.0f);
        level.addFreshEntityWithPassengers(twin);
        level.sendParticles(ParticleTypes.HEART, parent.getX(), parent.getY(1.0), parent.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, parent.getX(), parent.getY(), parent.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.8f, 1.5f);
    }

    /** Kochkunst: Was der Held isst, sättigt je Punkt 5 % länger. */
    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        FoodProperties food = event.getItem().get(DataComponents.FOOD);
        float bonus = cooking(player);
        if (food == null || bonus <= 0.0f) {
            return;
        }
        FoodData data = player.getFoodData();
        data.setSaturation(Math.min(data.getFoodLevel(), data.getSaturationLevel() + food.saturation() * bonus));
    }
}
