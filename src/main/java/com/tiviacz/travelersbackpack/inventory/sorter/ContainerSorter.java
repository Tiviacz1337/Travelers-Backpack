package com.tiviacz.travelersbackpack.inventory.sorter;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.util.ItemStackUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ContainerSorter {
    public static final int SORT_BACKPACK = 0;
    public static final int QUICK_STACK = 1;
    public static final int TRANSFER_TO_BACKPACK = 2;
    public static final int TRANSFER_TO_PLAYER = 3;

    public static void selectSort(BackpackWrapper backpackWrapper, Player player, int button, boolean shiftPressed) {
        backpackWrapper.batchStorageUpdate(() -> {
            if(button == SORT_BACKPACK) {
                sortBackpack(backpackWrapper, player, backpackWrapper.getSortType(), shiftPressed);
            } else if(button == QUICK_STACK) {
                quickStackToBackpackNoSort(backpackWrapper, player, shiftPressed);
            } else if(button == TRANSFER_TO_BACKPACK) {
                transferToBackpackNoSort(backpackWrapper, player, shiftPressed);
            } else if(button == TRANSFER_TO_PLAYER) {
                transferToPlayer(backpackWrapper, player);
            }
        });
    }

    public static void sortBackpack(BackpackWrapper backpackWrapper, Player player, SortSelector.SortType type, boolean shiftPressed) {
        if(shiftPressed) {
            backpackWrapper.setNextSortType();
        } else {
            List<ItemStack> stacks = new ArrayList<>();
            ItemStackHandler storage = backpackWrapper.getStorage();
            for(int i = 0; i < storage.getSlots(); i++) {
                addStackWithMerge(stacks, backpackWrapper.getUnsortableSlots().contains(i) ? ItemStack.EMPTY : storage.getStackInSlot(i).copy());
            }
            if(stacks.isEmpty()) return;
            stacks.sort(SortSelector.getSortTypeComparator(stacks, type));
            int j = 0;
            for(int i = 0; i < storage.getSlots(); i++) {
                if(backpackWrapper.getUnsortableSlots().contains(i)) continue;
                storage.setStackInSlot(i, j < stacks.size() ? stacks.get(j) : ItemStack.EMPTY);
                j++;
            }
        }
    }

    public static void quickStackToBackpackNoSort(BackpackWrapper backpackWrapper, Player player, boolean shiftPressed) {
        IItemHandler playerStacks = new InvWrapper(player.getInventory());
        CustomWrapper storage = new CustomWrapper(backpackWrapper, backpackWrapper.getStorage());
        Set<Item> storedItems = new HashSet<>();
        for(int j = 0; j < storage.getSlots(); ++j) {
            ItemStack existing = storage.getStackInSlot(j);
            if(!existing.isEmpty()) storedItems.add(existing.getItem());
        }
        for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
            ItemStack playerStack = playerStacks.getStackInSlot(i);
            if(playerStack.isEmpty() || !storedItems.contains(playerStack.getItem()) || isBackpackSlot(backpackWrapper, player, i))
                continue;
            ItemStack ext = playerStacks.extractItem(i, Integer.MAX_VALUE, false);
            ext = insertWithMerge(storage, ext, 0, storage.getSlots(), false);
            if(!ext.isEmpty()) {
                playerStacks.insertItem(i, ext, false);
            }
        }
    }

    public static void transferToBackpackNoSort(BackpackWrapper backpackWrapper, Player player, boolean shiftPressed) {
        IItemHandler playerStacks = new InvWrapper(player.getInventory());
        CustomWrapper wrapper = new CustomWrapper(backpackWrapper, backpackWrapper.getStorage());
        //Run for Memory Slots
        for(Pair<Integer, Pair<ItemStack, Boolean>> pair : backpackWrapper.getMemorySlots()) {
            for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
                ItemStack playerStack = playerStacks.getStackInSlot(i);
                if(playerStack.isEmpty() || isBackpackSlot(backpackWrapper, player, i))
                    continue;
                ItemStack memorized = pair.getSecond().getFirst();
                if(pair.getSecond().getSecond() ? !ItemStackUtils.isSameItemSameTags(memorized, playerStack) : !ItemStack.isSameItem(memorized, playerStack))
                    continue;
                ItemStack ext = playerStacks.extractItem(i, Integer.MAX_VALUE, false);
                ext = wrapper.insertItem(pair.getFirst(), ext, false);
                if(!ext.isEmpty()) {
                    playerStacks.insertItem(i, ext, false);
                }
            }
        }

        //Run for Normal Slots
        for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
            ItemStack playerStack = playerStacks.getStackInSlot(i);
            if(playerStack.isEmpty() || isBackpackSlot(backpackWrapper, player, i))
                continue;
            ItemStack ext = playerStacks.extractItem(i, Integer.MAX_VALUE, false);
            ext = insertWithMerge(wrapper, ext, 0, wrapper.getSlots(), false);
            if(!ext.isEmpty()) {
                playerStacks.insertItem(i, ext, false);
            }
        }
    }

    public static void transferToPlayer(BackpackWrapper backpackWrapper, Player player) {
        IItemHandler playerStacks = new InvWrapper(player.getInventory());
        CustomWrapper wrapper = new CustomWrapper(backpackWrapper, backpackWrapper.getStorage());
        for(int i = 0; i < wrapper.getSlots(); ++i) {
            ItemStack stack = wrapper.getStackInSlot(i);
            if(stack.isEmpty()) continue;
            int amount = stack.getCount() - insertWithMerge(playerStacks, stack, 9, 36, true).getCount();
            if(amount <= 0) continue;
            ItemStack ext = wrapper.extractItem(i, amount, false);
            ext = insertWithMerge(playerStacks, ext, 9, 36, false);
            if(!ext.isEmpty()) {
                wrapper.isTransferToPlayer = true;
                wrapper.insertItem(i, ext, false);
                wrapper.isTransferToPlayer = false;
            }
        }
    }

    private static ItemStack insertWithMerge(IItemHandler handler, ItemStack stack, int start, int end, boolean simulate) {
        for(int j = start; j < end && !stack.isEmpty(); ++j) {
            if(ItemStack.isSameItemSameComponents(handler.getStackInSlot(j), stack)) {
                stack = handler.insertItem(j, stack, simulate);
            }
        }
        for(int j = start; j < end && !stack.isEmpty(); ++j) {
            if(handler.getStackInSlot(j).isEmpty()) {
                stack = handler.insertItem(j, stack, simulate);
            }
        }
        return stack;
    }

    private static boolean isBackpackSlot(BackpackWrapper backpackWrapper, Player player, int slot) {
        return backpackWrapper.getOpenContext().isItem() && slot == (backpackWrapper.getBackpackSlotIndex() == -1 ? player.getInventory().selected : backpackWrapper.getBackpackSlotIndex());
    }

    private static void addStackWithMerge(List<ItemStack> stacks, ItemStack newStack) {
        if(newStack.isEmpty()) return;
        if(newStack.isStackable() && newStack.getCount() != newStack.getMaxStackSize()) {
            for(int j = stacks.size() - 1; j >= 0; j--) {
                ItemStack oldStack = stacks.get(j);
                if(canMergeItems(newStack, oldStack)) {
                    combineStacks(newStack, oldStack);
                    if(oldStack.isEmpty() || oldStack.getCount() == 0) {
                        stacks.remove(j);
                    }
                }
            }
        }
        stacks.add(newStack);
    }

    private static void combineStacks(ItemStack stack, ItemStack stack2) {
        int maxInsertAmount = Math.min(stack.getMaxStackSize() - stack.getCount(), stack2.getCount());
        stack.grow(maxInsertAmount);
        stack2.shrink(maxInsertAmount);
    }

    private static boolean canMergeItems(ItemStack stack1, ItemStack stack2) {
        if(!stack1.isStackable() || !stack2.isStackable()) {
            return false;
        }
        if(stack1.getCount() == stack2.getMaxStackSize() || stack2.getCount() == stack2.getMaxStackSize()) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(stack1, stack2);
    }

    public static class CustomWrapper implements IItemHandlerModifiable {
        public final BackpackWrapper wrapper;
        public final ItemStackHandler parent;
        public boolean isTransferToPlayer;

        public CustomWrapper(BackpackWrapper wrapper, ItemStackHandler parent) {
            this(wrapper, parent, false);
        }

        public CustomWrapper(BackpackWrapper wrapper, ItemStackHandler parent, boolean isTransferToPlayer) {
            this.wrapper = wrapper;
            this.parent = parent;
            this.isTransferToPlayer = isTransferToPlayer;
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            parent.setStackInSlot(slot, stack);
        }

        @Override
        public int getSlots() {
            return parent.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return parent.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if(isTransferToPlayer) return parent.insertItem(slot, stack, simulate);
            if(wrapper.getMemorizedSlot(slot).isPresent()) {
                return wrapper.getMemorySlots().stream().noneMatch(pair -> {
                    if(pair.getSecond().getSecond()) {
                        return pair.getFirst() == slot && ItemStackUtils.isSameItemSameTags(pair.getSecond().getFirst(), stack);
                    } else {
                        return pair.getFirst() == slot && ItemStack.isSameItem(pair.getSecond().getFirst(), stack);
                    }
                }) ? stack : parent.insertItem(slot, stack, simulate);
            }
            return wrapper.getUnsortableSlots().contains(slot) ? stack : parent.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return wrapper.getUnsortableSlots().contains(slot) ? ItemStack.EMPTY : parent.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return parent.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return parent.isItemValid(slot, stack);
        }
    }
}