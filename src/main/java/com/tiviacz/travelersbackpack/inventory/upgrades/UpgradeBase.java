package com.tiviacz.travelersbackpack.inventory.upgrades;

import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.UpgradeManager;
import com.tiviacz.travelersbackpack.inventory.upgrades.filter.IFilterSlots;
import com.tiviacz.travelersbackpack.util.StacksHandlerUtils;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

public abstract class UpgradeBase<T> implements IUpgrade<T> {
    public UpgradeManager upgradeManager;
    public int dataHolderSlot;
    public Point openTabSize;

    public boolean lastTabOpened;
    public boolean lastTagSelector;

    public UpgradeBase(UpgradeManager manager, int dataHolderSlot, Point openTabSize) {
        this.upgradeManager = manager;
        this.dataHolderSlot = dataHolderSlot;
        this.openTabSize = openTabSize;
    }

    public UpgradeManager getUpgradeManager() {
        return this.upgradeManager;
    }

    public BackpackWrapper getWrapper() {
        return getUpgradeManager().getWrapper();
    }

    public int getDataHolderSlot() {
        return this.dataHolderSlot;
    }

    @Override
    public boolean isTabOpened() {
        return StacksHandlerUtils.getStackInSlot(this.upgradeManager.getUpgradesHandler(), this.dataHolderSlot).getOrDefault(ModDataComponents.TAB_OPEN, false);
    }

    public ItemStack getDataHolderStack() {
        return StacksHandlerUtils.getStackInSlot(this.upgradeManager.getUpgradesHandler(), this.dataHolderSlot);
    }

    @Override
    public Point getTabSize() {
        if(isTabOpened()) {
            if(this instanceof IFilterSlots slots) {
                int x = this.openTabSize.x();
                if(slots.getSlotsInRow() > 3) {
                    x += (slots.getSlotsInRow() - 3) * 18;
                }
                return new Point(x, this.openTabSize.y() + (18 * slots.getRows()));
            }
            return this.openTabSize;
        }
        return new Point(24, 24);
    }

    public void updateDataHolderUnchecked(Consumer<ItemStack> updater) {
        ItemStack dataHolderStack = getDataHolderStack().copy();

        //TS fix prevent
        if(dataHolderStack.isEmpty()) return;

        updater.accept(dataHolderStack);
        StacksHandlerUtils.setStackInSlot(getUpgradeManager().getUpgradesHandler(), getDataHolderSlot(), dataHolderStack);
    }

    public <D> void updateDataHolderUnchecked(DataComponentType<D> dataKey, D value) {
        ItemStack dataHolderStack = getDataHolderStack().copy();

        //TS fix prevent
        if(dataHolderStack.isEmpty()) return;

        dataHolderStack.set(dataKey, value);
        StacksHandlerUtils.setStackInSlot(getUpgradeManager().getUpgradesHandler(), getDataHolderSlot(), dataHolderStack);
    }

    public void setCooldown(int cooldown) {
        ItemStack dataHolderStack = getDataHolderStack().copy();
        dataHolderStack.set(ModDataComponents.COOLDOWN, cooldown);
        StacksHandlerUtils.setStackInSlot(getUpgradeManager().getUpgradesHandler(), getDataHolderSlot(), dataHolderStack);
    }

    public int getCooldown() {
        return getDataHolderStack().getOrDefault(ModDataComponents.COOLDOWN, 100);
    }

    public boolean hasCooldown() {
        return getDataHolderStack().has(ModDataComponents.COOLDOWN);
    }
}