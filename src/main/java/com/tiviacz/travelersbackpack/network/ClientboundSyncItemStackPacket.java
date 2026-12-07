package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.util.ItemStackUtils;
import com.tiviacz.travelersbackpack.inventory.menu.AbstractBackpackMenu;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackItemMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record ClientboundSyncItemStackPacket(int entityId, int slot, Holder<Item> itemInstance,
                                             DataComponentMap map) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TravelersBackpack.MODID, "sync_itemstack");
    public static final Type<ClientboundSyncItemStackPacket> TYPE = new Type<>(ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundSyncItemStackPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ClientboundSyncItemStackPacket::entityId,
            ByteBufCodecs.INT, ClientboundSyncItemStackPacket::slot,
            ByteBufCodecs.holderRegistry(Registries.ITEM), ClientboundSyncItemStackPacket::itemInstance,
            ItemStackUtils.DATA_COMPONENT_MAP_STREAM_CODEC, ClientboundSyncItemStackPacket::map,
            ClientboundSyncItemStackPacket::new
    );

    public static void handle(ClientboundSyncItemStackPacket message, IPayloadContext ctx) {
        if(ctx.flow().isClientbound()) {
            ctx.enqueueWork(() -> {
                Player player = (Player)Minecraft.getInstance().player.level().getEntity(message.entityId());
                if(player == null) {
                    return;
                }

                //Sync clientside wrapper if integration enabled (Wrapper created on the fly)
                if(message.slot() == -1) {
                    if(player.containerMenu instanceof AbstractBackpackMenu menu && menu.getWrapper().getOpenContext().isEquipped()) {
                        ItemStack oldStack = menu.getWrapper().getBackpackStack().copy();
                        oldStack.applyComponents(message.map());
                        menu.getWrapper().setBackpackStack(oldStack);
                    }
                    return;
                }

                List<ItemStack> items = player.getInventory().items;
                if(message.slot() < 0 || message.slot() >= items.size()) return;

                ItemStack backpack = items.get(message.slot());
                if(backpack.is(message.itemInstance().value())) {
                    //Sync component changes on client
                    backpack.applyComponents(message.map());

                    //Update Item Backpack, only if menu of backpack from inventory is opened
                    if(player.containerMenu instanceof BackpackItemMenu menu && menu.getWrapper().getOpenContext().isItem()) {
                        menu.getWrapper().setBackpackStack(backpack);
                    }
                }
            });
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}