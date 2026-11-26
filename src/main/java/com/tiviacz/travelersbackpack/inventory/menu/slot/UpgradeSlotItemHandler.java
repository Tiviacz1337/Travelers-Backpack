package com.tiviacz.travelersbackpack.inventory.menu.slot;

import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class UpgradeSlotItemHandler<T extends UpgradeBase<?>> extends SlotItemHandler implements ShiftDirectionProvider<T> {
    private final T upgradeParent;

    public UpgradeSlotItemHandler(T upgradeParent, IItemHandler itemHandler, int index, int xPosition, int yPosition) {
        super(itemHandler, index, xPosition, yPosition);
        this.upgradeParent = upgradeParent;
    }

    @Override
    public T getUpgradeParent() {
        return this.upgradeParent;
    }
}