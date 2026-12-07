package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.filter.IFilter;
import com.tiviacz.travelersbackpack.util.NbtHelper;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class ServerboundFilterSettingsPacket {
    private final int slot;
    private final List<Integer> settings;

    public ServerboundFilterSettingsPacket(int slot, List<Integer> settings) {
        this.slot = slot;
        this.settings = settings;
    }

    public static ServerboundFilterSettingsPacket decode(FriendlyByteBuf buffer) {
        int slot = buffer.readInt();
        List<Integer> settings = buffer.readIntIdList().intStream().boxed().collect(Collectors.toList());

        return new ServerboundFilterSettingsPacket(slot, settings);
    }

    public static void encode(ServerboundFilterSettingsPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.slot);
        buffer.writeIntIdList(new IntArrayList(message.settings.stream().mapToInt(Integer::intValue).toArray()));
    }

    public static void handle(ServerboundFilterSettingsPacket message, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if(player == null || !(player.containerMenu instanceof BackpackBaseMenu menu)) return;

            BackpackWrapper wrapper = menu.getWrapper();
            if(message.slot < 0 || message.slot >= wrapper.getUpgrades().getSlots()) return;

            UpgradeBase<?> upgrade = wrapper.getUpgradeManager().mappedUpgrades.getOrDefault(message.slot, Optional.empty()).orElse(null);
            if(!(upgrade instanceof IFilter filter) || message.settings.size() != filter.getFilter().size()) return;

            ItemStack upgradeStack = wrapper.getUpgrades().getStackInSlot(message.slot).copy();
            NbtHelper.set(upgradeStack, ModDataHelper.FILTER_SETTINGS, List.copyOf(message.settings));
            wrapper.getUpgrades().setStackInSlot(message.slot, upgradeStack);

            filter.updateSettings();
        });
        ctx.get().setPacketHandled(true);
    }
}