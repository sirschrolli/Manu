package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alle Geräusche der Mod. Welche Audiodateien dahinterstehen, steht in
 * {@code assets/kingdomsatwar/sounds.json} (viele Mob-Geräusche nutzen Vanilla-Klänge mit eigener Tonhöhe).
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, KingdomsAtWar.MODID);

    // ---------------------------------------------------------------- Drachen
    // (Ruhe, Schmerz, Tod und Gebrüll seit 4.0.5 nach dem Element, siehe DRAGON_VOICES; der Schlüpfling zirpt für alle)
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_BABY_AMBIENT = register("entity.dragon.baby_ambient");
    /** Der Zwergdrache auf der Schulter: faucht bei Gefahr, schnurrt, wenn er hinauf darf (seit 2.0). */
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_HISS = register("entity.dragon.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_PURR = register("entity.dragon.purr");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_FLAP = register("entity.dragon.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_STEP = register("entity.dragon.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_EAT = register("entity.dragon.eat");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_BITE = register("entity.dragon.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_GROW = register("entity.dragon.grow");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_EGG_CRACK = register("block.dragon_egg.crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_EGG_HATCH = register("block.dragon_egg.hatch");
    public static final Map<DragonType, DeferredHolder<SoundEvent, SoundEvent>> DRAGON_BREATH = new EnumMap<>(DragonType.class);

    // ---------------------------------------------------------------- Soldaten und Banditen
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLDIER_HURT = register("entity.soldier.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLDIER_DEATH = register("entity.soldier.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLDIER_ARMOR = register("entity.soldier.armor");
    /** Ein Kampfschrei (seit 4.0.6): der Fürst eines Reichs, wenn er in Zorn gerät. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SOLDIER_WARCRY = register("entity.soldier.warcry");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDIT_AMBIENT = register("entity.bandit.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDIT_HURT = register("entity.bandit.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDIT_DEATH = register("entity.bandit.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMMAND_BATON = register("item.command_baton.command");
    // die neuen Waffen von 2.0, brechende Rüstung, die Zeitlupe beim Todesstoß (tools/audio/waffen_klang.py)
    // Drachenkanone, Pulverfass und einstürzende Mauern (2.0, Teil 10; tools/audio/kanonen_klang.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_FUSE = register("siege.cannon.fuse");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_FIRE = register("siege.cannon.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_FAR = register("siege.cannon.far");
    /** Eine Feldschlacht, meilenweit entfernt. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BATTLE_FAR = register("war.battle.far");
    /** Ein Heer im Gleichschritt, ein Heer im Sturm, zwei Reihen, die aufeinandertreffen, und Pfeile über dem Feld. */
    public static final DeferredHolder<SoundEvent, SoundEvent> WAR_MARCH = register("war.march");
    public static final DeferredHolder<SoundEvent, SoundEvent> WAR_CHARGE = register("war.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> WAR_CLASH = register("war.clash");
    public static final DeferredHolder<SoundEvent, SoundEvent> WAR_ARROWS = register("war.arrows");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_SWAB = register("siege.cannon.swab");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_RAM = register("siege.cannon.ram");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_IMPACT = register("siege.ball.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_CREAK = register("siege.wall.creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_COLLAPSE = register("siege.wall.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> KEG_KICK = register("siege.keg.kick");
    public static final DeferredHolder<SoundEvent, SoundEvent> KEG_ROLL = register("siege.keg.roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> KEG_EXPLODE = register("siege.keg.explode");

    public static final DeferredHolder<SoundEvent, SoundEvent> BLUNDERBUSS_FIRE = register("item.blunderbuss.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUNDERBUSS_POWDER = register("item.blunderbuss.powder");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUNDERBUSS_RAM = register("item.blunderbuss.ram");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUNDERBUSS_COCK = register("item.blunderbuss.cock");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUNDERBUSS_WET = register("item.blunderbuss.wet");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOWGUN_BLOW = register("item.blowgun.blow");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAPIER_RAISE = register("item.rapier.raise");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAPIER_PARRY = register("item.rapier.parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAPIER_RIPOSTE = register("item.rapier.riposte");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAFF_WHIRL = register("item.battle_staff.whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAFF_DEFLECT = register("item.battle_staff.deflect");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_CRACK = register("item.armor.crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_CLATTER = register("item.armor.clatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> FINAL_BLOW = register("ui.final_blow");

    // ---------------------------------------------------------------- Wilde Kreaturen
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_BOAR_AMBIENT = register("entity.wild_boar.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_BOAR_ANGRY = register("entity.wild_boar.angry");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_BOAR_HURT = register("entity.wild_boar.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_BOAR_DEATH = register("entity.wild_boar.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_BOAR_STEP = register("entity.wild_boar.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEER_AMBIENT = register("entity.deer.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEER_HURT = register("entity.deer.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEER_DEATH = register("entity.deer.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> DEER_STEP = register("entity.deer.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOOSE_AMBIENT = register("entity.goose.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOOSE_HISS = register("entity.goose.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOOSE_HURT = register("entity.goose.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOOSE_DEATH = register("entity.goose.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WISP_AMBIENT = register("entity.will_o_wisp.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> WISP_HURT = register("entity.will_o_wisp.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WISP_DEATH = register("entity.will_o_wisp.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WISP_VANISH = register("entity.will_o_wisp.vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_AMBIENT = register("entity.cave_troll.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_HURT = register("entity.cave_troll.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_DEATH = register("entity.cave_troll.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_STEP = register("entity.cave_troll.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_SMASH = register("entity.cave_troll.smash");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_PETRIFY = register("entity.cave_troll.petrify");
    /** 4.0.8: Der Trollvater schnarcht im Schlaf und brüllt beim Erwachen, im Zorn und beim Schrei selbst (statt Fuchs und Verwüster). */
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_SNORE = register("entity.cave_troll.snore");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLL_ROAR = register("entity.cave_troll.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINDWORM_AMBIENT = register("entity.lindworm.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINDWORM_HURT = register("entity.lindworm.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINDWORM_DEATH = register("entity.lindworm.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINDWORM_BITE = register("entity.lindworm.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINDWORM_SLITHER = register("entity.lindworm.slither");
    // Neue Monster (0.69)
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_GROWL = register("entity.werewolf.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_HOWL = register("entity.werewolf.howl");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_SNARL = register("entity.werewolf.snarl");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_HURT = register("entity.werewolf.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_DEATH = register("entity.werewolf.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEREWOLF_STEP = register("entity.werewolf.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_AMBIENT = register("entity.mire_shambler.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_HURT = register("entity.mire_shambler.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_DEATH = register("entity.mire_shambler.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_STEP = register("entity.mire_shambler.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_THROW = register("entity.mire_shambler.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_GRASP = register("entity.mire_shambler.grasp");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_RISE = register("entity.mire_shambler.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SHAMBLER_SPLAT = register("entity.mire_shambler.splat");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_AMBIENT = register("entity.ember_wyrm.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_HURT = register("entity.ember_wyrm.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_DEATH = register("entity.ember_wyrm.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_SURFACE = register("entity.ember_wyrm.surface");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_SPIT = register("entity.ember_wyrm.spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_BITE = register("entity.ember_wyrm.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_WYRM_DIVE = register("entity.ember_wyrm.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_AMBIENT = register("entity.ash_wraith.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_HURT = register("entity.ash_wraith.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_DEATH = register("entity.ash_wraith.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_CLOUD = register("entity.ash_wraith.cloud");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_BOLT = register("entity.ash_wraith.bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASH_WRAITH_FADE = register("entity.ash_wraith.fade");
    // Monster der Schattenwelt und des Ends (0.71)
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_CALL = register("entity.soul_heron.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_STAB = register("entity.soul_heron.stab");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_WINGS = register("entity.soul_heron.wings");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_HURT = register("entity.soul_heron.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_DEATH = register("entity.soul_heron.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_HERON_STEP = register("entity.soul_heron.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_AMBIENT = register("entity.night_ram.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_BLEAT = register("entity.night_ram.bleat");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_SCRAPE = register("entity.night_ram.scrape");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_CHARGE = register("entity.night_ram.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_IMPACT = register("entity.night_ram.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_STOMP = register("entity.night_ram.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_HURT = register("entity.night_ram.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_DEATH = register("entity.night_ram.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT_RAM_STEP = register("entity.night_ram.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_AMBIENT = register("entity.rift_hound.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_HOWL = register("entity.rift_hound.howl");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_PHASE = register("entity.rift_hound.phase");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_BITE = register("entity.rift_hound.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_HURT = register("entity.rift_hound.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_DEATH = register("entity.rift_hound.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_HOUND_STEP = register("entity.rift_hound.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_AMBIENT = register("entity.chorus_maw.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_OPEN = register("entity.chorus_maw.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_LASH = register("entity.chorus_maw.lash");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_BITE = register("entity.chorus_maw.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_SPIT = register("entity.chorus_maw.spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_TELEPORT = register("entity.chorus_maw.teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_HURT = register("entity.chorus_maw.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_MAW_DEATH = register("entity.chorus_maw.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> NYXAR_BREATH = register("entity.nyxar.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> NYXAR_SHRIEK = register("entity.nyxar.shriek");

    // ---------------------------------------------------------------- Wesen der Leere
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_MAW_AMBIENT = register("entity.void_maw.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_MAW_HURT = register("entity.void_maw.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_MAW_DEATH = register("entity.void_maw.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_MAW_INHALE = register("entity.void_maw.inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_MAW_BITE = register("entity.void_maw.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_AMBIENT = register("entity.shard_warden.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_HURT = register("entity.shard_warden.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_DEATH = register("entity.shard_warden.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_STEP = register("entity.shard_warden.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_AWAKEN = register("entity.shard_warden.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_CHARGE = register("entity.shard_warden.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_SHOOT = register("entity.shard_warden.shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARD_WARDEN_SLAM = register("entity.shard_warden.slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> WARDEN_SHARD_HIT = register("entity.warden_shard.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTORTLING_AMBIENT = register("entity.distortling.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTORTLING_HURT = register("entity.distortling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTORTLING_DEATH = register("entity.distortling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTORTLING_BLINK = register("entity.distortling.blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> DISTORTLING_ATTACK = register("entity.distortling.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_RAY_AMBIENT = register("entity.star_ray.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_RAY_HURT = register("entity.star_ray.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_RAY_DEATH = register("entity.star_ray.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_AMBIENT = register("entity.shattered_king.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_HURT = register("entity.shattered_king.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_DEATH = register("entity.shattered_king.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_AWAKEN = register("entity.shattered_king.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_ROAR = register("entity.shattered_king.roar");
    // der Weltenfresser (0.73)
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_AMBIENT = register("entity.world_eater.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_HURT = register("entity.world_eater.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_DEATH = register("entity.world_eater.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_AWAKEN = register("entity.world_eater.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_SHATTER = register("entity.world_eater.shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_ROAR = register("entity.world_eater.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_BITE = register("entity.world_eater.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_INHALE = register("entity.world_eater.inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_SNAP = register("entity.world_eater.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_SPIT = register("entity.world_eater.spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_CHUNK = register("entity.world_eater.chunk");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_SWEEP = register("entity.world_eater.sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_BREATH = register("entity.world_eater.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_GRAVITY = register("entity.world_eater.gravity");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_CALL = register("entity.world_eater.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_RIFT = register("entity.world_eater.rift");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORLD_EATER_CRUMBLE = register("entity.world_eater.crumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_SWEEP = register("entity.shattered_king.sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_GRAVITY = register("entity.shattered_king.gravity");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_BEAM = register("entity.shattered_king.beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_RIFT = register("entity.shattered_king.rift");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_ERUPT = register("entity.shattered_king.erupt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHATTERED_KING_QUAKE = register("entity.shattered_king.quake");

    // ---------------------------------------------------------------- Wesen des Meeres
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTA_RAY_HURT = register("entity.manta_ray.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTA_RAY_DEATH = register("entity.manta_ray.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTA_RAY_LEAP = register("entity.manta_ray.leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTA_RAY_SPLASH = register("entity.manta_ray.splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLOW_JELLYFISH_AMBIENT = register("entity.glow_jellyfish.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLOW_JELLYFISH_HURT = register("entity.glow_jellyfish.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLOW_JELLYFISH_DEATH = register("entity.glow_jellyfish.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLOW_JELLYFISH_STING = register("entity.glow_jellyfish.sting");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARK_HURT = register("entity.shark.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARK_DEATH = register("entity.shark.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHARK_BITE = register("entity.shark.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANGLERFISH_AMBIENT = register("entity.anglerfish.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANGLERFISH_HURT = register("entity.anglerfish.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANGLERFISH_DEATH = register("entity.anglerfish.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANGLERFISH_SNAP = register("entity.anglerfish.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANGLERFISH_BITE = register("entity.anglerfish.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_CRAB_CLACK = register("entity.giant_crab.clack");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_CRAB_PINCH = register("entity.giant_crab.pinch");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_CRAB_HURT = register("entity.giant_crab.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_CRAB_DEATH = register("entity.giant_crab.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_CRAB_STEP = register("entity.giant_crab.step");
    // Karkinos, der Riffkoloss
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_AMBIENT = register("entity.reef_colossus.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_HURT = register("entity.reef_colossus.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_DEATH = register("entity.reef_colossus.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_ROAR = register("entity.reef_colossus.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_CLACK = register("entity.reef_colossus.clack");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_SLAM = register("entity.reef_colossus.slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_JET = register("entity.reef_colossus.jet");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_BURROW = register("entity.reef_colossus.burrow");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_ERUPT = register("entity.reef_colossus.erupt");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_ROLL = register("entity.reef_colossus.roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_STEP = register("entity.reef_colossus.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_TIDE = register("entity.reef_colossus.tide");
    public static final DeferredHolder<SoundEvent, SoundEvent> REEF_COLOSSUS_LANCE = register("entity.reef_colossus.lance");
    // der Kraken (0.91)
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_AMBIENT = register("entity.kraken.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_HURT = register("entity.kraken.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_DEATH = register("entity.kraken.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_RISE = register("entity.kraken.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_ROAR = register("entity.kraken.roar");
    // Das Meervolk (seit 0.93): Summen und Singen der Meerjungfrauen, die tiefen Stimmen der Tritonwachen
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_AMBIENT = register("entity.mermaid.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_TRADE = register("entity.mermaid.trade");
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_YES = register("entity.mermaid.yes");
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_NO = register("entity.mermaid.no");
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_HURT = register("entity.mermaid.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MERMAID_DEATH = register("entity.mermaid.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRITON_AMBIENT = register("entity.triton.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRITON_HURT = register("entity.triton.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRITON_DEATH = register("entity.triton.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_WAVE = register("entity.kraken.wave");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_SWEEP = register("entity.kraken.sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_GRAB = register("entity.kraken.grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_BITE = register("entity.kraken.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_INK = register("entity.kraken.ink");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_WHIRL = register("entity.kraken.whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_SLAM = register("entity.kraken.slam");
    // seit 1.00: er schwimmt, rammt, taucht ab und bricht hervor, lässt Geysire steigen und Arme aus dem Wasser brechen
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_SWIM = register("entity.kraken.swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_CHARGE = register("entity.kraken.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_DIVE = register("entity.kraken.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_BREACH = register("entity.kraken.breach");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_GEYSER = register("entity.kraken.geyser");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_TENTACLE = register("entity.kraken.tentacle");
    // seit 1.1: die Rüstung der Zeitwächter (Chronit)
    public static final DeferredHolder<SoundEvent, SoundEvent> TIMEWARDEN_REWIND = register("item.timewarden.rewind");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIMEWARDEN_TICK = register("item.timewarden.tick");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIMEWARDEN_READY = register("item.timewarden.ready");
    // Feenreich (0.63)
    public static final DeferredHolder<SoundEvent, SoundEvent> FAE_PORTAL_AMBIENT = register("block.fae_portal.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAE_PORTAL_LIGHT = register("block.fae_portal.light");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAE_PORTAL_TRAVEL = register("block.fae_portal.travel");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_AMBIENT = register("entity.fairy.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_HURT = register("entity.fairy.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_DEATH = register("entity.fairy.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAIRY_GIFT = register("entity.fairy.gift");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSHROOMLING_AMBIENT = register("entity.mushroomling.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSHROOMLING_HURT = register("entity.mushroomling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSHROOMLING_DEATH = register("entity.mushroomling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSHROOMLING_PUFF = register("entity.mushroomling.puff");
    public static final DeferredHolder<SoundEvent, SoundEvent> THORN_VOLLEY = register("entity.thorn_wight.volley");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_SCREECH = register("entity.moth_queen.screech");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_AWAKEN = register("entity.moth_queen.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_GUST = register("entity.moth_queen.gust");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_SCALES = register("entity.moth_queen.scales");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_BEAM_CHARGE = register("entity.moth_queen.beam_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_BEAM = register("entity.moth_queen.beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_LULLABY = register("entity.moth_queen.lullaby");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_AMBIENT = register("entity.moth_queen.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_HURT = register("entity.moth_queen.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_DEATH = register("entity.moth_queen.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_QUEEN_DIVE = register("entity.moth_queen.dive");
    // Malleus, der Glutschmied (0.64)
    // der Steinhüter (0.96)
    // die Meerhexe (0.97)
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_AMBIENT = register("entity.sea_witch.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_HURT = register("entity.sea_witch.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_DEATH = register("entity.sea_witch.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_AWAKEN = register("entity.sea_witch.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_LAUGH = register("entity.sea_witch.laugh");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_SONG = register("entity.sea_witch.song");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_CAST = register("entity.sea_witch.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_INK = register("entity.sea_witch.ink");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_INK_HIT = register("entity.sea_witch.ink_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_WHIRLPOOL = register("entity.sea_witch.whirlpool");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_BUBBLE = register("entity.sea_witch.bubble");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_SUMMON = register("entity.sea_witch.summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_CORAL = register("entity.sea_witch.coral");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_CURSE = register("entity.sea_witch.curse");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_TAIL = register("entity.sea_witch.tail");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WITCH_FURY = register("entity.sea_witch.fury");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_AMBIENT = register("entity.soul_shepherd.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_HURT = register("entity.soul_shepherd.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_DEATH = register("entity.soul_shepherd.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_STEP = register("entity.soul_shepherd.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_AWAKEN = register("entity.soul_shepherd.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_BELL = register("entity.soul_shepherd.bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_HOOK = register("entity.soul_shepherd.hook");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_LANTERN = register("entity.soul_shepherd.lantern");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_WISPS = register("entity.soul_shepherd.wisps");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_WISP_HIT = register("entity.soul_shepherd.wisp_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_FOG = register("entity.soul_shepherd.fog");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_PEN = register("entity.soul_shepherd.pen");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_CRASH = register("entity.soul_shepherd.crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_STORM = register("entity.soul_shepherd.storm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_SHEPHERD_FURY = register("entity.soul_shepherd.fury");
    // die Sternenweberin (0.99)
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_AMBIENT = register("entity.star_weaver.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_HURT = register("entity.star_weaver.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_DEATH = register("entity.star_weaver.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_STEP = register("entity.star_weaver.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_AWAKEN = register("entity.star_weaver.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_THREAD = register("entity.star_weaver.thread");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_WEB = register("entity.star_weaver.web");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_CONSTELLATION = register("entity.star_weaver.constellation");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_STARFALL = register("entity.star_weaver.starfall");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_COCOON = register("entity.star_weaver.cocoon");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_BROOD = register("entity.star_weaver.brood");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_DROP = register("entity.star_weaver.drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_BITE = register("entity.star_weaver.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_SPINDLE = register("entity.star_weaver.spindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_FURY = register("entity.star_weaver.fury");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WEAVER_SPIDERLING = register("entity.star_weaver.spiderling");
    // der Stundenwächter (seit 1.1)
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_AMBIENT = register("entity.hour_warden.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_HURT = register("entity.hour_warden.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_DEATH = register("entity.hour_warden.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_STEP = register("entity.hour_warden.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_AWAKEN = register("entity.hour_warden.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_SWEEP = register("entity.hour_warden.sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_STRIKE = register("entity.hour_warden.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_GEARS = register("entity.hour_warden.gears");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_GEAR_HIT = register("entity.hour_warden.gear_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_TIME_STOP = register("entity.hour_warden.time_stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_FROZEN = register("entity.hour_warden.frozen");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_PENDULUM = register("entity.hour_warden.pendulum");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_HOURGLASS = register("entity.hour_warden.hourglass");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_HOURGLASS_BURST = register("entity.hour_warden.hourglass_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_BLINK = register("entity.hour_warden.blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_REWIND = register("entity.hour_warden.rewind");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_STAGGER = register("entity.hour_warden.stagger");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_FURY = register("entity.hour_warden.fury");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUR_WARDEN_TOLL = register("entity.hour_warden.toll");
    // der Minutenzeiger (seit 1.1)
    public static final DeferredHolder<SoundEvent, SoundEvent> MINUTE_HAND_HOUR = register("item.minute_hand.hour");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINUTE_HAND_JUMP = register("item.minute_hand.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_AMBIENT = register("entity.stone_keeper.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_HURT = register("entity.stone_keeper.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_DEATH = register("entity.stone_keeper.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_STEP = register("entity.stone_keeper.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_AWAKEN = register("entity.stone_keeper.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_ROAR = register("entity.stone_keeper.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_SMASH = register("entity.stone_keeper.smash");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_STOMP = register("entity.stone_keeper.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_DIG = register("entity.stone_keeper.dig");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_THROW = register("entity.stone_keeper.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_BOULDER = register("entity.stone_keeper.boulder");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_CRYSTAL = register("entity.stone_keeper.crystal");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_BEAM_CHARGE = register("entity.stone_keeper.beam_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_BEAM = register("entity.stone_keeper.beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_ARMOR = register("entity.stone_keeper.armor");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_KEEPER_SHATTER = register("entity.stone_keeper.shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_ROAR = register("entity.glutschmied.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_CLANG = register("entity.glutschmied.clang");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_THRUST = register("entity.glutschmied.thrust");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_SLAM = register("entity.glutschmied.slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_SPARKS = register("entity.glutschmied.sparks");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_THROW = register("entity.glutschmied.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_GLOB = register("entity.glutschmied.glob");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_CALL = register("entity.glutschmied.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_STOKE = register("entity.glutschmied.stoke");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_AMBIENT = register("entity.glutschmied.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_HURT = register("entity.glutschmied.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_DEATH = register("entity.glutschmied.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLUTSCHMIED_STEP = register("entity.glutschmied.step");
    // Ignara, die Flammenpriesterin (1.2)
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_AMBIENT = register("entity.ignara.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_PRAY = register("entity.ignara.pray");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_HURT = register("entity.ignara.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_DEATH = register("entity.ignara.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_AWAKEN = register("entity.ignara.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_LASH = register("entity.ignara.lash");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_SWING = register("entity.ignara.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_WAVE = register("entity.ignara.wave");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_PILLAR = register("entity.ignara.pillar");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_CHARGE = register("entity.ignara.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_SHARD = register("entity.ignara.shard");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_CALL = register("entity.ignara.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_PHOENIX = register("entity.ignara.phoenix");
    public static final DeferredHolder<SoundEvent, SoundEvent> IGNARA_DIVE = register("entity.ignara.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAME_ALTAR_IGNITE = register("block.flame_altar.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAME_WHIP_CRACK = register("item.flame_whip.crack");
    // Phasmor, der Leerwandlerkönig (1.5)
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_AMBIENT = register("entity.phasmor.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_GUARD = register("entity.phasmor.guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_HURT = register("entity.phasmor.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_DEATH = register("entity.phasmor.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_AWAKEN = register("entity.phasmor.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_CROWN = register("entity.phasmor.crown");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_SWING = register("entity.phasmor.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_SLASH = register("entity.phasmor.slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_BLINK = register("entity.phasmor.blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_ILLUSION = register("entity.phasmor.illusion");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_LIFT = register("entity.phasmor.lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_THROW = register("entity.phasmor.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_IMPACT = register("entity.phasmor.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_RIFT_OPEN = register("entity.phasmor.rift_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_RIFT_ERUPT = register("entity.phasmor.rift_erupt");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASMOR_STAGGER = register("entity.phasmor.stagger");
    // Sordin, der Kantor der Stille (1.7), sein Orgelpult und die Stimmgabel
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_AMBIENT = register("entity.sordin.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_ORGAN = register("entity.sordin.organ");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_HURT = register("entity.sordin.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_DEATH = register("entity.sordin.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_STEP = register("entity.sordin.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_AWAKEN = register("entity.sordin.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_SWING = register("entity.sordin.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_FORK = register("entity.sordin.fork");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_SONIC = register("entity.sordin.sonic");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_CHORD = register("entity.sordin.chord");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_NOTES = register("entity.sordin.notes");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_HUSH = register("entity.sordin.hush");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_FORTISSIMO = register("entity.sordin.fortissimo");
    public static final DeferredHolder<SoundEvent, SoundEvent> SORDIN_STAGGER = register("entity.sordin.stagger");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORGAN_DESK_KINDLE = register("block.organ_desk.kindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> TUNING_FORK_RESONATE = register("item.tuning_fork.resonate");
    // Kuno von Rabenfels, der Raubritter (1.8)
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_AWAKEN = register("entity.robber_knight.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_HURT = register("entity.robber_knight.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_DEATH = register("entity.robber_knight.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_STEP = register("entity.robber_knight.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_CHARGE = register("entity.robber_knight.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_LANCE_HIT = register("entity.robber_knight.lance_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_LANCE_BREAK = register("entity.robber_knight.lance_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_STOMP = register("entity.robber_knight.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_HORN = register("entity.robber_knight.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_SWING = register("entity.robber_knight.swing");
    // die Heere der Reiche (2.0, tools/audio/truppen_sounds.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_DRUM = register("entity.troop.drum");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_DRUM_ROLL = register("entity.troop.drum_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_HORN_ADVANCE = register("entity.troop.horn_advance");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_HORN_CHARGE = register("entity.troop.horn_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_HORN_RETREAT = register("entity.troop.horn_retreat");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_HORN_SCOUT = register("entity.troop.horn_scout");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_SWING = register("entity.troop.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_SWING_HEAVY = register("entity.troop.swing_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_CLASH = register("entity.troop.clash");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROOP_SHIELDS = register("entity.troop.shields");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARIOT_ROLL = register("entity.chariot.roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARIOT_CRASH = register("entity.chariot.crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARIOT_SCYTHE = register("entity.chariot.scythe");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARIOT_REINS = register("entity.chariot.reins");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_SMASH = register("entity.robber_knight.smash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_WHIRL = register("entity.robber_knight.whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_BASH = register("entity.robber_knight.bash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBBER_KNIGHT_FALL = register("entity.robber_knight.fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_BANNER_TEAR = register("block.raven_banner.tear");
    public static final DeferredHolder<SoundEvent, SoundEvent> MORNING_STAR_SMASH = register("item.morning_star.smash");
    // Ventor, der Gladiator der Winde (1.9), das Arenasiegel, der Sturmdreizack und das Wurfnetz
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_AWAKEN = register("entity.ventor.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_SHOUT = register("entity.ventor.shout");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_CROWD = register("entity.ventor.crowd");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_AMBIENT = register("entity.ventor.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_HURT = register("entity.ventor.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_DEATH = register("entity.ventor.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_FALL = register("entity.ventor.fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_GATHER = register("entity.ventor.gather");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_GUST = register("entity.ventor.gust");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_SLAM = register("entity.ventor.slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_THRUST = register("entity.ventor.thrust");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_STAB = register("entity.ventor.stab");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_NET = register("entity.ventor.net");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_THROW = register("entity.ventor.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_VORTEX = register("entity.ventor.vortex");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_RISE = register("entity.ventor.rise");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_DIVE = register("entity.ventor.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_IMPACT = register("entity.ventor.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_CYCLONE = register("entity.ventor.cyclone");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_RAGE = register("entity.ventor.rage");
    // Quetzara, die Gefiederte Schlange, und der Schlangenaltar (1.10)
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_AMBIENT = register("entity.quetzara.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_HISS = register("entity.quetzara.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_AWAKEN = register("entity.quetzara.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SCREECH = register("entity.quetzara.screech");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_RATTLE = register("entity.quetzara.rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_STRIKE = register("entity.quetzara.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_BITE = register("entity.quetzara.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SPIT = register("entity.quetzara.spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SPLASH = register("entity.quetzara.splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_FEATHERS = register("entity.quetzara.feathers");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_FEATHER_HIT = register("entity.quetzara.feather_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_WHIP = register("entity.quetzara.whip");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SQUEEZE = register("entity.quetzara.squeeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_MOLT = register("entity.quetzara.molt");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SKIN_BURST = register("entity.quetzara.skin_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_SLITHER = register("entity.quetzara.slither");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_HURT = register("entity.quetzara.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUETZARA_DEATH = register("entity.quetzara.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERPENT_ALTAR_SHATTER = register("block.serpent_altar.shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERPENT_ALTAR_OFFER = register("block.serpent_altar.offer");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENTOR_STORM = register("entity.ventor.storm");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_VORTEX_HOWL = register("entity.wind_vortex.howl");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARENA_SEAL_CAGE = register("block.arena_seal.cage");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARENA_SEAL_READY = register("block.arena_seal.ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_TRIDENT_BURST = register("item.storm_trident.burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLADIATOR_NET_SNARE = register("item.gladiator_net.snare");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_THRONE_KINDLE = register("block.void_throne.kindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_BLADE_DASH = register("item.phase_blade.dash");
    // seit 1.6: die Echoortung der Rüstung der Lauscher
    public static final DeferredHolder<SoundEvent, SoundEvent> LISTENER_ECHO = register("item.listener_armor.echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAE_ELYTRA_FLAP = register("item.fae_elytra.flap");
    // Asteria, die Sternenreiterin (0.65)
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_CRY = register("entity.asteria.cry");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_DESCENT = register("entity.asteria.descent");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_CHARGE = register("entity.asteria.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_IMPACT = register("entity.asteria.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_STARFALL = register("entity.asteria.starfall");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_STAR_IMPACT = register("entity.asteria.star_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_CONSTELLATION = register("entity.asteria.constellation");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_COMET_THROW = register("entity.asteria.comet_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_COMET_IMPACT = register("entity.asteria.comet_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_WINGBEAT = register("entity.asteria.wingbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_SUPERNOVA_CHARGE = register("entity.asteria.supernova_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_SUPERNOVA = register("entity.asteria.supernova");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_AMBIENT = register("entity.asteria.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_HURT = register("entity.asteria.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_DEATH = register("entity.asteria.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_BLACK_HOLE = register("entity.asteria.black_hole");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_COLLAPSE = register("entity.asteria.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> ASTERIA_CRESCENT = register("entity.asteria.crescent");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_WINGS_BOOST = register("item.star_wings.boost");
    // MissMystik, die Feen-Zauberkünstlerin (0.66)
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_AMBIENT = register("entity.miss_mystik.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_LAUGH = register("entity.miss_mystik.laugh");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_HURT = register("entity.miss_mystik.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_DEATH = register("entity.miss_mystik.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_DRUMROLL = register("entity.miss_mystik.drumroll");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_TADA = register("entity.miss_mystik.tada");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_APPLAUSE = register("entity.miss_mystik.applause");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_CARD_THROW = register("entity.miss_mystik.card_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_CARD_HIT = register("entity.miss_mystik.card_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_DOVES = register("entity.miss_mystik.doves");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_VANISH = register("entity.miss_mystik.vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_REAPPEAR = register("entity.miss_mystik.reappear");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_MIRRORS = register("entity.miss_mystik.mirrors");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_HAT_THROW = register("entity.miss_mystik.hat_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_VORTEX = register("entity.miss_mystik.vortex");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_SWORDS = register("entity.miss_mystik.swords");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_STAB = register("entity.miss_mystik.stab");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_SPOTLIGHT = register("entity.miss_mystik.spotlight");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_CARD_TRICK = register("entity.miss_mystik.card_trick");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIK_FIREWORK = register("entity.miss_mystik.firework");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIC_DECK_THROW = register("item.mystic_deck.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MYSTIC_HAT_VANISH = register("item.mystic_top_hat.vanish");
    // Anni der Troll (0.67)
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_AMBIENT = register("entity.anni_troll.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_LAUGH = register("entity.anni_troll.laugh");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_HURT = register("entity.anni_troll.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_DEATH = register("entity.anni_troll.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_STEP = register("entity.anni_troll.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_BOOT = register("entity.anni_troll.boot");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_DISCONNECT = register("entity.anni_troll.disconnect");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_WINDUP = register("entity.anni_troll.windup");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_SMASH = register("entity.anni_troll.smash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_LAG = register("entity.anni_troll.lag");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_TELEPORT = register("entity.anni_troll.teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_MISS = register("entity.anni_troll.miss");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_CLONE = register("entity.anni_troll.clone");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_CLONE_CRASH = register("entity.anni_troll.clone_crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_CLONE_POP = register("entity.anni_troll.clone_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_MISSING = register("entity.anni_troll.missing");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_RAIN = register("entity.anni_troll.rain");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_PIXEL = register("entity.anni_troll.pixel");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_ROLLBACK_MARK = register("entity.anni_troll.rollback_mark");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_ROLLBACK = register("entity.anni_troll.rollback");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_SCAN = register("entity.anni_troll.scan");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_CRASH = register("entity.anni_troll.crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_RESTART = register("entity.anni_troll.restart");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNI_REVIVE = register("entity.anni_troll.revive");
    public static final DeferredHolder<SoundEvent, SoundEvent> ERROR_CORE_HUM = register("block.error_core.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> ERROR_CORE_ON = register("block.error_core.on");
    public static final DeferredHolder<SoundEvent, SoundEvent> ERROR_CORE_OFF = register("block.error_core.off");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANNHAMMER_JOLT = register("item.bannhammer.jolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANNHAMMER_BAN = register("item.bannhammer.ban");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLITCH_WINGS_BLINK = register("item.glitch_wings.blink");

    // ---------------------------------------------------------------- Schrolli der Schöpfer (0.75)
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_AMBIENT = register("entity.schrolli.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_HURT = register("entity.schrolli.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_DEATH = register("entity.schrolli.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_AWAKEN = register("entity.schrolli.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_ASCEND = register("entity.schrolli.ascend");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_VOICE = register("entity.schrolli.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SPEAR = register("entity.schrolli.spear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SPEAR_FLY = register("entity.schrolli.spear_fly");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_PILLAR = register("entity.schrolli.pillar");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_CHARGE = register("entity.schrolli.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_BEAM = register("entity.schrolli.beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SMITE = register("entity.schrolli.smite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_HALO = register("entity.schrolli.halo");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_ORB = register("entity.schrolli.orb");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_BLAST = register("entity.schrolli.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_WINGS = register("entity.schrolli.wings");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_FEATHERS = register("entity.schrolli.feathers");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_BLINK = register("entity.schrolli.blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_CHOIR = register("entity.schrolli.choir");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_JUDGMENT = register("entity.schrolli.judgment");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_TIMESTOP = register("entity.schrolli.timestop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_TIME_RESUME = register("entity.schrolli.time_resume");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_TICK = register("entity.schrolli.tick");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_WORD = register("entity.schrolli.word");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SUPERNOVA = register("entity.schrolli.supernova");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_PLANET = register("entity.schrolli.planet");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_IMPACT = register("entity.schrolli.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_STAR = register("entity.schrolli.star");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_STUN = register("entity.schrolli.stun");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_HEAL = register("entity.schrolli.heal");
    // seit 0.76: der Nahkampf am Boden (die Klinge aus Licht)
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_BLADE = register("entity.schrolli.blade");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SWING = register("entity.schrolli.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SLASH = register("entity.schrolli.slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_DASH = register("entity.schrolli.dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_WHIRL = register("entity.schrolli.whirl");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_GUARD = register("entity.schrolli.guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_PARRY = register("entity.schrolli.parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_LAND = register("entity.schrolli.land");
    /** Die großen Künste (seit 2.0). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_HANDS = register("entity.schrolli.hands");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_CLAP = register("entity.schrolli.clap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_ROLL = register("entity.schrolli.roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_FLOOD = register("entity.schrolli.flood");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_FROST = register("entity.schrolli.frost");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_BOLT = register("entity.schrolli.bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_REWIND = register("entity.schrolli.rewind");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_ECHOES = register("entity.schrolli.echoes");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_ECHO_ROAR = register("entity.schrolli.echo_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_DARK = register("entity.schrolli.dark");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_HUNT = register("entity.schrolli.hunt");
    /** Sein Hof lebt: Kolosse, brechender Boden, die Weltenschlange (seit 2.0). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_COLOSSUS = register("entity.schrolli.colossus");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_COLOSSUS_HIT = register("entity.schrolli.colossus_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_CRUMBLE = register("entity.schrolli.crumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_COLLAPSE = register("entity.schrolli.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_SERPENT = register("entity.schrolli.serpent");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCHROLLI_GAZE = register("entity.schrolli.gaze");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERAPHLING_AMBIENT = register("entity.seraphling.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERAPHLING_HURT = register("entity.seraphling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERAPHLING_DEATH = register("entity.seraphling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERAPHLING_SHOOT = register("entity.seraphling.shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATOR_ALTAR_AWAKEN = register("block.creator_altar.awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATOR_ALTAR_HUM = register("block.creator_altar.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATOR_SCEPTER_CAST = register("item.creator_scepter.cast");

    // ---------------------------------------------------------------- Held
    /** Streicheln (die drei Tätschel-Töne aus PatPat, siehe licenses/patpat/NOTICE.md). */
    public static final DeferredHolder<SoundEvent, SoundEvent> HERO_PAT = register("hero.pat");

    static {
        for (DragonType type : DragonType.values()) {
            DRAGON_BREATH.put(type, register("entity.dragon.breath." + type.id()));
        }
    }

    // ---------------------------------------------------------------- Kriecher (2.0): jede Art hat ihre eigene Stimme
    /** Die Arten in der Reihenfolge von PlantCreeper.Look. */
    public static final List<String> CREEPER_KINDS = List.of("wald", "wueste", "schnee", "hoehle", "dschungel", "sumpf", "kueste", "berg", "tiefe", "glut", "leere");
    /** Knarren, Rasseln, Grollen, Schmatzen … je Art. */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> CREEPER_CALLS = creepers("call");
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> CREEPER_HURTS = creepers("hurt");
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> CREEPER_DEATHS = creepers("death");

    /** Der Urkriecher: ein ganzer Hügel, der knarrt, aufsteht, brüllt und stampft. */
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_AMBIENT = register("entity.urkriecher.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_HURT = register("entity.urkriecher.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_DEATH = register("entity.urkriecher.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_ROAR = register("entity.urkriecher.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_STOMP = register("entity.urkriecher.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> URKRIECHER_WAKE = register("entity.urkriecher.wake");

    private static List<DeferredHolder<SoundEvent, SoundEvent>> creepers(String what) {
        return CREEPER_KINDS.stream().map(kind -> register("entity.creeper." + kind + "." + what)).toList();
    }

    // ---------------------------------------------------------------- Himmelswacht der Bosse (0.82)
    /** Ins Visier genommen: ein aufsteigender Warnton beim Flieger. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_MARK = register("boss.sky_ward.mark");
    /** Das Siegel über dem Boss lädt sich auf. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_CHARGE = register("boss.sky_ward.charge");
    /** Der Bannpfeil löst sich. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_LAUNCH = register("boss.sky_ward.launch");
    /** Treffer: die Schwingen versagen. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_HIT = register("boss.sky_ward.hit");
    /** Der Bannpfeil verpufft (Ziel gelandet, Wand getroffen, zu alt). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_FIZZLE = register("boss.sky_ward.fizzle");
    /** Annäherungston in der Warnanzeige, je näher der Pfeil, desto schneller. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_PING = register("boss.sky_ward.ping");
    /** Der Flugbann endet: die Schwingen tragen wieder. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SKY_WARD_RELEASE = register("boss.sky_ward.release");

    // ---------------------------------------------------------------- Tiere der eigenen Biome (0.85)
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_AMBIENT = register("entity.snow_leopard.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_PURR = register("entity.snow_leopard.purr");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_HISS = register("entity.snow_leopard.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_EAT = register("entity.snow_leopard.eat");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_HURT = register("entity.snow_leopard.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_DEATH = register("entity.snow_leopard.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNOW_LEOPARD_STEP = register("entity.snow_leopard.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_AMBIENT = register("entity.primeval_elk.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_BUGLE = register("entity.primeval_elk.bugle");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_ANGRY = register("entity.primeval_elk.angry");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_IMPACT = register("entity.primeval_elk.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_EAT = register("entity.primeval_elk.eat");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_HURT = register("entity.primeval_elk.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_DEATH = register("entity.primeval_elk.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRIMEVAL_ELK_STEP = register("entity.primeval_elk.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_GULL_CALL = register("entity.storm_gull.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_GULL_HURT = register("entity.storm_gull.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_GULL_DEATH = register("entity.storm_gull.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_GULL_FLAP = register("entity.storm_gull.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_GULL_STEP = register("entity.storm_gull.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_SCREECH = register("entity.griffin.screech");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_GROWL = register("entity.griffin.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_WINGS = register("entity.griffin.wings");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_HURT = register("entity.griffin.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_DEATH = register("entity.griffin.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_STRIKE = register("entity.griffin.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIFFIN_STEP = register("entity.griffin.step");
    // Wesen der eigenen Biome (0.86): Glutsalamander, Moorschnapper, Flamingo
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_SALAMANDER_AMBIENT = register("entity.ember_salamander.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_SALAMANDER_HURT = register("entity.ember_salamander.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_SALAMANDER_DEATH = register("entity.ember_salamander.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_SALAMANDER_STEP = register("entity.ember_salamander.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_SALAMANDER_IGNITE = register("entity.ember_salamander.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_AMBIENT = register("entity.mire_snapper.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_HISS = register("entity.mire_snapper.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_SNAP = register("entity.mire_snapper.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_HURT = register("entity.mire_snapper.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_DEATH = register("entity.mire_snapper.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRE_SNAPPER_STEP = register("entity.mire_snapper.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_CALL = register("entity.flamingo.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_HURT = register("entity.flamingo.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_DEATH = register("entity.flamingo.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_FLAP = register("entity.flamingo.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_STEP = register("entity.flamingo.step");
    // Begleiter (2.5.4): Rabe und Eule
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_CAW = register("entity.raven.caw");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_HURT = register("entity.raven.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_DEATH = register("entity.raven.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_FLAP = register("entity.raven.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWL_HOOT = register("entity.owl.hoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWL_HURT = register("entity.owl.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWL_DEATH = register("entity.owl.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> OWL_FLAP = register("entity.owl.flap");
    // der Basilisk (3.4.0): Zischen, das Aufrichten zum Blick, der Blick selbst, Biss, Schmerz, Tod, Schritte; Stein, der sich um
    // ein Opfer schließt und wieder zerspringt; das Basiliskenauge
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_AMBIENT = register("entity.basilisk.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_REAR = register("entity.basilisk.rear");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_GAZE = register("entity.basilisk.gaze");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_BITE = register("entity.basilisk.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_HURT = register("entity.basilisk.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_DEATH = register("entity.basilisk.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_STEP = register("entity.basilisk.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_PETRIFY = register("entity.basilisk.petrify");
    public static final DeferredHolder<SoundEvent, SoundEvent> STONE_CRUMBLE = register("entity.basilisk.crumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASILISK_EYE_GLARE = register("item.basilisk_eye.glare");
    // die Mimik (3.4.1): Gurgeln, Zuschnappen, Erwachen (Brüllen aus der Truhe), Schmerz, Tod, trippelnde Schritte, Gold kauen und das
    // leise Knarren, mit dem sie sich verrät
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_AMBIENT = register("entity.mimic.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_CHOMP = register("entity.mimic.chomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_ROAR = register("entity.mimic.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_HURT = register("entity.mimic.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_DEATH = register("entity.mimic.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_STEP = register("entity.mimic.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_MUNCH = register("entity.mimic.munch");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIMIC_CREAK = register("entity.mimic.creak");
    // der Kobold (3.4.2): Tuscheln, Diebeskichern, Zugreifen, Quieken, Tod, tappende Schritte (manchmal mit dem Glöckchen) und die
    // kleine Hacke auf Stein
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_AMBIENT = register("entity.kobold.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_GIGGLE = register("entity.kobold.giggle");
    /** Sein dreckiges Lachen, wenn er einen bestohlen hat und wenn er sich eingräbt (seit 1.0 Beta 9). */
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_CACKLE = register("entity.kobold.cackle");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_SNATCH = register("entity.kobold.snatch");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_HURT = register("entity.kobold.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_DEATH = register("entity.kobold.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_STEP = register("entity.kobold.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_DIG = register("entity.kobold.dig");
    // der Yeti (3.4.3): Schnaufen, Brüllen mit Brustklopfen, Schmerz, Tod, schwere Schritte, der Wurf und der zerschellende Eisbrocken
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_AMBIENT = register("entity.yeti.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_ROAR = register("entity.yeti.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_HURT = register("entity.yeti.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_DEATH = register("entity.yeti.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_STEP = register("entity.yeti.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> YETI_THROW = register("entity.yeti.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_CHUNK_SHATTER = register("entity.ice_chunk.shatter");
    // das Mammut (3.4.4): tiefes Grollen, Trompeten, Schmerz, Tod, schwere Schritte, das Niedertrampeln und Kauen
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_AMBIENT = register("entity.mammoth.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_TRUMPET = register("entity.mammoth.trumpet");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_HURT = register("entity.mammoth.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_DEATH = register("entity.mammoth.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_STEP = register("entity.mammoth.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_STOMP = register("entity.mammoth.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAMMOTH_EAT = register("entity.mammoth.eat");
    // die Riesenschildkröte (3.4.5): ein tiefes Schnaufen, Schmerz, Tod, Schwimmen, der Flossenschlag, Fressen, Kriechen an Land und
    // der dumpfe Schlag, wenn sie sich in den Panzer zieht
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_AMBIENT = register("entity.giant_turtle.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_HURT = register("entity.giant_turtle.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_DEATH = register("entity.giant_turtle.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_SWIM = register("entity.giant_turtle.swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_DASH = register("entity.giant_turtle.dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_DASH_READY = register("entity.giant_turtle.dash_ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_EAT = register("entity.giant_turtle.eat");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_STEP = register("entity.giant_turtle.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_TURTLE_HIDE = register("entity.giant_turtle.hide");
    // die Zentauren (3.4.6): ein leises Summen, Schmerz, Tod, das Kriegshorn des Trupps und ein Lachen, wenn man ihnen etwas schenkt
    // (Hufschlag, Wiehern und Bogen wie bei Minecraft)
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTAUR_AMBIENT = register("entity.centaur.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTAUR_HURT = register("entity.centaur.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTAUR_DEATH = register("entity.centaur.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTAUR_HORN = register("entity.centaur.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTAUR_GIFT = register("entity.centaur.gift");
    // das Trüffelschwein (3.4.7): Schnüffeln, Wühlen in der Erde und das freudige Grunzen beim Fund (sonst klingt es wie ein Schwein)
    public static final DeferredHolder<SoundEvent, SoundEvent> TRUFFLE_PIG_SNIFF = register("entity.truffle_pig.sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRUFFLE_PIG_DIG = register("entity.truffle_pig.dig");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRUFFLE_PIG_FIND = register("entity.truffle_pig.find");
    // der Bluthund (3.4.8): das tiefe Geläut am Ende der Fährte und das Schnüffeln
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOODHOUND_BAY = register("entity.bloodhound.bay");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOODHOUND_SNIFF = register("entity.bloodhound.sniff");
    // die Brieftaube (3.4.9): das Gurren, das Flügelklatschen beim Auffliegen, Schmerz und Tod
    public static final DeferredHolder<SoundEvent, SoundEvent> PIGEON_COO = register("entity.carrier_pigeon.coo");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIGEON_FLAP = register("entity.carrier_pigeon.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIGEON_HURT = register("entity.carrier_pigeon.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIGEON_DEATH = register("entity.carrier_pigeon.death");
    // der Zyklop (3.5.1): Brummen und Schnüffeln, Schnarchen im Schlaf, das Gebrüll beim Erwachen, Schmerz, der Schrei, wenn er
    // geblendet ist, Tod, schwere Schritte und das gepresste Ächzen beim Wurf
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_AMBIENT = register("entity.cyclops.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_SNORE = register("entity.cyclops.snore");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_ROAR = register("entity.cyclops.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_HURT = register("entity.cyclops.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_BLIND = register("entity.cyclops.blind");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_DEATH = register("entity.cyclops.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_STEP = register("entity.cyclops.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLOPS_THROW = register("entity.cyclops.throw");
    // die Wilde Jagd (3.5.2): das Horn, Hufschlag in den Wolken, das Klagen der Reiter, Schmerz, Tod, das Brausen des Sturmritts;
    // das Geläut der Geisterhunde, ihr Aufjaulen und Winseln
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_HORN = register("entity.wild_hunt.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_GALLOP = register("entity.wild_hunt.gallop");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_WAIL = register("entity.wild_hunt.wail");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_HURT = register("entity.wild_hunt.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_DEATH = register("entity.wild_hunt.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WILD_HUNT_CHARGE = register("entity.wild_hunt.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GHOST_HOUND_BAY = register("entity.ghost_hound.bay");
    public static final DeferredHolder<SoundEvent, SoundEvent> GHOST_HOUND_HURT = register("entity.ghost_hound.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GHOST_HOUND_DEATH = register("entity.ghost_hound.death");

    // ---------------------------------------------------------------- Eigene Stimmen (4.0.2): die Wesen der Dungeons und Kerker
    // je Wesen Ruhe, Schmerz, Tod und Schritt (tools/audio/dungeon_voices.py) – bis 4.0.1 Klänge von Minecraft
    public static final Voice SPIDERLING = voice("spiderling");
    public static final Voice WEB_WEAVER = voice("web_weaver");
    public static final Voice SPIDER_KNIGHT = voice("spider_knight");
    public static final Voice BROOD_MOTHER = voice("brood_mother");
    public static final Voice SPIDER_QUEEN = voice("spider_queen");
    public static final Voice CRYPT_KING = voice("crypt_king");
    public static final Voice CHAIN_LORD = voice("chain_lord");
    public static final Voice GRAVE_WARDEN = voice("grave_warden");
    public static final Voice BONE_CALLER = voice("bone_caller");
    public static final Voice CRYPT_CRAWLER = voice("crypt_crawler");
    public static final Voice THORN_WIGHT = voice("thorn_wight");
    public static final Voice MYCELIUM_MOTHER = voice("mycelium_mother");
    public static final Voice FUNGAL_COLOSSUS = voice("fungal_colossus");
    public static final Voice SHROOM_WALKER = voice("shroom_walker");
    public static final Voice SPORE_PUFFER = voice("spore_puffer");
    public static final Voice GEAR_ROLLER = voice("gear_roller");
    public static final Voice CLOCKWORK_SOLDIER = voice("clockwork_soldier");
    public static final Voice BRASS_SENTINEL = voice("brass_sentinel");
    public static final Voice SLAG_GOLEM = voice("slag_golem");
    public static final Voice RUNE_WARDEN = voice("rune_warden");
    public static final Voice HAMMER_THRALL = voice("hammer_thrall");
    public static final Voice GORRAK = voice("gorrak");
    public static final Voice DUNGEON_MASTER = voice("dungeon_master", false);   // ein Mensch: seine Schritte klingen nach dem Boden
    public static final DeferredHolder<SoundEvent, SoundEvent> DUNGEON_MASTER_LAUGH = register("entity.dungeon_master.laugh");

    // ---------------------------------------------------------------- Eigene Stimmen (4.0.3): Wildnis, Wüste und Meer
    // (tools/audio/wild_voices.py) – was fliegt oder schwebt, ohne eigenen Schritt
    public static final Voice MINOTAUR = voice("minotaur");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINOTAUR_ROAR = register("entity.minotaur.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINOTAUR_SNORE = register("entity.minotaur.snore");
    public static final Voice SAND_PHARAOH = voice("sand_pharaoh");
    public static final Voice SAND_WRAITH = voice("sand_wraith");
    public static final Voice SCARAB = voice("scarab");
    public static final Voice JACKAL_WARDEN = voice("jackal_warden");
    public static final DeferredHolder<SoundEvent, SoundEvent> JACKAL_WARDEN_HOWL = register("entity.jackal_warden.howl");
    public static final Voice ICE_SPIDER = voice("ice_spider");
    public static final Voice FROST_SPIRIT = voice("frost_spirit", false);
    public static final Voice FROST_TORTOISE = voice("frost_tortoise");
    public static final Voice CORAL_GOLEM = voice("coral_golem");
    public static final Voice SHELL_WARRIOR = voice("shell_warrior");
    public static final Voice DEEP_EEL = voice("deep_eel");
    public static final Voice SILT_KRAKEN = voice("silt_kraken");
    public static final Voice MOON_MOTH = voice("moon_moth", false);
    public static final Voice NIGHT_WING = voice("night_wing", false);
    public static final Voice SOOT_WING = voice("soot_wing", false);
    public static final Voice SPARK_IMP = voice("spark_imp", false);
    public static final Voice VINELING = voice("vineling");
    public static final Voice CRYSTAL_CRAWLER = voice("crystal_crawler");
    public static final Voice CHORUS_WARDEN = voice("chorus_warden");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHORUS_WARDEN_SCREAM = register("entity.chorus_warden.scream");
    /** Seine Ruhe (Zirpen und Klicken) kam schon mit der Sternenweberin. */
    public static final Voice STAR_SPIDERLING = new Voice("star_spiderling", STAR_WEAVER_SPIDERLING, register("entity.star_spiderling.hurt"),
            register("entity.star_spiderling.death"), register("entity.star_spiderling.step"));

    // ---------------------------------------------------------------- Eigene Stimmen (4.0.4): Menschen und Wesen der Nacht
    // (tools/audio/folk_voices.py) – Menschen ohne eigenen Schritt (sie klingen nach dem Boden); Soldaten und Banditen seit 4.0.4
    // mit eigenen Stimmen in entity.soldier.hurt/death und entity.bandit.* (bis dahin Verweise auf Minecraft)
    public static final Voice HUMAN_MALE = voice("human_male", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> HUMAN_MALE_YES = register("entity.human_male.yes");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUMAN_MALE_NO = register("entity.human_male.no");
    public static final Voice HUMAN_FEMALE = voice("human_female", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> HUMAN_FEMALE_YES = register("entity.human_female.yes");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUMAN_FEMALE_NO = register("entity.human_female.no");
    public static final Voice VAMPIRE = voice("vampire", false);
    public static final Voice NECROMANCER = voice("necromancer", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> NECROMANCER_LAUGH = register("entity.necromancer.laugh");
    public static final Voice SHADOW_ARCHIVIST = voice("shadow_archivist", false);
    public static final Voice SHADE_STALKER = voice("shade_stalker", false);
    public static final Voice WAILING_SPIRIT = voice("wailing_spirit", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> WAILING_SPIRIT_WAIL = register("entity.wailing_spirit.wail");
    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_GHOST_SIGH = register("entity.village_ghost.ambient");
    public static final Voice GHOST_CAPTAIN = voice("ghost_captain");
    public static final Voice UMBRER = voice("umbrer", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> UMBRER_YES = register("entity.umbrer.yes");
    public static final DeferredHolder<SoundEvent, SoundEvent> UMBRER_NO = register("entity.umbrer.no");
    public static final Voice GOBLIN = voice("goblin", false);
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_YES = register("entity.goblin.yes");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_NO = register("entity.goblin.no");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_IMAGE_HURT = register("entity.mirror_image.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_IMAGE_DEATH = register("entity.mirror_image.death");

    // ---------------------------------------------------------------- Zauberstimmen (4.0.9)
    // Zauberrufe und Beschwörungen mit der eigenen Stimme (tools/audio/spell_voices.py) – bis 4.0.8 die des Illager-Magiers
    public static final DeferredHolder<SoundEvent, SoundEvent> NECROMANCER_CAST = register("entity.necromancer.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> NECROMANCER_CHANT = register("entity.necromancer.chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> DUNGEON_MASTER_CAST = register("entity.dungeon_master.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> DUNGEON_MASTER_CHANT = register("entity.dungeon_master.chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_CALLER_CAST = register("entity.bone_caller.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_CALLER_CHANT = register("entity.bone_caller.chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYPT_KING_CHANT = register("entity.crypt_king.chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAND_PHARAOH_CAST = register("entity.sand_pharaoh.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAND_PHARAOH_CHANT = register("entity.sand_pharaoh.chant");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADOW_ARCHIVIST_CAST = register("entity.shadow_archivist.cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADOW_ARCHIVIST_CHANT = register("entity.shadow_archivist.chant");

    // ---------------------------------------------------------------- Drachen nach Element (4.0.5)
    /**
     * Die Stimme eines Drachen nach seinem Element: Ruhe, Schmerz, Tod und das Gebrüll („entity.&lt;element&gt;_dragon.*“) – für
     * die Elementardrachen wie für die eigenen Drachen des Spielers; Nyxar hat die Stimme des Schattens.
     */
    public record DragonVoice(Voice voice, DeferredHolder<SoundEvent, SoundEvent> roarEvent) {
        public SoundEvent ambient() {
            return this.voice.ambient().get();
        }

        public SoundEvent hurt() {
            return this.voice.hurt().get();
        }

        public SoundEvent death() {
            return this.voice.death().get();
        }

        public SoundEvent roar() {
            return this.roarEvent.get();
        }
    }

    public static final Map<DragonType, DragonVoice> DRAGON_VOICES = new EnumMap<>(DragonType.class);
    public static final DragonVoice SHADOW_DRAGON = dragonVoice("shadow");

    static {
        for (DragonType type : DragonType.values()) {
            DRAGON_VOICES.put(type, dragonVoice(type.id()));
        }
    }

    /** Die Stimme eines Drachen dieses Elements (ohne Element: die des Schattens, Nyxar). */
    public static DragonVoice dragon(@org.jspecify.annotations.Nullable DragonType type) {
        return type == null ? SHADOW_DRAGON : DRAGON_VOICES.get(type);
    }

    private static DragonVoice dragonVoice(String element) {
        return new DragonVoice(voice(element + "_dragon", false), register("entity." + element + "_dragon.roar"));
    }

    // ---------------------------------------------------------------- Erzmagier (4.0.6)
    /**
     * Die Stimme eines Erzmagiers: Ruhe (eine geraunte Beschwörung, ein „hm“, ein Atemzug, Geflüster), Schmerz, Tod, der Zauberruf
     * („haa!“) und die Beschwörung (ein Raunen, das steigt und in einem Ruf endet) – „entity.&lt;element&gt;_mage.*“. Ignatius,
     * Fulgor und Gorvan sprechen mit Männer-, Isolde, Sylvana und Marena mit Frauenstimmen.
     */
    public record MageVoice(Voice voice, DeferredHolder<SoundEvent, SoundEvent> castEvent, DeferredHolder<SoundEvent, SoundEvent> chantEvent) {
        public SoundEvent ambient() {
            return this.voice.ambient().get();
        }

        public SoundEvent hurt() {
            return this.voice.hurt().get();
        }

        public SoundEvent death() {
            return this.voice.death().get();
        }

        /** Der kurze, kraftvolle Ruf, mit dem er einen Zauber wirft. */
        public SoundEvent cast() {
            return this.castEvent.get();
        }

        /** Die Beschwörung: beim Erwachen, bei der großen Kunst, wenn er etwas herbeiruft. */
        public SoundEvent chant() {
            return this.chantEvent.get();
        }
    }

    public static final Map<DragonType, MageVoice> MAGE_VOICES = new EnumMap<>(DragonType.class);

    static {
        for (DragonType type : DragonType.values()) {
            String p = "entity." + type.id() + "_mage.";
            MAGE_VOICES.put(type, new MageVoice(voice(type.id() + "_mage", false), register(p + "cast"), register(p + "chant")));
        }
    }

    /** Die Stimme des Erzmagiers dieses Elements. */
    public static MageVoice mage(DragonType type) {
        return MAGE_VOICES.get(type);
    }

    /** Die Stimme eines Menschen: eine Frauen- oder eine Männerstimme (seit 4.0.4). */
    public static Voice human(boolean feminine) {
        return feminine ? HUMAN_FEMALE : HUMAN_MALE;
    }

    /** Ein zustimmendes „aha“ oder „mh-hm!“ (seit 4.0.4). */
    public static SoundEvent humanYes(boolean feminine) {
        return (feminine ? HUMAN_FEMALE_YES : HUMAN_MALE_YES).get();
    }

    /** Ein ablehnendes „hm-hm“ oder „nä“ (seit 4.0.4). */
    public static SoundEvent humanNo(boolean feminine) {
        return (feminine ? HUMAN_FEMALE_NO : HUMAN_MALE_NO).get();
    }

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, id -> SoundEvent.createVariableRangeEvent(id));
    }

    /**
     * Die Laute eines Wesens: „entity.&lt;name&gt;.ambient“, „.hurt“, „.death“ und – außer bei Menschen, deren Schritte nach dem
     * Boden klingen – „.step“ (seit 4.0.2).
     */
    public record Voice(String name, DeferredHolder<SoundEvent, SoundEvent> ambient, DeferredHolder<SoundEvent, SoundEvent> hurt,
                        DeferredHolder<SoundEvent, SoundEvent> death, DeferredHolder<SoundEvent, SoundEvent> step) {
    }

    private static Voice voice(String name) {
        return voice(name, true);
    }

    private static Voice voice(String name, boolean steps) {
        String p = "entity." + name + ".";
        return new Voice(name, register(p + "ambient"), register(p + "hurt"), register(p + "death"), steps ? register(p + "step") : null);
    }
}
