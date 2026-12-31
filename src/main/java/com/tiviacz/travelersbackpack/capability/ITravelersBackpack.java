package com.tiviacz.travelersbackpack.capability;

import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public interface ITravelersBackpack {
    boolean hasBackpack();

    ItemStack getBackpack();

    void updateBackpack(ItemStack stack);

    void applyComponents(DataComponentMap map);

    void equipBackpack(ItemStack stack);

    void removeWearable();

    void removeWrapper();

    void remove();

    BackpackWrapper getWrapper();

    void synchronise();

    void synchronise(DataComponentMap map);

    default List<ItemStack> getSyncedPickItems() {
        return List.of();
    }

    default void setSyncedPickItems(List<ItemStack> items) {
    }

    default void synchronisePickItems(boolean force) {
    }
}