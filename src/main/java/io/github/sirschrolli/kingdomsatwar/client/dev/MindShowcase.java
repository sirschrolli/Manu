package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Mummy;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Revenant;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Habits;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Minds;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Senses;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Vorführung der klügeren Monster (2.0): Sie hören und folgen, umzingeln, gehen um den Schild herum, werfen Steine auf den Pfeiler und lauern vor der Tür. */
final class MindShowcase {
    private MindShowcase() {}

    /** Was in jedem Bild der Folge auf dem Server geschieht. */
    private interface Script extends BiConsumer<ServerLevel, Integer> {}

    private static ServerPlayer guest;

    static void film(Deque<Step> steps, String scene) {
        Stage stage = new Stage();
        steps.add(Step.once(minecraft -> NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof Mob mob && mob.isOnFire()) {
                mob.clearFire();
            }
        })));
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> RulerShowcase.clear(level, stage)));
        switch (scene) {
            case "film_mobs_spur" -> trail(steps, stage);
            case "film_mobs_ring" -> ring(steps, stage);
            case "film_mobs_schild" -> shield(steps, stage);
            case "film_mobs_pfeiler" -> pillar(steps, stage);
            case "film_mobs_lauern" -> lurk(steps, stage);
            default -> throw new IllegalArgumentException(scene);
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static Vec3 at(Stage stage, double x, double z) {
        return new Vec3(OX + x, stage.y, OZ + z);
    }

    private static void block(ServerLevel level, Stage stage, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), state, Block.UPDATE_ALL);
    }

    private static void wall(ServerLevel level, Stage stage, int x1, int z1, int x2, int z2, int height) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = 0; y < height; y++) {
                    boolean top = y == height - 1;
                    block(level, stage, x, y, z, top ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : ((x * 5 + y * 3 + z) % 4 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
                }
            }
        }
    }

    private static void join(ServerLevel level, Stage stage, double x, double z, float yaw, Item hand, Item off) {
        guest = ShowcaseGuest.join(level, "Ritter", at(stage, x, z), yaw, new ItemStack(hand), GameType.SURVIVAL);
        guest.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        guest.setHealth(400.0f);
        guest.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
        guest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(off));
        guest.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        guest.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        guest.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
    }

    private static void face(ServerPlayer player, Vec3 to) {
        Vec3 d = to.subtract(player.position());
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
    }

    /** Der Gast geht ein Stück (Blöcke je Bild). */
    private static void stride(ServerPlayer player, Vec3 to, double step) {
        Vec3 d = to.subtract(player.position()).multiply(1.0, 0.0, 1.0);
        if (d.length() < 0.05) {
            return;
        }
        face(player, to);
        Vec3 next = player.position().add(d.normalize().scale(Math.min(step, d.length())));
        player.setPos(next.x, player.getY(), next.z);
        player.setOnGround(true);
    }

    private static Mob spawn(ServerLevel level, Stage stage, Mob mob, double x, double z, float yaw) {
        RulerShowcase.place(level, mob, at(stage, x, z), yaw, false);
        Combat.pause(mob, 100000);
        return mob;
    }

    private static Zombie revenant(ServerLevel level, int look) {
        Revenant zombie = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
        zombie.setLook(Revenant.Look.values()[look % Revenant.Look.values().length]);
        return zombie;
    }

    private static Zombie mummy(ServerLevel level, int look) {
        Mummy mummy = ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
        mummy.setLook(Mummy.Look.values()[look % Mummy.Look.values().length]);
        return mummy;
    }

    private static void record(Deque<Step> steps, String name, int frames, Script script, BiConsumer<Minecraft, Integer> camera) {
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record(name, frames, minecraft -> {
            int now = frame[0]++;
            var server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                if (guest != null) {
                    guest.setHealth(Math.max(guest.getHealth(), 300.0f));
                    guest.doTick();
                }
                script.accept(server.overworld(), now);
            });
            camera.accept(minecraft, now);
        }));
        steps.add(Step.server(level -> {
            if (guest != null) {
                ShowcaseGuest.leave(level, guest);
                guest = null;
            }
        }));
    }

    private static void view(Minecraft minecraft, Stage stage, double x, double y, double z, double tx, double ty, double tz) {
        RulerShowcase.look(minecraft, new Vec3(OX + x, stage.y + y, OZ + z), new Vec3(OX + tx, stage.y + ty, OZ + tz));
    }

    // =====================================================================================
    // Szenen
    // =====================================================================================

    /** Er rennt an der Mauer entlang und dahinter: Zwei hören ihn, einer folgt seiner Spur um die Ecke. */
    private static void trail(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            wall(level, stage, -9, 0, 4, 0, 4);
            join(level, stage, -13.0, 3.5, -90.0f, Items.IRON_SWORD, Items.TORCH);
            all.add(spawn(level, stage, revenant(level, 0), -7.0, 9.0, 0.0f));
            all.add(spawn(level, stage, mummy(level, 1), -3.0, 11.5, 30.0f));
        }));
        record(steps, "film_mobs_spur", 330, (level, frame) -> {
            Vec3[] way = {at(stage, 7.5, 3.0), at(stage, 8.0, -4.0), at(stage, -4.0, -5.0)};
            Vec3 next = frame < 78 ? way[0] : frame < 108 ? way[1] : way[2];
            stride(guest, next, 0.27);
            if (frame < 150 && frame % 9 == 0) {
                Senses.noise(level, guest, guest.position(), 14.0f);
            }
            if (frame == 160) {
                guest.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            }
        }, (minecraft, frame) -> {
            double t = Math.min(1.0, frame / 250.0);
            view(minecraft, stage, -3.0 + 3.0 * t, 9.5 + 2.0 * t, 14.0 - 2.0 * t, -2.5 + 2.0 * t, 0.2, 2.0 - 3.0 * t);
        });
    }

    /** Neun gegen einen: Sie umzingeln ihn und wechseln sich ab. */
    private static void ring(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            join(level, stage, 0.0, 1.0, 180.0f, Items.IRON_SWORD, Items.SHIELD);
            for (int i = 0; i < 8; i++) {
                Mob mob = i % 3 == 2 ? mummy(level, i) : revenant(level, i);
                all.add(spawn(level, stage, mob, i % 4 * 1.7 - 2.5, -9.5 - i / 4 * 1.6, 0.0f));
            }
        }));
        record(steps, "film_mobs_ring", 300, (level, frame) -> {
            Mob near = null;
            for (Mob mob : all) {
                if (mob.isAlive() && (near == null || mob.distanceToSqr(guest) < near.distanceToSqr(guest))) {
                    near = mob;
                }
            }
            if (near != null) {
                face(guest, near.position());
                if (frame % 24 == 12 && near.distanceTo(guest) < 3.0f) {
                    guest.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                    near.hurtServer(level, guest.damageSources().playerAttack(guest), 2.0f);
                }
            }
        }, (minecraft, frame) -> {
            double a = 0.9 + frame * 0.004;
            view(minecraft, stage, Math.cos(a) * 9.5, 8.2, 1.0 + Math.sin(a) * 9.5, 0.0, 0.2, 0.6);
        });
    }

    /** Er hält den Schild vor sich: Erst geht einer außen herum, und als sie den Schild kennen, schlägt ihn einer beiseite. */
    private static void shield(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            join(level, stage, 0.0, 1.0, 180.0f, Items.IRON_SWORD, Items.SHIELD);
            all.add(spawn(level, stage, revenant(level, 2), 0.0, -6.0, 0.0f));
        }));
        record(steps, "film_mobs_schild", 300, (level, frame) -> {
            if (frame < 150) {
                guest.setYRot(180.0f);
                guest.setYHeadRot(180.0f);
            } else if (!all.isEmpty()) {
                face(guest, all.getFirst().position());
            }
            if (frame == 150) {
                Minds.habits(guest).teach(Habits.Trick.SHIELD, level.getGameTime());
            }
            if (!guest.isUsingItem() && !guest.getCooldowns().isOnCooldown(guest.getOffhandItem())) {
                guest.startUsingItem(InteractionHand.OFF_HAND);
            }
        }, (minecraft, frame) -> view(minecraft, stage, 5.4, 2.9, 5.2, 0.0, 0.9, 0.2));
    }

    /** Er steht auf einem Pfeiler: Zwei werfen Steine, der Jagdhund verschwindet hinter der Mauer. */
    private static void pillar(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            wall(level, stage, 6, -7, 7, 0, 4);
            for (int y = 0; y < 4; y++) {
                block(level, stage, 0, y, 0, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
            join(level, stage, 0.5, 0.5, 180.0f, Items.BOW, Items.AIR);
            guest.setPos(OX + 0.5, stage.y + 4.0, OZ + 0.5);
            all.add(spawn(level, stage, revenant(level, 1), -1.0, -7.0, 0.0f));
            all.add(spawn(level, stage, mummy(level, 0), 2.0, -8.0, 0.0f));
            all.add(spawn(level, stage, ModEntities.RIFT_HOUND.get().create(level, EntitySpawnReason.COMMAND), 3.5, -5.0, 0.0f));
        }));
        record(steps, "film_mobs_pfeiler", 330, (level, frame) -> {
            guest.setPos(OX + 0.5, stage.y + 4.0, OZ + 0.5);
            guest.setOnGround(true);
            if (!all.isEmpty()) {
                face(guest, all.get(frame / 60 % 2).position());
            }
        }, (minecraft, frame) -> view(minecraft, stage, -8.6, 5.4, 6.8, 1.6, 1.4, -1.8));
    }

    /** Zwei lauern neben der Haustür. Er kommt heraus … */
    private static void lurk(Deque<Step> steps, Stage stage) {
        List<Mob> all = new ArrayList<>();
        steps.add(Step.server(level -> {
            for (int x = -3; x <= 3; x++) {
                for (int z = -9; z <= -4; z++) {
                    for (int y = 0; y <= 4; y++) {
                        boolean edge = x == -3 || x == 3 || z == -9 || z == -4;
                        boolean corner = (x == -3 || x == 3) && (z == -9 || z == -4);
                        BlockState state = y == 4 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : corner ? Blocks.OAK_LOG.defaultBlockState()
                                : edge ? (y == 0 ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState();
                        block(level, stage, x, y, z, state);
                    }
                }
            }
            for (int x : new int[] {-2, 2}) {
                block(level, stage, x, 2, -4, Blocks.GLASS_PANE.defaultBlockState());
            }
            BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
            block(level, stage, 0, 0, -4, door);
            block(level, stage, 0, 1, -4, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            block(level, stage, 0, 3, -7, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            join(level, stage, 0.5, -6.5, 0.0f, Items.IRON_SWORD, Items.AIR);
            all.add(spawn(level, stage, revenant(level, 0), 2.6, -2.4, 90.0f));
            all.add(spawn(level, stage, mummy(level, 1), -1.8, -2.3, -90.0f));
            Vec3 watch = at(stage, 0.5, -3.0);
            all.forEach(mob -> Minds.lurk(mob, guest, mob.position(), watch));
        }));
        record(steps, "film_mobs_lauern", 190, (level, frame) -> {
            if (frame == 62) {
                BlockPos pos = new BlockPos(OX, stage.y, OZ - 4);
                ((DoorBlock) Blocks.SPRUCE_DOOR).setOpen(guest, level, level.getBlockState(pos), pos, true);
            }
            if (frame > 74 && frame < 118) {
                stride(guest, at(stage, 0.5, 0.6), 0.16);
            }
        }, (minecraft, frame) -> {
            double t = Math.min(1.0, frame / 120.0);
            view(minecraft, stage, 5.6 - 1.2 * t, 3.4, 5.4 - 0.4 * t, 0.4, 0.9, -2.6 + 0.8 * t);
        });
    }
}
