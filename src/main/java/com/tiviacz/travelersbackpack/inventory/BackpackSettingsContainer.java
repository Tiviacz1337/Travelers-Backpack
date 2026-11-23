package com.tiviacz.travelersbackpack.inventory;

import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackSettingsMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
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

    public static FriendlyByteBuf saveSettingsExtraData(FriendlyByteBuf buf, int screenID, int index) {
        buf.writeBoolean(false);
        buf.writeInt(screenID);
        buf.writeBlockPos(BlockPos.ZERO); //Not used
        buf.writeInt(index);
        return buf;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        if(this.openContext.isEquipped()) {
            return new BackpackSettingsMenu(pContainerId, pPlayerInventory, ComponentUtils.getBackpackWrapper(this.player));
        } else {
            return new BackpackSettingsMenu(pContainerId, pPlayerInventory, new BackpackWrapper(this.stack, this.openContext, pPlayer, pPlayer.level(), this.index));
        }
    }

    public static void openSettings(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext, int index) {
        if(!serverPlayerEntity.level().isClientSide) {
            serverPlayerEntity.openMenu(new ExtendedScreenHandlerFactory() {
                @Override
                public void writeScreenOpeningData(ServerPlayer player, FriendlyByteBuf buf) {
                    saveSettingsExtraData(buf, openContext.getId(), index);
                }

                @Override
                public Component getDisplayName() {
                    return Component.translatable("screen.travelersbackpack.item");
                }

                @Override
                public boolean shouldCloseCurrentScreen() {
                    return false;
                }

                @Override
                public @Nullable AbstractContainerMenu createMenu(int i, Inventory inventory, Player player) {
                    if(openContext.isEquipped()) {
                        return new BackpackSettingsMenu(i, inventory, ComponentUtils.getBackpackWrapper(player));
                    } else {
                        return new BackpackSettingsMenu(i, inventory, new BackpackWrapper(stack, openContext, player, player.level(), index));
                    }
                }
            });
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