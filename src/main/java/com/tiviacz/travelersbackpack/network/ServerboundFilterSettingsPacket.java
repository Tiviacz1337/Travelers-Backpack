package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.filter.IFilter;
import com.tiviacz.travelersbackpack.util.StacksHandlerUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

public record ServerboundFilterSettingsPacket(int slot, List<Integer> settings) implements CustomPacketPayload {
    public static final Type<ServerboundFilterSettingsPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TravelersBackpack.MODID, "filter_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundFilterSettingsPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ServerboundFilterSettingsPacket::slot,
            ByteBufCodecs.INT.apply(ByteBufCodecs.list()), ServerboundFilterSettingsPacket::settings,
            ServerboundFilterSettingsPacket::new
    );

    public static void handle(ServerboundFilterSettingsPacket message, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if(!(ctx.player().containerMenu instanceof BackpackBaseMenu menu)) return;

            BackpackWrapper wrapper = menu.getWrapper();
            if(message.slot() < 0 || message.slot() >= wrapper.getUpgrades().size()) return;

            UpgradeBase<?> upgrade = wrapper.getUpgradeManager().mappedUpgrades.getOrDefault(message.slot(), Optional.empty()).orElse(null);
            if(!(upgrade instanceof IFilter filter) || message.settings().size() != filter.getFilter().size()) return;

            ItemStack upgradeStack = StacksHandlerUtils.getStackInSlot(wrapper.getUpgrades(), message.slot()).copy();
            upgradeStack.set(ModDataComponents.FILTER_SETTINGS, List.copyOf(message.settings()));
            StacksHandlerUtils.setStackInSlot(wrapper.getUpgrades(), message.slot(), upgradeStack);

            filter.updateSettings();
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
