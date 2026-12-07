package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.common.BackpackManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ServerboundRetrieveBackpackPacket() implements CustomPacketPayload {
    public static final Type<ServerboundRetrieveBackpackPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersBackpack.MODID, "retrieve_backpack"));
    public static final ServerboundRetrieveBackpackPacket INSTANCE = new ServerboundRetrieveBackpackPacket();
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundRetrieveBackpackPacket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    public static void handle(ServerboundRetrieveBackpackPacket message, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if(ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof InventoryMenu menu && menu.getCarried().isEmpty()) {
                AttachmentUtils.getAttachment(player).ifPresent(attachment -> {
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
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}