package io.github.sirschrolli.kingdomsatwar.rune;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Die Runenschmiede (seit 3.6.0): links das Stück (Waffe oder Rüstungsteil), in der Mitte der Runenstein – rechts das Stück mit
 * der Rune. Nimmt man es heraus, kostet das {@link #COST} Erfahrungsstufen und den Runenstein; eine alte Rune wird ersetzt.
 */
public class RuneForgeMenu extends AbstractContainerMenu {
    public static final int ITEM = 0;
    public static final int RUNE = 1;
    public static final int RESULT = 2;
    private static final int INVENTORY = 3;
    /** Was das Einsetzen kostet (Erfahrungsstufen). */
    public static final int COST = 5;
    /** So wenig kostet es höchstens mit Runenkunde (Talentbaum, seit 3.6.2). */
    public static final int MIN_COST = 2;

    /** Was das Einsetzen diesen Helden kostet: je Punkt Runenkunde eine Stufe weniger, nie unter {@value #MIN_COST}. */
    public static int cost(Player player) {
        int rank = io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.of(player).rank(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.RUNE_LORE);
        return Math.max(MIN_COST, COST - io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.RUNE_LEVELS * rank);
    }

    // Lage der Fächer im Fenster (siehe RuneForgeScreen)
    public static final int ITEM_X = 27;
    public static final int RUNE_X = 76;
    public static final int RESULT_X = 134;
    public static final int SLOT_Y = 44;

    /** Warum nichts herauskommt (für das Fenster). */
    public enum Problem {
        NONE,
        /** Eine Waffenrune, aber kein passendes Stück (oder umgekehrt). */
        WRONG_KIND,
        /** Das Stück trägt diese Rune schon. */
        SAME_RUNE,
        /** Seit 3.6.3: Auf dem Stück liegt ein Fluch – darauf hält keine Rune, bis ein Priester ihn löst. */
        CURSED
    }

    private final ContainerLevelAccess access;
    private final Player player;
    private final Container input = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            RuneForgeMenu.this.slotsChanged(this);
        }
    };
    private final ResultContainer result = new ResultContainer();
    /** 0: nichts zu tun, sonst die Kosten (für die Anzeige im Fenster). */
    private final DataSlot cost = DataSlot.standalone();

    public RuneForgeMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public RuneForgeMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(Runes.RUNE_FORGE_MENU.get(), id);
        this.access = access;
        this.player = inventory.player;
        this.addSlot(new Slot(this.input, ITEM, ITEM_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return RuneEffects.isWeapon(stack) || RuneEffects.isArmor(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        this.addSlot(new Slot(this.input, RUNE, RUNE_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof RuneStoneItem;
            }
        });
        this.addSlot(new Slot(this.result, 0, RESULT_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return this.hasItem() && (player.hasInfiniteMaterials() || player.experienceLevel >= cost(player));
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                RuneForgeMenu.this.take(player, stack);
                super.onTake(player, stack);
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlot(this.cost);
    }

    /** Die Rune im mittleren Fach, oder null. */
    public @Nullable Rune rune() {
        return this.input.getItem(RUNE).getItem() instanceof RuneStoneItem stone ? stone.rune() : null;
    }

    public ItemStack item() {
        return this.input.getItem(ITEM);
    }

    /** Was das Herausnehmen kostet (0: nichts zu tun). */
    public int cost() {
        return this.cost.get();
    }

    /** Warum nichts herauskommt, obwohl beide Fächer belegt sind. */
    public Problem problem() {
        Rune rune = this.rune();
        ItemStack item = this.item();
        if (rune == null || item.isEmpty()) {
            return Problem.NONE;
        }
        if (io.github.sirschrolli.kingdomsatwar.curse.Curses.cursed(item)) {
            return Problem.CURSED;
        }
        if (!RuneEffects.fits(item, rune)) {
            return Problem.WRONG_KIND;
        }
        return RuneEffects.of(item) == rune ? Problem.SAME_RUNE : Problem.NONE;
    }

    /** Das Stück mit der Rune – oder nichts, wenn es nicht passt. */
    public static ItemStack forge(ItemStack item, ItemStack stone) {
        if (!(stone.getItem() instanceof RuneStoneItem rune) || !RuneEffects.fits(item, rune.rune()) || RuneEffects.of(item) == rune.rune()
                || io.github.sirschrolli.kingdomsatwar.curse.Curses.cursed(item)) {
            return ItemStack.EMPTY;
        }
        return RuneEffects.inscribe(item, rune.rune());
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.input) {
            ItemStack out = forge(this.input.getItem(ITEM), this.input.getItem(RUNE));
            this.result.setItem(0, out);
            this.cost.set(out.isEmpty() ? 0 : cost(this.player));
            this.broadcastChanges();
        }
    }

    /** Herausgenommen: Erfahrung und Runenstein sind fort, das alte Stück auch; es klingt und funkelt. */
    private void take(Player player, ItemStack stack) {
        if (!player.hasInfiniteMaterials()) {
            player.giveExperienceLevels(-cost(player));
        }
        this.input.setItem(ITEM, ItemStack.EMPTY);
        this.input.removeItem(RUNE, 1);
        Rune rune = RuneEffects.of(stack);
        this.access.execute((level, pos) -> {
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.3f);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2f, 0.8f);
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8f, 1.1f);
            if (level instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 30, 0.4, 0.3, 0.4, 0.6);
                if (rune != null) {
                    server.sendParticles(new net.minecraft.core.particles.DustParticleOptions(rune.color(), 1.1f),
                            pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 16, 0.3, 0.15, 0.3, 0.0);
                }
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, 10, 0.25, 0.05, 0.25, 0.1);
            }
        });
        if (player instanceof ServerPlayer server) {
            Achievements.grant(server, "kingdoms/runes");
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int end = INVENTORY + 36;
        if (index == RESULT) {
            if (!slot.mayPickup(player) || !this.moveItemStackTo(stack, INVENTORY, end, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, original);
        } else if (index < INVENTORY) {
            if (!this.moveItemStackTo(stack, INVENTORY, end, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof RuneStoneItem) {
            if (!this.moveItemStackTo(stack, RUNE, RUNE + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (RuneEffects.isWeapon(stack) || RuneEffects.isArmor(stack)) {
            if (!this.moveItemStackTo(stack, ITEM, ITEM + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.input));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Runes.RUNE_FORGE.get());
    }
}
