package com.tiviacz.travelersbackpack.items.upgrades;

import com.tiviacz.travelersbackpack.components.BackpackContainerContents;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.UpgradeManager;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.stonecutter.StonecutterUpgrade;
import net.minecraft.core.NonNullList;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.function.TriFunction;

import java.util.Optional;

public class StonecutterUpgradeItem extends UpgradeItem {
    public StonecutterUpgradeItem(Properties pProperties) {
        super(pProperties, "stonecutter_upgrade");
    }

    @Override
    public boolean isEnabled(FeatureFlagSet enabledFeatures) {
        return TravelersBackpackConfig.SERVER.backpackUpgrades.enableStonecutterUpgrade.get() && super.isEnabled(enabledFeatures);
    }

    @Override
    public Class<? extends UpgradeBase<?>> getUpgradeClass() {
        return StonecutterUpgrade.class;
    }

    @Override
    public boolean requiresEquippedBackpack() {
        return false;
    }

    @Override
    public TriFunction<UpgradeManager, Integer, ItemStack, Optional<? extends UpgradeBase<?>>> getUpgrade() {
        return (upgradeManager, dataHolderSlot, provider) -> {
            BackpackContainerContents contents = provider.getOrDefault(ModDataComponents.BACKPACK_CONTAINER, new BackpackContainerContents(1));
            NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
            if(!contents.getItems().isEmpty()) {
                items.set(0, contents.getItems().get(0).copy());
            }
            int selectedIndex = provider.getOrDefault(ModDataComponents.INDEX, -1);
            return Optional.of(new StonecutterUpgrade(upgradeManager, dataHolderSlot, items, selectedIndex));
        };
    }
}