package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.common.BackpackManager;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.init.ModNetwork;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public record ServerboundRetrieveBackpackPacket(boolean value) implements IPacket<ServerboundRetrieveBackpackPacket> {
    public static ServerboundRetrieveBackpackPacket decode(FriendlyByteBuf buffer) {
        boolean value = buffer.readBoolean();

        return new ServerboundRetrieveBackpackPacket(value);
    }

    public void encode(ServerboundRetrieveBackpackPacket message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.value);
    }

    public static void handle(MinecraftServer server, ServerPlayer player, ServerGamePacketListenerImpl handler, FriendlyByteBuf buf, PacketSender responseSender) {
        server.execute(() -> {
            if(player.containerMenu instanceof InventoryMenu menu && menu.getCarried().isEmpty()) {
                ComponentUtils.getComponentOptional(player).ifPresent(attachment -> {
                    if(attachment.hasBackpack()) {
                        ItemStack backpack = attachment.getBackpack().copy();
                        BackpackManager.addBackpack(player, backpack);
                        attachment.remove();
                        menu.setCarried(backpack);
                    }
                });
            }
        });
    }

    @Override
    public ResourceLocation getPacketId() {
        return ModNetwork.RETRIEVE_BACKPACK_ID;
    }
}