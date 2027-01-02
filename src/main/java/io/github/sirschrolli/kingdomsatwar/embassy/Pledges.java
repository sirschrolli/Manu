package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.army.ArmyRoster;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Ein eigener Soldat als Pfand für den Frieden (seit 2.0): Statt Sühnegeld zu zahlen, schickt man ihn für ein paar Tage an ihren Hof. Hält der Frieden, kommt er mit einem Rang mehr zurück. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Pledges {
    public static final int DAYS = 10;
    /** So nah muss der Soldat stehen, der geht. */
    private static final double NEAR = 28.0;

    private Pledges() {}

    static @Nullable Pledge of(MinecraftServer server, UUID host, Realm realm) {
        return EmbassyBook.of(server).pledges.stream().filter(pledge -> pledge.host().equals(host) && pledge.realm().equals(realm.id())).findFirst().orElse(null);
    }

    /** Wer gehen würde: der Ranghöchste in der Nähe, der nicht schon ganz oben ist ({@code null}: Niemand ist da). */
    public static @Nullable SoldierEntity candidate(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(SoldierEntity.class, player.getBoundingBox().inflate(NEAR), soldier -> soldier.isAlive() && player.getUUID().equals(soldier.getOwnerId()) && !soldier.isMercenary())
                .stream().max(Comparator.comparingInt((SoldierEntity soldier) -> soldier.getRank() >= SoldierEntity.MAX_RANK ? -1 : soldier.getRank()).thenComparing(soldier -> -soldier.distanceToSqr(player))).orElse(null);
    }

    /** Er geht mit an ihren Hof; gibt seinen Namen zurück. */
    public static Component send(ServerLevel level, ServerPlayer player, SoldierEntity soldier, Realm realm) {
        soldier.setHealth(soldier.getMaxHealth());
        soldier.clearFire();
        soldier.stopRiding();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        soldier.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        tag.putString("id", EntityType.getKey(soldier.getType()).toString());
        Component name = soldier.getDisplayName();
        EmbassyBook.of(level.getServer()).pledges.add(new Pledge(player.getUUID(), realm.id(), tag, PlayerRealms.day(level.getServer()) + DAYS));
        EmbassyBook.save(level.getServer());
        soldier.discard();
        return name;
    }

    /** Sein Herr bricht den Frieden: Jetzt ist er ihr Gefangener (beim Gesandten kann man ihn freikaufen). */
    static void broken(ServerLevel level, Realm realm, UUID host) {
        MinecraftServer server = level.getServer();
        Pledge pledge = of(server, host, realm);
        if (pledge == null) {
            return;
        }
        EmbassyBook.of(server).pledges.remove(pledge);
        EmbassyBook.save(server);
        RealmState state = RealmState.of(server.overworld());
        state.prisoners(realm, host).add(pledge.soldier());
        state.save(server.overworld());
        ServerPlayer player = server.getPlayerList().getPlayer(host);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("pledge.kingdomsatwar.broken", Diplomacy.captiveName(pledge.soldier()), realm.displayName()).withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 71) {
            return;
        }
        EmbassyBook book = EmbassyBook.of(server);
        long today = PlayerRealms.day(server);
        for (Pledge pledge : List.copyOf(book.pledges)) {
            ServerPlayer host = server.getPlayerList().getPlayer(pledge.host());
            if (today < pledge.until() || host == null || !host.isAlive() || host.isSpectator() || !host.onGround()) {
                continue;
            }
            Vec3 behind = Embassies.ground(host.level(), host.position().subtract(Vec3.directionFromRotation(0.0f, host.getYRot()).scale(3.0)));
            SoldierEntity soldier = Diplomacy.release(host.level(), pledge.soldier(), host, behind == null ? host.position() : behind);
            book.pledges.remove(pledge);
            EmbassyBook.save(server);
            if (soldier != null) {
                soldier.setRank(Math.min(SoldierEntity.MAX_RANK, soldier.getRank() + 1));
                ArmyRoster.enlist(server, host.getUUID(), soldier.getUUID());
                host.sendSystemMessage(Component.translatable("pledge.kingdomsatwar.back", soldier.getDisplayName(), Realm.byId(pledge.realm()).shortName()).withStyle(ChatFormatting.GOLD));
                Achievements.grant(host, "kingdoms/pledge");
            }
        }
    }

    public static boolean away(MinecraftServer server, UUID host, Realm realm) {
        return of(server, host, realm) != null;
    }

    /** Für Prüfungen: Die Zeit ist um. */
    /** In den Wirren achtet niemand auf ihn: Er kommt gleich heim. */
    static void fell(MinecraftServer server, Realm old) {
        for (Pledge pledge : java.util.List.copyOf(EmbassyBook.of(server).pledges)) {
            if (pledge.realm().equals(old.id())) {
                hurry(server, pledge.host(), old);
            }
        }
    }

    public static void hurry(MinecraftServer server, UUID host, Realm realm) {
        Pledge pledge = of(server, host, realm);
        if (pledge != null) {
            EmbassyBook.of(server).pledges.remove(pledge);
            EmbassyBook.of(server).pledges.add(new Pledge(pledge.host(), pledge.realm(), pledge.soldier(), PlayerRealms.day(server)));
        }
    }

    public static void reset(MinecraftServer server) {
        EmbassyBook.of(server).pledges.clear();
        EmbassyBook.save(server);
    }
}
