package io.github.sirschrolli.kingdomsatwar.story;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate;
import io.github.sirschrolli.kingdomsatwar.abyss.hoard.HoardLocator;
import io.github.sirschrolli.kingdomsatwar.block.RecruitmentTableBlock;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.item.DragonCompassItem;
import io.github.sirschrolli.kingdomsatwar.network.ChapterCardPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenChroniclePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate;
import io.github.sirschrolli.kingdomsatwar.world.LairRecords;
import io.github.sirschrolli.kingdomsatwar.world.SealCircle;
import io.github.sirschrolli.kingdomsatwar.world.SealState;
import io.github.sirschrolli.kingdomsatwar.world.ShadowGate;
import io.github.sirschrolli.kingdomsatwar.worldgen.citadel.CitadelLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.NestLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.throne.ThroneLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Geschichte „Das Siegel“ auf dem Server: verfolgt für jeden Spieler, wie weit er ist ({@link StoryProgress}),
 * bestimmt das aktuelle Kapitel, blendet beim Beginn eines Kapitels dessen Titelkarte ein und stellt zusammen, was die
 * Chronik zeigt.
 *
 * <p>Kapitel I und II gehören dem Spieler (eigenes Heer, Siegelkreis gefunden), ebenso die Krone; die Drachen, das Siegel und die großen
 * Siege danach (Nyxar, der Zerbrochene König, der Weltenfresser, der Schöpfer) gehören der ganzen Welt – wer später dazukommt, steigt
 * dort ein, wo die Welt gerade steht.
 *
 * <p>Seit 1.0 Beta 17 endet sie nicht mehr mit Nyxar: Sein Herz führt weiter in die Leere, von dort in den Abgrund und zuletzt zum
 * Schöpfer. Es zählt immer das Weiteste, was erreicht ist – niemand bleibt hängen, nur weil er etwa die Krone noch nicht trägt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Story {
    /** So nah (waagerecht) muss man der Kreismitte kommen, damit der Siegelkreis als gefunden gilt. */
    public static final double CIRCLE_FOUND_RADIUS = 30.0;
    /** So nah muss man einem Nest kommen, damit die Chronik den Drachen beim Namen nennt. */
    public static final double NEST_DISCOVER_RADIUS = 160.0;
    private static final String[] DIRECTIONS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private Story() {}

    public static StoryProgress progress(ServerPlayer player) {
        return player.getData(ModAttachments.STORY);
    }

    private static void save(ServerPlayer player, StoryProgress progress) {
        player.setData(ModAttachments.STORY, progress);
    }

    /**
     * Ist dieses Ziel erreicht? Große Siege zählen für alle in der Welt; für Welten aus älteren Versionen (die sie noch nicht merkten)
     * zählt auch, was in der Statistik des Spielers steht.
     */
    public static boolean has(ServerPlayer player, Flag flag) {
        if (progress(player).has(flag) || SealState.of(player.level()).won(flag)) {
            return true;
        }
        EntityType<?> boss = switch (flag) {
            case NYXAR_DEFEATED -> ModEntities.NYXAR.get();
            case KING_DEFEATED -> ModEntities.SHATTERED_KING.get();
            case EATER_DEFEATED -> ModEntities.WORLD_EATER.get();
            case CREATOR_DEFEATED -> ModEntities.SCHROLLI.get();
            default -> null;
        };
        return boss != null && player.getStats().getValue(Stats.ENTITY_KILLED.get(boss)) > 0;
    }

    /** Das Kapitel, in dem der Spieler gerade steckt. */
    public static Chapter current(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        SealState seal = SealState.of(overworld);
        return chapter(flag -> has(player, flag), seal.isBroken(), seal.insertedCount(), LairRecords.of(overworld).defeatedCount());
    }

    /**
     * Das Kapitel zu einem Stand der Geschichte: welche Ziele erreicht sind, ob das Siegel gebrochen ist, wie viele Splitter stecken und
     * wie viele Drachen frei sind. Hinter dem Tor zählt immer das Weiteste.
     */
    public static Chapter chapter(Predicate<Flag> has, boolean sealBroken, int inserted, int defeated) {
        if (!sealBroken) {
            if (has.test(Flag.FOUND_CIRCLE) || inserted > 0) {
                return Chapter.dragon(defeated);
            }
            return kingdom(has, inserted, defeated) ? Chapter.CHRONICLE : Chapter.KINGDOM;
        }
        if (has.test(Flag.CREATOR_DEFEATED)) {
            return Chapter.END;
        }
        if (has.test(Flag.EATER_DEFEATED)) {
            return Chapter.CREATOR;
        }
        if (has.test(Flag.KING_DEFEATED) || has.test(Flag.ENTERED_ABYSS)) {
            return Chapter.ABYSS;
        }
        if (has.test(Flag.ENTERED_VOID)) {
            return Chapter.VOID;
        }
        if (has.test(Flag.NYXAR_DEFEATED)) {
            return has.test(Flag.CROWNED) ? Chapter.VOID : Chapter.CROWN;
        }
        return has.test(Flag.ENTERED_SHADOW) ? Chapter.NYXAR : Chapter.SEAL;
    }

    /**
     * Steht das Königreich (Kapitel I): eine Siedlung gegründet und der erste Getreue angeheuert – oder die Welt ist schon weiter, weil ein
     * Drache frei ist (Spielstände aus älteren Versionen, Mitspieler).
     */
    public static boolean kingdom(Predicate<Flag> has, int inserted, int defeated) {
        return has.test(Flag.RECRUITED) && has.test(Flag.TOWN_FOUNDED) || defeated > 0 || inserted > 0;
    }

    // =====================================================================================
    // Ereignisse
    // =====================================================================================

    /**
     * Beim ersten Betreten der Welt erfährt der Spieler, mit welcher Taste er die Chronik aufschlägt (seit 0.79 gibt es kein
     * Buch mehr dazu: Die Chronik hat jeder immer bei sich).
     */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, Story::welcome);
        }
    }

    private static void welcome(ServerPlayer player) {
        StoryProgress p = progress(player);
        if (!p.has(Flag.CHRONICLE_GIVEN)) {
            p.set(Flag.CHRONICLE_GIVEN);
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.story.chronicle_key",
                    Component.keybind("key.kingdomsatwar.chronicle").withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW));
            save(player, p);
        }
    }

    public static void giveChronicle(ServerPlayer player) {
        ItemStack book = new ItemStack(ModItems.CHRONICLE.get());
        player.getInventory().placeItemBackInInventory(book, Prediction.SERVER_ONLY);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 7) {
            update(player);
        }
    }

    @SubscribeEvent
    static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getPlacedBlock().getBlock() instanceof RecruitmentTableBlock) {
            StoryProgress p = progress(player);
            if (p.set(Flag.TABLE_PLACED)) {
                save(player, p);
            }
        }
    }

    /** Der Spieler hat mit dem Stadtbanner seine Siedlung gegründet. */
    public static void onTownFounded(ServerPlayer player) {
        StoryProgress p = progress(player);
        if (p.set(Flag.TOWN_FOUNDED)) {
            save(player, p);
            Moments.once(player, "town_founded");
            update(player);
        }
    }

    /** Merkt sich, dass der Erzähler diesen Augenblick erzählt (siehe {@link Moments}); false, wenn er es schon tat. */
    static boolean tellOnce(ServerPlayer player, String moment) {
        StoryProgress p = progress(player);
        if (!p.tell(moment)) {
            return false;
        }
        save(player, p);
        return true;
    }

    /** Der Spieler wurde gekrönt: Damit beginnt das nächste Kapitel (das Herz der Schatten ruft in die Leere), sobald der Jubel verhallt ist. */
    public static void onCrowned(ServerPlayer player) {
        StoryProgress p = progress(player);
        if (p.set(Flag.CROWNED)) {
            quiet(player, p, 160);
            save(player, p);
        }
    }

    /** Nyxar ist gefallen (sein Sieg steht schon in {@link SealState}): Alle hören es vom Erzähler, sobald der große Titel verblasst ist. */
    public static void onNyxarDefeated(ServerLevel level) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            StoryProgress p = progress(player);
            quiet(player, p, 220);
            save(player, p);
        }
    }

    /** Die großen Gegner nach Nyxar: Ihr Fall bringt die Geschichte für alle voran. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        EntityType<?> type = event.getEntity().getType();
        if (type == ModEntities.SHATTERED_KING.get()) {
            onVictory(level, Flag.KING_DEFEATED, 220);
        } else if (type == ModEntities.WORLD_EATER.get()) {
            onVictory(level, Flag.EATER_DEFEATED, 360);
        } else if (type == ModEntities.SCHROLLI.get()) {
            onVictory(level, Flag.CREATOR_DEFEATED, 440);
        }
    }

    /** Ein großer Sieg für die ganze Welt; die Titelkarte wartet, bis der Gegner zerfallen und der große Titel verblasst ist. */
    public static void onVictory(ServerLevel level, Flag victory, int quiet) {
        SealState seal = SealState.of(level);
        if (seal.win(victory)) {
            seal.save(level);
        }
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            StoryProgress p = progress(player);
            quiet(player, p, quiet);
            save(player, p);
        }
    }

    private static void quiet(ServerPlayer player, StoryProgress p, int ticks) {
        p.setQuietUntil(Math.max(p.quietUntil(), player.level().getGameTime() + ticks));
    }

    /** Der Spieler hat einen Soldaten angeworben. */
    public static void onRecruited(ServerPlayer player) {
        StoryProgress p = progress(player);
        boolean changed = p.set(Flag.TABLE_PLACED);
        changed |= p.set(Flag.RECRUITED);
        if (changed) {
            save(player, p);
            update(player);
        }
    }

    /** Ein Drache ist frei: Alle erfahren es, wer ein neues Kapitel erreicht, sieht dessen Titelkarte (mit dem Namen des Drachen). */
    public static void onDragonDefeated(ServerLevel level, DragonType element) {
        Component dragon = Component.translatable("lair.kingdomsatwar." + element.id() + ".dragon").withColor(element.color());
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.story.dragon_fallen", dragon).withStyle(ChatFormatting.GOLD));
            StoryProgress p = progress(player);
            Chapter chapter = current(player);
            int defeated = LairRecords.of(level).defeatedCount();
            if (chapter.ordinal() > p.lastCard()) {
                sendCard(player, chapter, element.ordinal());
                p.setLastCard(chapter.ordinal());
            } else if (chapter.isDragon() && defeated >= 6) {
                // der sechste Drache: kein neues Kapitel, aber der Erzähler meldet sich
                narrate(player, "fallen_" + element.id() + ",all_fallen");
            }
            p.setDefeatsTold(defeated);
            save(player, p);
        }
    }

    /** Ein Splitter steckt im Monolithen (wer ihn einsetzt, hat den Kreis natürlich gefunden). */
    public static void onShardInserted(ServerLevel level, ServerPlayer player, DragonType element) {
        StoryProgress p = progress(player);
        if (p.set(Flag.FOUND_CIRCLE)) {
            save(player, p);
        }
        if (!SealState.of(level).isBroken()) {
            Moments.once(player, "first_shard");
        }
    }

    /** Das Siegel ist gebrochen: Jeder sieht die Titelkarte von Kapitel IX. */
    public static void onSealBroken(ServerLevel level) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            update(player);
        }
    }

    /** Prüft Entdeckungen und Kapitelwechsel eines Spielers (einmal pro Sekunde). */
    public static void update(ServerPlayer player) {
        StoryProgress p = progress(player);
        boolean changed = false;
        ServerLevel level = player.level();
        ServerLevel overworld = level.getServer().overworld();
        if (level.dimension() == Level.OVERWORLD && !player.isSpectator()) {
            changed |= discoverNests(player, level, p);
            if (!p.has(Flag.TOWN_FOUNDED) && Towns.of(level.getServer()).ruledBy(player.getUUID()) != null) {
                changed |= p.set(Flag.TOWN_FOUNDED);     // auch wer in der Siedlung eines anderen mitregiert, hat ein Zuhause
            }
            if (!p.has(Flag.FOUND_CIRCLE)) {
                changed |= circle(player, level, p);
            }
        }
        // zum ersten Mal in der Schattenwelt, der Leere oder dem Abgrund
        String arrived = "";
        if (level.dimension() == ShadowGate.SHADOW_WORLD) {
            changed |= p.set(Flag.ENTERED_SHADOW);
        } else if (level.dimension() == VoidGate.THE_VOID && p.set(Flag.ENTERED_VOID)) {
            changed = true;
            arrived = "void";
        } else if (level.dimension() == AbyssGate.THE_ABYSS && p.set(Flag.ENTERED_ABYSS)) {
            changed = true;
            arrived = "abyss";
        }
        Chapter chapter = current(player);
        if (chapter.ordinal() > p.lastCard()) {
            if (level.getGameTime() >= p.quietUntil()) {
                sendCard(player, chapter, -1);
                p.setLastCard(chapter.ordinal());
                changed = true;
            }
        } else if (arrived.equals("void") && chapter == Chapter.VOID || arrived.equals("abyss") && chapter == Chapter.ABYSS) {
            narrate(player, arrived);
        }
        int defeated = LairRecords.of(overworld).defeatedCount();
        if (p.defeatsTold() != defeated) {
            p.setDefeatsTold(defeated);
            changed = true;
        }
        if (changed) {
            save(player, p);
        }
    }

    private static boolean discoverNests(ServerPlayer player, ServerLevel level, StoryProgress p) {
        boolean changed = false;
        Map<DragonType, ChunkPos> nests = NestLocator.all(level);
        for (Map.Entry<DragonType, ChunkPos> entry : nests.entrySet()) {
            DragonType type = entry.getKey();
            if (p.hasDiscovered(type)) {
                continue;
            }
            BlockPos center = DragonCompassItem.nestCenter(level, type, entry.getValue());
            if (horizontal(player, center) < NEST_DISCOVER_RADIUS) {
                p.discover(type);
                changed = true;
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.story.discovered",
                        Component.translatable("lair.kingdomsatwar." + type.id() + ".name").withColor(type.color()))
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
        }
        return changed;
    }

    /**
     * Der Siegelkreis: Er gilt als gefunden, sobald das Königreich steht (Kapitel I kommt vor Kapitel II). Wer vorher schon dort war,
     * muss nicht noch einmal hin – die Chronik erinnert sich.
     */
    private static boolean circle(ServerPlayer player, ServerLevel level, StoryProgress p) {
        boolean near = nearCircle(player, level);
        if (!near && !p.has(Flag.SAW_CIRCLE)) {
            return false;
        }
        boolean ready = player.isCreative() || !ModServerConfig.STORY_IN_ORDER.get()
                || kingdom(p::has, SealState.of(level).insertedCount(), LairRecords.of(level).defeatedCount()) || SealState.of(level).isBroken();
        if (!ready) {
            if (!p.set(Flag.SAW_CIRCLE)) {
                return false;
            }
            Moments.once(player, "circle_early");
            StoryGate.tell(player, "story.kingdomsatwar.gate.circle");
            return true;
        }
        p.set(Flag.FOUND_CIRCLE);
        player.sendSystemMessage(Component.translatable(near ? "message.kingdomsatwar.story.found_circle" : "message.kingdomsatwar.story.remembered_circle")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.6f);
        return true;
    }

    private static boolean nearCircle(ServerPlayer player, ServerLevel level) {
        ChunkPos chunk = SealCircleLocator.find(level);
        if (chunk == null) {
            return false;
        }
        BlockPos approx = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        if (horizontal(player, approx) > CIRCLE_FOUND_RADIUS) {
            return false;
        }
        BlockPos center = SealCircle.center(level);
        return center != null && Math.abs(player.getY() - center.getY()) < 24;
    }

    private static double horizontal(ServerPlayer player, BlockPos pos) {
        double dx = pos.getX() + 0.5 - player.getX();
        double dz = pos.getZ() + 0.5 - player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static void sendCard(ServerPlayer player, Chapter chapter, int fallen) {
        int defeated = LairRecords.of(player.level().getServer().overworld()).defeatedCount();
        ModNetwork.send(player, new ChapterCardPayload(chapter.ordinal(), fallen, narration(player, chapter, fallen, defeated)));
    }

    /** Nur der Erzähler (ohne Titelkarte), z. B. nach dem letzten Drachen oder beim ersten Blick in die Leere. */
    public static void narrate(ServerPlayer player, String lines) {
        ModNetwork.send(player, new ChapterCardPayload(-1, -1, lines));
    }

    /**
     * Was der Erzähler zu einer Titelkarte sagt (Kennungen aus {@code tools/audio/lines.py}, durch Kommas getrennt) – nach dem, wie der
     * Spieler zu diesem Kapitel kam: Wer schon gekrönt war, als Nyxar fiel, hört beides hintereinander; wer durch den Riss eines anderen
     * in den Abgrund trat, hört vom Abgrund statt vom König.
     */
    private static String narration(ServerPlayer player, Chapter chapter, int fallen, int defeated) {
        return narration(chapter, fallen, defeated, flag -> has(player, flag), progress(player).lastCard());
    }

    /** Wie {@link #narration(Chapter, int, int)}, dazu die erreichten Ziele und das zuletzt gesehene Kapitel. */
    public static String narration(Chapter chapter, int fallen, int defeated, Predicate<Flag> has, int lastCard) {
        return switch (chapter) {
            case VOID -> has.test(Flag.ENTERED_VOID) ? "void" : lastCard < Chapter.CROWN.ordinal() ? "nyxar,crowned" : "crowned";
            case ABYSS -> has.test(Flag.KING_DEFEATED) ? "king_fallen" : "abyss";
            default -> narration(chapter, fallen, defeated);
        };
    }

    /** Was der Erzähler zu einem Kapitel sagt; zu den Drachen den Namen des befreiten Drachen und wie viele noch gefangen sind. */
    public static String narration(Chapter chapter, int fallen, int defeated) {
        if (chapter.isDragon()) {
            List<String> parts = new ArrayList<>();
            if (fallen >= 0 && fallen < DragonType.values().length) {
                parts.add("fallen_" + DragonType.values()[fallen].id());
            }
            int done = Math.max(Mth.clamp(defeated, 0, 6), chapter.dragonIndex());
            int remaining = 6 - done;
            if (remaining <= 0) {
                parts.add("all_fallen");
            } else if (done == 0) {
                parts.add("dragon_1");
            } else {
                parts.add("remaining_" + remaining);
            }
            return String.join(",", parts);
        }
        return switch (chapter) {
            case KINGDOM -> "kingdom";
            case CHRONICLE -> "chronicle";
            case SEAL -> "seal";
            case NYXAR -> "shadow";
            case CROWN -> "nyxar,crown";
            case VOID -> "crowned";
            case ABYSS -> "king_fallen";
            case CREATOR -> "eater_fallen,creator";
            case END -> "end";
            default -> "";
        };
    }

    // =====================================================================================
    // Chronik
    // =====================================================================================

    /** Schlägt die Chronik auf (der Server stellt die Seiten zusammen). */
    public static void openChronicle(ServerPlayer player) {
        update(player);
        StoryProgress p = progress(player);
        if (p.set(Flag.CHRONICLE_READ)) {
            save(player, p);
        }
        ModNetwork.send(player, new OpenChroniclePayload(build(player)));
    }

    public static ChronicleData build(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        StoryProgress p = progress(player);
        SealState seal = SealState.of(overworld);
        LairRecords records = LairRecords.of(overworld);
        boolean here = player.level().dimension() == Level.OVERWORLD;
        ChronicleData.Place circle = ChronicleData.Place.NONE;
        BlockPos circleCenter = SealCircle.center(overworld);
        if (circleCenter != null && here) {
            circle = place(player, circleCenter);
        }
        Map<DragonType, ChunkPos> nests = NestLocator.all(overworld);
        List<ChronicleData.Dragon> dragons = new ArrayList<>();
        for (DragonType type : DragonCompassItem.ORDER) {
            ChunkPos chunk = nests.get(type);
            int phase = switch (records.phase(type)) {
                case DORMANT -> 0;
                case AWAKE -> 1;
                case DEFEATED -> 2;
            };
            ChronicleData.Place place = chunk == null ? ChronicleData.Place.NOWHERE_PLACE : ChronicleData.Place.NONE;
            if (chunk != null && here) {
                place = place(player, DragonCompassItem.nestCenter(overworld, type, chunk));
            }
            dragons.add(new ChronicleData.Dragon(type, phase, p.hasDiscovered(type) || phase == 2, seal.isInserted(type), place));
        }
        int flags = 0;
        for (Flag flag : Flag.values()) {
            if (has(player, flag)) {
                flags |= 1 << flag.ordinal();
            }
        }
        BlockPos target = target(player.level());
        Town town = Towns.of(player.level().getServer()).byOwner(player.getUUID());
        return new ChronicleData(current(player).ordinal(), flags, records.defeatedCount(), seal.isBroken(), circle,
                target == null ? ChronicleData.Place.NONE : place(player, target), town == null ? 0 : Coronation.requirements(player, town),
                List.copyOf(dragons));
    }

    /** Wohin die Geschichte in dieser Welt führt: Nyxars Zitadelle, der Thron in der Leere, der Hort im Abgrund ({@code null}: nirgends). */
    private static @Nullable BlockPos target(ServerLevel level) {
        if (level.dimension() == ShadowGate.SHADOW_WORLD) {
            return CitadelLocator.approximateCenter(level);
        }
        if (level.dimension() == VoidGate.THE_VOID) {
            return ThroneLocator.center(level);
        }
        return level.dimension() == AbyssGate.THE_ABYSS ? HoardLocator.center(level) : null;
    }

    private static ChronicleData.Place place(ServerPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (distance < 48) {
            return new ChronicleData.Place(ChronicleData.HERE, distance);
        }
        double bearing = Math.toDegrees(Math.atan2(dx, -dz));   // 0 = Norden, 90 = Osten
        return new ChronicleData.Place(Mth.positiveModulo((int) Math.round(bearing / 45.0), 8), distance);
    }

    /** Übersetzungsschlüssel einer Himmelsrichtung (0..7). */
    public static String directionKey(int direction) {
        return "direction.kingdomsatwar." + DIRECTIONS[Math.floorMod(direction, 8)];
    }

    /** Für Befehle und Tests: Fortschritt eines Spielers zurücksetzen. */
    public static void reset(ServerPlayer player) {
        StoryProgress p = progress(player);
        boolean given = p.has(Flag.CHRONICLE_GIVEN);
        p.reset();
        if (given) {
            p.set(Flag.CHRONICLE_GIVEN);
        }
        save(player, p);
    }
}
