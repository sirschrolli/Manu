package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Was die neuen Knoten des Talentbaums (seit 3.6.2) in der Welt bewirken, soweit sie nicht einfach Werte heben (Standhaft,
 * Leichtfuß und Seefahrer stehen in {@link HeroLevel#apply}) oder an ihrem Ort wirken (Manafluss beim Zaubern, Runenkunde an der
 * Runenschmiede, Feilschen beim Händler, Schmiedekunst und Meisterschmied am Amboss, Segensglück beim Öffnen eines Dungeons und
 * bei der Wahrsagerin, Förster beim Holzfällen):
 *
 * <ul>
 *   <li><b>Wuchtschlag:</b> Ein Hieb trifft mitunter anderthalbfach – mit Funken und einem dumpfen Klang.</li>
 *   <li><b>Blutrausch:</b> Wer ein Monster erschlägt, heilt ein wenig.</li>
 *   <li><b>Kochkunst:</b> Essen sättigt länger.</li>
 * </ul>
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

    /** Wuchtschlag: mitunter trifft ein Hieb anderthalbfach. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!melee(source) || !(source.getEntity() instanceof ServerPlayer player) || event.getEntity() == player) {
            return;
        }
        float chance = critChance(player);
        if (chance <= 0.0f || player.getRandom().nextFloat() >= chance) {
            return;
        }
        event.setAmount(event.getAmount() * HeroSkill.CRIT_FACTOR);
        LivingEntity target = event.getEntity();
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
