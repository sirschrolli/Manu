package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Wurfwaffen (2.5.0, {@code wurfwaffen}): ein Übungsplatz mit Zielscheiben; ein Ritter wirft Messer, Beil, Speer
 * und Bola (im Flug angehalten, von der Seite), das Beil steckt in der Scheibe, die Bola fesselt einen Untoten, ein Bandit wirft ein
 * Messer auf den Zuschauer; die Waffen im Fenster und in der Hand, der Wurfspeer auch ausgeholt.
 */
final class ThrowingShowcase {
    private ThrowingShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Ein Wesen ohne eigenen Willen bei {@code at}, mit Blick in Richtung {@code yaw}. */
    private static <T extends Mob> T stand(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    /** Der Werfer wirft: eine Waffe dieser Art auf {@code target}, gerade so, dass sie trifft. */
    private static ThrownWeaponEntity hurl(ServerLevel level, LivingEntity thrower, ThrowingWeaponItem.Kind kind, Vec3 target) {
        ThrownWeaponEntity thrown = new ThrownWeaponEntity(level, thrower, new ItemStack(Knights.weapon(kind).get()), kind, 1.0f);
        Vec3 from = thrown.position();
        Vec3 d = target.subtract(from);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        // ein wenig höher zielen: die Waffe fällt im Flug
        double ticks = flat / kind.velocity;
        thrown.shoot(d.x, d.y + kind.gravity * ticks * ticks * 0.5, d.z, kind.velocity, 0.0f);
        thrown.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(thrown);
        thrower.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return thrown;
    }

    static void throwing(Deque<Step> steps) {
        Vec3[] base = new Vec3[1];
        Mob[] knight = new Mob[1];
        Mob[] targets = new Mob[2];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 3000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty easy", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        // der Übungsplatz: ein Stück Rasen, hinten Zielscheiben auf Strohballen vor einer Holzwand
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ServerPlayer player = player(any);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
            base[0] = Vec3.atBottomCenterOf(at);
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-12, -1, -6), at.offset(12, -1, 22))) {
                level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-12, 0, -6), at.offset(12, 8, 22))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            // die Wand hinter den Zielen
            for (int x = -6; x <= 6; x++) {
                for (int y = 0; y <= 3; y++) {
                    level.setBlock(at.offset(x, y, 16), (y == 3 ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS).defaultBlockState(), 2);
                }
                level.setBlock(at.offset(x, 0, 17), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
            }
            for (int x : new int[] {-4, 0, 4}) {
                level.setBlock(at.offset(x, 0, 14), Blocks.HAY_BLOCK.defaultBlockState(), 2);
                level.setBlock(at.offset(x, 1, 14), Blocks.TARGET.defaultBlockState(), 2);
            }
            // Zäune an den Seiten
            for (int z = 2; z <= 15; z++) {
                level.setBlock(at.offset(-7, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                level.setBlock(at.offset(7, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            }
            // der Ritter, der wirft, und zwei Untote als lebende Ziele (mit Helmen, die Sonne scheint)
            knight[0] = stand(level, ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), base[0].add(-1.5, 0.0, 2.0), 0.0f);
            for (int i = 0; i < 2; i++) {
                Mob zombie = stand(level, ModEntities.ZOMBIE.get(), base[0].add(i == 0 ? -5.0 : 4.5, 0.0, 10.0), i == 0 ? 160.0f : 200.0f);
                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                targets[i] = zombie;
            }
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Knights.THROWING_KNIFE.get(), 12));
            player.getInventory().setItem(1, new ItemStack(Knights.THROWING_AXE.get(), 4));
            player.getInventory().setItem(2, new ItemStack(Knights.JAVELIN.get(), 3));
            player.getInventory().setItem(3, new ItemStack(Knights.BOLA.get(), 6));
            // zum Vergleich beim Ausholen: der Dreizack von Minecraft
            player.getInventory().setItem(4, new ItemStack(Items.TRIDENT));
            player.getInventory().setSelectedSlot(0);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            KingdomsAtWar.LOGGER.info("[Showcase] Übungsplatz bei {}", at);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        // 1: der Ritter wirft ein Messer – im Flug angehalten, von der Seite
        flight(steps, base, knight, ThrowingWeaponItem.Kind.KNIFE, () -> base[0].add(-4.0, 1.6, 14.0), 6.5, "wurf_1_messer", 1.6, 0.5);
        // 2: das Beil fliegt in die Zielscheibe und bleibt mit der Schneide stecken
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            clear(level, base[0]);
            park(player(any), base[0]);
            knight[0].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Knights.THROWING_AXE.get()));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(any -> hurl(any.getServer().overworld(), knight[0], ThrowingWeaponItem.Kind.AXE, base[0].add(0.0, 1.3, 13.95))));
        steps.add(Step.waitTicks(50));
        steps.add(Step.once(minecraft -> {
            ThrownWeaponEntity axe = newest(minecraft, base[0]);
            Vec3 at = axe == null ? base[0].add(0.0, 1.55, 13.9) : axe.position();
            look(minecraft, at.add(1.7, 0.3, -1.3), at.add(0.0, -0.15, 0.0));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("wurf_2_beil"));
        // 3: der Wurfspeer im Flug
        flight(steps, base, knight, ThrowingWeaponItem.Kind.JAVELIN, () -> base[0].add(4.0, 1.7, 14.0), 7.0, "wurf_3_speer", -2.8, 0.7);
        // 4: die Bola wirbelt flach durch die Luft …
        flight(steps, base, knight, ThrowingWeaponItem.Kind.BOLA, () -> targets[1].position().add(0.0, 0.9, 0.0), 5.0, "wurf_4_bola", 1.2, 1.3);
        // 5: … und wickelt sich um die Beine des Untoten
        steps.add(Step.until(() -> {
            var level = Minecraft.getInstance().level;
            return level != null && !level.getEntitiesOfClass(ThrownWeaponEntity.class, new AABB(base[0], base[0]).inflate(30.0),
                    thrown -> thrown.wrapped() != null).isEmpty();
        }, 200));
        steps.add(Step.server(any -> {
            Mob zombie = targets[1];
            // erst wenn das Rot des Treffers verblasst ist
            ShowcaseRunner.freezeAt(any.getServer().overworld().getGameTime() + 16);
            hover(player(any), zombie.position().add(-1.3, 1.05, -1.8), zombie.position().add(0.0, 0.55, 0.0));
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("wurf_5_gefesselt"));
        steps.add(Step.thaw());
        // 6: ein Bandit wirft ein Messer auf einen Wachmann – von der Seite gesehen, das Messer im Flug
        Mob[] bandit = new Mob[1];
        Mob[] guard = new Mob[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            clear(level, base[0]);
            for (Mob mob : targets) {
                mob.discard();
            }
            knight[0].discard();
            park(player(any), base[0]);
            bandit[0] = stand(level, ModEntities.BANDIT.get(), base[0].add(0.5, 0.0, 11.5), 180.0f);
            guard[0] = stand(level, ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), base[0].add(0.5, 0.0, 3.0), 0.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            ThrownWeaponEntity knife = pose(level, bandit[0], ThrowingWeaponItem.Kind.KNIFE, guard[0].position().add(0.0, 1.2, 0.0), 2.6);
            Vec3 mid = knife.position().lerp(bandit[0].position().add(0.0, 1.2, 0.0), 0.4);
            hover(player(any), mid.add(2.6, 0.4, -0.3), mid);
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("wurf_6_bandit"));
        steps.add(Step.thaw());
        steps.add(Step.server(any -> {
            bandit[0].discard();
            guard[0].discard();
            clear(any.getServer().overworld(), base[0]);
        }));
        // die Waffen im Fenster (im Überlebensmodus – sonst öffnet sich das Kreativfenster)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        String[] names = {"wurf_7_messer", "wurf_8_beil", "wurf_9_speer", "wurf_10_bola"};
        for (int i = 0; i < names.length; i++) {
            int slot = i;
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 18 * slot + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(names[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        // in der Hand: jede Waffe aus eigener Sicht, von vorn und von hinten
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            CaravanShowcase.look(player, base[0].x, base[0].y, base[0].z + 5.0, base[0].x, base[0].y + 1.62, base[0].z + 14.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        steps.add(Step.waitTicks(20));
        String[] weapons = {"messer", "beil", "speer", "bola"};
        for (int i = 0; i < weapons.length; i++) {
            int slot = i;
            String weapon = weapons[i];
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(slot);
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            }));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("wurf_hand_" + weapon));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("wurf_vorn_" + weapon));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("wurf_hinten_" + weapon));
        }
        // der Wurfspeer, ausgeholt (die Taste bleibt gedrückt): von vorn, von hinten und aus eigener Sicht; losgelassen fliegt er
        for (String[] held : new String[][] {{"2", "ausholen"}, {"4", "dreizack"}}) {
            int slot = Integer.parseInt(held[0]);
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(slot);
                minecraft.player.setYBodyRot(minecraft.player.getYRot());
                minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                minecraft.options.keyUse.setDown(true);
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("wurf_" + held[1] + "_vorn"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("wurf_" + held[1] + "_hinten"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot("wurf_" + held[1] + "_hand"));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(20));
        }
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.waitTicks(10));
    }

    /** Räumt geworfene Waffen vom Platz. */
    private static void clear(ServerLevel level, Vec3 base) {
        for (ThrownWeaponEntity old : level.getEntitiesOfClass(ThrownWeaponEntity.class, new AABB(base, base).inflate(30.0))) {
            old.discard();
        }
    }

    /**
     * Die zuletzt geworfene Waffe auf dem Platz, wie der Zuschauer sie sieht (oder null): Er rechnet den Flug selbst und ist dem
     * Server oft ein, zwei Ticks voraus – die Kamera richtet sich nach dem, was im Bild ist.
     */
    private static ThrownWeaponEntity newest(Minecraft minecraft, Vec3 base) {
        ThrownWeaponEntity newest = null;
        for (ThrownWeaponEntity thrown : minecraft.level.getEntitiesOfClass(ThrownWeaponEntity.class, new AABB(base, base).inflate(30.0))) {
            if (newest == null || thrown.tickCount < newest.tickCount) {
                newest = thrown;
            }
        }
        return newest;
    }

    /** Die Kamera (das Auge des Zuschauers) nach {@code eye}, mit Blick auf {@code at}. */
    private static void look(Minecraft minecraft, Vec3 eye, Vec3 at) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> hover(player(server.overworld()), eye, at));
    }

    /**
     * Der Zuschauer schwebt mit dem Auge bei {@code eye} und schaut auf {@code at}. Fliegen muss er dabei: Wer im Kreativmodus einmal
     * gelandet ist, fliegt nicht mehr – und fiele bei angehaltener Welt zu Boden.
     */
    private static void hover(ServerPlayer player, Vec3 eye, Vec3 at) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z);
    }

    /** Der Zuschauer aus der Flugbahn: seitlich hinter dem Werfer, hoch genug, dass nichts ihn trifft. */
    private static void park(ServerPlayer player, Vec3 base) {
        hover(player, base.add(6.0, 4.1, -3.0), base.add(0.0, 1.0, 8.0));
    }

    /**
     * Eine Waffe im Flug, wie hingestellt (die Welt steht schon still): Sie erscheint dort, wo sie nach {@code distance} Blöcken Flug
     * wäre – mit Flugrichtung und Tempo, aber ohne dass ein Tick vergeht. So ist sie genau dort im Bild, wo die Kamera hinschaut
     * (ein echter Wurf liefe beim Zuschauer ein, zwei Ticks voraus).
     */
    private static ThrownWeaponEntity pose(ServerLevel level, LivingEntity thrower, ThrowingWeaponItem.Kind kind, Vec3 target, double distance) {
        ThrownWeaponEntity thrown = new ThrownWeaponEntity(level, thrower, new ItemStack(Knights.weapon(kind).get()), kind, 1.0f);
        Vec3 from = thrown.position();
        Vec3 d = target.subtract(from);
        double ticks = Math.sqrt(d.x * d.x + d.z * d.z) / kind.velocity;
        thrown.shoot(d.x, d.y + kind.gravity * ticks * ticks * 0.5, d.z, kind.velocity, 0.0f);
        // der Flug bis dorthin, wie ihn der Pfeil rechnet: weiter, bremsen, fallen
        Vec3 pos = from;
        Vec3 v = thrown.getDeltaMovement();
        while (pos.distanceTo(from) < distance) {
            pos = pos.add(v);
            v = v.scale(0.99).subtract(0.0, kind.gravity, 0.0);
        }
        thrown.setPos(pos);
        thrown.setDeltaMovement(v);
        thrown.setYRot((float) (Math.atan2(v.x, v.z) * 180.0 / Math.PI));
        thrown.setXRot((float) (Math.atan2(v.y, v.horizontalDistance()) * 180.0 / Math.PI));
        thrown.yRotO = thrown.getYRot();
        thrown.xRotO = thrown.getXRot();
        thrown.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(thrown);
        KingdomsAtWar.LOGGER.info("[Showcase] {} hingestellt bei {} (Flug {})", kind, pos, v);
        return thrown;
    }

    /** Die Kamera neben die Waffe: {@code side} Blöcke seitlich der Flugbahn (etwas von hinten), {@code up} darüber, mit Blick auf sie. */
    private static void beside(ServerPlayer player, ThrownWeaponEntity thrown, double side, double up) {
        Vec3 at = thrown.position();
        Vec3 dir = thrown.getDeltaMovement().multiply(1.0, 0.0, 1.0);
        dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
        Vec3 right = new Vec3(dir.z, 0.0, -dir.x);
        hover(player, at.add(right.scale(side)).add(dir.scale(-side * 0.35)).add(0.0, up, 0.0), at);
    }

    /**
     * Der Ritter wirft eine Waffe dieser Art auf {@code target}: Die Welt hält an, die Waffe hängt {@code distance} Blöcke weit auf ihrer
     * Bahn, und die Kamera schaut von der Seite ({@code side} Blöcke neben der Flugbahn, {@code up} darüber) auf sie. Danach fliegt
     * sie weiter.
     */
    private static void flight(Deque<Step> steps, Vec3[] base, Mob[] knight, ThrowingWeaponItem.Kind kind, java.util.function.Supplier<Vec3> target,
            double distance, String shot, double side, double up) {
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            clear(level, base[0]);
            park(player(any), base[0]);
            knight[0].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Knights.weapon(kind).get()));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(any -> any.getServer().tickRateManager().setFrozen(true)));
        steps.add(Step.frozen());
        steps.add(Step.server(any -> beside(player(any), pose(any.getServer().overworld(), knight[0], kind, target.get(), distance), side, up)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> {
            for (ThrownWeaponEntity thrown : minecraft.level.getEntitiesOfClass(ThrownWeaponEntity.class, new AABB(base[0], base[0]).inflate(30.0))) {
                KingdomsAtWar.LOGGER.info("[Showcase] beim Zuschauer: {} bei {} (Kamera {})", thrown.kind(), thrown.position(), minecraft.player.getEyePosition());
            }
        }));
        steps.add(Step.screenshot(shot));
        steps.add(Step.thaw());
    }
}
