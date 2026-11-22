package com.tiviacz.travelersbackpack.inventory;

import com.tiviacz.travelersbackpack.capability.CapabilityUtils;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackSettingsMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public record BackpackSettingsContainer(ItemStack stack, Player player, OpenContext openContext,
                                        int index) implements MenuProvider, Nameable {
    /**
     * @deprecated Use {@link #BackpackSettingsContainer(ItemStack, Player, OpenContext, int)} instead.
     */
    @Deprecated
    public BackpackSettingsContainer(ItemStack stack, Player player, int screenID, int index) {
        this(stack, player, OpenContext.fromId(screenID), index);
    }

    /**
     * @deprecated Use {@link #openContext()} instead.
     */
    @Deprecated
    public int screenID() {
        return this.openContext.getId();
    }

    @Override
    public Component getName() {
        return Component.translatable("screen.travelersbackpack.item");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("screen.travelersbackpack.item");
    }

    public static FriendlyByteBuf saveSettingsExtraData(FriendlyByteBuf buf, OpenContext openContext, int index) {
        buf.writeBoolean(false);
        buf.writeInt(openContext.getId());
        buf.writeBlockPos(BlockPos.ZERO); //Not used
        buf.writeInt(index);
        return buf;
    }

    /**
     * @deprecated Use {@link #saveSettingsExtraData(FriendlyByteBuf, OpenContext, int)} instead.
     */
    @Deprecated
    public static FriendlyByteBuf saveSettingsExtraData(FriendlyByteBuf buf, int screenID, int index) {
        return saveSettingsExtraData(buf, OpenContext.fromId(screenID), index);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        if(this.openContext.isEquipped()) {
            return new BackpackSettingsMenu(pContainerId, pPlayerInventory, CapabilityUtils.getBackpackWrapper(this.player));
        } else {
            return new BackpackSettingsMenu(pContainerId, pPlayerInventory, new BackpackWrapper(this.stack, this.openContext, pPlayer, this.index));
        }
    }

    public static void openSettings(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext, int index) {
        if(!serverPlayerEntity.level().isClientSide) {
            NetworkHooks.openScreen(serverPlayerEntity, new BackpackSettingsContainer(stack, serverPlayerEntity, openContext, index), buf -> saveSettingsExtraData(buf, openContext, index));
        }
    }

    /**
     * @deprecated Use {@link #openSettings(ServerPlayer, ItemStack, OpenContext, int)} instead.
     */
    @Deprecated
    public static void openSettings(ServerPlayer serverPlayerEntity, ItemStack stack, int screenID, int index) {
        openSettings(serverPlayerEntity, stack, OpenContext.fromId(screenID), index);
    }
}