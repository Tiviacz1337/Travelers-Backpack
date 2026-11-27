package com.tiviacz.travelersbackpack.inventory.menu.slot;

import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.upgrades.crafting.CraftingContainerImproved;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.Collections;

public class ResultSlotExt extends ResultSlot implements PickAllPreventable {
    protected final ResultContainer inv;
    protected final BackpackWrapper wrapper;

    public ResultSlotExt(BackpackWrapper wrapper, Player player, CraftingContainerImproved matrix, ResultContainer inv, int slotIndex, int xPosition, int yPosition) {
        super(player, matrix, inv, slotIndex, xPosition, yPosition);
        this.inv = inv;
        this.wrapper = wrapper;
    }

    @Override
    public boolean mayPickup(Player player) {
        return true;
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public ItemStack remove(int amount) {
        if(this.hasItem()) {
            this.removeCount += Math.min(amount, this.getItem().getCount());
        }
        return this.getItem().copy();
    }

    @Override
    protected void onSwapCraft(int numItemsCrafted) {
        super.onSwapCraft(numItemsCrafted);
        this.inv.setItem(0, this.getItem().copy()); // https://github.com/Shadows-of-Fire/FastWorkbench/issues/62 - Vanilla's SWAP action will leak this stack here.
    }

    @Override
    public void set(ItemStack stack) {
    }

    @Override
    protected void checkTakeAchievements(ItemStack stack) {
        if(this.removeCount > 0) {
            stack.onCraftedBy(this.player.level(), this.player, this.removeCount);
            ForgeEventFactory.firePlayerCraftingEvent(this.player, stack, this.craftSlots);
        }
        this.removeCount = 0;

        Recipe<?> recipe = this.inv.getRecipeUsed();
        if(recipe != null) {
            this.player.triggerRecipeCrafted(this.inv.getRecipeUsed(), this.craftSlots.getItems());
            if(!recipe.isSpecial()) {
                this.player.awardRecipes(Collections.singleton(recipe));
            }
        }
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        this.checkTakeAchievements(stack);
        ForgeHooks.setCraftingPlayer(player);
        NonNullList<ItemStack> list;
        Recipe<CraftingContainer> recipe = (Recipe<CraftingContainer>)this.inv.getRecipeUsed();
        if(recipe != null && recipe.matches(this.craftSlots, player.level()))
            list = recipe.getRemainingItems(this.craftSlots);
        else list = ((CraftingContainerImproved)this.craftSlots).getStackList();
        ForgeHooks.setCraftingPlayer(null);

        for(int i = 0; i < list.size(); ++i) {
            ItemStack itemstack = this.craftSlots.getItem(i);
            ItemStack itemstack1 = list.get(i);

            if(!itemstack.isEmpty()) {
                this.craftSlots.removeItem(i, 1);
                itemstack = this.craftSlots.getItem(i);
            }

            if(!itemstack1.isEmpty()) {
                if(itemstack.isEmpty()) {
                    this.craftSlots.setItem(i, itemstack1);
                } else if(ItemStack.isSameItemSameTags(itemstack, itemstack1)) {
                    itemstack1.grow(itemstack.getCount());
                    this.craftSlots.setItem(i, itemstack1);
                } else if(!this.player.getInventory().add(itemstack1)) {
                    this.player.drop(itemstack1, false);
                }
            }
        }
    }

    @Override
    public ItemStack safeTake(int amount, int maxAmount, Player player) {
        if(player.level().isClientSide()) {
            return ItemStack.EMPTY;
        }
        return super.safeTake(amount, maxAmount, player);
    }

    @Override
    public ItemStack getItem() {
        if(player.level().isClientSide) return super.getItem();
        // Crafting Tweaks fakes 64x right click operations to right-click craft a stack to the "held" item, so we need to verify the recipe here.
        Recipe<CraftingContainer> recipe = (Recipe<CraftingContainer>)this.inv.getRecipeUsed();
        if(recipe != null && recipe.matches(this.craftSlots, player.level())) return super.getItem();
        return ItemStack.EMPTY;
    }
}