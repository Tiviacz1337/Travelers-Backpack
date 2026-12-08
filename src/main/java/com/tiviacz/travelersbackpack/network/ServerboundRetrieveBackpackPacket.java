package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.common.BackpackManager;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

public record ServerboundRetrieveBackpackPacket() implements CustomPacketPayload {
    public static final Type<ServerboundRetrieveBackpackPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersBackpack.MODID, "retrieve_backpack"));
    public static final ServerboundRetrieveBackpackPacket INSTANCE = new ServerboundRetrieveBackpackPacket();
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundRetrieveBackpackPacket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    public static void handle(ServerboundRetrieveBackpackPacket message, ServerPlayNetworking.Context ctx) {
        ctx.player().getServer().execute(() -> {
            ServerPlayer player = ctx.player();
            if(player.containerMenu instanceof InventoryMenu menu && menu.getCarried().isEmpty()) {
                ComponentUtils.getComponent(player).ifPresent(attachment -> {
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