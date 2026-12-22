package io.github.sirschrolli.kingdomsatwar.group;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.network.GroupPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Die Gruppen der Spieler (seit 1.0 Beta 17): Bis zu {@value #MAX} Freunde ziehen gemeinsam los. Einer lädt ein, der andere nimmt an – im
 * Gruppenfenster (Taste O), im Chat oder mit {@code /kaw gruppe}. Solange sie zusammengehören:
 * <ul>
 *   <li>sehen sie einander am linken Bildrand (Leben, Stufe, Entfernung und Richtung),</li>
 *   <li>verletzen sie, ihre Soldaten, Drachen und Tiere einander nicht ({@link #together}),</li>
 *   <li>teilen sie Heldenerfahrung und Jagdaufträge, wenn sie beieinander sind ({@link GroupEvents}),</li>
 *   <li>helfen sie einander auf ({@link Downed}),</li>
 *   <li>schreiben sie sich im Gruppenchat ({@code /g}) und leihen sich Truppen ({@link TroopLoans}).</li>
 * </ul>
 * Gespeichert wird an der Oberwelt; wer sich abmeldet, bleibt Mitglied.
 */
public final class Groups {
    public static final int MAX = 8;
    /** So lange gilt eine Einladung (Ticks): eine Minute. */
    public static final int INVITE_TICKS = 1200;

    /** Ein Mitglied; der Name bleibt bekannt, auch wenn es nicht da ist. */
    public record Member(UUID id, String name) {
        static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
                Codec.STRING.optionalFieldOf("name", "?").forGetter(Member::name)).apply(i, Member::new));
    }

    /** Eine Gruppe: ihr Anführer (er darf Mitglieder entfernen und die Führung weitergeben) und alle Mitglieder samt ihm. */
    public record Party(UUID id, UUID leader, List<Member> members) {
        static final Codec<Party> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Party::id),
                UUIDUtil.CODEC.fieldOf("leader").forGetter(Party::leader),
                Member.CODEC.listOf().fieldOf("members").forGetter(Party::members)).apply(i, Party::new));

        public Party {
            members = List.copyOf(members);
        }

        public boolean has(UUID player) {
            return this.member(player) != null;
        }

        public @Nullable Member member(UUID player) {
            for (Member member : this.members) {
                if (member.id().equals(player)) {
                    return member;
                }
            }
            return null;
        }
    }

    /** Was aus einer Handlung wurde: gelungen oder nicht, und warum. */
    public record Result(boolean success, Component message) {
        static Result ok(String key, Object... args) {
            return new Result(true, Component.translatable("group.kingdomsatwar." + key, args));
        }

        static Result no(String key, Object... args) {
            return new Result(false, Component.translatable("group.kingdomsatwar.refused." + key, args));
        }
    }

    private record Invite(UUID from, UUID to, int until) {}

    public static final Codec<Groups> CODEC = RecordCodecBuilder.create(i -> i.group(
            Party.CODEC.listOf().optionalFieldOf("groups", List.of()).forGetter(g -> List.copyOf(g.parties.values())),
            TroopLoans.Loan.CODEC.listOf().optionalFieldOf("loans", List.of()).forGetter(g -> List.copyOf(g.loans.values())))
            .apply(i, Groups::new));

    /** Offene Einladungen (nicht gespeichert – sie gelten nur eine Minute). */
    private static final List<Invite> INVITES = new ArrayList<>();
    /** Wer im Chat gerade nur zur Gruppe spricht. */
    private static final java.util.Set<UUID> CHAT_ONLY = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Zu welcher Gruppe jemand gehört – zum schnellen Nachsehen bei jedem Hieb (immer ganz ausgetauscht, nie verändert). */
    private static volatile Map<UUID, UUID> side = Map.of();

    private final Map<UUID, Party> parties = new HashMap<>();
    /** Verliehene Soldaten nach ihrer Kennung ({@link TroopLoans}). */
    final Map<UUID, TroopLoans.Loan> loans = new HashMap<>();

    public Groups() {}

    private Groups(List<Party> parties, List<TroopLoans.Loan> loans) {
        parties.forEach(party -> this.parties.put(party.id(), party));
        loans.forEach(loan -> this.loans.put(loan.soldier(), loan));
    }

    public static Groups of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.GROUPS);
    }

    void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.GROUPS, this);
        this.index();
    }

    /** Baut das schnelle Verzeichnis neu (nach jeder Änderung und beim Start des Servers). */
    void index() {
        Map<UUID, UUID> map = new HashMap<>();
        for (Party party : this.parties.values()) {
            for (Member member : party.members()) {
                map.put(member.id(), party.id());
            }
        }
        side = Map.copyOf(map);
    }

    static void forget() {
        side = Map.of();
        INVITES.clear();
        CHAT_ONLY.clear();
    }

    // =====================================================================================
    // Wer gehört zu wem
    // =====================================================================================

    public @Nullable Party party(UUID player) {
        UUID id = side.get(player);
        Party party = id == null ? null : this.parties.get(id);
        return party != null && party.has(player) ? party : null;
    }

    /** Die Gruppe eines Spielers ({@code null}: er ist allein unterwegs). */
    public static @Nullable Party partyOf(ServerPlayer player) {
        return side.containsKey(player.getUUID()) ? of(player.level().getServer()).party(player.getUUID()) : null;
    }

    /** Sind die beiden verschiedene Spieler derselben Gruppe? */
    public static boolean together(@Nullable UUID a, @Nullable UUID b) {
        Map<UUID, UUID> known = side;
        if (known.isEmpty() || a == null || b == null || a.equals(b)) {
            return false;
        }
        UUID group = known.get(a);
        return group != null && group.equals(known.get(b));
    }

    /** Dienen die beiden Wesen (Spieler, Soldaten, Drachen, Tiere) verschiedenen Spielern derselben Gruppe? */
    public static boolean together(Entity a, Entity b) {
        return !side.isEmpty() && together(PlayerRealms.lordOf(a), PlayerRealms.lordOf(b));
    }

    /** Die anderen Mitglieder, die gerade da sind. */
    public static List<ServerPlayer> mates(ServerPlayer player) {
        Party party = partyOf(player);
        if (party == null) {
            return List.of();
        }
        List<ServerPlayer> mates = new ArrayList<>();
        for (Member member : party.members()) {
            ServerPlayer mate = member.id().equals(player.getUUID()) ? null : player.level().getServer().getPlayerList().getPlayer(member.id());
            if (mate != null) {
                mates.add(mate);
            }
        }
        return mates;
    }

    /** Die anderen Mitglieder in der Nähe: dieselbe Welt, am Leben, höchstens {@code range} Blöcke entfernt. */
    public static List<ServerPlayer> matesNear(ServerPlayer player, double range) {
        List<ServerPlayer> mates = new ArrayList<>(mates(player));
        mates.removeIf(mate -> mate.level() != player.level() || !mate.isAlive() || mate.isSpectator() || mate.distanceToSqr(player) > range * range);
        return mates;
    }

    // =====================================================================================
    // Einladen, beitreten, gehen
    // =====================================================================================

    public static Result invite(ServerPlayer from, ServerPlayer to) {
        MinecraftServer server = from.level().getServer();
        Groups groups = of(server);
        if (from == to) {
            return Result.no("self");
        }
        Party mine = groups.party(from.getUUID());
        if (mine != null && mine.has(to.getUUID())) {
            return Result.no("already", to.getName());
        }
        if (mine != null && mine.members().size() >= MAX) {
            return Result.no("full", MAX);
        }
        if (groups.party(to.getUUID()) != null) {
            return Result.no("taken", to.getName());
        }
        int now = server.getTickCount();
        INVITES.removeIf(invite -> invite.until() <= now || invite.from().equals(from.getUUID()) && invite.to().equals(to.getUUID()));
        // haben beide einander eingeladen, ist alles gesagt
        for (Invite invite : INVITES) {
            if (invite.from().equals(to.getUUID()) && invite.to().equals(from.getUUID())) {
                return accept(from, to.getUUID());
            }
        }
        INVITES.add(new Invite(from.getUUID(), to.getUUID(), now + INVITE_TICKS));
        to.sendSystemMessage(inviteMessage(from));
        to.level().playSound(null, to.getX(), to.getY(), to.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        GroupEvents.send(to);
        return Result.ok("invited", to.getName());
    }

    private static Component inviteMessage(ServerPlayer from) {
        String id = from.getUUID().toString();
        MutableComponent accept = Component.translatable("group.kingdomsatwar.accept").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withBold(true).withClickEvent(new ClickEvent.RunCommand("/kaw gruppe annehmen " + id))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("group.kingdomsatwar.accept.hint", from.getName()))));
        MutableComponent decline = Component.translatable("group.kingdomsatwar.decline").withStyle(style -> style.withColor(ChatFormatting.RED)
                .withBold(true).withClickEvent(new ClickEvent.RunCommand("/kaw gruppe ablehnen " + id)));
        return Component.translatable("group.kingdomsatwar.invitation", from.getName()).withStyle(ChatFormatting.YELLOW).append(" ").append(accept)
                .append(" ").append(decline);
    }

    /** Nimmt die Einladung von {@code from} an: Der Eingeladene tritt dessen Gruppe bei (gibt es noch keine, entsteht sie jetzt). */
    public static Result accept(ServerPlayer player, UUID from) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        int now = server.getTickCount();
        boolean valid = INVITES.removeIf(invite -> invite.from().equals(from) && invite.to().equals(player.getUUID()) && invite.until() > now);
        ServerPlayer host = server.getPlayerList().getPlayer(from);
        if (!valid || host == null) {
            return Result.no("expired");
        }
        if (groups.party(player.getUUID()) != null) {
            return Result.no("in_group");
        }
        Party party = groups.party(from);
        if (party == null) {
            party = new Party(UUID.randomUUID(), from, List.of(new Member(from, host.getGameProfile().name())));
        }
        if (party.members().size() >= MAX) {
            return Result.no("full", MAX);
        }
        List<Member> members = new ArrayList<>(party.members());
        members.add(new Member(player.getUUID(), player.getGameProfile().name()));
        party = new Party(party.id(), party.leader(), members);
        groups.parties.put(party.id(), party);
        groups.save(server);
        INVITES.removeIf(invite -> invite.to().equals(player.getUUID()));
        tell(server, party, player.getUUID(), Component.translatable("group.kingdomsatwar.joined", player.getName()).withStyle(ChatFormatting.GREEN));
        sync(server, party);
        return Result.ok("welcome", host.getName());
    }

    /**
     * Beim gemeinsamen Start ({@link Lobby}): Alle, die noch keine Gruppe haben, kommen in die des Gastgebers. Hat er selbst noch keine,
     * entsteht sie jetzt, und er führt sie an; wer schon zu einer anderen gehört, bleibt dort. Gibt zurück, wie viele dazugekommen sind.
     */
    public static int gather(ServerPlayer host, List<ServerPlayer> players) {
        MinecraftServer server = host.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(host.getUUID());
        List<Member> members = new ArrayList<>(party != null ? party.members() : List.of(new Member(host.getUUID(), host.getGameProfile().name())));
        int before = members.size();
        for (ServerPlayer player : players) {
            if (player != host && members.size() < MAX && groups.party(player.getUUID()) == null) {
                members.add(new Member(player.getUUID(), player.getGameProfile().name()));
                INVITES.removeIf(invite -> invite.to().equals(player.getUUID()));
            }
        }
        int joined = members.size() - before;
        if (joined == 0) {
            return 0;
        }
        Party next = new Party(party != null ? party.id() : UUID.randomUUID(), party != null ? party.leader() : host.getUUID(), members);
        groups.parties.put(next.id(), next);
        groups.save(server);
        Member leader = next.member(next.leader());
        tell(server, next, null, Component.translatable("group.kingdomsatwar.gathered", leader == null ? host.getName() : Component.literal(leader.name()))
                .withStyle(ChatFormatting.GREEN));
        sync(server, next);
        return joined;
    }

    public static Result decline(ServerPlayer player, UUID from) {
        MinecraftServer server = player.level().getServer();
        boolean had = INVITES.removeIf(invite -> invite.from().equals(from) && invite.to().equals(player.getUUID()));
        ServerPlayer host = server.getPlayerList().getPlayer(from);
        if (had && host != null) {
            host.sendSystemMessage(Component.translatable("group.kingdomsatwar.declined_by", player.getName()).withStyle(ChatFormatting.GRAY));
        }
        GroupEvents.send(player);
        return had ? Result.ok("declined") : Result.no("expired");
    }

    public static Result leave(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(player.getUUID());
        if (party == null) {
            return Result.no("alone");
        }
        groups.remove(server, party, player.getUUID(), Component.translatable("group.kingdomsatwar.left", player.getName()));
        return Result.ok("you_left");
    }

    public static Result kick(ServerPlayer player, UUID target) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(player.getUUID());
        Member member = party == null ? null : party.member(target);
        if (member == null || target.equals(player.getUUID())) {
            return Result.no("alone");
        }
        if (!party.leader().equals(player.getUUID())) {
            return Result.no("not_leader");
        }
        groups.remove(server, party, target, Component.translatable("group.kingdomsatwar.kicked", member.name()));
        ServerPlayer gone = server.getPlayerList().getPlayer(target);
        if (gone != null) {
            gone.sendSystemMessage(Component.translatable("group.kingdomsatwar.you_were_kicked").withStyle(ChatFormatting.RED));
        }
        return Result.ok("kicked", member.name());
    }

    public static Result lead(ServerPlayer player, UUID target) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(player.getUUID());
        Member member = party == null ? null : party.member(target);
        if (member == null) {
            return Result.no("alone");
        }
        if (!party.leader().equals(player.getUUID())) {
            return Result.no("not_leader");
        }
        Party next = new Party(party.id(), target, party.members());
        groups.parties.put(next.id(), next);
        groups.save(server);
        tell(server, next, null, Component.translatable("group.kingdomsatwar.new_leader", member.name()).withStyle(ChatFormatting.GOLD));
        sync(server, next);
        return Result.ok("new_leader", member.name());
    }

    private void remove(MinecraftServer server, Party party, UUID target, Component message) {
        List<Member> members = new ArrayList<>(party.members());
        members.removeIf(member -> member.id().equals(target));
        TroopLoans.returnAll(server, this, target);
        CHAT_ONLY.remove(target);
        if (members.size() < 2) {
            // allein ist man keine Gruppe
            this.parties.remove(party.id());
            members.forEach(member -> TroopLoans.returnAll(server, this, member.id()));
            this.save(server);
            for (Member last : members) {
                CHAT_ONLY.remove(last.id());
                ServerPlayer player = server.getPlayerList().getPlayer(last.id());
                if (player != null) {
                    player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GRAY));
                    player.sendSystemMessage(Component.translatable("group.kingdomsatwar.dissolved").withStyle(ChatFormatting.GRAY));
                    GroupEvents.send(player);
                }
            }
        } else {
            UUID leader = party.leader().equals(target) ? members.getFirst().id() : party.leader();
            Party next = new Party(party.id(), leader, members);
            this.parties.put(next.id(), next);
            this.save(server);
            tell(server, next, null, message.copy().withStyle(ChatFormatting.GRAY));
            sync(server, next);
        }
        ServerPlayer gone = server.getPlayerList().getPlayer(target);
        if (gone != null) {
            GroupEvents.send(gone);
        }
    }

    /** Ein Mitglied hat einen neuen Namen (oder war beim Beitritt noch unbekannt). */
    static void rename(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(player.getUUID());
        String name = player.getGameProfile().name();
        if (party == null || party.member(player.getUUID()).name().equals(name)) {
            return;
        }
        List<Member> members = new ArrayList<>(party.members());
        members.replaceAll(member -> member.id().equals(player.getUUID()) ? new Member(member.id(), name) : member);
        groups.parties.put(party.id(), new Party(party.id(), party.leader(), members));
        groups.save(server);
    }

    // =====================================================================================
    // Sprechen
    // =====================================================================================

    static void tell(MinecraftServer server, Party party, @Nullable UUID except, Component message) {
        for (Member member : party.members()) {
            ServerPlayer player = member.id().equals(except) ? null : server.getPlayerList().getPlayer(member.id());
            if (player != null) {
                player.sendSystemMessage(message);
            }
        }
    }

    /** Eine Nachricht nur an die eigene Gruppe. */
    public static Result chat(ServerPlayer player, String text) {
        Party party = partyOf(player);
        if (party == null) {
            return Result.no("alone");
        }
        String clean = text.strip();
        if (clean.isEmpty()) {
            return Result.no("empty");
        }
        if (clean.length() > 256) {
            clean = clean.substring(0, 256);
        }
        tell(player.level().getServer(), party, null, Component.translatable("group.kingdomsatwar.chat", player.getName(), Component.literal(clean))
                .withStyle(ChatFormatting.AQUA));
        return new Result(true, Component.empty());
    }

    /** Geht alles, was dieser Spieler schreibt, nur an seine Gruppe? */
    public static boolean chatsToGroup(ServerPlayer player) {
        return CHAT_ONLY.contains(player.getUUID()) && partyOf(player) != null;
    }

    public static void chatToGroup(ServerPlayer player, boolean on) {
        if (on) {
            CHAT_ONLY.add(player.getUUID());
        } else {
            CHAT_ONLY.remove(player.getUUID());
        }
        GroupEvents.send(player);
    }

    // =====================================================================================
    // Was das Spiel der Mitglieder weiß
    // =====================================================================================

    static void sync(MinecraftServer server, Party party) {
        for (Member member : party.members()) {
            ServerPlayer player = server.getPlayerList().getPlayer(member.id());
            if (player != null) {
                GroupEvents.send(player);
            }
        }
    }

    /** Der Stand der Gruppe, wie ihn dieser Spieler sieht (ohne Gruppe: nur seine Einladungen). */
    static GroupPayload view(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Groups groups = of(server);
        Party party = groups.party(player.getUUID());
        List<GroupPayload.Entry> entries = new ArrayList<>();
        if (party != null) {
            // der Anführer steht oben, die anderen in der Reihenfolge ihres Beitritts
            List<Member> members = new ArrayList<>(party.members());
            members.sort(java.util.Comparator.comparing(member -> !member.id().equals(party.leader())));
            for (Member member : members) {
                ServerPlayer mate = server.getPlayerList().getPlayer(member.id());
                int lent = groups.lentTo(player.getUUID(), member.id());
                if (mate == null) {
                    entries.add(new GroupPayload.Entry(member.id(), member.name(), false, 0, 0.0f, 20.0f, 0.0f, player.level().dimension().identifier(),
                            0.0f, 0.0f, 0.0f, 0, lent));
                } else {
                    entries.add(new GroupPayload.Entry(member.id(), member.name(), true, HeroLevel.of(mate).level(), mate.isAlive() ? mate.getHealth() : 0.0f,
                            mate.getMaxHealth(), mate.getAbsorptionAmount(), mate.level().dimension().identifier(), (float) mate.getX(), (float) mate.getY(),
                            (float) mate.getZ(), Downed.secondsLeft(mate), lent));
                }
            }
        }
        int now = server.getTickCount();
        List<GroupPayload.Invitation> invitations = new ArrayList<>();
        for (Invite invite : INVITES) {
            if (invite.to().equals(player.getUUID()) && invite.until() > now) {
                ServerPlayer from = server.getPlayerList().getPlayer(invite.from());
                if (from != null) {
                    invitations.add(new GroupPayload.Invitation(invite.from(), from.getGameProfile().name()));
                }
            }
        }
        return new GroupPayload(party == null ? player.getUUID() : party.leader(), entries, invitations, CHAT_ONLY.contains(player.getUUID()));
    }

    static boolean invited(ServerPlayer player) {
        int now = player.level().getServer().getTickCount();
        for (Invite invite : INVITES) {
            if (invite.to().equals(player.getUUID()) && invite.until() > now - 40) {
                return true;
            }
        }
        return false;
    }

    /** So viele eigene Soldaten hat {@code lender} gerade an {@code borrower} verliehen. */
    int lentTo(UUID lender, UUID borrower) {
        int count = 0;
        for (TroopLoans.Loan loan : this.loans.values()) {
            if (!loan.recalled() && loan.lender().equals(lender) && loan.borrower().equals(borrower)) {
                count++;
            }
        }
        return count;
    }

    static void send(ServerPlayer player, GroupPayload payload) {
        ModNetwork.send(player, payload);
    }

    // =====================================================================================
    // Befehl: /kaw gruppe …
    // =====================================================================================

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("gruppe")
                .executes(context -> list(context.getSource().getPlayerOrException()))
                .then(Commands.literal("einladen").then(Commands.argument("spieler", EntityArgument.player())
                        .executes(context -> answer(context.getSource().getPlayerOrException(),
                                invite(context.getSource().getPlayerOrException(), EntityArgument.getPlayer(context, "spieler"))))))
                .then(Commands.literal("annehmen").then(Commands.argument("von", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(context -> byId(context, Groups::accept))))
                .then(Commands.literal("ablehnen").then(Commands.argument("von", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(context -> byId(context, Groups::decline))))
                .then(Commands.literal("mitmachen").then(Commands.argument("von", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .then(Commands.argument("auftrag", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(context -> byId(context, (player, from) -> SharedQuests.join(player, from,
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(context, "auftrag")))))))
                .then(Commands.literal("verlassen").executes(context -> answer(context.getSource().getPlayerOrException(),
                        leave(context.getSource().getPlayerOrException()))));
    }

    /** Der kurze Weg in den Gruppenchat: {@code /g Nachricht}; ohne Nachricht schaltet er um, wohin der Chat geht. */
    public static LiteralArgumentBuilder<CommandSourceStack> chatCommand() {
        return Commands.literal("g")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (partyOf(player) == null) {
                        return answer(player, Result.no("alone"));
                    }
                    boolean on = !CHAT_ONLY.contains(player.getUUID());
                    chatToGroup(player, on);
                    return answer(player, Result.ok(on ? "chat_on" : "chat_off"));
                })
                .then(Commands.argument("nachricht", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            Result result = chat(player, com.mojang.brigadier.arguments.StringArgumentType.getString(context, "nachricht"));
                            return result.success() ? 1 : answer(player, result);
                        }));
    }

    private static int byId(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context,
            java.util.function.BiFunction<ServerPlayer, UUID, Result> action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        UUID from;
        try {
            from = UUID.fromString(com.mojang.brigadier.arguments.StringArgumentType.getString(context, "von"));
        } catch (IllegalArgumentException e) {
            return answer(player, Result.no("expired"));
        }
        return answer(player, action.apply(player, from));
    }

    static int answer(ServerPlayer player, Result result) {
        player.sendSystemMessage(result.message().copy().withStyle(result.success() ? ChatFormatting.GREEN : ChatFormatting.RED));
        return result.success() ? 1 : 0;
    }

    private static int list(ServerPlayer player) {
        Party party = partyOf(player);
        if (party == null) {
            return answer(player, Result.no("alone"));
        }
        player.sendSystemMessage(Component.translatable("group.kingdomsatwar.list", party.members().size(), MAX).withStyle(ChatFormatting.GOLD));
        for (Member member : party.members()) {
            boolean here = player.level().getServer().getPlayerList().getPlayer(member.id()) != null;
            MutableComponent line = Component.literal(" • " + member.name());
            if (member.id().equals(party.leader())) {
                line.append(" ").append(Component.translatable("group.kingdomsatwar.leader").withStyle(ChatFormatting.GOLD));
            }
            player.sendSystemMessage(line.withStyle(here ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }
        return party.members().size();
    }
}
