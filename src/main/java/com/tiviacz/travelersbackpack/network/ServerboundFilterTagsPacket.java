package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.upgrades.FilterUpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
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

public record ServerboundFilterTagsPacket(int slot, List<String> tags) implements CustomPacketPayload {
    public static final Type<ServerboundFilterTagsPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TravelersBackpack.MODID, "filter_tags"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundFilterTagsPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ServerboundFilterTagsPacket::slot,
            ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(256)), ServerboundFilterTagsPacket::tags,
            ServerboundFilterTagsPacket::new
    );

    public static void handle(ServerboundFilterTagsPacket message, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if(!(ctx.player().containerMenu instanceof BackpackBaseMenu menu)) return;

            BackpackWrapper wrapper = menu.getWrapper();
            if(message.slot() < 0 || message.slot() >= wrapper.getUpgrades().size()) return;

            UpgradeBase<?> upgrade = wrapper.getUpgradeManager().mappedUpgrades.getOrDefault(message.slot(), Optional.empty()).orElse(null);
            if(!(upgrade instanceof FilterUpgradeBase<?, ?> filterUpgrade)) return;

            List<String> tags = message.tags().stream().filter(tag -> Identifier.tryParse(tag) != null).distinct().toList();

            ItemStack upgradeStack = StacksHandlerUtils.getStackInSlot(wrapper.getUpgrades(), message.slot()).copy();
            upgradeStack.set(ModDataComponents.FILTER_TAGS, tags);
            StacksHandlerUtils.setStackInSlot(wrapper.getUpgrades(), message.slot(), upgradeStack);

            filterUpgrade.getFilterSettings().updateFilterTags(tags);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}