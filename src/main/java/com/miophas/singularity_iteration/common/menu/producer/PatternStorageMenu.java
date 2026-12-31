package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.AnswerSound;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/** The pattern storage: the pattern in view and, since 0.1.11.264, the whole library. */
public class PatternStorageMenu extends MachineMenu<mio_icif_pattern_storage> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, MEMORY_X = 8, MEMORY_Y = 137;
    public static final int MEMORY_SLOT = 0, LIBRARY = mio_icif_pattern_storage.MAX_PATTERNS;
    /** 0.1.11.264: button id of the first library place; id 10 + i picks pattern i. */
    public static final int PICK = 10;

    public final Value energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity()),
        currentIndex = value(mio_icif_pattern_storage::getCurrentIndex), maxIndex = value(mio_icif_pattern_storage::getStoredCount);
    /** The UU of the pattern in view in buckets: what was scanned, and (0.1.11.260) what the Replicator takes now, 0 when it cannot copy the item. */
    public final Wide currentUuCost = real(mio_icif_pattern_storage::getCurrentUuCost), price = real(mio_icif_pattern_storage::getCurrentPrice);
    /** 0.1.11.260: the EU of a copy at that price. */
    public final Wide copyEu = wide(mio_icif_pattern_storage::getCurrentCopyEu);
    private final Wide priced = wide(mio_icif_pattern_storage::pricedMask);
    /** Hidden slots carry the items with all they hold: the pattern in view and one slot for each pattern. */
    private final SimpleContainer preview = new SimpleContainer(1), library = new SimpleContainer(LIBRARY);

    public PatternStorageMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public PatternStorageMenu(int id, Inventory inventory, @Nullable mio_icif_pattern_storage machine) {
        super(mio_icif_menus.PATTERN_STORAGE_MENU_TYPE.get(), id, inventory, machine, mio_icif_pattern_storage::getItemHandler, 1);
        single(MEMORY_SLOT, MEMORY_X, MEMORY_Y, stack -> stack.getItem() instanceof mio_icif_memory);
        hidden(preview, 0);
        for (int i = 0; i < LIBRARY; i++) hidden(library, i);
        player(inventory, 160, 218);
    }

    private void hidden(SimpleContainer container, int index) {
        addSlot(new Slot(container, index, -1000, -1000) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
    }

    @Override
    protected void read() {
        super.read();
        if (blockEntity == null) return;
        copy(blockEntity.getCurrentPattern(), preview, 0);
        for (int i = 0; i < LIBRARY; i++) copy(blockEntity.getPatternItem(i), library, i);
    }

    private static void copy(ItemStack from, SimpleContainer to, int index) {
        if (!ItemStack.matches(from, to.getItem(index))) to.setItem(index, from.copy());
    }

    public ItemStack getCurrentPattern() { return preview.getItem(0).copy(); }

    /** 0.1.11.264: the pattern at that place in the library, empty past the end. */
    public ItemStack getLibraryItem(int index) { return index < 0 || index >= LIBRARY ? ItemStack.EMPTY : library.getItem(index); }

    /** 0.1.11.264: whether the Replicator can copy the pattern at that place now. */
    public boolean isPriced(int index) { return index >= 0 && index < LIBRARY && (priced.get() >>> index & 1L) != 0; }

    @Override public boolean stillValid(Player player) { return player.level().isClientSide || MachineMenuAccess.valid(player, blockEntity); }

    @Override
    protected boolean pressed(mio_icif_pattern_storage storage, Player player, int button) {
        if (player.containerMenu != this) return false;
        switch (button) {
            case 0 -> storage.previousPattern();
            case 1 -> storage.nextPattern();
            case 2 -> { return answer(player, storage.exportCurrentPattern(), mio_icif_sounds.PATTERN_WRITE); }
            case 3 -> { return answer(player, storage.importMemoryPattern(), mio_icif_sounds.PATTERN_READ); }
            default -> {
                int index = button - PICK;
                if (index < 0 || index >= storage.getStoredCount()) return false;
                storage.setCurrentIndex(index);
                return storage.getCurrentIndex() == index;
            }
        }
        return true;
    }

    /** 0.1.11.451: the crystal was written or read, or it was not. */
    private static boolean answer(Player player, boolean done, DeferredHolder<SoundEvent, SoundEvent> sound) {
        AnswerSound.play(player, done ? sound : mio_icif_sounds.UI_REJECT);
        return done;
    }
}
