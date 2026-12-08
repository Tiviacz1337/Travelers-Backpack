package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.init.ModNetwork;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.upgrades.FilterUpgradeBase;
import com.tiviacz.travelersbackpack.inventory.upgrades.UpgradeBase;
import com.tiviacz.travelersbackpack.util.NbtHelper;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ServerboundFilterTagsPacket implements IPacket<ServerboundFilterTagsPacket> {
    private final int slot;
    private final List<String> tags;

    public ServerboundFilterTagsPacket(int slot, List<String> tags) {
        this.slot = slot;
        this.tags = tags;
    }

    public static ServerboundFilterTagsPacket decode(FriendlyByteBuf buffer) {
        int slot = buffer.readInt();
        List<String> tags = buffer.readCollection(size -> {
            if(size > 256) {
                throw new DecoderException(size + " elements exceeded max size of: 256");
            }
            return new ArrayList<>(size);
        }, buf -> buf.readUtf(256));

        return new ServerboundFilterTagsPacket(slot, tags);
    }

    public void encode(ServerboundFilterTagsPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.slot);
        buffer.writeCollection(message.tags, (buf, tag) -> buf.writeUtf(tag, 256));
    }

    public ResourceLocation getPacketId() {
        return ModNetwork.FILTER_TAGS_ID;
    }

    public static void handle(MinecraftServer server, ServerPlayer player, ServerGamePacketListenerImpl handler, FriendlyByteBuf buf, PacketSender responseSender) {
        ServerboundFilterTagsPacket message = decode(buf);

        server.execute(() -> {
            if(!(player.containerMenu instanceof BackpackBaseMenu menu)) return;

            BackpackWrapper wrapper = menu.getWrapper();
            if(message.slot < 0 || message.slot >= wrapper.getUpgrades().getSlots()) return;

            UpgradeBase<?> upgrade = wrapper.getUpgradeManager().mappedUpgrades.getOrDefault(message.slot, Optional.empty()).orElse(null);
            if(!(upgrade instanceof FilterUpgradeBase<?, ?> filterUpgrade)) return;

            List<String> tags = message.tags.stream().filter(tag -> ResourceLocation.tryParse(tag) != null).distinct().toList();

            ItemStack upgradeStack = wrapper.getUpgrades().getStackInSlot(message.slot).copy();
            NbtHelper.set(upgradeStack, ModDataHelper.FILTER_TAGS, tags);
            wrapper.getUpgrades().setStackInSlot(message.slot, upgradeStack);

            filterUpgrade.getFilterSettings().updateFilterTags(tags);
        });
    }
}