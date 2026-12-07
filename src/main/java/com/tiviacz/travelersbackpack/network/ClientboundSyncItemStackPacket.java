package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.inventory.menu.AbstractBackpackMenu;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackItemMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

public class ClientboundSyncItemStackPacket {
    private final int entityID;
    private final int slot;
    private final Item itemInstance;
    private final CompoundTag map;

    public ClientboundSyncItemStackPacket(int entityId, int slot, Item itemInstance, CompoundTag map) {
        this.entityID = entityId;
        this.slot = slot;
        this.itemInstance = itemInstance;
        this.map = map;
    }

    public static ClientboundSyncItemStackPacket decode(FriendlyByteBuf buffer) {
        int entityID = buffer.readInt();
        int slot = buffer.readInt();
        Item itemInstance = buffer.readById(BuiltInRegistries.ITEM);
        CompoundTag map = buffer.readNbt();

        return new ClientboundSyncItemStackPacket(entityID, slot, itemInstance, map);
    }

    public static void encode(ClientboundSyncItemStackPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.entityID);
        buffer.writeInt(message.slot);
        buffer.writeId(BuiltInRegistries.ITEM, message.itemInstance);
        buffer.writeNbt(message.map);
    }

    public static void handle(ClientboundSyncItemStackPacket message, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
        {
            Player player = (Player)Minecraft.getInstance().player.level().getEntity(message.entityID);
            if(player == null) {
                return;
            }

            //Sync clientside wrapper if integration enabled (Wrapper created on the fly)
            if(message.slot == -1) {
                if(player.containerMenu instanceof AbstractBackpackMenu menu && menu.getWrapper().getOpenContext().isEquipped()) {
                    ItemStack oldStack = menu.getWrapper().getBackpackStack().copy();
                    for(String key : message.map.getAllKeys()) {
                        oldStack.getOrCreateTag().put(key, message.map.get(key));
                    }
                    menu.getWrapper().setBackpackStack(oldStack);
                }
                return;
            }

            List<ItemStack> items = player.getInventory().items;
            if(message.slot < 0 || message.slot >= items.size()) return;

            ItemStack backpack = items.get(message.slot);
            if(backpack.is(message.itemInstance)) {
                //Sync component changes on client
                for(String key : message.map.getAllKeys()) {
                    backpack.getOrCreateTag().put(key, message.map.get(key));
                }

                //Update Item Backpack, only if menu of backpack from inventory is opened
                if(player.containerMenu instanceof BackpackItemMenu menu && menu.getWrapper().getOpenContext().isItem()) {
                    menu.getWrapper().setBackpackStack(backpack);
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
