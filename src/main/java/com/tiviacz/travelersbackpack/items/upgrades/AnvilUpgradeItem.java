package com.tiviacz.travelersbackpack.items.upgrades;

import com.tiviacz.travelersbackpack.components.BackpackContainerContents;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.UpgradeManager;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.anvil.AnvilUpgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.apache.commons.lang3.function.TriFunction;

import java.util.List;
import java.util.Optional;

public class AnvilUpgradeItem extends UpgradeItem {
    public static final int DURABILITY = 3;

    public AnvilUpgradeItem(Properties pProperties) {
        super(pProperties, null);
    }

    @Override
    public boolean isEnabled(FeatureFlagSet enabledFeatures) {
        return TravelersBackpackConfig.SERVER.backpackUpgrades.enableAnvilUpgrade.get() && super.isEnabled(enabledFeatures);
    }

    public static int getAnvilDamage(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.ANVIL_DAMAGE, 0);
    }

    @Override
    public boolean isBarVisible(ItemStack pStack) {
        return getAnvilDamage(pStack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack pStack) {
        return Mth.clamp(Math.round(13.0F - getAnvilDamage(pStack) * 13.0F / DURABILITY), 0, 13);
    }

    @Override
    public int getBarColor(ItemStack pStack) {
        float health = Math.max(0.0F, (float)(DURABILITY - getAnvilDamage(pStack)) / DURABILITY);
        return Mth.hsvToRgb(health / 3.0F, 1.0F, 1.0F);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        MutableComponent tooltip = Component.translatable("item.travelersbackpack.anvil_upgrade_tooltip");
        tooltip.append(CommonComponents.SPACE).append(Component.translatable("item.travelersbackpack.anvil_upgrade_destroy_tooltip"));
        tooltipComponents.add(tooltip.withStyle(ChatFormatting.BLUE));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    @Override
    public boolean requiresEquippedBackpack() {
        return false;
    }

    @Override
    public Class<? extends UpgradeBase<?>> getUpgradeClass() {
        return AnvilUpgrade.class;
    }

    @Override
    public TriFunction<UpgradeManager, Integer, ItemStack, Optional<? extends UpgradeBase<?>>> getUpgrade() {
        return (upgradeManager, dataHolderSlot, provider) -> {
            BackpackContainerContents contents = provider.getOrDefault(ModDataComponents.BACKPACK_CONTAINER.get(), new BackpackContainerContents(2));
            NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
            contents.copyInto(items);
            return Optional.of(new AnvilUpgrade(upgradeManager, dataHolderSlot, items));
        };
    }
}