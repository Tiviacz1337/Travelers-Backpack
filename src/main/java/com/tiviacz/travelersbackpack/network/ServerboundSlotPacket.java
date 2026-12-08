package com.tiviacz.travelersbackpack.network;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.init.ModNetwork;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackSettingsMenu;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ServerboundSlotPacket implements IPacket<ServerboundSlotPacket> {
    private final int selectType;
    private final List<?> slotsData;

    public ServerboundSlotPacket(int selectType, List<?> slotsData) {
        this.selectType = selectType;
        this.slotsData = slotsData;
    }

    public static ServerboundSlotPacket decode(FriendlyByteBuf buffer) {
        int selectType = buffer.readInt();
        List<?> slotsData = new ArrayList<>();
        if(selectType == UNSORTABLES) {
            slotsData = buffer.readIntIdList().intStream().boxed().collect(Collectors.toList());
        }
        if(selectType == MEMORY) {
            slotsData = buffer.readList(buf -> Pair.of(buf.readVarInt(), buf.readBoolean()));
        }
        return new ServerboundSlotPacket(selectType, slotsData);
    }

    public void encode(ServerboundSlotPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.selectType);
        List<?> slotsData = message.slotsData;
        if(message.selectType == UNSORTABLES) {
            List<Integer> unsortables = (List<Integer>)slotsData;
            buffer.writeIntIdList(new IntArrayList(unsortables.stream().mapToInt(Integer::intValue).toArray()));
        }
        if(message.selectType == MEMORY) {
            buffer.writeCollection((List<Pair<Integer, Boolean>>)slotsData, (buf, pair) -> {
                buf.writeVarInt(pair.getFirst());
                buf.writeBoolean(pair.getSecond());
            });
        }
    }

    public ResourceLocation getPacketId() {
        return ModNetwork.SLOTS_ID;
    }

    public static final int UNSORTABLES = 0;
    public static final int MEMORY = 1;

    public static void handle(MinecraftServer server, ServerPlayer player, ServerGamePacketListenerImpl handler, FriendlyByteBuf buf, PacketSender responseSender) {
        ServerboundSlotPacket message = decode(buf);
        server.execute(() -> {
            if(!(player.containerMenu instanceof BackpackSettingsMenu menu)) return;
            if(message.selectType != UNSORTABLES && message.selectType != MEMORY) return;

            BackpackWrapper wrapper = menu.getWrapper();
            int storageEnd = menu.BACKPACK_INV_END;
            String syncKey = null;

            if(message.selectType == UNSORTABLES) {
                wrapper.setUnsortableSlots(((List<Integer>)message.slotsData).stream().filter(index -> index >= 0 && index < storageEnd).distinct().toList());
                syncKey = ModDataHelper.UNSORTABLE_SLOTS;
            }
            if(message.selectType == MEMORY) {
                List<Pair<Integer, Pair<ItemStack, Boolean>>> oldMemoryStacks = wrapper.getMemorySlots();
                List<Pair<Integer, Pair<ItemStack, Boolean>>> memoryStacks = new ArrayList<>();
                Set<Integer> addedSlots = new HashSet<>();
                for(Pair<Integer, Boolean> memorizedSlot : (List<Pair<Integer, Boolean>>)message.slotsData) {
                    int index = memorizedSlot.getFirst();
                    if(index < 0 || index >= storageEnd || !addedSlots.add(index)) {
                        continue;
                    }
                    ItemStack retrievedStack = memorizedSlot.getSecond() ? menu.getSlot(index).getItem().copy() : menu.getSlot(index).getItem().getItem().getDefaultInstance();
                    if(retrievedStack.isEmpty()) {
                        for(Pair<Integer, Pair<ItemStack, Boolean>> oldMemorizedSlot : oldMemoryStacks) {
                            if(oldMemorizedSlot.getFirst() == index) {
                                retrievedStack = oldMemorizedSlot.getSecond().getFirst();
                                break;
                            }
                        }
                    }
                    if(retrievedStack.isEmpty()) {
                        continue; //not allowed in codec
                    }
                    memoryStacks.add(Pair.of(index, Pair.of(retrievedStack, memorizedSlot.getSecond())));
                }
                wrapper.setMemorySlots(memoryStacks);
                syncKey = ModDataHelper.MEMORY_SLOTS;
            }

            //Update backpack data on clients
            wrapper.sendDataToClients(syncKey);
        });
    }
}