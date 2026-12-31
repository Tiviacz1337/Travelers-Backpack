package com.tiviacz.travelersbackpack.inventory;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.blockentity.BackpackBlockEntity;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import com.tiviacz.travelersbackpack.common.BackpackAbilities;
import com.tiviacz.travelersbackpack.components.*;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.init.ModItems;
import com.tiviacz.travelersbackpack.inventory.menu.AbstractBackpackMenu;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.menu.slot.ToolSlotItemHandler;
import com.tiviacz.travelersbackpack.inventory.sorter.SortSelector;
import com.tiviacz.travelersbackpack.inventory.upgrades.IEnable;
import com.tiviacz.travelersbackpack.inventory.upgrades.ITickableUpgrade;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.smelting.FurnaceUpgrade;
import com.tiviacz.travelersbackpack.inventory.upgrades.stonecutter.StonecutterUpgrade;
import com.tiviacz.travelersbackpack.inventory.upgrades.tanks.TanksUpgrade;
import com.tiviacz.travelersbackpack.items.SleepingBagItem;
import com.tiviacz.travelersbackpack.items.upgrades.TanksUpgradeItem;
import com.tiviacz.travelersbackpack.items.upgrades.UpgradeItem;
import com.tiviacz.travelersbackpack.network.ClientboundSyncItemStackPacket;
import com.tiviacz.travelersbackpack.util.ItemStackUtils;
import com.tiviacz.travelersbackpack.util.RegistryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class BackpackWrapper {
    public static final BackpackWrapper DUMMY = new BackpackWrapper(ModItems.STANDARD_TRAVELERS_BACKPACK.toStack(), OpenContext.BLOCK_ENTITY, (Level)null);

    protected ItemStack stack;
    private ItemStackHandler inventory = new ItemStackHandler(0);
    private ItemStackHandler upgrades = new ItemStackHandler(0);
    private ItemStackHandler tools = new ItemStackHandler(0);

    private UpgradeManager upgradeManager = new UpgradeManager();
    private final ArrayList<Player> playersUsing = new ArrayList<>();
    private final OpenContext openContext;
    private int tanksCapacity = 0;
    public int index = -1;

    @Nullable
    private UUID owner = null;
    private Supplier<Level> levelSupplier = () -> null;
    private Supplier<BlockPos> backpackPosSupplier = () -> null;

    //Storage, Upgrades, Tools
    //0 - off, 1 - on
    public int[] dataLoad = new int[]{1, 1, 1};
    private Predicate<UpgradeItem> upgradeFilter = AttachmentUtils.ALL_UPGRADES;
    public Runnable saveHandler = () -> {
    };
    public Runnable abilityHandler = () -> {
    };
    private boolean skipStorageSave;
    private boolean storageChanged;

    /**
     * @deprecated use getBackpackPos()
     */
    @Deprecated
    public BlockPos backpackPos;

    public static final int STORAGE_ID = 0;
    public static final int UPGRADES_ID = 1;
    public static final int TOOLS_ID = 2;

    //Equipped
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Player player) {
        this(stack, openContext, player, -1);
    }

    //Item in slot
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Player player, int index) {
        this(stack, openContext, player, player == null ? null : player.level(), AttachmentUtils.LOAD_ALL.get());
        //Index argument to disable slot with backpack
        this.index = index;
    }

    //Block Entity
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Level level) {
        this(stack, openContext, null, level, AttachmentUtils.LOAD_ALL.get());
    }

    /**
     * @deprecated use new constructors with OpenContext argument
     */
    @Deprecated
    public BackpackWrapper(ItemStack stack, int screenID, @Nullable Player player, @Nullable Level level, int index) {
        this(stack, OpenContext.fromId(screenID), player, level, AttachmentUtils.LOAD_ALL.get());
        this.loadSkippedData();
        this.index = index;
    }

    //Custom data context
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Player player, @Nullable Level level, int[] dataLoad) {
        this(stack, openContext, player, level, dataLoad, AttachmentUtils.ALL_UPGRADES);
    }

    //Custom data context with upgrade filter
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Player player, @Nullable Level level, int[] dataLoad, Predicate<UpgradeItem> upgradeFilter) {
        this.upgradeFilter = upgradeFilter;
        if(player != null) {
            addUser(player);
            setLevel(player::level);
            setBackpackPos(player::blockPosition);
        } else {
            setLevel(() -> level);
        }
        if(openContext.isEquipped() && player != null) {
            this.setBackpackOwner(player);
        }

        initializeSleepingBag(stack);
        if(!isSizeInitialized(stack)) {
            initializeSize(stack);
        }

        this.stack = stack;
        this.openContext = openContext;
        this.dataLoad = dataLoad;

        if(getLevel() == null && openContext.isBlockEntity()) {
            return;
        }
        this.loadBackpackData();
    }

    //Compatibility only
    @Deprecated
    private void loadSkippedData() {
        if(getLevel() == null && this.openContext.isBlockEntity()) {
            this.loadBackpackData();
        }
    }

    public void loadBackpackData() {
        this.loadHandlers();
        this.setBackpackTankCapacity();
        this.upgradeManager = new UpgradeManager(this);

        if(!this.stack.has(ModDataComponents.RENDER_INFO)) {
            this.setRenderInfo(RenderInfo.EMPTY.compoundTag());
        }

        if(getLevel() != null && this.dataLoad[UPGRADES_ID] == 1 && stack.has(ModDataComponents.STARTER_UPGRADES)) {
            StarterUpgrades upgrades = stack.get(ModDataComponents.STARTER_UPGRADES);
            if(upgrades != null) {
                upgrades.upgrades().forEach(this::setStarterUpgrade);
                stack.remove(ModDataComponents.STARTER_UPGRADES);
                this.upgradeManager.updateUpgrades();
            }
        }

        //Old Data Conversion (Should not run in regular case)
        if(getLevel() != null && this.dataLoad[UPGRADES_ID] == 1 && stack.has(ModDataComponents.FLUID_TANKS)) {
            ItemStack oldTanks = ModItems.TANKS_UPGRADE.toStack();
            oldTanks.set(ModDataComponents.FLUIDS, new Fluids(stack.get(ModDataComponents.FLUID_TANKS).leftFluidStack(), stack.get(ModDataComponents.FLUID_TANKS).rightFluidStack()));
            this.setStarterUpgrade(oldTanks);
            stack.remove(ModDataComponents.FLUID_TANKS);
            this.upgradeManager.updateUpgrades();
        }
    }

    //Create wrapper from the Backpack Stack
    public static BackpackWrapper fromStack(ItemStack backpackStack) {
        return new BackpackWrapper(backpackStack, OpenContext.ITEM, (Level)null);
    }

    //Create wrapper with tanks upgrade only for fluid API
    public static BackpackWrapper fromStackFluidAccess(ItemStack backpackStack) {
        return new BackpackWrapper(backpackStack, OpenContext.ITEM, null, null, AttachmentUtils.UPGRADES_ONLY.get(), upgradeItem -> upgradeItem instanceof TanksUpgradeItem);
    }

    public void setBackpackStack(ItemStack backpack) {
        this.stack = backpack;

        //Update client tanks if present
        getUpgradeManager().getUpgrade(TanksUpgrade.class).ifPresent(tanksUpgrade -> tanksUpgrade.syncClients(backpack));
        getUpgradeManager().getUpgrade(FurnaceUpgrade.class).ifPresent(furnaceUpgrade -> furnaceUpgrade.syncClient(backpack));
        getUpgradeManager().getUpgrade(StonecutterUpgrade.class).ifPresent(stonecutterUpgrade -> stonecutterUpgrade.syncClient(backpack));
        //Update Sleeping Bag after detachment
        setSleepingBagColor(backpack.getOrDefault(ModDataComponents.SLEEPING_BAG_COLOR, DyeColor.RED.getId()));
    }

    public ItemStack getBackpackStack() {
        return this.stack;
    }

    public int getBackpackSlotIndex() {
        return this.index;
    }

    public Predicate<UpgradeItem> getUpgradeFilter() {
        return this.upgradeFilter;
    }

    public boolean hasUpgradeFilter() {
        return this.upgradeFilter != AttachmentUtils.ALL_UPGRADES;
    }

    public void setBackpackOwner(Player player) {
        this.owner = player.getUUID();
    }

    @Nullable
    public Player getBackpackOwner() {
        Level level = getLevel();
        if(level == null || this.owner == null) {
            return null;
        }
        return level.getPlayerByUUID(this.owner);
    }

    public ArrayList<Player> getPlayersUsing() {
        return this.playersUsing;
    }

    public void addUser(Player player) {
        if(!this.playersUsing.contains(player)) {
            this.playersUsing.add(player);
        }
    }

    public void invalidateUser(Player player, AbstractBackpackMenu closingMenu) {
        //Client side fix to prevent breaking screen while viewing JEI recipes, can't think of other solution as of now
        if(player.level().isClientSide && player.containerMenu == closingMenu) {
            return;
        }
        if(player.containerMenu instanceof AbstractBackpackMenu menu && menu != closingMenu && menu.getWrapper() == this) {
            return;
        }
        this.playersUsing.remove(player);
    }

    public void invalidateUserDirect(Player player) {
        this.playersUsing.remove(player);
    }

    public void setLevel(Supplier<Level> levelSupplier) {
        this.levelSupplier = levelSupplier;
    }

    @Nullable
    public Level getLevel() {
        return this.levelSupplier.get();
    }

    public void setBackpackPos(Supplier<BlockPos> pos) {
        this.backpackPosSupplier = pos;
        this.backpackPos = pos.get();
    }

    @Nullable
    public BlockPos getBackpackPos() {
        return this.backpackPosSupplier.get();
    }

    public Optional<ContainerLevelAccess> getContainerLevelAccess() {
        if(getLevel() == null || getBackpackPos() == null) {
            return Optional.empty();
        } else {
            return Optional.of(ContainerLevelAccess.create(getLevel(), getBackpackPos()));
        }
    }

    public ItemStackHandler loadHandler(DataComponentType<BackpackContainerContents> data, int defaultSize, int dataId, BiFunction<NonNullList<ItemStack>, Integer, ItemStackHandler> handlerFunction) {
        if(this.stack.has(data)) {
            BackpackContainerContents contents = this.stack.get(data);
            if(contents.getItems().size() < defaultSize) {
                contents = expandContents(contents, defaultSize, this.stack, data);
            }

            NonNullList<ItemStack> stacks = NonNullList.withSize(contents.getItems().size(), ItemStack.EMPTY);
            contents.copyInto(stacks);
            return handlerFunction.apply(stacks, dataId);
        }
        return handlerFunction.apply(NonNullList.withSize(defaultSize, ItemStack.EMPTY), dataId);
    }

    public void loadHandlers() {
        if(this.dataLoad[STORAGE_ID] == 1) {
            loadStorage();
        }
        if(this.dataLoad[UPGRADES_ID] == 1) {
            loadUpgrades();
        }
        if(this.dataLoad[TOOLS_ID] == 1) {
            loadTools();
        }
    }

    public void loadStorage() {
        this.inventory = loadHandler(ModDataComponents.BACKPACK_CONTAINER.get(), getStorageSize(), STORAGE_ID, this::createHandler);
    }

    public void loadUpgrades() {
        this.upgrades = loadHandler(ModDataComponents.UPGRADES.get(), getUpgradesSize(), UPGRADES_ID, this::createUpgradeHandler);
    }

    public void loadTools() {
        this.tools = loadHandler(ModDataComponents.TOOLS_CONTAINER.get(), getToolSize(), TOOLS_ID, this::createHandler);
    }

    public void loadAdditionally(int type) {
        //Load handler additionally if not loaded in artificial wrapper
        if(dataLoad[type] == 0) {
            if(type == STORAGE_ID) loadStorage();
            if(type == UPGRADES_ID) loadUpgrades();
            if(type == TOOLS_ID) loadTools();
            dataLoad[type] = 1;
        }
    }

    public BackpackContainerContents expandContents(BackpackContainerContents contents, int size, ItemStack backpack, DataComponentType type) {
        if(contents.getItems().size() < size) {
            List<ItemStack> oldItems = contents.getItems();
            //Populate expanded items list with empty stacks
            ArrayList<ItemStack> itemList = new ArrayList<>(Collections.nCopies(size, ItemStack.EMPTY));

            for(int i = 0; i < oldItems.size(); i++) {
                if(!oldItems.get(i).isEmpty()) {
                    itemList.set(i, oldItems.get(i));
                }
            }
            //Expanded items
            BackpackContainerContents expandedContents = BackpackContainerContents.fromItems(size, itemList);
            backpack.set(type, expandedContents);
            return expandedContents;
        }
        return contents;
    }

    public void setStarterUpgrade(ItemStack upgrade) {
        if(upgrade.getItem().isEnabled(this.getLevel().enabledFeatures())) {
            for(int i = 0; i < this.upgrades.getSlots(); i++) {
                if(this.upgrades.getStackInSlot(i).isEmpty()) {
                    this.upgrades.setStackInSlot(i, upgrade);

                    if(upgrade.getItem() instanceof TanksUpgradeItem) {
                        this.updateRenderInfo(TanksUpgradeItem::writeToRenderData);
                    }
                    break;
                }
            }
        }
    }

    public int getStorageSize() {
        return this.stack.getOrDefault(ModDataComponents.STORAGE_SLOTS, Tiers.LEATHER.getStorageSlots());
    }

    public int getUpgradesSize() {
        return this.stack.getOrDefault(ModDataComponents.UPGRADE_SLOTS, Tiers.LEATHER.getUpgradeSlots());
    }

    public int getToolSize() {
        return this.stack.getOrDefault(ModDataComponents.TOOL_SLOTS, Tiers.LEATHER.getToolSlots());
    }

    public StorageAccessWrapper getStorageForInputOutput() {
        return new StorageAccessWrapper(this, getStorage());
    }

    public StorageAccessWrapper getStorageForInputOutput(boolean shouldSkipVoiding) {
        return new StorageAccessWrapper(this, getStorage(), shouldSkipVoiding);
    }

    public ItemStackHandler getStorage() {
        return this.inventory;
    }

    public ItemStackHandler getUpgrades() {
        return this.upgrades;
    }

    public ItemStackHandler getTools() {
        return this.tools;
    }

    public UpgradeManager getUpgradeManager() {
        return this.upgradeManager;
    }

    @Nullable
    public RegistryAccess getRegistriesAccess() {
        if(this.getLevel() != null) {
            return this.getLevel().registryAccess();
        }
        if(!playersUsing.isEmpty() && playersUsing.get(0).level().registryAccess() != null) {
            return playersUsing.get(0).level().registryAccess();
        }
        if(RegistryHelper.getRegistryAccess().isPresent()) {
            return RegistryHelper.getRegistryAccess().get();
        }
        return null;
    }

    public <T extends UpgradeBase<T>> Optional<T> getUpgrade(Class<T> upgradeClass) {
        return this.getUpgradeManager().getUpgrade(upgradeClass);
    }

    public List<Integer> getUnsortableSlots() {
        return this.stack.getOrDefault(ModDataComponents.SLOTS, Slots.EMPTY).unsortables();
    }

    public List<Pair<Integer, Pair<ItemStack, Boolean>>> getMemorySlots() {
        return this.stack.getOrDefault(ModDataComponents.SLOTS, Slots.EMPTY).memory();
    }

    public OpenContext getOpenContext() {
        return this.openContext;
    }

    /**
     * @deprecated use getOpenContext()
     */
    @Deprecated
    public int getScreenID() {
        return this.openContext.getId();
    }

    public Component getBackpackScreenTitle() {
        return this.stack.has(DataComponents.CUSTOM_NAME) ? this.stack.get(DataComponents.CUSTOM_NAME) : Component.translatable("screen.travelersbackpack.title");
    }

    public void setUnsortableSlots(List<Integer> unsortables) {
        Slots old = this.stack.getOrDefault(ModDataComponents.SLOTS, Slots.EMPTY);
        setData(ModDataComponents.SLOTS.get(), Slots.updateUnsortables(old, unsortables));
    }

    public void setMemorySlots(List<Pair<Integer, Pair<ItemStack, Boolean>>> memory) {
        Slots old = this.stack.getOrDefault(ModDataComponents.SLOTS, Slots.EMPTY);
        setData(ModDataComponents.SLOTS.get(), Slots.updateMemory(old, memory));
    }

    public <T> void setDataAndSync(DataComponentType<T> dataComponentType, T value) {
        setData(dataComponentType, value);

        //Update on client
        sendDataToClients(dataComponentType);
    }

    public <T> void setData(DataComponentType<T> dataComponentType, T value) {
        this.stack.set(dataComponentType, value);
        this.saveHandler.run();

        if(dataComponentType == ModDataComponents.ABILITY_ENABLED) {
            this.abilityHandler.run();
        }
    }

    public boolean showToolSlots() {
        return this.stack.getOrDefault(ModDataComponents.SHOW_TOOL_SLOTS, false);
    }

    public boolean showMoreButtons() {
        return this.stack.getOrDefault(ModDataComponents.SHOW_MORE_BUTTONS, false);
    }

    public boolean tanksVisible() {
        if(this.stack.has(ModDataComponents.RENDER_INFO)) {
            return this.stack.get(ModDataComponents.RENDER_INFO).hasTanks();
        }
        return getUpgradeManager().getUpgrade(TanksUpgrade.class).isPresent();
    }

    public int getBackpackTankCapacity() {
        return this.tanksCapacity;
    }

    public void setBackpackTankCapacity() {
        int rows = getRows() + (isExtended() ? 2 : 0);
        this.tanksCapacity = Tiers.of(this.stack.getOrDefault(ModDataComponents.TIER, 0)).getTankCapacityPerRow() * rows;
    }

    public RenderInfo getRenderInfo() {
        return this.stack.getOrDefault(ModDataComponents.RENDER_INFO, RenderInfo.EMPTY);
    }

    public void setRenderInfo(CompoundTag compound) {
        setDataAndSync(ModDataComponents.RENDER_INFO.get(), new RenderInfo(compound));
    }

    public void updateRenderInfo(Consumer<CompoundTag> compoundConsumer) {
        CompoundTag currentInfo = getRenderInfo().compoundTag().copy();
        compoundConsumer.accept(currentInfo);
        if(!getRenderInfo().compoundTag().equals(currentInfo)) {
            setDataAndSync(ModDataComponents.RENDER_INFO.get(), new RenderInfo(currentInfo));
        }
    }

    public boolean isAbilityEnabled() {
        return this.stack.getOrDefault(ModDataComponents.ABILITY_ENABLED, TravelersBackpackConfig.SERVER.backpackAbilities.forceAbilityEnabled.get());
    }

    public SortSelector.SortType getSortType() {
        int type = this.stack.getOrDefault(ModDataComponents.SORT_TYPE, 0);
        return SortSelector.SortType.values()[type];
    }

    public void setNextSortType() {
        SortSelector.SortType type = getSortType();
        setDataAndSync(ModDataComponents.SORT_TYPE.get(), type.next().ordinal());
    }

    public int getSleepingBagColor() {
        return this.stack.getOrDefault(ModDataComponents.SLEEPING_BAG_COLOR, SleepingBagItem.getDefaultColor());
    }

    public void setSleepingBagColor(int colorId) {
        setDataAndSync(ModDataComponents.SLEEPING_BAG_COLOR.get(), colorId);
    }

    public boolean isOwner(Player player) {
        if(getBackpackOwner() != null) {
            return getBackpackOwner().getId() == player.getId();
        }
        return true;
    }

    public boolean isDyed() {
        return this.stack.has(DataComponents.DYED_COLOR);
    }

    public int getDyeColor() {
        return this.stack.getOrDefault(DataComponents.DYED_COLOR, new DyedItemColor(-1, false)).rgb();
    }

    public int getCooldown() {
        return this.stack.getOrDefault(ModDataComponents.COOLDOWN, 0);
    }

    public void setCooldown(int cooldownInSeconds) {
        setDataAndSync(ModDataComponents.COOLDOWN.get(), cooldownInSeconds);
    }

    //Block Entity
    public void decreaseCooldown() {
        if(getCooldown() > 0) {
            this.stack.update(ModDataComponents.COOLDOWN, 0, currentCooldown -> currentCooldown - 1);
            this.saveHandler.run();
        }
    }

    public boolean canUpgradeTick() {
        return this.stack.has(ModDataComponents.UPGRADE_TICK_INTERVAL);
    }

    public boolean hasTickingUpgrade() {
        return this.upgradeManager.hasTickingUpgrade();
    }

    public int getUpgradeTickInterval() {
        return this.stack.getOrDefault(ModDataComponents.UPGRADE_TICK_INTERVAL, 100);
    }

    public void setUpgradeTickInterval(int ticks) {
        setDataAndSync(ModDataComponents.UPGRADE_TICK_INTERVAL.get(), ticks);
    }

    public void removeUpgradeTickInterval() {
        this.stack.remove(ModDataComponents.UPGRADE_TICK_INTERVAL);
    }

    public boolean isExtended() {
        return getStorageSize() > 81;
    }

    public int getSlotsInRow() {
        if(isExtended()) {
            return 11;
        }
        return 9;
    }

    public int getRows() {
        return (int)Math.ceil((double)getStorageSize() / getSlotsInRow());
    }

    public void sendDataToClients(DataComponentType... dataComponentTypes) {
        //Other methods sync data for block entities
        if(getOpenContext().isBlockEntity()) return;

        //Sync stack in slot or hand
        if(getOpenContext().isItem() && getPlayersUsing().stream().anyMatch(p -> !p.level().isClientSide)) {
            int slotIndex = this.index == -1 ? getPlayersUsing().get(0).getInventory().selected : this.index;
            PacketDistributor.sendToPlayer((ServerPlayer)this.getPlayersUsing().get(0), new ClientboundSyncItemStackPacket(getPlayersUsing().get(0).getId(), slotIndex, getBackpackStack().getItemHolder(), ItemStackUtils.createDataComponentMap(getBackpackStack(), dataComponentTypes)));
            return;
        }
        //Sync stack equipped in back slot
        if(TravelersBackpack.enableIntegration()) {
            //Sync backpack data on clients differently for integration, because of the way backpacks are handled
            if(getOpenContext().isEquipped() && getPlayersUsing().stream().anyMatch(p -> !p.level().isClientSide)) {
                for(Player player : getPlayersUsing()) {
                    if(((ServerPlayer)player).connection == null) continue; //?
                    PacketDistributor.sendToPlayer((ServerPlayer)player, new ClientboundSyncItemStackPacket(player.getId(), -1, getBackpackStack().getItemHolder(), ItemStackUtils.createDataComponentMap(getBackpackStack(), dataComponentTypes)));
                }
            }
            return;
        }
        //Sync attachment stack
        if(getBackpackOwner() != null) {
            DataComponentMap.Builder mapBuilder = DataComponentMap.builder();
            ItemStack serverDataHolder = AttachmentUtils.getWearingBackpack(getBackpackOwner());

            //Reduce size only if heavy data is synced
            List<DataComponentType> types = Arrays.asList(dataComponentTypes);
            if(types.contains(ModDataComponents.BACKPACK_CONTAINER.get()) || types.contains(ModDataComponents.SLOTS.get())) {
                serverDataHolder = ItemStackUtils.reduceSize(serverDataHolder);
            }
            for(DataComponentType type : dataComponentTypes) {
                if(!serverDataHolder.has(type)) {
                    continue;
                }
                mapBuilder.set(type, serverDataHolder.get(type));
            }
            if(getBackpackOwner() instanceof ServerPlayer serverPlayer && serverPlayer.connection == null) return; //?
            AttachmentUtils.getAttachment(getBackpackOwner()).ifPresent(data -> data.synchronise(mapBuilder.build()));
        }
    }

    public Optional<Pair<Integer, Pair<ItemStack, Boolean>>> getMemorizedSlot(int slot) {
        return getMemorySlots().stream()
                .filter(pair -> pair.getFirst() == slot)
                .findFirst();
    }

    private ItemStackHandler createHandler(NonNullList<ItemStack> stacks, int dataId) {
        return new ItemStackHandler(stacks) {
            @Override
            protected void onContentsChanged(int slot) {
                if(BackpackWrapper.this.skipStorageSave && dataId == STORAGE_ID) {
                    BackpackWrapper.this.storageChanged = true;
                    return;
                }
                setSlotChanged(slot, getStackInSlot(slot), dataId);

                if(dataId == TOOLS_ID) {
                    sendDataToClients(ModDataComponents.TOOLS_CONTAINER.get());
                } else if(dataId == STORAGE_ID) {
                    syncPickItemsToOwner();
                }

                //Update comparator
                saveHandler.run();
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                if(dataId == TOOLS_ID) {
                    return ToolSlotItemHandler.isValid(stack);
                }
                return BackpackSlotItemHandler.isItemValid(stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return 8192;
            }
        };
    }

    public void setSlotChanged(int index, ItemStack stack, int dataId) {
        switch(dataId) {
            case STORAGE_ID:
                this.stack.update(ModDataComponents.BACKPACK_CONTAINER, new BackpackContainerContents(this.getStorage().getSlots()), new BackpackContainerContents.Slot(index, stack), BackpackContainerContents::updateSlot);
                break;
            case UPGRADES_ID:
                this.stack.update(ModDataComponents.UPGRADES, new BackpackContainerContents(this.getUpgrades().getSlots()), new BackpackContainerContents.Slot(index, stack), BackpackContainerContents::updateSlot);
                break;
            case TOOLS_ID:
                this.stack.update(ModDataComponents.TOOLS_CONTAINER, new BackpackContainerContents(this.getTools().getSlots()), new BackpackContainerContents.Slot(index, stack), BackpackContainerContents::updateSlot);
                break;
        }
    }

    public void batchStorageUpdate(Runnable action) {
        this.skipStorageSave = true;
        this.storageChanged = false;
        try {
            action.run();
        } finally {
            this.skipStorageSave = false;
            if(this.storageChanged) this.saveStorage();
        }
    }

    public void saveStorage() {
        if(this.dataLoad[STORAGE_ID] == 0) return;
        NonNullList<ItemStack> items = NonNullList.withSize(this.inventory.getSlots(), ItemStack.EMPTY);
        for(int i = 0; i < items.size(); i++) {
            items.set(i, this.inventory.getStackInSlot(i));
        }
        this.stack.set(ModDataComponents.BACKPACK_CONTAINER, BackpackContainerContents.fromItems(items.size(), items));
        syncPickItemsToOwner();
        this.saveHandler.run();
    }

    private void syncPickItemsToOwner() {
        if(!getOpenContext().isEquipped() || TravelersBackpack.enableIntegration()) {
            return;
        }
        if(getBackpackOwner() instanceof ServerPlayer owner && !owner.level().isClientSide) {
            AttachmentUtils.getAttachment(owner).ifPresent(data -> data.synchronisePickItems(false));
        }
    }

    public void applyLowestTickInterval() {
        int minimalTickInterval = 100;
        for(int i = 0; i < this.upgrades.getSlots(); i++) {
            ItemStack upgrade = this.upgrades.getStackInSlot(i);
            if(!upgrade.isEmpty()) {
                if(upgrade.getOrDefault(ModDataComponents.UPGRADE_ENABLED, true) && upgrade.has(ModDataComponents.COOLDOWN)) {
                    minimalTickInterval = Math.min(minimalTickInterval, upgrade.get(ModDataComponents.COOLDOWN));
                }
            }
        }
        if(!canUpgradeTick() || minimalTickInterval != getUpgradeTickInterval()) {
            setUpgradeTickInterval(minimalTickInterval);
        }
    }

    public void updateMinimalTickInterval(ItemStack newStack) {
        if(this.getLevel() != null && this.getLevel().isClientSide) return;

        boolean applyLowestTickInterval = false;
        if(newStack.getItem() instanceof UpgradeItem upgradeItem) {
            if(upgradeItem.isTickingUpgrade()) {
                if(newStack.getOrDefault(ModDataComponents.UPGRADE_ENABLED, true)) {
                    int tickInterval = getUpgradeTickInterval();
                    if(newStack.has(ModDataComponents.COOLDOWN)) {
                        tickInterval = newStack.get(ModDataComponents.COOLDOWN);
                    }
                    if(!canUpgradeTick() || tickInterval < getUpgradeTickInterval()) {
                        setUpgradeTickInterval(tickInterval);
                    } else if(tickInterval > getUpgradeTickInterval()) {
                        applyLowestTickInterval = true;
                    }
                } else {
                    applyLowestTickInterval = true;
                }
            }
        } else {
            applyLowestTickInterval = true;
        }

        if(canUpgradeTick()) {
            if(!hasTickingUpgrade()) {
                if(hasUpgradeFilter()) return;
                removeUpgradeTickInterval();
            } else if(applyLowestTickInterval) {
                applyLowestTickInterval();
            }
        }
    }

    private ItemStackHandler createUpgradeHandler(NonNullList<ItemStack> stacks, int dataId) {
        return new ItemStackHandler(stacks) {
            @Override
            protected void onContentsChanged(int slot) {
                setSlotChanged(slot, getStackInSlot(slot), dataId);

                //Menu and screen updates
                if(!getPlayersUsing().isEmpty()) {
                    getUpgradeManager().detectedChange();
                }

                updateMinimalTickInterval(getStackInSlot(slot));

                //Update client
                saveHandler.run();
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                boolean isValid = true;
                //Check if upgrade is already present
                for(int i = 0; i < this.getSlots(); i++) {
                    if(getStackInSlot(i).getItem() == stack.getItem()) {
                        isValid = false;
                        break;
                    }
                }
                if(!isValid) {
                    return false;
                }
                if(stack.getItem() instanceof TanksUpgradeItem) {
                    isValid = TanksUpgradeItem.canBePutInBackpack(getBackpackTankCapacity(), stack);
                }
                if(!checkIfUpgradeValid(stack)) {
                    isValid = false;
                }
                return isValid;
            }

            public boolean checkIfUpgradeValid(ItemStack upgradeStack) {
                if(upgradeStack.getItem() instanceof UpgradeItem upgradeItem) {
                    Player player = getPlayersUsing().isEmpty() ? null : getPlayersUsing().getFirst();
                    if(player == null) {
                        return false;
                    }
                    return upgradeItem.isEnabled(player.level().enabledFeatures());
                }
                return false;
            }
        };
    }

    public static boolean isSizeInitialized(ItemStack stack) {
        return stack.has(ModDataComponents.STORAGE_SLOTS) && stack.has(ModDataComponents.UPGRADE_SLOTS) && stack.has(ModDataComponents.TOOL_SLOTS);
    }

    public static void initializeSize(ItemStack stack) {
        Tiers.Tier tier = Tiers.LEATHER;
        if(stack.has(ModDataComponents.TIER)) {
            tier = Tiers.of(stack.get(ModDataComponents.TIER));
        }
        if(!stack.has(ModDataComponents.STORAGE_SLOTS)) {
            stack.set(ModDataComponents.STORAGE_SLOTS.get(), tier.getStorageSlots());
        }
        if(!stack.has(ModDataComponents.UPGRADE_SLOTS)) {
            stack.set(ModDataComponents.UPGRADE_SLOTS.get(), tier.getUpgradeSlots());
        }
        if(!stack.has(ModDataComponents.TOOL_SLOTS)) {
            stack.set(ModDataComponents.TOOL_SLOTS.get(), tier.getToolSlots());
        }
    }

    public void initializeSleepingBag(ItemStack stack) {
        if(TravelersBackpackConfig.serverSpec.isLoaded()) {
            if(!TravelersBackpackConfig.SERVER.backpackUpgrades.enableSleepingBag.get()) {
                if(!stack.has(ModDataComponents.SLEEPING_BAG_COLOR)) {
                    stack.set(ModDataComponents.SLEEPING_BAG_COLOR, -1);
                }
            }
        }
    }

    //Used if slots are removed/added - reconstructs modifiable slots & updates screen
    public void requestMenuAndScreenUpdate() {
        requestMenuUpdate();
        requestScreenUpdate();
    }

    public void requestMenuAndScreenUpdate(int slot) {
        requestMenuUpdate(slot);
        requestScreenUpdate();
    }

    public void requestMenuUpdate() {
        if(!getPlayersUsing().isEmpty()) {
            getPlayersUsing().stream().filter(player -> player.containerMenu instanceof BackpackBaseMenu).forEach(player -> ((BackpackBaseMenu)player.containerMenu).rebuildModifiableSlots());
        }
    }

    public void requestMenuUpdate(int slot) {
        if(!getPlayersUsing().isEmpty()) {
            getPlayersUsing().stream().filter(player -> player.containerMenu instanceof BackpackBaseMenu).forEach(player -> ((BackpackBaseMenu)player.containerMenu).updateModifiableSlotsPosition(slot));
        }
    }

    public void requestScreenUpdate() {
        if(getPlayersUsing().stream().anyMatch(player -> player.level().isClientSide)) {
            if(Minecraft.getInstance().screen instanceof BackpackScreen screen) {
                screen.updateScreen(false);
            }
        }
    }

    public static void tickForBlockEntity(BackpackBlockEntity backpackBlockEntity) {
        BackpackWrapper wrapper = backpackBlockEntity.getWrapper();
        if(wrapper != BackpackWrapper.DUMMY) {
            if(wrapper.hasTickingUpgrade()) {
                int ticks = (int)backpackBlockEntity.getLevel().getGameTime();
                int upgradeTicks = wrapper.getUpgradeTickInterval();
                if(upgradeTicks == 0) return;

                if(ticks % upgradeTicks == 0) {
                    wrapper.getUpgradeManager().upgrades.forEach(upgradeBase -> {
                        if(upgradeBase instanceof ITickableUpgrade tickable) {
                            boolean tick = true;
                            if(upgradeBase instanceof IEnable enable) {
                                tick = enable.isEnabled(upgradeBase);
                            }
                            if(tick) {
                                tickable.tick(null, backpackBlockEntity.getLevel(), backpackBlockEntity.getBlockPos(), ticks);
                            }
                        }
                    });
                }
            }

            if(BackpackAbilities.isOnList(BackpackAbilities.BLOCK_ABILITIES_LIST, wrapper.getBackpackStack()) && wrapper.isAbilityEnabled()) {
                boolean decreaseCooldown = BackpackAbilities.ABILITIES.abilityTickBlock(backpackBlockEntity);
                if(wrapper.getCooldown() > 0) {
                    if(decreaseCooldown) {
                        wrapper.decreaseCooldown();
                    }
                }
            }
        }
    }

    @Nullable
    public static BackpackWrapper getBackpackWrapper(Player player, ItemStack backpack, int[] dataLoad) {
        //Callers already check if player is wearing the backpack
        if(!backpack.isEmpty()) {
            if(player.containerMenu instanceof AbstractBackpackMenu menu && menu.getWrapper().getOpenContext().isEquipped()) {
                return menu.getWrapper();
            } else {
                for(Player otherPlayer : player.level().players()) {
                    if(otherPlayer.containerMenu instanceof AbstractBackpackMenu menu && menu.getWrapper().isOwner(player) && menu.getWrapper().getOpenContext().isEquipped()) {
                        return menu.getWrapper();
                    }
                }
                return new BackpackWrapper(backpack, OpenContext.EQUIPPED, player, player.level(), dataLoad);
            }
        }
        return null;
    }

    public static void tick(ItemStack stack, Player player, boolean integration) {
        if(!integration) {
            if(TravelersBackpack.enableIntegration()) return;
        }

        //Stack comes from the back slot, so player is wearing the backpack
        if(player.isAlive() && !stack.isEmpty()) {
            int ticks = (int)player.level().getGameTime();

            if(BackpackAbilities.ITEM_ABILITIES_LIST.contains(stack.getItem())) {
                if(BackpackAbilities.isAbilityEnabledInConfig(stack)) {
                    if(stack.getOrDefault(ModDataComponents.ABILITY_ENABLED, TravelersBackpackConfig.SERVER.backpackAbilities.forceAbilityEnabled.get())) {
                        boolean decreaseCooldown = BackpackAbilities.ABILITIES.abilityTick(stack, player);
                        if(decreaseCooldown && ticks % 100 == 0) {
                            decreaseAbilityCooldown(stack, player);
                        }
                    } else { //Tick cooldown even if ability switched off
                        if(ticks % 100 == 0) {
                            decreaseAbilityCooldown(stack, player);
                        }
                    }
                }
            } else if(stack.getOrDefault(ModDataComponents.ABILITY_ENABLED, false)) {
                stack.set(ModDataComponents.ABILITY_ENABLED, false);
            }
            if(stack.has(ModDataComponents.UPGRADE_TICK_INTERVAL)) {
                int upgradeTicks = stack.get(ModDataComponents.UPGRADE_TICK_INTERVAL);
                if(upgradeTicks == 0) return;
                BackpackWrapper wrapper;
                if(ticks % upgradeTicks == 0) {
                    wrapper = AttachmentUtils.getBackpackWrapper(player, stack, AttachmentUtils.UPGRADES_ONLY.get());
                    wrapper.getUpgradeManager().upgrades.forEach(upgradeBase -> {
                        if(upgradeBase instanceof ITickableUpgrade tickable) {
                            boolean tick = true;
                            if(upgradeBase instanceof IEnable enable) {
                                tick = enable.isEnabled(upgradeBase);
                            }
                            if(tick) {
                                tickable.tick(player, player.level(), player.blockPosition(), ticks);
                            }
                        }
                    });
                }
            }
        }
    }

    private static void decreaseAbilityCooldown(ItemStack stack, Player player) {
        if(player.level().isClientSide || stack.getOrDefault(ModDataComponents.COOLDOWN, 0) <= 0) {
            return;
        }
        BackpackWrapper wrapper = AttachmentUtils.getBackpackWrapper(player, stack, AttachmentUtils.NO_ITEMS.get());
        if(wrapper == null) return; //Carpet mod fix
        wrapper.setCooldown(Math.max(0, wrapper.getCooldown() - 100));
    }
}
