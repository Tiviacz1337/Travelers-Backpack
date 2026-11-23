package com.tiviacz.travelersbackpack.inventory;

import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.component.TravelersBackpackComponent;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackItemMenu;
import dev.onyxstudios.cca.api.v3.component.ComponentProvider;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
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

public class BackpackContainer implements MenuProvider, Nameable {
    public final ItemStack stack;
    public final Player player;
    public final OpenContext openContext;
    /**
     * @deprecated Use {@link #openContext} instead.
     */
    @Deprecated
    public final int screenID;
    public final int index;

    public BackpackContainer(ItemStack stack, Player player, OpenContext openContext) {
        this(stack, player, openContext, -1);
    }

    public BackpackContainer(ItemStack stack, Player player, OpenContext openContext, int index) {
        this.stack = stack;
        this.player = player;
        this.openContext = openContext;
        this.screenID = openContext.getId();
        this.index = index;
    }

    /**
     * @deprecated Use {@link #BackpackContainer(ItemStack, Player, OpenContext)} instead.
     */
    @Deprecated
    public BackpackContainer(ItemStack stack, Player player, int screenID) {
        this(stack, player, OpenContext.fromId(screenID), -1);
    }

    /**
     * @deprecated Use {@link #BackpackContainer(ItemStack, Player, OpenContext, int)} instead.
     */
    @Deprecated
    public BackpackContainer(ItemStack stack, Player player, int screenID, int index) {
        this(stack, player, OpenContext.fromId(screenID), index);
    }

    @Override
    public Component getName() {
        return Component.translatable("screen.travelersbackpack.item");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("screen.travelersbackpack.item");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        if(this.openContext.isEquipped()) {
            return new BackpackItemMenu(pContainerId, pPlayerInventory, ComponentUtils.getBackpackWrapper(this.player));
        } else {
            return new BackpackItemMenu(pContainerId, pPlayerInventory, new BackpackWrapper(this.stack, this.openContext, pPlayer, pPlayer.level(), this.index));
        }
    }

    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, @Nullable Player target, int screenID) {
        buf.writeInt(screenID);
        buf.writeInt(target == null ? -1 : target.getId());
        return buf;
    }

    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, int index, int screenID) {
        buf.writeInt(screenID);
        buf.writeInt(index);
        return buf;
    }

    //Component
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext) {
        if(!serverPlayerEntity.level().isClientSide) {
            serverPlayerEntity.openMenu(new ExtendedScreenHandlerFactory() {
                @Override
                public void writeScreenOpeningData(ServerPlayer player, FriendlyByteBuf buf) {
                    saveExtraData(buf, null, openContext.getId());
                }

                @Override
                public Component getDisplayName() {
                    return Component.translatable("screen.travelersbackpack.item");
                }

                @Override
                public @Nullable AbstractContainerMenu createMenu(int i, Inventory inventory, Player player) {
                    if(openContext.isEquipped()) {
                        return new BackpackItemMenu(i, inventory, ComponentUtils.getBackpackWrapper(player));
                    } else {
                        return new BackpackItemMenu(i, inventory, new BackpackWrapper(stack, openContext, player, player.level()));
                    }
                }
            });
        }
    }

    //Item
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext, int index) {
        if(!serverPlayerEntity.level().isClientSide) {
            serverPlayerEntity.openMenu(new ExtendedScreenHandlerFactory() {
                @Override
                public void writeScreenOpeningData(ServerPlayer player, FriendlyByteBuf buf) {
                    saveExtraData(buf, index, openContext.getId());
                }

                @Override
                public boolean shouldCloseCurrentScreen() {
                    return false;
                }

                @Override
                public Component getDisplayName() {
                    return Component.translatable("screen.travelersbackpack.item");
                }

                @Override
                public @Nullable AbstractContainerMenu createMenu(int i, Inventory inventory, Player player) {
                    if(openContext.isEquipped()) {
                        return new BackpackItemMenu(i, inventory, ComponentUtils.getBackpackWrapper(player));
                    } else {
                        return new BackpackItemMenu(i, inventory, new BackpackWrapper(stack, openContext, player, player.level(), index));
                    }
                }
            });
        }
    }

    public static void openAnotherPlayerBackpack(ServerPlayer opener, ServerPlayer targetPlayer, ItemStack stack, OpenContext openContext) {
        if(!opener.level().isClientSide) {
            synchroniseToOpener(opener, targetPlayer);

            opener.openMenu(new ExtendedScreenHandlerFactory() {
                @Override
                public void writeScreenOpeningData(ServerPlayer player, FriendlyByteBuf buf) {
                    saveExtraData(buf, targetPlayer, openContext.getId());
                }

                @Override
                public Component getDisplayName() {
                    return Component.translatable("screen.travelersbackpack.item");
                }

                @Override
                public @Nullable AbstractContainerMenu createMenu(int i, Inventory inventory, Player player) {
                    if(openContext.isEquipped()) {
                        return new BackpackItemMenu(i, inventory, ComponentUtils.getBackpackWrapper(targetPlayer));
                    } else {
                        return new BackpackItemMenu(i, inventory, new BackpackWrapper(stack, openContext, player, player.level()));
                    }
                }
            });
        }
    }

    /**
     * @deprecated Use {@link #openBackpack(ServerPlayer, ItemStack, OpenContext)} instead.
     */
    @Deprecated
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, int screenID) {
        openBackpack(serverPlayerEntity, stack, OpenContext.fromId(screenID));
    }

    /**
     * @deprecated Use {@link #openBackpack(ServerPlayer, ItemStack, OpenContext, int)} instead.
     */
    @Deprecated
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, int screenID, int index) {
        openBackpack(serverPlayerEntity, stack, OpenContext.fromId(screenID), index);
    }

    /**
     * @deprecated Use {@link #openAnotherPlayerBackpack(ServerPlayer, ServerPlayer, ItemStack, OpenContext)} instead.
     */
    @Deprecated
    public static void openAnotherPlayerBackpack(ServerPlayer opener, ServerPlayer targetPlayer, ItemStack stack, int screenID) {
        openAnotherPlayerBackpack(opener, targetPlayer, stack, OpenContext.fromId(screenID));
    }

    public static void synchroniseToOpener(ServerPlayer opener, ServerPlayer target) {
        if(opener != null) { //Sync data from target to opener
            ComponentUtils.WEARABLE.syncWith(opener, (ComponentProvider)target, (buf, rec) -> ((TravelersBackpackComponent)ComponentUtils.WEARABLE.get(target)).writeSyncPacket(ComponentUtils.getWearingBackpack(target), buf, rec, false), p -> true);
        }
    }
}