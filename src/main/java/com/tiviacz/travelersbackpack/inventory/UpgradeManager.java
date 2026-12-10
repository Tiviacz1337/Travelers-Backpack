package com.tiviacz.travelersbackpack.inventory;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.tiviacz.travelersbackpack.inventory.upgrades.FilterUpgradeBase;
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

    public void detectedChange() {
        boolean needsUpdate = updateUpgrades();

        //Tag selector changes slot count
        if(updateTagSelectors()) {
            needsUpdate = true;
        }

        //Only update slots position
        List<Integer> changedTabs = updateTabs();

        if(!needsUpdate && changedTabs.isEmpty()) {
            return;
        }

        //Update menu and screen
        if(!getWrapper().getPlayersUsing().isEmpty()) {
            getWrapper().getPlayersUsing().stream().filter(player -> !player.level().isClientSide()).forEach(player -> player.containerMenu.broadcastChanges());
        }
        if(!needsUpdate && changedTabs.size() == 1) {
            getWrapper().requestMenuAndScreenUpdate(changedTabs.getFirst());
        } else {
            getWrapper().requestMenuAndScreenUpdate();
        }
    }

    public boolean updateUpgrades() {
        boolean changed = false;

        for(int slot : new ArrayList<>(this.mappedUpgrades.keySet())) {
            if(isUpgradeInvalid(slot) && invalidateUpgrade(slot)) {
                changed = true;
            }
        }

        for(UpgradeBase<?> upgrade : new ArrayList<>(this.upgrades)) {
            if(!this.mappedUpgrades.containsValue(Optional.of(upgrade))) {
                upgrade.remove();
                this.upgrades.remove(upgrade);
                changed = true;
            }
        }

        for(int slot = 0; slot < getUpgradesHandler().size(); slot++) {
            if(!this.mappedUpgrades.containsKey(slot) && applyUpgrade(slot)) {
                changed = true;
            }
        }
        return changed;
    }

    public boolean updateTagSelectors() {
        boolean changed = false;
        for(UpgradeBase<?> upgrade : this.upgrades) {
            boolean tagSelector = isTagSelector(upgrade);
            if(upgrade.lastTagSelector != tagSelector) {
                upgrade.lastTagSelector = tagSelector;
                changed = true;
            }
        }
        return changed;
    }

    public List<Integer> updateTabs() {
        List<Integer> changedTabs = new ArrayList<>();
        for(UpgradeBase<?> upgrade : this.upgrades) {
            boolean tabOpened = upgrade.isTabOpened();
            if(upgrade.lastTabOpened != tabOpened) {
                upgrade.lastTabOpened = tabOpened;
                changedTabs.add(upgrade.getDataHolderSlot());
            }
        }
        return changedTabs;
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
            if(canAddUpgrade(upgradeItem) && getWrapper().getUpgradeFilter().test(upgradeItem)) {
                upgradeItem.getUpgrade().apply(this, slot, upgradeStack).ifPresent(upgrade -> {
                    upgrade.lastTabOpened = upgrade.isTabOpened();
                    upgrade.lastTagSelector = isTagSelector(upgrade);
                    this.upgrades.add(upgrade);
                    this.mappedUpgrades.put(slot, Optional.of(upgrade));
                    atomic.set(true);
                });
            }
        }
        return atomic.get();
    }

    public boolean isTagSelector(UpgradeBase<?> upgrade) {
        return upgrade instanceof FilterUpgradeBase<?, ?> filterUpgrade && filterUpgrade.isTagSelector();
    }

    public boolean hasTickingUpgrade() {
        return this.upgrades.stream()
                .filter(upgradeBase -> upgradeBase instanceof ITickableUpgrade && upgradeBase instanceof IEnable)
                .anyMatch(upgrade -> ((IEnable)upgrade).isEnabled(upgrade));
    }
}