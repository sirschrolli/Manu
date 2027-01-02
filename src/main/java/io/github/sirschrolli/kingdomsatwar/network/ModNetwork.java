package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Netzwerk-Nachrichten zwischen Spiel (Client) und Server. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ModNetwork {
    /** Erhöhen, wenn sich Nachrichten ändern – Client und Server müssen zusammenpassen. */
    private static final String PROTOCOL = "57";   // 2.0, Vorschau 37: Iridia

    /** Eine angemeldete Nachricht: ihre Art, ihr Codec und die Richtung ({@code toServer}: vom Spiel zum Server). */
    public record Registered(CustomPacketPayload.Type<?> type, StreamCodec<? super RegistryFriendlyByteBuf, ?> codec, boolean toServer) {}

    private static final List<Registered> REGISTERED = new ArrayList<>();

    private ModNetwork() {}

    /**
     * Alle Nachrichten der Mod – für den Test, dass jede über das Netz heil ankommt (im Einzelspieler werden Nachrichten
     * nicht verpackt; ein Fehler im Codec zeigte sich sonst erst auf einem Server, im LAN oder in einer Essential-Welt).
     */
    public static List<Registered> registered() {
        return List.copyOf(REGISTERED);
    }

    /**
     * Schickt eine Nachricht an einen Spieler – nur, wenn sein Spiel sie versteht (Spieler der automatischen Tests haben
     * zum Beispiel keine Verbindung zur Mod).
     */
    public static void send(net.minecraft.server.level.ServerPlayer player, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload)) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        REGISTERED.clear();
        toServer(registrar, DragonBreathPayload.TYPE, DragonBreathPayload.STREAM_CODEC, DragonBreathPayload::handle);
        toServer(registrar, RequestChroniclePayload.TYPE, RequestChroniclePayload.STREAM_CODEC, RequestChroniclePayload::handle);
        toServer(registrar, RequestFishBookPayload.TYPE, RequestFishBookPayload.STREAM_CODEC, RequestFishBookPayload::handle);
        toServer(registrar, AccessoryPayload.TYPE, AccessoryPayload.STREAM_CODEC, AccessoryPayload::handle);
        toServer(registrar, QuestActionPayload.TYPE, QuestActionPayload.STREAM_CODEC, QuestActionPayload::handle);
        toServer(registrar, FishingResultPayload.TYPE, FishingResultPayload.STREAM_CODEC, FishingResultPayload::handle);
        toServer(registrar, FishBagTakePayload.TYPE, FishBagTakePayload.STREAM_CODEC, FishBagTakePayload::handle);
        toServer(registrar, HealPayload.TYPE, HealPayload.STREAM_CODEC, HealPayload::handle);
        toServer(registrar, FaeFlapPayload.TYPE, FaeFlapPayload.STREAM_CODEC, FaeFlapPayload::handle);
        toServer(registrar, IridiaWingPayload.TYPE, IridiaWingPayload.STREAM_CODEC, IridiaWingPayload::handle);
        toServer(registrar, StarBoostPayload.TYPE, StarBoostPayload.STREAM_CODEC, StarBoostPayload::handle);
        toServer(registrar, CreatorBoostPayload.TYPE, CreatorBoostPayload.STREAM_CODEC, CreatorBoostPayload::handle);
        toServer(registrar, CreatorLeapPayload.TYPE, CreatorLeapPayload.STREAM_CODEC, CreatorLeapPayload::handle);
        toServer(registrar, GlitchBlinkPayload.TYPE, GlitchBlinkPayload.STREAM_CODEC, GlitchBlinkPayload::handle);
        toServer(registrar, ProvisionPayload.TYPE, ProvisionPayload.STREAM_CODEC, ProvisionPayload::handle);
        toServer(registrar, CampaignPayload.TYPE, CampaignPayload.STREAM_CODEC, CampaignPayload::handle);
        toServer(registrar, TrainPayload.TYPE, TrainPayload.STREAM_CODEC, TrainPayload::handle);
        toServer(registrar, HeroTalentPayload.TYPE, HeroTalentPayload.STREAM_CODEC, HeroTalentPayload::handle);
        toServer(registrar, HeroAbilityPayload.TYPE, HeroAbilityPayload.STREAM_CODEC, HeroAbilityPayload::handle);
        toServer(registrar, HeroPatPayload.TYPE, HeroPatPayload.STREAM_CODEC, HeroPatPayload::handle);
        toServer(registrar, HirePayload.TYPE, HirePayload.STREAM_CODEC, HirePayload::handle);
        toServer(registrar, TradePayload.TYPE, TradePayload.STREAM_CODEC, TradePayload::handle);
        toServer(registrar, TownActionPayload.TYPE, TownActionPayload.STREAM_CODEC, TownActionPayload::handle);
        toServer(registrar, SelectSpellPayload.TYPE, SelectSpellPayload.STREAM_CODEC, SelectSpellPayload::handle);
        toServer(registrar, SavePlanPayload.TYPE, SavePlanPayload.STREAM_CODEC, SavePlanPayload::handle);
        toServer(registrar, WaystoneCompassPayload.TYPE, WaystoneCompassPayload.STREAM_CODEC, WaystoneCompassPayload::handle);
        toServer(registrar, BatFormPayload.TYPE, BatFormPayload.STREAM_CODEC, BatFormPayload::handle);
        toServer(registrar, BloodSkillPayload.TYPE, BloodSkillPayload.STREAM_CODEC, BloodSkillPayload::handle);
        toServer(registrar, ForgeStrikePayload.TYPE, ForgeStrikePayload.STREAM_CODEC, ForgeStrikePayload::handle);
        toServer(registrar, TakeWantedPayload.TYPE, TakeWantedPayload.STREAM_CODEC, TakeWantedPayload::handle);
        toServer(registrar, JailActionPayload.TYPE, JailActionPayload.STREAM_CODEC, JailActionPayload::handle);
        toServer(registrar, BarrelPinPayload.TYPE, BarrelPinPayload.STREAM_CODEC, BarrelPinPayload::handle);   // seit 1.1: das Fassschloss
        toClient(registrar, OpenBarrelPinPayload.TYPE, OpenBarrelPinPayload.STREAM_CODEC);
        toClient(registrar, BarrelPinResultPayload.TYPE, BarrelPinResultPayload.STREAM_CODEC);
        toServer(registrar, EnvoyActionPayload.TYPE, EnvoyActionPayload.STREAM_CODEC, EnvoyActionPayload::handle);
        toServer(registrar, VerdictPayload.TYPE, VerdictPayload.STREAM_CODEC, VerdictPayload::handle);   // seit 2.0: das Urteil über einen besiegten Herrscher
        toServer(registrar, DungeonMasterChoicePayload.TYPE, DungeonMasterChoicePayload.STREAM_CODEC, DungeonMasterChoicePayload::handle);
        toServer(registrar, DungeonWatchChoicePayload.TYPE, DungeonWatchChoicePayload.STREAM_CODEC, DungeonWatchChoicePayload::handle);
        toServer(registrar, TourneyActionPayload.TYPE, TourneyActionPayload.STREAM_CODEC, TourneyActionPayload::handle);
        toServer(registrar, SendPigeonPayload.TYPE, SendPigeonPayload.STREAM_CODEC, SendPigeonPayload::handle);
        toServer(registrar, DrawTarotPayload.TYPE, DrawTarotPayload.STREAM_CODEC, DrawTarotPayload::handle);   // seit 3.6.1
        toClient(registrar, OpenSavePlanPayload.TYPE, OpenSavePlanPayload.STREAM_CODEC);
        toClient(registrar, ForgeStartPayload.TYPE, ForgeStartPayload.STREAM_CODEC);
        toClient(registrar, PlanListPayload.TYPE, PlanListPayload.STREAM_CODEC);
        toClient(registrar, ImportListPayload.TYPE, ImportListPayload.STREAM_CODEC);
        toClient(registrar, OpenTradePayload.TYPE, OpenTradePayload.STREAM_CODEC);
        toClient(registrar, QuestBoardPayload.TYPE, QuestBoardPayload.STREAM_CODEC);
        toClient(registrar, OpenTownPayload.TYPE, OpenTownPayload.STREAM_CODEC);
        toClient(registrar, StartIntroPayload.TYPE, StartIntroPayload.STREAM_CODEC);
        toClient(registrar, OpenRecruitScreenPayload.TYPE, OpenRecruitScreenPayload.STREAM_CODEC);
        toClient(registrar, OpenMercenaryBoardPayload.TYPE, OpenMercenaryBoardPayload.STREAM_CODEC);
        toClient(registrar, RecruitResultPayload.TYPE, RecruitResultPayload.STREAM_CODEC);
        toClient(registrar, ScreenShakePayload.TYPE, ScreenShakePayload.STREAM_CODEC);
        toClient(registrar, IridiaHexPayload.TYPE, IridiaHexPayload.STREAM_CODEC);
        toClient(registrar, IridiaCallPayload.TYPE, IridiaCallPayload.STREAM_CODEC);
        toClient(registrar, DungeonClockPayload.TYPE, DungeonClockPayload.STREAM_CODEC);
        toClient(registrar, OpenChroniclePayload.TYPE, OpenChroniclePayload.STREAM_CODEC);
        toClient(registrar, OpenFishBookPayload.TYPE, OpenFishBookPayload.STREAM_CODEC);
        toClient(registrar, OpenFishBagPayload.TYPE, OpenFishBagPayload.STREAM_CODEC);
        toClient(registrar, OpenWaystoneCompassPayload.TYPE, OpenWaystoneCompassPayload.STREAM_CODEC);
        toClient(registrar, FishingStartPayload.TYPE, FishingStartPayload.STREAM_CODEC);
        toClient(registrar, FishingCatchPayload.TYPE, FishingCatchPayload.STREAM_CODEC);
        toClient(registrar, FishingEndPayload.TYPE, FishingEndPayload.STREAM_CODEC);
        toClient(registrar, HookVoidPayload.TYPE, HookVoidPayload.STREAM_CODEC);
        toClient(registrar, ChapterCardPayload.TYPE, ChapterCardPayload.STREAM_CODEC);
        toClient(registrar, HeroLevelUpPayload.TYPE, HeroLevelUpPayload.STREAM_CODEC);
        toClient(registrar, HeroImmortalPayload.TYPE, HeroImmortalPayload.STREAM_CODEC);
        toClient(registrar, HeroPatEffectPayload.TYPE, HeroPatEffectPayload.STREAM_CODEC);
        toClient(registrar, ItemActivationPayload.TYPE, ItemActivationPayload.STREAM_CODEC);
        toClient(registrar, MapTablePayload.TYPE, MapTablePayload.STREAM_CODEC);
        toClient(registrar, WantedBoardPayload.TYPE, WantedBoardPayload.STREAM_CODEC);
        toClient(registrar, JailLedgerPayload.TYPE, JailLedgerPayload.STREAM_CODEC);
        toClient(registrar, OpenWantedPayload.TYPE, OpenWantedPayload.STREAM_CODEC);
        toClient(registrar, OpenRiddlePayload.TYPE, OpenRiddlePayload.STREAM_CODEC);
        toClient(registrar, BloodMoonPayload.TYPE, BloodMoonPayload.STREAM_CODEC);
        toClient(registrar, MeteorShowerPayload.TYPE, MeteorShowerPayload.STREAM_CODEC);
        toClient(registrar, OpenEnvoyPayload.TYPE, OpenEnvoyPayload.STREAM_CODEC);
        toClient(registrar, OpenVerdictPayload.TYPE, OpenVerdictPayload.STREAM_CODEC);
        toClient(registrar, OpenCaptainPayload.TYPE, OpenCaptainPayload.STREAM_CODEC);                   // Teil 10: ein Hauptmann kniet vor dir
        toClient(registrar, CaptainListPayload.TYPE, CaptainListPayload.STREAM_CODEC);
        toClient(registrar, BlastPayload.TYPE, BlastPayload.STREAM_CODEC);                               // Teil 10: Kanone, Pulverfass, stürzende Mauer
        toClient(registrar, OpenFeudPayload.TYPE, OpenFeudPayload.STREAM_CODEC);                         // Teil 10: Ein Bote wirbt um dich
        toServer(registrar, FeudAnswerPayload.TYPE, FeudAnswerPayload.STREAM_CODEC, FeudAnswerPayload::handle);
        toClient(registrar, RealmChartPayload.TYPE, RealmChartPayload.STREAM_CODEC);                     // Teil 10: die Karte der Reiche
        toServer(registrar, RealmChartRequestPayload.TYPE, RealmChartRequestPayload.STREAM_CODEC, RealmChartRequestPayload::handle);
        toClient(registrar, LeaguerViewPayload.TYPE, LeaguerViewPayload.STREAM_CODEC);                   // Teil 10: eine Burg aushungern
        toServer(registrar, LeaguerRequestPayload.TYPE, LeaguerRequestPayload.STREAM_CODEC, LeaguerRequestPayload::handle);
        toClient(registrar, HoldingViewPayload.TYPE, HoldingViewPayload.STREAM_CODEC);                   // Teil 10: eine eroberte Burg verwalten
        toServer(registrar, HoldingOrderPayload.TYPE, HoldingOrderPayload.STREAM_CODEC, HoldingOrderPayload::handle);
        toClient(registrar, FallenBookPayload.TYPE, FallenBookPayload.STREAM_CODEC);                     // Teil 10: das Buch der Gefallenen
        toClient(registrar, RefugeeViewPayload.TYPE, RefugeeViewPayload.STREAM_CODEC);                   // Teil 10: Flüchtlinge bitten um Aufnahme
        toServer(registrar, RefugeeAnswerPayload.TYPE, RefugeeAnswerPayload.STREAM_CODEC, RefugeeAnswerPayload::handle);
        toClient(registrar, RuinViewPayload.TYPE, RuinViewPayload.STREAM_CODEC);                         // Teil 10: ein geplündertes Dorf wieder aufbauen
        toServer(registrar, RuinOrderPayload.TYPE, RuinOrderPayload.STREAM_CODEC, RuinOrderPayload::handle);
        toClient(registrar, CourtViewPayload.TYPE, CourtViewPayload.STREAM_CODEC);                       // Audienz und Gericht
        toServer(registrar, CourtAnswerPayload.TYPE, CourtAnswerPayload.STREAM_CODEC, CourtAnswerPayload::handle);
        toClient(registrar, TalkPayload.TYPE, TalkPayload.STREAM_CODEC);                                 // ein Gespräch (seit 2.0: die Wahrsagerin)
        toClient(registrar, HerbariumPayload.TYPE, HerbariumPayload.STREAM_CODEC);                       // das Herbarium der Gärtnerin (seit 2.0)
        toClient(registrar, CrownTunePayload.TYPE, CrownTunePayload.STREAM_CODEC);                       // die Große Krönung (seit 2.0): Musik
        toClient(registrar, CrownScenePayload.TYPE, CrownScenePayload.STREAM_CODEC);                     // … und der Film für den, der gekrönt wird
        toServer(registrar, TalkAnswerPayload.TYPE, TalkAnswerPayload.STREAM_CODEC, TalkAnswerPayload::handle);
        toClient(registrar, NobleViewPayload.TYPE, NobleViewPayload.STREAM_CODEC);                       // Adelshäuser und Verschwörung
        toServer(registrar, AccusePayload.TYPE, AccusePayload.STREAM_CODEC, AccusePayload::handle);
        toClient(registrar, OpenTermsPayload.TYPE, OpenTermsPayload.STREAM_CODEC);                       // Teil 10: ein Herold unter der weißen Fahne
        toServer(registrar, CaptainAnswerPayload.TYPE, CaptainAnswerPayload.STREAM_CODEC, CaptainAnswerPayload::handle);
        toServer(registrar, CaptainListRequestPayload.TYPE, CaptainListRequestPayload.STREAM_CODEC, CaptainListRequestPayload::handle);
        toClient(registrar, OpenTourneyPayload.TYPE, OpenTourneyPayload.STREAM_CODEC);
        toClient(registrar, OpenDungeonMasterPayload.TYPE, OpenDungeonMasterPayload.STREAM_CODEC);
        toClient(registrar, DungeonWatchOfferPayload.TYPE, DungeonWatchOfferPayload.STREAM_CODEC);
        toClient(registrar, OpenPigeonPayload.TYPE, OpenPigeonPayload.STREAM_CODEC);
        toClient(registrar, OpenTarotPayload.TYPE, OpenTarotPayload.STREAM_CODEC);       // seit 3.6.1: die Wahrsagerin
        toClient(registrar, OpenStarChartPayload.TYPE, OpenStarChartPayload.STREAM_CODEC);   // seit 3.6.4: die Sternkarte
        toClient(registrar, EclipsePayload.TYPE, EclipsePayload.STREAM_CODEC);               // seit 3.7.0: die Sonnenfinsternis
        toClient(registrar, VolcanoShakePayload.TYPE, VolcanoShakePayload.STREAM_CODEC);     // seit 3.7.1: die Erde bebt
        toClient(registrar, ConstellationsTonightPayload.TYPE, ConstellationsTonightPayload.STREAM_CODEC); // seit 3.7.3: der Himmel heute Nacht
        toClient(registrar, TarotResultPayload.TYPE, TarotResultPayload.STREAM_CODEC);
        // seit 1.0 Beta 9: die große Küche
        toServer(registrar, CookRequestPayload.TYPE, CookRequestPayload.STREAM_CODEC, CookRequestPayload::handle);
        toServer(registrar, CookResultPayload.TYPE, CookResultPayload.STREAM_CODEC, CookResultPayload::handle);
        toClient(registrar, KitchenOpenPayload.TYPE, KitchenOpenPayload.STREAM_CODEC);
        toClient(registrar, CookStartPayload.TYPE, CookStartPayload.STREAM_CODEC);
        toClient(registrar, CookDonePayload.TYPE, CookDonePayload.STREAM_CODEC);
        toClient(registrar, CookHelpPayload.TYPE, CookHelpPayload.STREAM_CODEC);
        // seit 1.0 Beta 17: Gruppen, Aufhelfen, Kombo-Schläge
        toServer(registrar, GroupActionPayload.TYPE, GroupActionPayload.STREAM_CODEC, GroupActionPayload::handle);
        toClient(registrar, GroupPayload.TYPE, GroupPayload.STREAM_CODEC);
        toClient(registrar, DownedPayload.TYPE, DownedPayload.STREAM_CODEC);
        toClient(registrar, ComboPayload.TYPE, ComboPayload.STREAM_CODEC);
        // seit 2.0: kurze Bewegungen der anderen (Parade, Blasrohr, Rückstoß)
        toClient(registrar, HeroGesturePayload.TYPE, HeroGesturePayload.STREAM_CODEC);
        // seit 2.0: ein Boss fällt, die Zeit vergeht kurz langsamer
        toClient(registrar, FinalBlowPayload.TYPE, FinalBlowPayload.STREAM_CODEC);
        // seit 1.0 Beta 17: allein oder gemeinsam, der Warteraum
        toServer(registrar, LobbyActionPayload.TYPE, LobbyActionPayload.STREAM_CODEC, LobbyActionPayload::handle);
        toClient(registrar, LobbyPayload.TYPE, LobbyPayload.STREAM_CODEC);
        // seit 1.1.1: der Siedlungsrand zum Bauplan. Freiwillig – wer noch 1.1 spielt, kann weiter mitspielen und sieht ihn nur nicht
        toClient(registrar.optional(), TownEdgePayload.TYPE, TownEdgePayload.STREAM_CODEC);
        // seit 1.1.7: welche Fassung auf dem Server läuft. Ebenso freiwillig
        toClient(registrar.optional(), ServerVersionPayload.TYPE, ServerVersionPayload.STREAM_CODEC);
        // seit 2.0: gleich regnet es. Ebenso freiwillig
        toClient(registrar.optional(), RainAheadPayload.TYPE, RainAheadPayload.STREAM_CODEC);
        // seit 2.0: wo der Wächter der Ebene wartet (man hört ihn atmen). Ebenso freiwillig
        toClient(registrar.optional(), DungeonEchoPayload.TYPE, DungeonEchoPayload.STREAM_CODEC);
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec, IPayloadHandler<T> handler) {
        // wer am Boden liegt (seit 1.0 Beta 17), zaubert, handelt und befiehlt nicht – nur mit seiner Gruppe kann er noch reden
        registrar.playToServer(type, codec, (payload, context) -> {
            if (payload instanceof GroupActionPayload || !(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                    || !io.github.sirschrolli.kingdomsatwar.group.Downed.is(player)) {
                handler.handle(payload, context);
            }
        });
        REGISTERED.add(new Registered(type, codec, true));
    }

    /** Nachrichten an das Spiel: Ihre Empfänger meldet das Spiel selbst an (nur dort gibt es die Fenster). */
    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        registrar.playToClient(type, codec);
        REGISTERED.add(new Registered(type, codec, false));
    }
}
