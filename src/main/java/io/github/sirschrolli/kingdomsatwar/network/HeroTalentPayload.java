package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server: Der Spieler steckt einen Punkt in den Knoten {@code skill} des Talentbaums (Nummer in {@link HeroSkill}, seit
 * 3.6.2 – zuvor ein freies Talent) – oder verteilt mit {@code skill = -3} den ganzen Baum neu (seit 3.8.0 gibt es nur noch einen
 * Topf; die alten Nummern −1 und −2 verteilen ebenfalls alles neu) – oder schaltet mit {@code skill = -4} seine Aura an oder aus (seit
 * 3.9.0). Der Server prüft alles noch einmal, auch, ob der Knoten offen ist.
 */
public record HeroTalentPayload(int skill) implements CustomPacketPayload {
    /** Den ganzen Talentbaum neu verteilen. */
    public static final int RESET_ALL = -3;
    /** Die Aura der Kronen an- oder ausschalten (seit 3.9.0). */
    public static final int AURA = -4;
    public static final CustomPacketPayload.Type<HeroTalentPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("hero_talent"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeroTalentPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HeroTalentPayload::skill, HeroTalentPayload::new);

    @Override
    public CustomPacketPayload.Type<HeroTalentPayload> type() {
        return TYPE;
    }

    static void handle(HeroTalentPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        HeroSkill[] skills = HeroSkill.values();
        if (payload.skill() == AURA) {
            io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns.toggleAura(player);
        } else if (payload.skill() < 0 && payload.skill() >= RESET_ALL) {
            HeroLevel.reset(player);
        } else if (payload.skill() >= 0 && payload.skill() < skills.length) {
            HeroLevel.spend(player, skills[payload.skill()]);
        }
    }
}
