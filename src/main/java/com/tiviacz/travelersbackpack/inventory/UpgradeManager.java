package com.tiviacz.travelersbackpack.inventory;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.upgrades.IEnable;
import com.tiviacz.travelersbackpack.inventory.upgrades.ITickableUpgrade;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.item.upgrade.UpgradeItem;
import com.tiviacz.travelersbackpack.util.StacksHandlerUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class UpgradeManager {
    public final BackpackWrapper wrapper;
    public final ItemStacksResourceHandler upgradesHandler;
    public BiMap<Integer, Optional<UpgradeBase<?>>> mappedUpgrades;
    public List<UpgradeBase<?>> upgrades = new ArrayList<>();

    //Dummy manager
    public UpgradeManager() {
        this.wrapper = BackpackWrapper.DUMMY;
        this.upgradesHandler = new ItemStacksResourceHandler(0);
        this.mappedUpgrades = HashBiMap.create();
    }

    public UpgradeManager(BackpackWrapper wrapper) {
        this.wrapper = wrapper;
        this.upgradesHandler = wrapper.getUpgrades();
        this.mappedUpgrades = HashBiMap.create();
        if(upgradesHandler != null) {
            initializeUpgrades();
        }
    }

    public BackpackWrapper getWrapper() {
        return this.wrapper;
    }

    public ItemStacksResourceHandler getUpgradesHandler() {
        return this.upgradesHandler;
    }

    public boolean hasUpgradeInSlot(int slot) {
        return this.mappedUpgrades.containsKey(slot);
    }

    public <T extends UpgradeBase<T>> Optional<T> getUpgrade(Class<T> upgradeClass) {
        return upgrades.stream()
                .filter(upgradeClass::isInstance)
                .map(upgradeClass::cast)
                .findFirst();
    }

    public boolean canAddUpgrade(UpgradeItem upgradeItem) {
        return upgrades.stream().noneMatch(u -> u.getClass().equals(upgradeItem.getUpgradeClass()));
    }

    public boolean invalidateUpgrade(int slot) {
        Optional<UpgradeBase<?>> upgrade = this.mappedUpgrades.get(slot);

        //Error - item in slot is not an upgrade, just return
        if(upgrade == null) {
            return false;
        }

        upgrade.ifPresent(upg -> {
            this.mappedUpgrades.remove(slot);
            upg.remove();
            upgrades.remove(upg);
        });
        return true;
    }

    public void initializeUpgrades() {
        for(int i = 0; i < getUpgradesHandler().size(); i++) {
            applyUpgrade(i);
        }
    }

    public void detectedChange(ItemStack previousStack, int slot) {
        boolean updatePosition = false;

        //Sync upgrades with upgrade slots
        boolean needsUpdate = updateUpgrades();

        //Update if tab changed status
        boolean changedTabStatus = getTabStatus(previousStack) != getTabStatus(StacksHandlerUtils.getStackInSlot(getUpgradesHandler(), slot));
        boolean isTagSelector = isTagSelector(StacksHandlerUtils.getStackInSlot(getUpgradesHandler(), slot), previousStack);

        //Update if tab changed status
        if(changedTabStatus || isTagSelector) {
            if(!needsUpdate && changedTabStatus) {
                updatePosition = true;
            }
            needsUpdate = true;
        }

        //Update menu and screen
        if(needsUpdate) {
            if(!getWrapper().getPlayersUsing().isEmpty()) {
                getWrapper().getPlayersUsing().stream().filter(player -> !player.level().isClientSide()).forEach(player -> player.containerMenu.broadcastChanges());
            }
            if(!updatePosition) {
                getWrapper().requestMenuAndScreenUpdate();
            } else {
                getWrapper().requestMenuAndScreenUpdate(slot);
            }
        }
    }

    //Matches active upgrades with items in upgrade slots
    //Result depends only on current slots, not on the order of changes, so client and server always end up the same
    public boolean updateUpgrades() {
        boolean changed = false;

        //Remove upgrades that are no longer in their slots
        for(int slot : new ArrayList<>(this.mappedUpgrades.keySet())) {
            if(isUpgradeInvalid(slot) && invalidateUpgrade(slot)) {
                changed = true;
            }
        }

        //Remove upgrades without slot
        for(UpgradeBase<?> upgrade : new ArrayList<>(this.upgrades)) {
            if(!this.mappedUpgrades.containsValue(Optional.of(upgrade))) {
                upgrade.remove();
                this.upgrades.remove(upgrade);
                changed = true;
            }
        }

        //Add upgrades from slots
        for(int slot = 0; slot < getUpgradesHandler().size(); slot++) {
            if(!this.mappedUpgrades.containsKey(slot) && applyUpgrade(slot)) {
                changed = true;
            }
        }
        return changed;
    }

    public boolean isUpgradeInvalid(int slot) {
        Optional<UpgradeBase<?>> upgrade = this.mappedUpgrades.get(slot);
        if(upgrade == null || upgrade.isEmpty()) {
            return false;
        }
        if(slot >= getUpgradesHandler().size()) {
            return true;
        }
        ItemStack upgradeStack = StacksHandlerUtils.getStackInSlot(getUpgradesHandler(), slot);
        return !(upgradeStack.getItem() instanceof UpgradeItem upgradeItem) || !upgrade.get().getClass().equals(upgradeItem.getUpgradeClass());
    }

    public boolean applyUpgrade(int slot) {
        AtomicBoolean atomic = new AtomicBoolean(false);
        ItemStack upgradeStack = StacksHandlerUtils.getStackInSlot(getUpgradesHandler(), slot);
        if(upgradeStack.getItem() instanceof UpgradeItem upgradeItem) {
            if(canAddUpgrade(upgradeItem)) {
                upgradeItem.getUpgrade().apply(this, slot, upgradeStack).ifPresent(upgrade -> {
                    this.upgrades.add(upgrade);
                    this.mappedUpgrades.put(slot, Optional.of(upgrade));
                    atomic.set(true);
                });
            }
        }
        return atomic.get();
    }

    public boolean getTabStatus(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.TAB_OPEN, false);
    }

    public boolean isTagSelector(ItemStack current, ItemStack tracker) {
        return isTagSelector(current) ^ isTagSelector(tracker);
    }

    public boolean isTagSelector(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.FILTER_SETTINGS, List.of(1, 0, 1)).get(1) == 2;
    }

    public boolean hasTickingUpgrade() {
        return this.upgrades.stream()
                .filter(upgradeBase -> upgradeBase instanceof ITickableUpgrade && upgradeBase instanceof IEnable)
                .anyMatch(upgrade -> ((IEnable)upgrade).isEnabled(upgrade));
    }
}