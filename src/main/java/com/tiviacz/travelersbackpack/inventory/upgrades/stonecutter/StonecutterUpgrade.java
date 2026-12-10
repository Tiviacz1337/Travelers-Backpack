package com.tiviacz.travelersbackpack.inventory.upgrades.stonecutter;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import com.tiviacz.travelersbackpack.client.screens.widgets.WidgetBase;
import com.tiviacz.travelersbackpack.components.BackpackContainerContents;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.UpgradeManager;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.menu.slot.UpgradeSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.upgrades.IMoveSelector;
import com.tiviacz.travelersbackpack.inventory.upgrades.Point;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import net.minecraft.core.NonNullList;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class StonecutterUpgrade extends UpgradeBase<StonecutterUpgrade> implements IMoveSelector {
    private final ItemStackHandler stonecutterHandler;
    private final Supplier<Level> level;
    private final ResultContainer resultContainer;
    private List<RecipeHolder<StonecutterRecipe>> recipes;
    private final Slot resultSlot;
    private ItemStack input = ItemStack.EMPTY;
    private int selectedRecipeIndex = -1;
    private long lastSoundTime;
    private Runnable slotUpdateListener = () -> {
    };

    public StonecutterUpgrade(UpgradeManager manager, int dataHolderSlot, NonNullList<ItemStack> stonecutterHandler, int selectedIndex) {
        super(manager, dataHolderSlot, new Point(93, 105));
        this.stonecutterHandler = createHandler(stonecutterHandler);
        this.level = () -> getWrapper().getLevel();
        this.selectedRecipeIndex = selectedIndex;
        this.recipes = new ArrayList<>();
        this.input = ItemStack.EMPTY;
        this.slotUpdateListener = () -> {};
        this.resultContainer = new ResultContainer();
        this.resultSlot = new StonecutterResultSlot<>(this, this.resultContainer, 0, 55, 23) {
            @Override
            public void onTake(Player player, ItemStack carried) {
                carried.onCraftedBy(player.level(), player, carried.getCount());
                StonecutterUpgrade.this.resultContainer.awardUsedRecipes(player, this.getRelevantItems());
                ItemStack remaining = StonecutterUpgrade.this.stonecutterHandler.extractItem(0, 1, false);
                if(!remaining.isEmpty()) {
                    StonecutterUpgrade.this.setupResultSlot(StonecutterUpgrade.this.selectedRecipeIndex);
                }
                getWrapper().getContainerLevelAccess().ifPresent(access -> access.execute((level, pos) -> {
                    long gameTime = level.getGameTime();
                    if(lastSoundTime != gameTime) {
                        level.playSound(null, pos, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 1.0F);
                        lastSoundTime = gameTime;
                    }
                }));
                super.onTake(player, carried);
            }

            private List<ItemStack> getRelevantItems() {
                return List.of(StonecutterUpgrade.this.stonecutterHandler.getStackInSlot(0));
            }
        };

        ItemStack slotStack = this.stonecutterHandler.getStackInSlot(0);
        if(!slotStack.isEmpty()) {
            this.slotsChanged(slotStack);
            if(this.isValidRecipeIndex(this.selectedRecipeIndex)) {
                this.setupResultSlot(this.selectedRecipeIndex);
            }
        }
    }

    public void registerUpdateListener(Runnable slotUpdateListener) {
        this.slotUpdateListener = slotUpdateListener;
    }

    public void syncClient(ItemStack backpack) {
        int slot = getDataHolderSlot();
        BackpackContainerContents contents = backpack.get(ModDataComponents.UPGRADES);
        if(contents == null) return;
        if(slot >= contents.getItems().size()) return;
        ItemStack stack = contents.getItems().get(slot);
        this.selectedRecipeIndex = stack.getOrDefault(ModDataComponents.INDEX, -1);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public WidgetBase<BackpackScreen> createWidget(BackpackScreen screen, int x, int y) {
        return new StonecutterWidget(screen, this, new Point(screen.getGuiLeft() + x, screen.getGuiTop() + y));
    }

    @Override
    public List<Pair<Integer, Integer>> getUpgradeSlotsPosition(int x, int y) {
        List<Pair<Integer, Integer>> positions = new ArrayList<>();
        positions.add(Pair.of(x + 7, y + 23));
        positions.add(Pair.of(x + 55, y + 23));
        return positions;
    }

    @Override
    public List<? extends Slot> getUpgradeSlots(BackpackBaseMenu menu, BackpackWrapper wrapper, int x, int y) {
        List<Slot> slots = new ArrayList<>();
        slots.add(new UpgradeSlotItemHandler<>(this, this.stonecutterHandler, 0, x + 7, y + 23));
        this.resultSlot.x = x + 55;
        this.resultSlot.y = y + 23;
        slots.add(this.resultSlot);
        return slots;
    }

    public void setSlotChanged(ItemStack dataHolderStack, int index, ItemStack stack) {
        dataHolderStack.update(ModDataComponents.BACKPACK_CONTAINER, new BackpackContainerContents(1), new BackpackContainerContents.Slot(index, stack), BackpackContainerContents::updateSlot);
    }

    private ItemStackHandler createHandler(NonNullList<ItemStack> stacks) {
        return new ItemStackHandler(stacks) {
            @Override
            protected void onContentsChanged(int slot) {
                updateDataHolderUnchecked(dataHolderStack -> setSlotChanged(dataHolderStack, slot, getStackInSlot(slot)));

                StonecutterUpgrade.this.slotsChanged(getStackInSlot(slot));
                StonecutterUpgrade.this.slotUpdateListener.run();
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return BackpackSlotItemHandler.isItemValid(stack);
            }
        };
    }

    public void slotsChanged(ItemStack slotStack) {
        if(!slotStack.is(this.input.getItem())) {
            this.input = slotStack.copy();
            this.setupRecipeList(slotStack);
        }
    }

    public boolean hasInputItem() {
        return !this.stonecutterHandler.getStackInSlot(0).isEmpty() && !this.recipes.isEmpty();
    }

    private void setupRecipeList(ItemStack item) {
        this.resultSlot.set(ItemStack.EMPTY);
        Level level = this.level.get();
        if(!item.isEmpty() && level != null) {
            this.recipes = level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, new SingleRecipeInput(item), level);

            //Display result of selected recipe from data holder
            if(this.isValidRecipeIndex(this.selectedRecipeIndex) && this.resultSlot.getItem().isEmpty()) {
                this.setupResultSlot(this.selectedRecipeIndex);
            }
        } else {
            if(level == null) {
                this.input = ItemStack.EMPTY;
            }
            this.recipes = new ArrayList<>();
        }
    }

    public List<RecipeHolder<StonecutterRecipe>> getRecipes() {
        return this.recipes;
    }

    public int getNumRecipes() {
        return this.recipes.size();
    }

    public int getSelectedRecipeIndex() {
        return this.selectedRecipeIndex;
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if(this.selectedRecipeIndex == buttonId) {
            return false;
        }

        if(this.isValidRecipeIndex(buttonId)) {
            this.selectedRecipeIndex = buttonId;
            this.setupResultSlot(buttonId);
            updateDataHolderUnchecked(ModDataComponents.INDEX.get(), buttonId);
            return true;
        }
        return false;
    }

    private boolean isValidRecipeIndex(int buttonId) {
        return buttonId >= 0 && buttonId < this.recipes.size();
    }

    public void setupResultSlot(int index) {
        if (!this.recipes.isEmpty() && this.isValidRecipeIndex(index)) {
            RecipeHolder<StonecutterRecipe> recipeholder = this.recipes.get(index);
            ItemStack itemstack = recipeholder.value().assemble(new SingleRecipeInput(this.stonecutterHandler.getStackInSlot(0)), this.level.get().registryAccess());
            if (itemstack.isItemEnabled(this.level.get().enabledFeatures())) {
                this.resultContainer.setRecipeUsed(recipeholder);
                this.resultSlot.set(itemstack);
            } else {
                this.resultSlot.set(ItemStack.EMPTY);
            }
        } else {
            this.resultSlot.set(ItemStack.EMPTY);
        }

        //this.broadcastChanges();
    }
}