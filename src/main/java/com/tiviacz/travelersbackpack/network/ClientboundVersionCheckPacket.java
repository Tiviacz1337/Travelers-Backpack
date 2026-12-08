package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.init.ModNetwork;
import com.tiviacz.travelersbackpack.util.LogHelper;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public record ClientboundVersionCheckPacket(String version) implements IPacket<ClientboundVersionCheckPacket> {
    public static int versionCheckTimeout = -1;

    public static ClientboundVersionCheckPacket decode(FriendlyByteBuf buffer) {
        return new ClientboundVersionCheckPacket(buffer.readUtf());
    }

    @Override
    public void encode(ClientboundVersionCheckPacket message, FriendlyByteBuf buffer) {
        buffer.writeUtf(message.version());
    }

    public static void handle(Minecraft client, ClientPacketListener listener, FriendlyByteBuf buf, PacketSender sender) {
        ClientboundVersionCheckPacket message = decode(buf);
        client.execute(() -> {
            versionCheckTimeout = -1;
            if(!message.version().equals(TravelersBackpack.getModVersion())) {
                sendMismatchMessage("The server has version " + message.version() + ", but you have " + TravelersBackpack.getModVersion() + ".");
            }
        });
    }

    public static void tickVersionCheck() {
        if(versionCheckTimeout > 0 && --versionCheckTimeout == 0) {
            versionCheckTimeout = -1;
            sendMismatchMessage("The server has an older version than yours (you have " + TravelersBackpack.getModVersion() + ").");
        }
    }

    public static void sendMismatchMessage(String message) {
        LogHelper.warn("Version mismatch! " + message + " Errors may occur.");
        if(Minecraft.getInstance().player != null) {
            Minecraft.getInstance().gui.getChat().addMessage(Component.literal("[Traveler's Backpack] " + message + " Errors may occur. Use the same version as the server to avoid them.").withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public ResourceLocation getPacketId() {
        return ModNetwork.VERSION_CHECK_ID;
    }
}