package com.tiviacz.travelersbackpack.network;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackSettingsMenu;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record ServerboundSlotPacket(int selectType, List<Integer> unsortables,
                                    List<Pair<Integer, Boolean>> memorizedSlots) implements CustomPacketPayload {
    public static final Type<ServerboundSlotPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersBackpack.MODID, "slots"));
    private static final StreamCodec<ByteBuf, Pair<Integer, Boolean>> MEMORIZED_SLOT_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Pair::getFirst,
            ByteBufCodecs.BOOL, Pair::getSecond,
            Pair::of
    );
    public static final StreamCodec<FriendlyByteBuf, ServerboundSlotPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ServerboundSlotPacket::selectType,
            ByteBufCodecs.INT.apply(ByteBufCodecs.list()), ServerboundSlotPacket::unsortables,
            MEMORIZED_SLOT_CODEC.apply(ByteBufCodecs.list()), ServerboundSlotPacket::memorizedSlots,
            ServerboundSlotPacket::new
    );

    public static final int UNSORTABLES = 0;
    public static final int MEMORY = 1;

    public static void handle(ServerboundSlotPacket message, ServerPlayNetworking.Context ctx) {
        ctx.player().getServer().execute(() -> {
            if(!(ctx.player().containerMenu instanceof BackpackSettingsMenu menu)) return;
            if(message.selectType() != UNSORTABLES && message.selectType() != MEMORY) return;

            BackpackWrapper wrapper = menu.getWrapper();
            int storageEnd = menu.BACKPACK_INV_END;

            if(message.selectType() == UNSORTABLES) {
                wrapper.setUnsortableSlots(message.unsortables().stream().filter(index -> index >= 0 && index < storageEnd).distinct().toList());
            }
            if(message.selectType() == MEMORY) {
                List<Pair<Integer, Pair<ItemStack, Boolean>>> oldMemoryStacks = wrapper.getMemorySlots();
                List<Pair<Integer, Pair<ItemStack, Boolean>>> memoryStacks = new ArrayList<>();
                Set<Integer> addedSlots = new HashSet<>();
                for(Pair<Integer, Boolean> memorizedSlot : message.memorizedSlots()) {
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
            }

            //Update backpack data on clients
            wrapper.sendDataToClients(ModDataComponents.SLOTS);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
