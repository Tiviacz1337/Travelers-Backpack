package com.tiviacz.travelersbackpack.inventory;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.blockentity.BackpackBlockEntity;
import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import com.tiviacz.travelersbackpack.common.BackpackAbilities;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.components.Fluids;
import com.tiviacz.travelersbackpack.components.RenderInfo;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.init.ModItems;
import com.tiviacz.travelersbackpack.inventory.handler.ItemStackHandler;
import com.tiviacz.travelersbackpack.inventory.handler.StorageAccessWrapper;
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
import com.tiviacz.travelersbackpack.util.NbtHelper;
import com.tiviacz.travelersbackpack.util.PacketDistributorHelper;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class BackpackWrapper {
    public static final BackpackWrapper DUMMY = new BackpackWrapper(ModItems.STANDARD_TRAVELERS_BACKPACK.getDefaultInstance(), OpenContext.BLOCK_ENTITY, (Level)null);

    protected ItemStack stack;
    private ItemStackHandler inventory = new ItemStackHandler(0);
    private ItemStackHandler upgrades = new ItemStackHandler(0);
    private ItemStackHandler tools = new ItemStackHandler(0);

    private UpgradeManager upgradeManager = new UpgradeManager();
    private final ArrayList<Player> playersUsing = new ArrayList<>();
    private final OpenContext openContext;
    private long tanksCapacity = 0;
    public int index = -1;

    @Nullable
    private UUID owner = null;
    private Supplier<Level> levelSupplier = () -> null;
    private Supplier<BlockPos> backpackPosSupplier = () -> null;

    //Storage, Upgrades, Tools
    //0 - off, 1 - on
    public int[] dataLoad = new int[]{1, 1, 1};
    private Predicate<UpgradeItem> upgradeFilter = ComponentUtils.ALL_UPGRADES;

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
        this(stack, openContext, player, player == null ? null : player.level(), ComponentUtils.LOAD_ALL.get());
        //Index argument to disable slot with backpack
        this.index = index;
    }

    //Block Entity
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Level level) {
        this(stack, openContext, null, level, ComponentUtils.LOAD_ALL.get());
    }

    /**
     * @deprecated use new constructors with OpenContext argument
     */
    @Deprecated
    public BackpackWrapper(ItemStack stack, int screenID, @Nullable Player player, @Nullable Level level, int index) {
        this(stack, OpenContext.fromId(screenID), player, level, ComponentUtils.LOAD_ALL.get());
        this.loadSkippedData();
        this.index = index;
    }

    //Custom data context
    public BackpackWrapper(ItemStack stack, OpenContext openContext, @Nullable Player player, @Nullable Level level, int[] dataLoad) {
        this(stack, openContext, player, level, dataLoad, ComponentUtils.ALL_UPGRADES);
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
        int storageSlots = NbtHelper.getOrDefault(this.stack, ModDataHelper.STORAGE_SLOTS, Tiers.LEATHER.getStorageSlots());
        int upgradeSlots = NbtHelper.getOrDefault(this.stack, ModDataHelper.UPGRADE_SLOTS, Tiers.LEATHER.getUpgradeSlots());
        int toolSlots = NbtHelper.getOrDefault(this.stack, ModDataHelper.TOOL_SLOTS, Tiers.LEATHER.getToolSlots());

        this.inventory = createHandler(storageSlots, STORAGE_ID);
        this.upgrades = createUpgradeHandler(upgradeSlots, UPGRADES_ID);
        this.tools = createHandler(toolSlots, TOOLS_ID);

        this.loadHandlers();
        this.setBackpackTankCapacity();

        this.upgradeManager = new UpgradeManager(this);
        if(!NbtHelper.has(this.stack, ModDataHelper.RENDER_INFO)) {
            this.setRenderInfo(RenderInfo.EMPTY.compoundTag());
        }

        if(getLevel() != null && this.dataLoad[UPGRADES_ID] == 1 && NbtHelper.has(this.stack, ModDataHelper.STARTER_UPGRADES)) {
            List<ItemStack> upgrades = NbtHelper.get(this.stack, ModDataHelper.STARTER_UPGRADES);
            upgrades.forEach(this::setStarterUpgrade);
            NbtHelper.remove(this.stack, ModDataHelper.STARTER_UPGRADES);
            this.upgradeManager.updateUpgrades();
        }

        this.converter(this.stack, storageSlots, toolSlots);
    }

    //Create wrapper from the Backpack Stack
    public static BackpackWrapper fromStack(ItemStack backpackStack) {
        return new BackpackWrapper(backpackStack, OpenContext.ITEM, (Level)null);
    }

    //Create wrapper with tanks upgrade only for fluid API
    public static BackpackWrapper fromStackFluidAccess(ItemStack backpackStack) {
        return new BackpackWrapper(backpackStack, OpenContext.ITEM, null, null, ComponentUtils.UPGRADES_ONLY.get(), upgradeItem -> upgradeItem instanceof TanksUpgradeItem);
    }

    public void setBackpackStack(ItemStack backpack) {
        this.stack = backpack;

        //Update client tanks if present
        getUpgradeManager().getUpgrade(TanksUpgrade.class).ifPresent(tanksUpgrade -> tanksUpgrade.syncClients(backpack));
        getUpgradeManager().getUpgrade(FurnaceUpgrade.class).ifPresent(furnaceUpgrade -> furnaceUpgrade.syncClient(backpack));
        getUpgradeManager().getUpgrade(StonecutterUpgrade.class).ifPresent(stonecutterUpgrade -> stonecutterUpgrade.syncClient(backpack));
        //Update Sleeping Bag after detachment
        setSleepingBagColor(NbtHelper.getOrDefault(backpack, ModDataHelper.SLEEPING_BAG_COLOR, DyeColor.RED.getId()));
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
        return this.upgradeFilter != ComponentUtils.ALL_UPGRADES;
    }

    public void setBackpackOwner(@Nullable Player player) {
        this.owner = player == null ? null : player.getUUID();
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

    public void loadHandler(String dataKey, int defaultSize, ItemStackHandler... handlers) {
        if(NbtHelper.has(this.stack, dataKey)) {
            CompoundTag contents = NbtHelper.getHandlerNbt(this.stack, dataKey);
            if(contents.contains("Size")) {
                if(contents.getInt("Size") < defaultSize) {
                    contents = expandContents(contents, defaultSize, this.stack, dataKey);
                }
            }
            for(ItemStackHandler handler : handlers) {
                handler.deserializeNBT(contents);
            }
        }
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
        loadHandler(ModDataHelper.BACKPACK_CONTAINER, getStorageSize(), this.inventory);
    }

    public void loadUpgrades() {
        loadHandler(ModDataHelper.UPGRADES, getUpgradesSize(), this.upgrades);
    }

    public void loadTools() {
        loadHandler(ModDataHelper.TOOLS_CONTAINER, getToolSize(), this.tools);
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

    public CompoundTag expandContents(CompoundTag contents, int size, ItemStack backpack, String type) {
        if(contents.getInt("Size") < size) {
            NonNullList<ItemStack> stacks = NonNullList.withSize(size, ItemStack.EMPTY);
            ListTag tagList = contents.getList("Items", 10);
            for(int i = 0; i < tagList.size(); ++i) {
                CompoundTag itemTags = tagList.getCompound(i);
                int slot = itemTags.getInt("Slot");
                if(slot >= 0 && slot < stacks.size()) {
                    stacks.set(slot, ItemStack.of(itemTags));
                }
            }
            CompoundTag expandedContents = NbtHelper.serializeHandler(new ItemStackHandler(stacks));
            backpack.getOrCreateTag().put(type, expandedContents);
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
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.STORAGE_SLOTS, Tiers.LEATHER.getStorageSlots());
    }

    public int getUpgradesSize() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.UPGRADE_SLOTS, Tiers.LEATHER.getUpgradeSlots());
    }

    public int getToolSize() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.TOOL_SLOTS, Tiers.LEATHER.getToolSlots());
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

    public <T extends UpgradeBase<T>> Optional<T> getUpgrade(Class<T> upgradeClass) {
        return this.getUpgradeManager().getUpgrade(upgradeClass);
    }

    public List<Integer> getUnsortableSlots() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.UNSORTABLE_SLOTS, List.of());
    }

    public List<Pair<Integer, Pair<ItemStack, Boolean>>> getMemorySlots() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.MEMORY_SLOTS, List.of());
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
        return this.stack.hasCustomHoverName() ? this.stack.getHoverName() : Component.translatable("screen.travelersbackpack.title");
    }

    public void setUnsortableSlots(List<Integer> unsortables) {
        setData(ModDataHelper.UNSORTABLE_SLOTS, unsortables);
    }

    public void setMemorySlots(List<Pair<Integer, Pair<ItemStack, Boolean>>> memory) {
        setData(ModDataHelper.MEMORY_SLOTS, memory);
    }

    public <T> void setDataAndSync(String dataKey, T value) {
        setData(dataKey, value);

        //Update on client
        sendDataToClients(dataKey);
    }

    public <T> void setData(String dataKey, T value) {
        NbtHelper.set(this.stack, dataKey, value);
        this.saveHandler.run();

        if(dataKey.equals(ModDataHelper.ABILITY_ENABLED)) {
            this.abilityHandler.run();
        }
    }

    public boolean showToolSlots() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.SHOW_TOOL_SLOTS, false);
    }

    public boolean showMoreButtons() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.SHOW_MORE_BUTTONS, false);
    }

    public boolean tanksVisible() {
        if(NbtHelper.has(this.stack, ModDataHelper.RENDER_INFO)) {
            return ((RenderInfo)NbtHelper.get(this.stack, ModDataHelper.RENDER_INFO)).hasTanks();
        }
        return getUpgradeManager().getUpgrade(TanksUpgrade.class).isPresent();
    }

    public long getBackpackTankCapacity() {
        return this.tanksCapacity;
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

    public void setBackpackTankCapacity() {
        int rows = getRows() + (isExtended() ? 2 : 0);
        this.tanksCapacity = Tiers.of(NbtHelper.getOrDefault(this.stack, ModDataHelper.TIER, 0)).getTankCapacityPerRow() * rows;
    }

    public RenderInfo getRenderInfo() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.RENDER_INFO, RenderInfo.EMPTY);
    }

    public void setRenderInfo(CompoundTag compound) {
        setDataAndSync(ModDataHelper.RENDER_INFO, new RenderInfo(compound));
    }

    public void updateRenderInfo(Consumer<CompoundTag> compoundConsumer) {
        CompoundTag currentInfo = getRenderInfo().compoundTag().copy();
        compoundConsumer.accept(currentInfo);
        if(!getRenderInfo().compoundTag().equals(currentInfo)) {
            setDataAndSync(ModDataHelper.RENDER_INFO, new RenderInfo(currentInfo));
        }
    }

    public boolean isAbilityEnabled() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.ABILITY_ENABLED, TravelersBackpackConfig.getConfig().backpackAbilities.forceAbilityEnabled);
    }

    public SortSelector.SortType getSortType() {
        int type = NbtHelper.getOrDefault(this.stack, ModDataHelper.SORT_TYPE, 0);
        return SortSelector.SortType.values()[type];
    }

    public void setNextSortType() {
        SortSelector.SortType type = getSortType();
        setDataAndSync(ModDataHelper.SORT_TYPE, type.next().ordinal());
    }

    public int getSleepingBagColor() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.SLEEPING_BAG_COLOR, SleepingBagItem.getDefaultColor());
    }

    public void setSleepingBagColor(int colorId) {
        setDataAndSync(ModDataHelper.SLEEPING_BAG_COLOR, colorId);
    }

    public boolean isOwner(Player player) {
        if(getBackpackOwner() != null) {
            return getBackpackOwner().getId() == player.getId();
        }
        return true;
    }

    public boolean isDyed() {
        return NbtHelper.has(this.stack, ModDataHelper.COLOR);
    }

    public int getDyeColor() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.COLOR, -1);
    }

    public int getCooldown() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.COOLDOWN, 0);
    }

    public void setCooldown(int cooldownInSeconds) {
        setDataAndSync(ModDataHelper.COOLDOWN, cooldownInSeconds);
    }

    //Block Entity
    public void decreaseCooldown() {
        if(getCooldown() > 0) {
            int currentCooldown = getCooldown();
            NbtHelper.set(this.stack, ModDataHelper.COOLDOWN, currentCooldown - 1);
            this.saveHandler.run();
        }
    }

    public boolean canUpgradeTick() {
        return NbtHelper.has(this.stack, ModDataHelper.UPGRADE_TICK_INTERVAL);
    }

    public boolean hasTickingUpgrade() {
        return this.upgradeManager.hasTickingUpgrade();
    }

    public int getUpgradeTickInterval() {
        return NbtHelper.getOrDefault(this.stack, ModDataHelper.UPGRADE_TICK_INTERVAL, 100);
    }

    public void setUpgradeTickInterval(int ticks) {
        setDataAndSync(ModDataHelper.UPGRADE_TICK_INTERVAL, ticks);
    }

    public void removeUpgradeTickInterval() {
        NbtHelper.remove(this.stack, ModDataHelper.UPGRADE_TICK_INTERVAL);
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

    public void sendDataToClients(String... keys) {
        //Other methods sync data for block entities
        if(getOpenContext().isBlockEntity()) return;

        //Sync stack in slot or hand
        if(getOpenContext().isItem() && getPlayersUsing().stream().anyMatch(p -> !p.level().isClientSide)) {
            CompoundTag builder = new CompoundTag();
            ItemStack serverDataHolder = getBackpackStack();
            //Reduce size only if heavy data is synced, reduceSize works on a copy
            List<String> types = Arrays.asList(keys);
            if(types.contains(ModDataHelper.BACKPACK_CONTAINER) || types.contains(ModDataHelper.MEMORY_SLOTS)) {
                serverDataHolder = ItemStackUtils.reduceSize(serverDataHolder);
            }
            for(String key : keys) {
                if(!serverDataHolder.getTag().contains(key)) continue;
                builder.put(key, serverDataHolder.getTag().get(key).copy());
            }
            int slotIndex = this.index == -1 ? getPlayersUsing().get(0).getInventory().selected : this.index;
            PacketDistributorHelper.sendToPlayer((ServerPlayer)this.getPlayersUsing().get(0), new ClientboundSyncItemStackPacket(getPlayersUsing().get(0).getId(), slotIndex, getBackpackStack().getItem(), builder));
            return;
        }
        //Sync stack equipped in back slot
        if(TravelersBackpack.enableIntegration()) {
            //Sync backpack data on clients differently for integration, because of the way backpacks are handled
            if(getOpenContext().isEquipped() && getPlayersUsing().stream().anyMatch(p -> !p.level().isClientSide)) {
                for(Player player : getPlayersUsing()) {
                    CompoundTag builder = new CompoundTag();
                    ItemStack serverDataHolder = getBackpackStack();
                    //Reduce size only if heavy data is synced, reduceSize works on a copy
                    List<String> types = Arrays.asList(keys);
                    if(types.contains(ModDataHelper.BACKPACK_CONTAINER) || types.contains(ModDataHelper.MEMORY_SLOTS)) {
                        serverDataHolder = ItemStackUtils.reduceSize(serverDataHolder);
                    }
                    for(String key : keys) {
                        if(!serverDataHolder.getTag().contains(key)) continue;
                        builder.put(key, serverDataHolder.getTag().get(key).copy());
                    }
                    PacketDistributorHelper.sendToPlayer((ServerPlayer)player, new ClientboundSyncItemStackPacket(player.getId(), -1, getBackpackStack().getItem(), builder));
                }
            }
            return;
        }
        //Sync attachment stack
        if(getBackpackOwner() != null) {
            CompoundTag builder = new CompoundTag();
            ItemStack serverDataHolder = ComponentUtils.getWearingBackpack(getBackpackOwner());

            //Reduce size only if heavy data is synced
            List<String> types = Arrays.asList(keys);
            if(types.contains(ModDataHelper.BACKPACK_CONTAINER) || types.contains(ModDataHelper.MEMORY_SLOTS)) {
                serverDataHolder = ItemStackUtils.reduceSize(serverDataHolder);
            }
            for(String key : keys) {
                if(!serverDataHolder.getTag().contains(key)) continue;
                builder.put(key, serverDataHolder.getTag().get(key).copy());
            }
            ComponentUtils.getComponentOptional(getBackpackOwner()).ifPresent(data -> data.synchronise(builder));
        }
    }

    public Optional<Pair<Integer, Pair<ItemStack, Boolean>>> getMemorizedSlot(int slot) {
        return getMemorySlots().stream()
                .filter(pair -> pair.getFirst() == slot)
                .findFirst();
    }

    private ItemStackHandler createHandler(int size, int dataId) {
        return new ItemStackHandler(size) {
            @Override
            protected void onContentsChanged(int slot) {
                if(BackpackWrapper.this.skipStorageSave && dataId == STORAGE_ID) {
                    BackpackWrapper.this.storageChanged = true;
                    return;
                }
                setSlotChanged(slot, getStackInSlot(slot), dataId);

                if(dataId == TOOLS_ID) {
                    sendDataToClients(ModDataHelper.TOOLS_CONTAINER);
                }

                //Update comparator
                saveHandler.run();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if(dataId == TOOLS_ID) {
                    return ToolSlotItemHandler.isValid(stack);
                }
                return BackpackSlotItemHandler.isItemValid(stack);
            }
        };
    }

    public void setSlotChanged(int index, ItemStack stack, int dataId) {
        switch(dataId) {
            case STORAGE_ID:
                NbtHelper.update(this.stack, ModDataHelper.BACKPACK_CONTAINER, this.getStorage().getSlots(), index, stack);
                break;
            case UPGRADES_ID:
                NbtHelper.update(this.stack, ModDataHelper.UPGRADES, this.getUpgrades().getSlots(), index, stack);
                break;
            case TOOLS_ID:
                NbtHelper.update(this.stack, ModDataHelper.TOOLS_CONTAINER, this.getTools().getSlots(), index, stack);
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
        NbtHelper.set(this.stack, ModDataHelper.BACKPACK_CONTAINER, this.inventory);
        this.saveHandler.run();
    }

    public void applyLowestTickInterval() {
        int minimalTickInterval = 100;
        for(int i = 0; i < this.upgrades.getSlots(); i++) {
            ItemStack upgrade = this.upgrades.getStackInSlot(i);
            if(!upgrade.isEmpty()) {
                if(NbtHelper.getOrDefault(upgrade, ModDataHelper.UPGRADE_ENABLED, true) && NbtHelper.has(upgrade, ModDataHelper.COOLDOWN)) {
                    minimalTickInterval = Math.min(minimalTickInterval, NbtHelper.get(upgrade, ModDataHelper.COOLDOWN));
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
                if(NbtHelper.getOrDefault(newStack, ModDataHelper.UPGRADE_ENABLED, true)) {
                    int tickInterval = getUpgradeTickInterval();
                    if(NbtHelper.has(newStack, ModDataHelper.COOLDOWN)) {
                        tickInterval = NbtHelper.get(newStack, ModDataHelper.COOLDOWN);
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

    private ItemStackHandler createUpgradeHandler(int size, int dataId) {
        return new ItemStackHandler(size) {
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
            public boolean isItemValid(int slot, ItemStack stack) {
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
                    Player player = getPlayersUsing().isEmpty() ? null : getPlayersUsing().get(0);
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
        return NbtHelper.has(stack, ModDataHelper.STORAGE_SLOTS) && NbtHelper.has(stack, ModDataHelper.UPGRADE_SLOTS) && NbtHelper.has(stack, ModDataHelper.TOOL_SLOTS);
    }

    public static void initializeSize(ItemStack stack) {
        Tiers.Tier tier = Tiers.LEATHER;
        if(NbtHelper.has(stack, ModDataHelper.TIER)) {
            tier = Tiers.of((int)NbtHelper.get(stack, ModDataHelper.TIER));
        } else {
            NbtHelper.set(stack, ModDataHelper.TIER, Tiers.LEATHER.getOrdinal());
        }
        if(!NbtHelper.has(stack, ModDataHelper.STORAGE_SLOTS)) {
            NbtHelper.set(stack, ModDataHelper.STORAGE_SLOTS, tier.getStorageSlots());
        }
        if(!NbtHelper.has(stack, ModDataHelper.UPGRADE_SLOTS)) {
            NbtHelper.set(stack, ModDataHelper.UPGRADE_SLOTS, tier.getUpgradeSlots());
        }
        if(!NbtHelper.has(stack, ModDataHelper.TOOL_SLOTS)) {
            NbtHelper.set(stack, ModDataHelper.TOOL_SLOTS, tier.getToolSlots());
        }
    }

    public void initializeSleepingBag(ItemStack stack) {
        if(!TravelersBackpackConfig.getConfig().backpackUpgrades.enableSleepingBag) {
            if(!NbtHelper.has(stack, ModDataHelper.SLEEPING_BAG_COLOR)) {
                NbtHelper.set(stack, ModDataHelper.SLEEPING_BAG_COLOR, -1);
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
                    if(NbtHelper.getOrDefault(stack, ModDataHelper.ABILITY_ENABLED, TravelersBackpackConfig.getConfig().backpackAbilities.forceAbilityEnabled)) {
                        boolean decreaseCooldown = BackpackAbilities.ABILITIES.abilityTickEquipped(stack, player);
                        if(decreaseCooldown && ticks % 100 == 0) {
                            decreaseAbilityCooldown(stack, player);
                        }
                    } else { //Tick cooldown even if ability switched off
                        if(ticks % 100 == 0) {
                            decreaseAbilityCooldown(stack, player);
                        }
                    }
                }
            } else if(NbtHelper.getOrDefault(stack, ModDataHelper.ABILITY_ENABLED, false)) {
                NbtHelper.set(stack, ModDataHelper.ABILITY_ENABLED, false);
            }
            if(NbtHelper.has(stack, ModDataHelper.UPGRADE_TICK_INTERVAL)) {
                int upgradeTicks = NbtHelper.get(stack, ModDataHelper.UPGRADE_TICK_INTERVAL);
                if(upgradeTicks == 0) return;
                BackpackWrapper wrapper;
                if(ticks % upgradeTicks == 0) {
                    wrapper = ComponentUtils.getBackpackWrapper(player, stack, ComponentUtils.UPGRADES_ONLY.get());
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

    public void converter(ItemStack stack, int storageSlots, int toolSlots) {
        if(NbtHelper.has(stack, ModDataHelper.BACKPACK_CONTAINER)) {
            if(storageSlots != ((NonNullList<ItemStack>)NbtHelper.get(stack, ModDataHelper.BACKPACK_CONTAINER)).size()) {
                stack.getTag().put(ModDataHelper.BACKPACK_CONTAINER, NbtHelper.expandTag(stack, ModDataHelper.BACKPACK_CONTAINER, storageSlots));
            }
        }

        if(NbtHelper.has(stack, ModDataHelper.TOOLS_CONTAINER)) {
            if(toolSlots != ((NonNullList<ItemStack>)NbtHelper.get(stack, ModDataHelper.TOOLS_CONTAINER)).size()) {
                stack.getTag().put(ModDataHelper.TOOLS_CONTAINER, NbtHelper.expandTag(stack, ModDataHelper.TOOLS_CONTAINER, toolSlots));
            }
        }

        //Old Data Conversion (Should not run in regular case)
        if(getLevel() != null && this.dataLoad[UPGRADES_ID] == 1 && (NbtHelper.has(stack, ModDataHelper.LEFT_TANK) || NbtHelper.has(stack, ModDataHelper.RIGHT_TANK))) {
            CompoundTag oldTank = NbtHelper.has(stack, ModDataHelper.LEFT_TANK) ? stack.getTag().getCompound(ModDataHelper.LEFT_TANK) : new CompoundTag();
            CompoundTag oldTank2 = NbtHelper.has(stack, ModDataHelper.RIGHT_TANK) ? stack.getTag().getCompound(ModDataHelper.RIGHT_TANK) : new CompoundTag();
            FluidVariantWrapper leftFluidStack = FluidVariantWrapper.blank();
            FluidVariantWrapper rightFluidStack = FluidVariantWrapper.blank();

            if(!oldTank.isEmpty()) {
                FluidVariant variant = FluidVariant.fromNbt(oldTank.getCompound("variant"));
                long amount = oldTank.getLong("amount");
                FluidVariantWrapper fluidStack = new FluidVariantWrapper(variant, amount);
                if(!fluidStack.isEmpty()) {
                    leftFluidStack = fluidStack;
                }
            }
            if(!oldTank2.isEmpty()) {
                FluidVariant variant = FluidVariant.fromNbt(oldTank2.getCompound("variant"));
                long amount = oldTank2.getLong("amount");
                FluidVariantWrapper fluidStack = new FluidVariantWrapper(variant, amount);
                if(!fluidStack.isEmpty()) {
                    rightFluidStack = fluidStack;
                }
            }
            ItemStack oldTanks = ModItems.TANKS_UPGRADE.getDefaultInstance();
            NbtHelper.set(oldTanks, ModDataHelper.FLUIDS, new Fluids(leftFluidStack, rightFluidStack));
            this.setStarterUpgrade(oldTanks);

            stack.getTag().remove(ModDataHelper.LEFT_TANK);
            stack.getTag().remove(ModDataHelper.RIGHT_TANK);
            this.upgradeManager.updateUpgrades();

            if(getLevel() != null && this.dataLoad[UPGRADES_ID] == 1 && stack.hasTag() && stack.getTag().contains("CraftingInventory")) {
                ItemStack craftingUpgrade = ModItems.CRAFTING_UPGRADE.getDefaultInstance();
                ItemStackHandler craftingInventory = new ItemStackHandler(9);
                craftingInventory.deserializeNBT(stack.getTag().getCompound("CraftingInventory"));
                NbtHelper.set(craftingUpgrade, ModDataHelper.BACKPACK_CONTAINER, craftingInventory);
                this.setStarterUpgrade(craftingUpgrade);

                stack.getTag().remove("CraftingInventory");
                this.upgradeManager.updateUpgrades();
            }
        }
    }

    private static void decreaseAbilityCooldown(ItemStack stack, Player player) {
        if(player.level().isClientSide || NbtHelper.getOrDefault(stack, ModDataHelper.COOLDOWN, 0) <= 0) {
            return;
        }
        BackpackWrapper wrapper = ComponentUtils.getBackpackWrapper(player, stack, ComponentUtils.NO_ITEMS.get());
        if(wrapper == null) return; //Carpet mod fix
        wrapper.setCooldown(Math.max(0, wrapper.getCooldown() - 100));
    }
}
