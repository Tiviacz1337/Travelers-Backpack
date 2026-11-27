package com.tiviacz.travelersbackpack.inventory.upgrades.anvil;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import com.tiviacz.travelersbackpack.client.screens.widgets.WidgetBase;
import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.init.ModItems;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.UpgradeManager;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.menu.slot.UpgradeSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.upgrades.Point;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.items.upgrades.AnvilUpgradeItem;
import com.tiviacz.travelersbackpack.util.NbtHelper;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AnvilUpgrade extends UpgradeBase<AnvilUpgrade> {
    protected static final int SLOT_INPUT = 0;
    protected static final int SLOT_ADDITION = 1;
    public static final int TOO_EXPENSIVE_COST = 40;
    private final ItemStackHandler items;
    private final ResultContainer resultSlots = new ResultContainer();
    private final AnvilResultSlot resultSlot;
    private ItemStack lastInput;
    private String itemName = "";
    private int cost;
    private int repairItemCountCost;

    public AnvilUpgrade(UpgradeManager manager, int dataHolderSlot, NonNullList<ItemStack> anvilContents) {
        super(manager, dataHolderSlot, new Point(108, 92));
        this.lastInput = anvilContents.get(SLOT_INPUT).copy();
        this.items = createHandler(anvilContents);
        this.resultSlot = new AnvilResultSlot(this, this.resultSlots, 0, 85, 42);
        createResult();
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public WidgetBase<BackpackScreen> createWidget(BackpackScreen screen, int x, int y) {
        return new AnvilWidget(screen, this, new Point(screen.getGuiLeft() + x, screen.getGuiTop() + y));
    }

    @Override
    public List<Pair<Integer, Integer>> getUpgradeSlotsPosition(int x, int y) {
        List<Pair<Integer, Integer>> positions = new ArrayList<>();
        positions.add(Pair.of(x + 7, y + 42));
        positions.add(Pair.of(x + 46, y + 42));
        positions.add(Pair.of(x + 85, y + 42));
        return positions;
    }

    @Override
    public List<Slot> getUpgradeSlots(BackpackBaseMenu menu, BackpackWrapper wrapper, int x, int y) {
        List<Slot> slots = new ArrayList<>();
        slots.add(new UpgradeSlotItemHandler<>(this, this.items, SLOT_INPUT, x + 7, y + 42));
        slots.add(new UpgradeSlotItemHandler<>(this, this.items, SLOT_ADDITION, x + 46, y + 42));
        this.resultSlot.x = x + 85;
        this.resultSlot.y = y + 42;
        slots.add(this.resultSlot);
        return slots;
    }

    public void setSlotChanged(ItemStack dataHolderStack, int index, ItemStack stack) {
        NbtHelper.update(dataHolderStack, ModDataHelper.BACKPACK_CONTAINER, 2, index, stack);
    }

    private ItemStackHandler createHandler(NonNullList<ItemStack> stacks) {
        return new ItemStackHandler(stacks) {
            @Override
            protected void onContentsChanged(int slot) {
                if(slot == SLOT_INPUT) {
                    if(!ItemStack.matches(lastInput, getStackInSlot(slot))) {
                        itemName = "";
                    }
                    lastInput = getStackInSlot(slot).copy();
                }
                updateDataHolderUnchecked(dataHolderStack -> setSlotChanged(dataHolderStack, slot, getStackInSlot(slot)));
                createResult();
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return BackpackSlotItemHandler.isItemValid(stack);
            }
        };
    }

    public ItemStack getStack(int slot) {
        return this.items.getStackInSlot(slot).copy();
    }

    public void setStack(int slot, ItemStack stack) {
        this.items.setStackInSlot(slot, stack);
    }

    public void createResult() {
        Player player = getPlayer();
        boolean instabuild = player != null && player.getAbilities().instabuild;
        ItemStack input = getStack(SLOT_INPUT);
        this.cost = 1;
        int price = 0;
        int repairCost = 0;
        int namingCost = 0;

        if(input.isEmpty()) {
            resetResult();
            return;
        }

        ItemStack result = input.copy();
        ItemStack addition = getStack(SLOT_ADDITION);
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(result);
        repairCost += input.getBaseRepairCost() + (addition.isEmpty() ? 0 : addition.getBaseRepairCost());
        this.repairItemCountCost = 0;
        boolean isBook = false;

        if(!addition.isEmpty()) {
            isBook = addition.is(Items.ENCHANTED_BOOK) && !EnchantedBookItem.getEnchantments(addition).isEmpty();

            if(result.isDamageableItem() && result.getItem().isValidRepairItem(input, addition)) {
                int repairAmount = Math.min(result.getDamageValue(), result.getMaxDamage() / 4);
                if(repairAmount <= 0) {
                    resetResult();
                    return;
                }

                int count;
                for(count = 0; repairAmount > 0 && count < addition.getCount(); count++) {
                    result.setDamageValue(result.getDamageValue() - repairAmount);
                    price++;
                    repairAmount = Math.min(result.getDamageValue(), result.getMaxDamage() / 4);
                }
                this.repairItemCountCost = count;
            } else {
                if(!isBook && (!result.is(addition.getItem()) || !result.isDamageableItem())) {
                    resetResult();
                    return;
                }

                if(result.isDamageableItem() && !isBook) {
                    int inputDurability = input.getMaxDamage() - input.getDamageValue();
                    int additionDurability = addition.getMaxDamage() - addition.getDamageValue() + result.getMaxDamage() * 12 / 100;
                    int damage = Math.max(0, result.getMaxDamage() - (inputDurability + additionDurability));
                    if(damage < result.getDamageValue()) {
                        result.setDamageValue(damage);
                        price += 2;
                    }
                }

                Map<Enchantment, Integer> additionEnchantments = EnchantmentHelper.getEnchantments(addition);
                boolean anyCompatible = false;
                boolean anyIncompatible = false;

                for(Enchantment enchantment : additionEnchantments.keySet()) {
                    if(enchantment == null) {
                        continue;
                    }
                    int currentLevel = enchantments.getOrDefault(enchantment, 0);
                    int level = additionEnchantments.get(enchantment);
                    level = currentLevel == level ? level + 1 : Math.max(level, currentLevel);
                    boolean canApply = enchantment.canEnchant(input) || instabuild || input.is(Items.ENCHANTED_BOOK);

                    for(Enchantment other : enchantments.keySet()) {
                        if(other != enchantment && !enchantment.isCompatibleWith(other)) {
                            canApply = false;
                            price++;
                        }
                    }

                    if(!canApply) {
                        anyIncompatible = true;
                        continue;
                    }

                    anyCompatible = true;
                    level = Math.min(level, enchantment.getMaxLevel());
                    enchantments.put(enchantment, level);
                    int fee = switch(enchantment.getRarity()) {
                        case COMMON -> 1;
                        case UNCOMMON -> 2;
                        case RARE -> 4;
                        case VERY_RARE -> 8;
                    };
                    if(isBook) {
                        fee = Math.max(1, fee / 2);
                    }
                    price += fee * level;
                    if(input.getCount() > 1) {
                        price = TOO_EXPENSIVE_COST;
                    }
                }

                if(anyIncompatible && !anyCompatible) {
                    resetResult();
                    return;
                }
            }
        }

        if(!Util.isBlank(this.itemName)) {
            if(!this.itemName.equals(input.getHoverName().getString())) {
                namingCost = 1;
                price += namingCost;
                result.setHoverName(Component.literal(this.itemName));
            }
        } else if(input.hasCustomHoverName()) {
            namingCost = 1;
            price += namingCost;
            result.resetHoverName();
        }

        if(isBook && !result.isBookEnchantable(addition)) {
            result = ItemStack.EMPTY;
        }

        this.cost = repairCost + price;
        if(price <= 0) {
            result = ItemStack.EMPTY;
        }

        if(namingCost == price && namingCost > 0 && this.cost >= TOO_EXPENSIVE_COST) {
            this.cost = TOO_EXPENSIVE_COST - 1;
        }

        if(this.cost >= TOO_EXPENSIVE_COST && !instabuild) {
            result = ItemStack.EMPTY;
        }

        if(!result.isEmpty()) {
            int baseRepairCost = Math.max(result.getBaseRepairCost(), addition.isEmpty() ? 0 : addition.getBaseRepairCost());
            if(namingCost != price || namingCost == 0) {
                baseRepairCost = AnvilMenu.calculateIncreasedRepairCost(baseRepairCost);
            }
            result.setRepairCost(baseRepairCost);
            EnchantmentHelper.setEnchantments(enchantments, result);
        }

        this.resultSlots.setItem(0, result);
    }

    public void resetResult() {
        this.resultSlots.setItem(0, ItemStack.EMPTY);
        this.cost = 0;
    }

    public boolean mayPickup(Player player) {
        return player != null && (player.getAbilities().instabuild || player.experienceLevel >= this.cost) && this.cost > 0;
    }

    public void onTake(Player player, ItemStack stack) {
        int repairCount = this.repairItemCountCost;

        if(!player.getAbilities().instabuild) {
            player.giveExperienceLevels(-this.cost);
        }

        float breakChance = ForgeHooks.onAnvilRepair(player, stack, getStack(SLOT_INPUT), getStack(SLOT_ADDITION));

        setStack(SLOT_INPUT, ItemStack.EMPTY);
        if(repairCount > 0) {
            ItemStack addition = getStack(SLOT_ADDITION);
            if(!addition.isEmpty() && addition.getCount() > repairCount) {
                addition.shrink(repairCount);
                setStack(SLOT_ADDITION, addition);
            } else {
                setStack(SLOT_ADDITION, ItemStack.EMPTY);
            }
        } else {
            setStack(SLOT_ADDITION, ItemStack.EMPTY);
        }

        this.cost = 0;

        if(player instanceof ServerPlayer serverPlayer) {
            boolean destroyed = !player.getAbilities().instabuild && damageAnvil(serverPlayer, breakChance);
            serverPlayer.level().levelEvent(destroyed ? LevelEvent.SOUND_ANVIL_BROKEN : LevelEvent.SOUND_ANVIL_USED, serverPlayer.blockPosition(), 0);

            if(destroyed) {
                BackpackWrapper wrapper = getWrapper();
                int slot = getDataHolderSlot();
                serverPlayer.server.execute(() -> destroyUpgrade(wrapper, slot, serverPlayer));
            }
        }
    }

    public boolean damageAnvil(ServerPlayer player, float breakChance) {
        ItemStack dataHolderStack = getDataHolderStack();
        if(player.getRandom().nextFloat() >= breakChance) {
            return false;
        }

        int damage = AnvilUpgradeItem.getAnvilDamage(dataHolderStack) + 1;
        if(damage >= AnvilUpgradeItem.DURABILITY) {
            return true;
        }
        updateDataHolderUnchecked(ModDataHelper.ANVIL_DAMAGE, damage);
        return false;
    }

    public static void destroyUpgrade(BackpackWrapper wrapper, int slot, ServerPlayer player) {
        ItemStack upgradeStack = wrapper.getUpgrades().getStackInSlot(slot);
        if(!(upgradeStack.getItem() instanceof AnvilUpgradeItem)) {
            return;
        }

        NonNullList<ItemStack> contents = NbtHelper.getOrDefault(upgradeStack, ModDataHelper.BACKPACK_CONTAINER, NonNullList.withSize(2, ItemStack.EMPTY));
        wrapper.getUpgrades().setStackInSlot(slot, ItemStack.EMPTY);

        for(ItemStack stack : contents) {
            if(!stack.isEmpty()) {
                player.getInventory().placeItemBackInInventory(stack.copy());
            }
        }
        player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.BLANK_UPGRADE.get()));
        wrapper.saveHandler.run();
    }

    public Player getPlayer() {
        return getWrapper().getPlayersUsing().isEmpty() ? null : getWrapper().getPlayersUsing().get(0);
    }

    public boolean setItemName(String name) {
        String filteredName = SharedConstants.filterText(name);
        if(filteredName.length() > AnvilMenu.MAX_NAME_LENGTH || filteredName.equals(this.itemName)) {
            return false;
        }
        this.itemName = filteredName;
        createResult();
        return true;
    }

    public String getItemName() {
        return this.itemName;
    }

    public ItemStack getInputStack() {
        return getStack(SLOT_INPUT);
    }

    public ItemStack getAdditionStack() {
        return getStack(SLOT_ADDITION);
    }

    public int getCost() {
        return this.cost;
    }

    public ItemStack getResult() {
        return this.resultSlots.getItem(0);
    }

    public static void setName(ServerPlayer player, int slot, String name) {
        if(player.containerMenu instanceof BackpackBaseMenu menu) {
            menu.getWrapper().getUpgradeManager().getUpgrade(AnvilUpgrade.class).ifPresent(upgrade -> {
                if(upgrade.getDataHolderSlot() == slot) {
                    upgrade.setItemName(name);
                }
            });
        }
    }
}