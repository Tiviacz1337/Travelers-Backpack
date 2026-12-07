package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.capability.CapabilityUtils;
import com.tiviacz.travelersbackpack.common.BackpackManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerboundRetrieveBackpackPacket(boolean value) {

    public static ServerboundRetrieveBackpackPacket decode(final FriendlyByteBuf buffer) {
        boolean value = buffer.readBoolean();

        return new ServerboundRetrieveBackpackPacket(value);
    }

    public static void encode(final ServerboundRetrieveBackpackPacket message, final FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.value);
    }

    public static void handle(final ServerboundRetrieveBackpackPacket message, final Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if(player != null && player.containerMenu instanceof InventoryMenu menu && menu.getCarried().isEmpty()) {
                CapabilityUtils.getCapability(player).ifPresent(attachment -> {
                    if(attachment.hasBackpack()) {
                        ItemStack backpack = attachment.getBackpack().copy();
                        BackpackManager.addBackpack(player, backpack);
                        attachment.remove();
                        menu.setCarried(backpack);
                    }
                });
            }
        });

        ctx.get().setPacketHandled(true);
    }
}