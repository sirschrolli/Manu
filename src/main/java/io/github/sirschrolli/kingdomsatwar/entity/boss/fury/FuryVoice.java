package io.github.sirschrolli.kingdomsatwar.entity.boss.fury;

import io.github.sirschrolli.kingdomsatwar.entity.abyss.HourWardenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.abyss.WorldEaterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.arena.VentorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.mage.MageBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.castle.RobberKnightEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.deep.SordinEntity;
import io.github.sirschrolli.kingdomsatwar.entity.end.AsteriaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.end.PhasmorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.fae.MissMystikEntity;
import io.github.sirschrolli.kingdomsatwar.entity.fae.MothQueenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.fae.StoneKeeperEntity;
import io.github.sirschrolli.kingdomsatwar.entity.glitch.AnniTrollEntity;
import io.github.sirschrolli.kingdomsatwar.entity.nether.GlutschmiedEntity;
import io.github.sirschrolli.kingdomsatwar.entity.nether.IgnaraEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.KrakenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.ReefColossusEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaWitchEntity;
import io.github.sirschrolli.kingdomsatwar.entity.serpent.QuetzaraEntity;
import io.github.sirschrolli.kingdomsatwar.entity.shadow.SoulShepherdEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.ShatteredKingEntity;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/**
 * Womit ein Boss in Zorn gerät (seit 4.0.6): mit seiner eigenen Stimme – die Drachen brüllen, die Erzmagier rufen, die übrigen
 * Bosse mit ihrem Gebrüll, Schrei oder Lachen. Bis 4.0.5 brüllten alle wie ein Verwüster mit einem Enderdrachen darüber.
 */
public record FuryVoice(Supplier<SoundEvent> sound, float pitch) {
    static FuryVoice of(Supplier<SoundEvent> sound, float pitch) {
        return new FuryVoice(sound, pitch);
    }

    /** Die Stimme seines Zorns (nie null: wer keine eigene hat, brüllt wie Nyxar). */
    public static FuryVoice of(LivingEntity boss) {
        return switch (boss) {
            case DragonBossEntity dragon -> of(() -> dragon.voice().roar(), 0.9f);
            case MageBossEntity mage -> of(() -> mage.voice().cast(), 0.85f);
            case PhasmorEntity _ -> of(ModSounds.PHASMOR_AWAKEN, 0.9f);
            case QuetzaraEntity _ -> of(ModSounds.QUETZARA_SCREECH, 0.9f);
            case StoneKeeperEntity _ -> of(ModSounds.STONE_KEEPER_ROAR, 0.9f);
            case SordinEntity _ -> of(ModSounds.SORDIN_FORTISSIMO, 1.0f);
            case GlutschmiedEntity _ -> of(ModSounds.GLUTSCHMIED_ROAR, 0.9f);
            case IgnaraEntity _ -> of(ModSounds.IGNARA_CALL, 0.95f);
            case MothQueenEntity _ -> of(ModSounds.MOTH_QUEEN_SCREECH, 0.9f);
            case ShatteredKingEntity _ -> of(ModSounds.SHATTERED_KING_ROAR, 0.9f);
            case ReefColossusEntity _ -> of(ModSounds.REEF_COLOSSUS_ROAR, 0.9f);
            case AnniTrollEntity _ -> of(ModSounds.ANNI_LAUGH, 0.9f);
            case AsteriaEntity _ -> of(ModSounds.ASTERIA_CRY, 0.95f);
            case MissMystikEntity _ -> of(ModSounds.MYSTIK_LAUGH, 0.9f);
            case SoulShepherdEntity _ -> of(ModSounds.SOUL_SHEPHERD_FURY, 1.0f);
            case StarWeaverEntity _ -> of(ModSounds.STAR_WEAVER_FURY, 1.0f);
            case WorldEaterEntity _ -> of(ModSounds.WORLD_EATER_ROAR, 0.9f);
            case HourWardenEntity _ -> of(ModSounds.HOUR_WARDEN_FURY, 1.0f);
            case KrakenEntity _ -> of(ModSounds.KRAKEN_ROAR, 0.9f);
            case SeaWitchEntity _ -> of(ModSounds.SEA_WITCH_FURY, 1.0f);
            case RobberKnightEntity _ -> of(ModSounds.ROBBER_KNIGHT_HORN, 1.0f);
            case VentorEntity _ -> of(ModSounds.VENTOR_RAGE, 1.0f);
            case RealmWarriorEntity _ -> of(ModSounds.SOLDIER_WARCRY, 0.95f);
            case SchrolliEntity _ -> of(ModSounds.SCHROLLI_WORD, 1.0f);
            default -> of(() -> ModSounds.SHADOW_DRAGON.roar(), 1.0f);
        };
    }
}
