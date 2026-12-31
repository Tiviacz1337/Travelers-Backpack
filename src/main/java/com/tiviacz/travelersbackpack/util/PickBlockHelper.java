package com.tiviacz.travelersbackpack.util;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.capability.ITravelersBackpack;
import com.tiviacz.travelersbackpack.components.BackpackContainerContents;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class PickBlockHelper {
    public static boolean shouldPickFromBackpack(@Nullable Player player, boolean isCreative, Inventory inventory, ItemStack target) {
        return !isCreative && inventory.findSlotMatchingItem(target) == -1 && canPickFromBackpack(player, inventory, target);
    }

    public static boolean canPickFromBackpack(@Nullable Player player, Inventory inventory, ItemStack target) {
        if(player == null || target.isEmpty() || !AttachmentUtils.isWearingBackpack(player)) {
            return false;
        }
        if(player.level() != null && !target.isItemEnabled(player.level().enabledFeatures())) {
            return false;
        }
        if(!canSwapHotbarItemIntoBackpack(inventory)) {
            return false;
        }
        return hasMatchingItem(player, target);
    }

    public static boolean canSwapHotbarItemIntoBackpack(Inventory inventory) {
        int hotbarSlot = inventory.getSuitableHotbarSlot();
        ItemStack pickResult = inventory.getItem(hotbarSlot);
        if(pickResult.isEmpty()) {
            return true;
        }
        if(!TravelersBackpackConfig.serverSpec.isLoaded()) {
            return true;
        }
        return BackpackSlotItemHandler.isItemValid(pickResult);
    }

    public static boolean hasMatchingItem(@Nullable Player player, ItemStack target) {
        if(player == null || target.isEmpty()) {
            return false;
        }
        if(TravelersBackpack.enableIntegration()) {
            ItemStack backpack = AttachmentUtils.getWearingBackpack(player);
            return containsMatchingItem(backpack, target);
        }
        return AttachmentUtils.getAttachment(player)
                .filter(ITravelersBackpack::hasBackpack)
                .map(data -> {
                    if(player.level() != null && !player.level().isClientSide) {
                        BackpackWrapper wrapper = data.getWrapper();
                        if(wrapper != null) {
                            return containsMatchingItem(wrapper.getStorage(), target);
                        }
                        return containsMatchingItem(data.getBackpack(), target);
                    }
                    return containsMatchingItem(data.getSyncedPickItems(), target);
                })
                .orElse(false);
    }

    public static boolean containsMatchingItem(ItemStack backpack, ItemStack target) {
        if(backpack.isEmpty() || target.isEmpty()) {
            return false;
        }
        BackpackContainerContents contents = backpack.get(ModDataComponents.BACKPACK_CONTAINER.get());
        if(contents == null) {
            return false;
        }
        return containsMatchingItem(contents.getItems(), target);
    }

    public static boolean containsMatchingItem(IItemHandler handler, ItemStack target) {
        if(target.isEmpty()) {
            return false;
        }
        for(int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if(!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, target)) {
                return true;
            }
        }
        return false;
    }

    public static boolean containsMatchingItem(List<ItemStack> stacks, ItemStack target) {
        if(target.isEmpty()) {
            return false;
        }
        for(ItemStack stack : stacks) {
            if(!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, target)) {
                return true;
            }
        }
        return false;
    }

    public static List<ItemStack> collectDistinctPickItems(ItemStack backpack, @Nullable BackpackWrapper wrapper) {
        List<ItemStack> distinct = new ArrayList<>();
        if(wrapper != null && wrapper.dataLoad[BackpackWrapper.STORAGE_ID] == 1) {
            IItemHandler storage = wrapper.getStorage();
            for(int i = 0; i < storage.getSlots(); i++) {
                addIfPickableDistinct(distinct, storage.getStackInSlot(i));
            }
        } else if(!backpack.isEmpty()) {
            BackpackContainerContents contents = backpack.get(ModDataComponents.BACKPACK_CONTAINER.get());
            if(contents != null) {
                for(ItemStack stack : contents.getItems()) {
                    addIfPickableDistinct(distinct, stack);
                }
            }
        }
        return List.copyOf(distinct);
    }

    private static void addIfPickableDistinct(List<ItemStack> distinct, ItemStack stack) {
        if(stack.isEmpty() || hasNestedContainerContents(stack)) {
            return;
        }
        if(!containsMatchingItem(distinct, stack)) {
            distinct.add(stack.copyWithCount(1));
        }
    }

    private static boolean hasNestedContainerContents(ItemStack stack) {
        if(stack.has(ModDataComponents.BACKPACK_CONTAINER.get())) {
            return true;
        }
        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if(container != null && container.nonEmptyStream().findAny().isPresent()) {
            return true;
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        return bundle != null && !bundle.isEmpty();
    }

    public static boolean sameItemSet(List<ItemStack> first, List<ItemStack> second) {
        if(first.size() != second.size()) {
            return false;
        }
        for(ItemStack stack : first) {
            if(!containsMatchingItem(second, stack)) {
                return false;
            }
        }
        return true;
    }
}
