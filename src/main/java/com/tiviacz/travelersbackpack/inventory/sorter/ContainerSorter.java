package com.tiviacz.travelersbackpack.inventory.sorter;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.util.InventoryHelper;
import com.tiviacz.travelersbackpack.util.ItemStackUtils;
import com.tiviacz.travelersbackpack.util.Reference;
import com.tiviacz.travelersbackpack.util.StacksHandlerUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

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
            ItemStacksResourceHandler storage = backpackWrapper.getStorage();
            for(int i = 0; i < storage.size(); i++) {
                addStackWithMerge(stacks, backpackWrapper.getUnsortableSlots().contains(i) ? ItemStack.EMPTY : StacksHandlerUtils.getStackInSlot(storage, i));
            }
            if(stacks.isEmpty()) return;
            stacks.sort(SortSelector.getSortTypeComparator(stacks, type));
            int j = 0;
            for(int i = 0; i < storage.size(); i++) {
                if(backpackWrapper.getUnsortableSlots().contains(i)) continue;
                StacksHandlerUtils.setStackInSlot(storage, i, j < stacks.size() ? stacks.get(j) : ItemStack.EMPTY);
                j++;
            }
        }
    }

    public static void quickStackToBackpackNoSort(BackpackWrapper backpackWrapper, Player player, boolean shiftPressed) {
        ResourceHandler<ItemResource> playerStacks = VanillaContainerWrapper.of(player.getInventory());
        CustomResourceHandler storage = new CustomResourceHandler(backpackWrapper, backpackWrapper.getStorage());
        Set<Item> storedItems = new HashSet<>();
        for(int j = 0; j < storage.getSlots(); ++j) {
            ItemStack existing = storage.getStackInSlot(j);
            if(!existing.isEmpty()) storedItems.add(existing.getItem());
        }
        for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
            ItemStack playerStack = playerStacks.getResource(i).toStack(playerStacks.getAmountAsInt(i));
            if(playerStack.isEmpty() || !storedItems.contains(playerStack.getItem()) || isBackpackSlot(backpackWrapper, player, i))
                continue;
            ItemStack ext = InventoryHelper.extractItem(playerStacks, i, Integer.MAX_VALUE, false);
            ext = insertWithMerge(storage, ext, 0, storage.getSlots(), false);
            if(!ext.isEmpty()) {
                ItemUtil.insertItemReturnRemaining(playerStacks, i, ext, false, null);
            }
        }
    }

    public static void transferToBackpackNoSort(BackpackWrapper backpackWrapper, Player player, boolean shiftPressed) {
        ResourceHandler<ItemResource> playerStacks = VanillaContainerWrapper.of(player.getInventory());
        CustomResourceHandler wrapper = new CustomResourceHandler(backpackWrapper, backpackWrapper.getStorage());
        //Run for Memory Slots
        for(Pair<Integer, Pair<ItemStack, Boolean>> pair : backpackWrapper.getMemorySlots()) {
            for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
                ItemStack playerStack = playerStacks.getResource(i).toStack(playerStacks.getAmountAsInt(i));
                if(playerStack.isEmpty() || isBackpackSlot(backpackWrapper, player, i))
                    continue;
                ItemStack memorized = pair.getSecond().getFirst();
                if(pair.getSecond().getSecond() ? !ItemStackUtils.isSameItemSameTags(memorized, playerStack) : !ItemStack.isSameItem(memorized, playerStack))
                    continue;
                ItemStack ext = InventoryHelper.extractItem(playerStacks, i, Integer.MAX_VALUE, false);
                ext = ItemUtil.insertItemReturnRemaining(wrapper, pair.getFirst(), ext, false, null);
                if(!ext.isEmpty()) {
                    ItemUtil.insertItemReturnRemaining(playerStacks, i, ext, false, null);
                }
            }
        }

        //Run for Normal Slots
        for(int i = shiftPressed ? 0 : 9; i < 36; ++i) {
            ItemStack playerStack = playerStacks.getResource(i).toStack(playerStacks.getAmountAsInt(i));
            if(playerStack.isEmpty() || isBackpackSlot(backpackWrapper, player, i))
                continue;
            ItemStack ext = InventoryHelper.extractItem(playerStacks, i, Integer.MAX_VALUE, false);
            ext = insertWithMerge(wrapper, ext, 0, wrapper.getSlots(), false);
            if(!ext.isEmpty()) {
                ItemUtil.insertItemReturnRemaining(playerStacks, i, ext, false, null);
            }
        }
    }

    public static void transferToPlayer(BackpackWrapper backpackWrapper, Player player) {
        ResourceHandler<ItemResource> playerStacks = VanillaContainerWrapper.of(player.getInventory());
        CustomResourceHandler wrapper = new CustomResourceHandler(backpackWrapper, backpackWrapper.getStorage());
        for(int i = 0; i < wrapper.getSlots(); ++i) {
            ItemStack stack = wrapper.getStackInSlot(i);
            if(stack.isEmpty()) continue;
            int amount = stack.getCount() - insertWithMerge(playerStacks, stack, 9, 36, true).getCount();
            if(amount <= 0) continue;
            ItemStack ext = InventoryHelper.extractItem(wrapper, i, amount, false);
            ext = insertWithMerge(playerStacks, ext, 9, 36, false);
            if(!ext.isEmpty()) {
                wrapper.isTransferToPlayer = true;
                ItemUtil.insertItemReturnRemaining(wrapper, i, ext, false, null);
                wrapper.isTransferToPlayer = false;
            }
        }
    }

    private static ItemStack insertWithMerge(ResourceHandler<ItemResource> handler, ItemStack stack, int start, int end, boolean simulate) {
        for(int j = start; j < end && !stack.isEmpty(); ++j) {
            if(ItemStack.isSameItemSameComponents(handler.getResource(j).toStack(), stack)) {
                stack = ItemUtil.insertItemReturnRemaining(handler, j, stack, simulate, null);
            }
        }
        for(int j = start; j < end && !stack.isEmpty(); ++j) {
            if(handler.getResource(j).isEmpty()) {
                stack = ItemUtil.insertItemReturnRemaining(handler, j, stack, simulate, null);
            }
        }
        return stack;
    }

    private static boolean isBackpackSlot(BackpackWrapper backpackWrapper, Player player, int slot) {
        return backpackWrapper.getOpenContext().isItem() && slot == (backpackWrapper.getBackpackSlotIndex() == -1 ? player.getInventory().getSelectedSlot() : backpackWrapper.getBackpackSlotIndex());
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

    public static class CustomResourceHandler implements ResourceHandler<ItemResource> {
        public final BackpackWrapper wrapper;
        public final ItemStacksResourceHandler parent;
        public boolean isTransferToPlayer;

        public CustomResourceHandler(BackpackWrapper wrapper, ItemStacksResourceHandler parent) {
            this(wrapper, parent, false);
        }

        public CustomResourceHandler(BackpackWrapper wrapper, ItemStacksResourceHandler parent, boolean isTransferToPlayer) {
            this.wrapper = wrapper;
            this.parent = parent;
            this.isTransferToPlayer = isTransferToPlayer;
        }

        public ItemStack getStackInSlot(int slot) {
            return getResource(slot).toStack(getAmountAsInt(slot));
        }

        public int getSlots() {
            return size();
        }

        public void setStackInSlot(int slot, ItemStack stack) {
            parent.set(slot, ItemResource.of(stack), stack.getCount());
        }

        @Override
        public int size() {
            return parent.size();
        }

        @Override
        public ItemResource getResource(int index) {
            return parent.getResource(index);
        }

        @Override
        public long getAmountAsLong(int index) {
            return parent.getAmountAsLong(index);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return parent.getCapacityAsLong(index, resource);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return parent.isValid(index, resource);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if(isTransferToPlayer) return parent.insert(index, resource, amount, transaction);
            if(wrapper.getMemorizedSlot(index).isPresent()) {
                return wrapper.getMemorySlots().stream().noneMatch(pair -> {
                    if(pair.getSecond().getSecond()) {
                        return pair.getFirst() == index && ItemStackUtils.isSameItemSameTags(pair.getSecond().getFirst(), resource.toStack());
                    } else {
                        return pair.getFirst() == index && ItemStack.isSameItem(pair.getSecond().getFirst(), resource.toStack());
                    }
                }) ? 0 : parent.insert(index, resource, amount, transaction);
            }
            return wrapper.getUnsortableSlots().contains(index) ? 0 : parent.insert(index, resource, amount, transaction);
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return wrapper.getUnsortableSlots().contains(index) ? 0 : parent.extract(index, resource, amount, transaction);
        }
    }
}