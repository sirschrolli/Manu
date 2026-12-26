package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/**
 * Was die Knoten des Talentbaums (seit 3.6.2) in der Welt bewirken, soweit sie nicht einfach Werte heben ({@link HeroLevel#apply}: auch
 * die kleinen Knoten, seit 3.9.0) oder an ihrem Ort wirken (Manafluss beim Zaubern, Runenkunde an der Runenschmiede, Feilschen beim
 * Händler, Schmiedekunst und Meisterschmied am Amboss, Segensglück beim Öffnen eines Dungeons und bei der Wahrsagerin, Förster beim
 * Holzfällen). Die Kronen der Äste stehen in {@link HeroCrowns}.
 *
 * <ul>
 *   <li><b>Wuchtschlag, Vollstrecker, Drachentöter, Berserker:</b> Ein Hieb trifft härter, mitunter anderthalbfach.</li>
 *   <li><b>Lage</b> (seit 3.9.0): Je nach Lage – nachts, gegen Untote, aus dem Sprung, von hinten … – treffen Hiebe, Pfeile und Zauber
 *       des Helden härter ({@link #holds}).</li>
 *   <li><b>Zauberkraft</b> (seit 3.9.0): Zauber treffen härter; <b>Manastahl</b> gibt mit jedem Hieb Mana zurück; <b>Runenwacht</b>,
 *       <b>Zauberschutz</b> und <b>Blitzableiter</b> mindern Schaden; <b>Fährtenleser</b> lässt Getroffene leuchten.</li>
 *   <li><b>Rudelstärke, Treue Gefährten</b> (seit 3.9.0): Die Tiere, Drachen und Soldaten eines Helden treffen härter und halten mehr
 *       aus.</li>
 *   <li><b>Blutrausch, Schatzsucher, Ertrag des Viehs:</b> Was beim Erschlagen geschieht.</li>
 *   <li><b>Zimmermann, Hirte, Kochkunst, Feinschmecker, Trankkunde, Heilkunde, Belesenheit, Giftfest:</b> beim Herstellen, Züchten,
 *       Essen und Trinken, Heilen, Sammeln von Erfahrung und gegen schädliche Wirkungen.</li>
 *   <li><b>Manaschild</b> (seit 3.8.0): Einen Teil jedes Treffers zahlt das Mana statt des Lebens.</li>
 * </ul>
 * (Manaquell wirkt im Stab, Schatzangler über das Glück beim Angeln.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroSkills {
    private HeroSkills() {}

    static int rank(Player player, HeroSkill skill) {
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

    /** Meisterschmied: die Aussicht, dass ein gelungenes Stück eine Güte besser wird – mit dem Meisterstück (Krone, seit 3.9.0) immer. */
    public static float masterSmith(Player player) {
        if (rank(player, HeroSkill.MASTERWORK) > 0) {
            return 1.0f;
        }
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

    /** Ein Zauber (die Zauber der Stäbe treffen als Magie des Zaubernden)? */
    static boolean spell(DamageSource source) {
        return source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.MAGIC);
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

    /** Hirte: die Aussicht auf Zwillinge beim Züchten (mit der Fruchtbaren Herde, Krone seit 3.9.0: immer). */
    public static float herder(Player player) {
        if (rank(player, HeroSkill.HERD_BLESSING) > 0) {
            return 1.0f;
        }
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

    /** Zauberkraft und die kleinen Knoten der Zauberkraft (seit 3.9.0): um welchen Anteil Zauber härter treffen. */
    public static float spellPower(Player player) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        return HeroSkill.SPELL_POWER_BONUS * hero.rank(HeroSkill.SPELL_POWER) + (float) HeroLevel.stat(hero, HeroSkill.Stat.SPELL);
    }

    /** Rudelstärke und Rudelführer (seit 3.9.0): um welchen Anteil die Tiere, Drachen und Soldaten des Helden härter treffen. */
    public static float packDamage(Player owner) {
        HeroLevel.Hero hero = HeroLevel.of(owner);
        return HeroSkill.PACK_DAMAGE_BONUS * hero.rank(HeroSkill.PACK_DAMAGE) + (hero.rank(HeroSkill.PACK_LEADER) > 0 ? HeroCrowns.PACK_DAMAGE : 0.0f);
    }

    /** Treue Gefährten und Rudelführer (seit 3.9.0): um welchen Anteil die Eigenen des Helden weniger Schaden nehmen. */
    public static float packArmor(Player owner) {
        HeroLevel.Hero hero = HeroLevel.of(owner);
        return Math.min(0.6f, HeroSkill.PACK_ARMOR_SHARE * hero.rank(HeroSkill.PACK_ARMOR)
                + (hero.rank(HeroSkill.PACK_LEADER) > 0 ? HeroCrowns.PACK_ARMOR : 0.0f));
    }

    /** Heilkunde und die kleinen Knoten der Heilkraft (seit 3.9.0): um welchen Anteil jede Heilung stärker wirkt. */
    public static float healing(Player player) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        return HeroSkill.HEALING_POWER_BONUS * hero.rank(HeroSkill.HEALING_POWER) + (float) HeroLevel.stat(hero, HeroSkill.Stat.HEAL);
    }

    /** Ein Boss oder Drache (für den Drachentöter)? */
    static boolean mighty(LivingEntity target) {
        return target instanceof io.github.sirschrolli.kingdomsatwar.entity.boss.ElementalBoss
                || target.typeHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
    }

    // ------------------------------------------------------------------------------------------------ die Lage (seit 3.9.0)

    /** Ist es Nacht in der Oberwelt (da, wo der Held steht)? */
    static boolean night(Player player) {
        Level level = player.level();
        return level.dimension() == Level.OVERWORLD && level.isDarkOutside();
    }

    /**
     * Gilt diese Lage für einen Treffer des Helden an {@code target}? Hiebe, Pfeile und Zauber zählen – der Sturzhieb nur für Hiebe, der
     * Fernschuss nur für Geschosse.
     */
    public static boolean holds(HeroSkill.Situation situation, Player player, LivingEntity target, DamageSource source) {
        Level level = player.level();
        boolean melee = melee(source);
        boolean projectile = source.getDirectEntity() instanceof Projectile;
        return switch (situation) {
            case NIGHT -> night(player);
            case FULL_MOON -> night(player) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, player.position())
                    == MoonPhase.FULL_MOON;
            case DAY -> level.dimension() == Level.OVERWORLD && level.isBrightOutside() && level.canSeeSky(player.blockPosition().above());
            case UNDEAD -> target.is(EntityTypeTags.UNDEAD);
            case ARTHROPOD -> target.is(EntityTypeTags.ARTHROPOD);
            case ILLAGER -> target.is(EntityTypeTags.ILLAGER) || target instanceof net.minecraft.world.entity.monster.Witch;
            case BEAST -> target instanceof Animal;
            case AQUATIC -> target.is(EntityTypeTags.AQUATIC);
            case AIRBORNE -> melee && player.fallDistance > 0.0 && !player.onGround() && !player.onClimbable() && !player.isInWater();
            case BEHIND -> behind(player, target);
            case FIRST_STRIKE -> target.getHealth() >= target.getMaxHealth();
            case FULL_HEALTH -> player.getHealth() >= player.getMaxHealth();
            case OUTNUMBERED -> level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8.0),
                    e -> e instanceof Enemy && e.isAlive()).size() >= 3;
            case BURNING -> target.isOnFire();
            case IN_WATER -> player.isInWater();
            case RAIN -> level.isRainingAt(player.blockPosition().above()) || level.isThundering() && level.canSeeSky(player.blockPosition().above());
            case UNDERGROUND -> level.dimension() == Level.OVERWORLD && !level.canSeeSky(player.blockPosition().above())
                    && player.getY() < level.getSeaLevel();
            case NETHER -> level.dimension() == Level.NETHER;
            case FOREIGN -> level.dimension() != Level.OVERWORLD && level.dimension() != Level.NETHER;
            case SNEAKING -> player.isCrouching();
            case MOUNTED -> player.isPassenger();
            case FOREST -> level.getBiome(player.blockPosition()).is(BiomeTags.IS_FOREST)
                    || level.getBiome(player.blockPosition()).is(BiomeTags.IS_TAIGA) || level.getBiome(player.blockPosition()).is(BiomeTags.IS_JUNGLE);
            case AFFLICTED -> target.getActiveEffects().stream().anyMatch(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL);
            case FULL_MANA -> Mana.maxFor(player) > 0.0f && Mana.get(player) >= Mana.maxFor(player) * 0.9f;
            case SHIELD -> player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
            case FAR_SHOT -> projectile && player.distanceToSqr(target) >= 20.0 * 20.0;
            case FULL_FOOD -> player.getFoodData().getFoodLevel() >= 20;
        };
    }

    /** Steht der Held hinter dem Ziel (es schaut von ihm weg)? */
    private static boolean behind(Player player, LivingEntity target) {
        Vec3 look = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        Vec3 to = player.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        if (look.lengthSqr() < 1.0e-4 || to.lengthSqr() < 1.0e-4) {
            return false;
        }
        return look.normalize().dot(to.normalize()) < -0.3;
    }

    /** Was die Knoten der Lage für diesen Treffer zusammen bringen (Anteil). */
    public static float situational(Player player, LivingEntity target, DamageSource source) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        float sum = 0.0f;
        for (HeroSkill.Situation situation : HeroSkill.Situation.values()) {
            float bonus = HeroLevel.situation(hero, situation);
            if (bonus > 0.0f && holds(situation, player, target, source)) {
                sum += bonus;
            }
        }
        return sum;
    }

    // ------------------------------------------------------------------------------------------------ Schaden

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
        float mana = Mana.get(player);
        float absorbed = Math.min(share, mana / HeroSkill.MANA_SHIELD_COST);
        if (absorbed <= 0.01f) {
            return;
        }
        Mana.set(player, mana - absorbed * HeroSkill.MANA_SHIELD_COST);
        event.setAmount(event.getAmount() - absorbed);
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1.0), player.getZ(), 6 + rank, 0.35, 0.5, 0.35, 0.6);
    }

    /**
     * Wie hart ein Treffer ist: Trifft der Held, zählen Vollstrecker, Drachentöter, Berserker, Arkane Klinge (Hiebe), die Lage (Hiebe,
     * Pfeile, Zauber), Zauberkraft (Zauber), die Flammenklinge gegen Brennende, die Blutspur gegen Blutende und zuletzt der Wuchtschlag;
     * treffen seine Tiere, Drachen oder Soldaten, die Rudelstärke; werden sie getroffen, die Treuen Gefährten; wird er selbst
     * getroffen, Runenwacht, Zauberschutz und Blitzableiter.
     */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (source.getEntity() instanceof ServerPlayer player && target != player) {
            attack(event, player, target, source);
        } else if (source.getEntity() instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner && target != owner) {
            float bonus = packDamage(owner);
            if (bonus > 0.0f) {
                event.setAmount(event.getAmount() * (1.0f + bonus));
            }
        }
        if (target instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner && source.getEntity() != owner) {
            float ward = packArmor(owner);
            if (ward > 0.0f) {
                event.setAmount(event.getAmount() * (1.0f - ward));
            }
        }
        if (target instanceof ServerPlayer player) {
            defend(event, player, source);
        }
    }

    private static void attack(LivingIncomingDamageEvent event, ServerPlayer player, LivingEntity target, DamageSource source) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        boolean melee = melee(source);
        float amount = event.getAmount();
        if (melee) {
            float execution = execution(player);
            if (execution > 0.0f && target.getHealth() < target.getMaxHealth() * HeroSkill.EXECUTION_THRESHOLD) {
                amount *= 1.0f + execution;
            }
            float slayer = dragonslayer(player);
            if (slayer > 0.0f && mighty(target)) {
                amount *= 1.0f + slayer;
            }
            float rage = berserker(player);
            if (rage > 0.0f) {
                amount *= 1.0f + rage;
            }
            // Arkane Klinge (Krone des Runenritters): ein Hundertstel des höchsten Manas mehr
            if (hero.rank(HeroSkill.ARCANE_BLADE) > 0) {
                amount += Mana.maxFor(player) * HeroCrowns.ARCANE_SHARE;
            }
        }
        float bonus = situational(player, target, source);
        if (spell(source)) {
            bonus += spellPower(player);
        }
        // Flammenklinge (Krone des Kriegers): Brennende trifft man härter; Blutspur (Krone des Jägers): Blutende
        if (hero.rank(HeroSkill.FLAME_BLADE) > 0 && target.isOnFire()) {
            bonus += HeroCrowns.FLAME_BONUS;
        }
        if (hero.rank(HeroSkill.BLOOD_TRAIL) > 0 && target.hasEffect(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.BLEEDING)) {
            bonus += HeroCrowns.BLOOD_BONUS;
        }
        if (bonus > 0.0f) {
            amount *= 1.0f + bonus;
        }
        // die Legende (seit 1.0 Beta 7): je Punkt ein halbes Prozent mehr – mit allem, womit der Held trifft
        float legend = HeroLevel.legend(hero);
        if (legend > 0.0f) {
            amount *= 1.0f + legend;
        }
        // die Kleinode (seit 1.0 Beta 4): Gegenschlag nach dem Schattentanz, Jagdfieber, Glückstreffer, Ambossschlag
        event.setAmount(HeroJewels.attack(player, hero, target, source, melee, amount));
        // zuletzt der Wuchtschlag: mitunter trifft ein Hieb anderthalbfach
        float chance = melee ? critChance(player) : 0.0f;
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

    private static void defend(LivingIncomingDamageEvent event, ServerPlayer player, DamageSource source) {
        // die Kleinode (seit 1.0 Beta 4): wer im Schattentanz ausweicht, den trifft gar nichts
        if (HeroJewels.defend(event, player, source)) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        float ward = 0.0f;
        // Runenwacht: solange das Mana mindestens halb voll ist
        int guard = hero.rank(HeroSkill.RUNE_GUARD);
        if (guard > 0 && Mana.maxFor(player) > 0.0f && Mana.get(player) >= Mana.maxFor(player) * 0.5f) {
            ward += HeroSkill.RUNE_GUARD_SHARE * guard;
        }
        if (spell(source)) {
            ward += HeroSkill.SPELL_WARD_SHARE * hero.rank(HeroSkill.SPELL_WARD);
        }
        if (source.is(DamageTypes.LIGHTNING_BOLT)) {
            ward += HeroSkill.LIGHTNING_ROD_WARD * hero.rank(HeroSkill.LIGHTNING_ROD);
        }
        if (ward > 0.0f) {
            event.setAmount(event.getAmount() * Math.max(0.0f, 1.0f - ward));
        }
    }

    /**
     * Was ein Treffer danach bewirkt (nur, wenn er auch Schaden tat): Manastahl gibt Mana zurück, der Fährtenleser lässt das Ziel leuchten;
     * dazu die Kronen, die auf Treffer hören ({@link HeroCrowns#hit}, {@link HeroCrowns#hurt}).
     */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getInflictedDamage() <= 0.0f) {
            return;
        }
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (source.getEntity() instanceof ServerPlayer player && target != player && player.isAlive()) {
            HeroLevel.Hero hero = HeroLevel.of(player);
            boolean melee = melee(source);
            int strike = hero.rank(HeroSkill.MANA_STRIKE);
            if (melee && strike > 0) {
                Mana.set(player, Math.min(Mana.maxFor(player), Mana.get(player) + HeroSkill.MANA_STRIKE_MANA * strike));
            }
            int track = hero.rank(HeroSkill.HUNT_TRACK);
            if (track > 0 && (melee || source.getDirectEntity() instanceof Projectile) && target.isAlive()) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, HeroSkill.HUNT_TRACK_TICKS * track, 0, false, false), player);
            }
            HeroCrowns.hit(player, hero, target, source, melee, event.getInflictedDamage());
            HeroJewels.hit(player, hero, target, melee);
        }
        if (target instanceof ServerPlayer player) {
            HeroCrowns.hurt(player, source, event.getInflictedDamage());
        }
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

    /**
     * Schatzsucher: Ein Monster, das der Held erschlägt, lässt mitunter eine Münze fallen (meist Bronze, jede vierte Silber). Ertrag des
     * Viehs (seit 3.9.0): Ein Tier lässt mitunter noch einmal Fleisch, Leder und Wolle fallen. Dazu der Goldregen ({@link HeroCrowns}).
     */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LivingEntity dead = event.getEntity();
        if (dead instanceof Animal && !(dead instanceof OwnableEntity pet && pet.getOwner() != null)) {
            float chance = HeroSkill.ANIMAL_YIELD_CHANCE * rank(player, HeroSkill.ANIMAL_YIELD);
            if (chance > 0.0f && player.getRandom().nextFloat() < chance) {
                for (ItemEntity drop : java.util.List.copyOf(event.getDrops())) {
                    ItemStack stack = drop.getItem();
                    if (stack.isStackable() && !stack.isEmpty()) {
                        ItemEntity more = new ItemEntity(dead.level(), drop.getX(), drop.getY(), drop.getZ(), stack.copy());
                        more.setDefaultPickUpDelay();
                        event.getDrops().add(more);
                    }
                }
            }
        }
        if (!(dead instanceof Enemy)) {
            return;
        }
        HeroCrowns.loot(player, dead, event.getDrops());
        float chance = treasure(player);
        if (chance <= 0.0f || player.getRandom().nextFloat() >= chance) {
            return;
        }
        io.github.sirschrolli.kingdomsatwar.economy.Coin coin = player.getRandom().nextInt(4) == 0
                ? io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER : io.github.sirschrolli.kingdomsatwar.economy.Coin.BRONZE;
        int count = coin == io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER ? 1 : 1 + player.getRandom().nextInt(3);
        ItemEntity drop = new ItemEntity(dead.level(), dead.getX(), dead.getY(0.5), dead.getZ(), new ItemStack(coin.item(), count));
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

    /**
     * Hirte: Beim Züchten kommen mitunter Zwillinge – ein zweites Junges neben dem ersten, mit Herzen. Mit der Fruchtbaren Herde (Krone,
     * seit 3.9.0) immer, und die Jungen wachsen doppelt so schnell.
     */
    @SubscribeEvent
    static void onBaby(BabyEntitySpawnEvent event) {
        if (!(event.getCausedByPlayer() instanceof ServerPlayer player) || !(event.getParentA() instanceof AgeableMob parent)
                || !(event.getParentB() instanceof AgeableMob partner) || event.getChild() == null) {
            return;
        }
        boolean blessed = rank(player, HeroSkill.HERD_BLESSING) > 0;
        if (blessed) {
            event.getChild().setAge(HeroCrowns.HERD_AGE);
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
        if (blessed) {
            twin.setAge(HeroCrowns.HERD_AGE);
        }
        twin.snapTo(parent.getX(), parent.getY(), parent.getZ(), parent.getYRot(), 0.0f);
        level.addFreshEntityWithPassengers(twin);
        level.sendParticles(ParticleTypes.HEART, parent.getX(), parent.getY(1.0), parent.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, parent.getX(), parent.getY(), parent.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.8f, 1.5f);
    }

    /**
     * Essen und Trinken: Kochkunst (Essen sättigt je Punkt 5 % länger), Feinschmecker (jede Mahlzeit heilt, seit 3.9.0), Trankkunde
     * (was man trinkt, wirkt länger, seit 3.9.0) – und die Kronen des Kochs und des Alchemisten ({@link HeroCrowns#ate},
     * {@link HeroCrowns#drank}).
     */
    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack used = event.getItem();
        FoodProperties food = used.get(DataComponents.FOOD);
        if (food != null) {
            float bonus = cooking(player);
            if (bonus > 0.0f) {
                FoodData data = player.getFoodData();
                data.setSaturation(Math.min(data.getFoodLevel(), data.getSaturationLevel() + food.saturation() * bonus));
            }
            int gourmet = rank(player, HeroSkill.GOURMET);
            if (gourmet > 0) {
                player.heal(HeroSkill.GOURMET_HEAL * gourmet);
            }
            HeroCrowns.ate(player);
        }
        net.minecraft.world.item.alchemy.PotionContents potion = used.get(DataComponents.POTION_CONTENTS);
        if (potion != null && potion.hasEffects()) {
            HeroCrowns.drank(event, player, used, potion);
        }
    }

    /** Heilkunde und Heilkraft (seit 3.9.0): Jede Heilung des Helden wirkt stärker. */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            float bonus = healing(player);
            if (bonus > 0.0f) {
                event.setAmount(event.getAmount() * (1.0f + bonus));
            }
        }
    }

    /** Belesenheit (seit 3.9.0): Erfahrungskugeln bringen mehr – mit der Weisheit der Alten (Krone) doppelt so viel. */
    @SubscribeEvent
    static void onOrb(PlayerXpEvent.PickupXp event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        float share = HeroSkill.ORB_BONUS_SHARE * hero.rank(HeroSkill.ORB_BONUS) + (hero.rank(HeroSkill.ANCIENT_WISDOM) > 0 ? 1.0f : 0.0f);
        int value = event.getOrb().getValue();
        if (share <= 0.0f || value <= 0) {
            return;
        }
        int extra = Mth.floor(value * share + player.getRandom().nextFloat());
        if (extra > 0) {
            player.giveExperiencePoints(extra);
        }
    }

    /** Giftfest (seit 3.9.0): Gift, Verdorren, Blutung und Hunger wirken mitunter gar nicht. */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int rank = rank(player, HeroSkill.POISON_WARD);
        var effect = event.getEffectInstance().getEffect();
        if (rank <= 0 || !(effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER) || effect.is(MobEffects.HUNGER)
                || effect.is(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.BLEEDING))) {
            return;
        }
        if (player.getRandom().nextFloat() < HeroSkill.POISON_WARD_CHANCE * rank) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
