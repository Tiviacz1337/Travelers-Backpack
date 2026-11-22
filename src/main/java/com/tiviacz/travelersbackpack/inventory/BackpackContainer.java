package com.tiviacz.travelersbackpack.inventory;

import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackItemMenu;
import com.tiviacz.travelersbackpack.network.ClientboundSyncAttachmentPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public record BackpackContainer(ItemStack stack, Player player, OpenContext openContext,
                                int index,
                                boolean triggerClientSideContainerClosing) implements MenuProvider, Nameable {
    public BackpackContainer(ItemStack stack, Player player, OpenContext openContext, int index) {
        this(stack, player, openContext, index, true);
    }

    public BackpackContainer(ItemStack stack, Player player, OpenContext openContext) {
        this(stack, player, openContext, -1, true);
    }

    /**
     * @deprecated Use {@link #BackpackContainer(ItemStack, Player, OpenContext, int, boolean)} instead.
     */
    @Deprecated
    public BackpackContainer(ItemStack stack, Player player, int screenID, int index, boolean triggerClientSideContainerClosing) {
        this(stack, player, OpenContext.fromId(screenID), index, triggerClientSideContainerClosing);
    }

    /**
     * @deprecated Use {@link #BackpackContainer(ItemStack, Player, OpenContext, int)} instead.
     */
    @Deprecated
    public BackpackContainer(ItemStack stack, Player player, int screenID, int index) {
        this(stack, player, OpenContext.fromId(screenID), index, true);
    }

    /**
     * @deprecated Use {@link #BackpackContainer(ItemStack, Player, OpenContext)} instead.
     */
    @Deprecated
    public BackpackContainer(ItemStack stack, Player player, int screenID) {
        this(stack, player, OpenContext.fromId(screenID), -1, true);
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

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        if(this.openContext.isEquipped()) {
            return new BackpackItemMenu(pContainerId, pPlayerInventory, AttachmentUtils.getBackpackWrapper(this.player));
        } else {
            return new BackpackItemMenu(pContainerId, pPlayerInventory, new BackpackWrapper(this.stack, this.openContext, pPlayer, this.index));
        }
    }

    @Override
    public boolean shouldTriggerClientSideContainerClosingOnOpen() {
        return this.triggerClientSideContainerClosing;
    }

    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, @Nullable Player target, OpenContext openContext) {
        buf.writeInt(openContext.getId());
        buf.writeInt(target == null ? -1 : target.getId());
        return buf;
    }

    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, int index, OpenContext openContext) {
        buf.writeInt(openContext.getId());
        buf.writeInt(index);
        return buf;
    }

    //Capability
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext) {
        if(!serverPlayerEntity.level().isClientSide) {
            serverPlayerEntity.openMenu(new BackpackContainer(stack, serverPlayerEntity, openContext), buf -> saveExtraData(buf, null, openContext));
        }
    }

    //Item
    public static void openBackpack(ServerPlayer serverPlayerEntity, ItemStack stack, OpenContext openContext, int index) {
        if(!serverPlayerEntity.level().isClientSide) {
            serverPlayerEntity.openMenu(new BackpackContainer(stack, serverPlayerEntity, openContext, index, false), buf -> saveExtraData(buf, index, openContext));
        }
    }

    public static void openAnotherPlayerBackpack(ServerPlayer opener, ServerPlayer targetPlayer, ItemStack stack, OpenContext openContext) {
        if(!opener.level().isClientSide) {
            synchroniseToOpener(opener, targetPlayer);
            opener.openMenu(new BackpackContainer(stack, targetPlayer, openContext), buf -> saveExtraData(buf, targetPlayer, openContext));
        }
    }

    /**
     * @deprecated Use {@link #saveExtraData(FriendlyByteBuf, Player, OpenContext)} instead.
     */
    @Deprecated
    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, @Nullable Player target, int screenID) {
        return saveExtraData(buf, target, OpenContext.fromId(screenID));
    }

    /**
     * @deprecated Use {@link #saveExtraData(FriendlyByteBuf, int, OpenContext)} instead.
     */
    @Deprecated
    public static FriendlyByteBuf saveExtraData(FriendlyByteBuf buf, int index, int screenID) {
        return saveExtraData(buf, index, OpenContext.fromId(screenID));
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
        if(opener != null) {
            AttachmentUtils.getAttachment(target).ifPresent(cap -> PacketDistributor.sendToPlayer(opener, new ClientboundSyncAttachmentPacket(target.getId(), cap.getBackpack())));
        }
    }
}