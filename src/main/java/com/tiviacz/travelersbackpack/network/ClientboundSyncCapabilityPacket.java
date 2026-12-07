package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.capability.CapabilityUtils;
import com.tiviacz.travelersbackpack.util.ItemStackUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ClientboundSyncCapabilityPacket {
    private final int entityID;
    private final ItemStack backpack;
    private final boolean removeData;

    public ClientboundSyncCapabilityPacket(int entityID, ItemStack serverBackpack) {
        this(entityID, ItemStackUtils.reduceSize(serverBackpack), false);
    }

    public ClientboundSyncCapabilityPacket(int entityID, ItemStack backpack, boolean removeData) {
        this.entityID = entityID;
        this.backpack = backpack;
        this.removeData = removeData;
    }

    public static ClientboundSyncCapabilityPacket decode(FriendlyByteBuf buffer) {
        int entityID = buffer.readInt();
        ItemStack backpack = buffer.readItem();
        boolean removeData = buffer.readBoolean();
        return new ClientboundSyncCapabilityPacket(entityID, backpack, removeData);
    }

    public static void encode(ClientboundSyncCapabilityPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.entityID);
        buffer.writeItem(message.backpack);
        buffer.writeBoolean(message.removeData);
    }

    public static void handle(ClientboundSyncCapabilityPacket message, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            Player player = (Player)Minecraft.getInstance().level.getEntity(message.entityID);
            CapabilityUtils.getCapability(player).ifPresent(data -> {
                if(message.removeData) {
                    data.remove();
                } else {
                    data.updateBackpack(message.backpack);
                }
            });
        });
        ctx.get().setPacketHandled(true);
    }
}