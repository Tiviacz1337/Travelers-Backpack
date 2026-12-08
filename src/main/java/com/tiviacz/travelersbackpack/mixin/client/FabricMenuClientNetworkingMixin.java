package com.tiviacz.travelersbackpack.mixin.client;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.compat.replay.ReplayCompat;
import net.fabricmc.fabric.impl.screenhandler.client.ClientNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientNetworking.class)
public abstract class FabricMenuClientNetworkingMixin {
    @Inject(method = "openScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private void travelersbackpack$skipBackpackMenusInReplay(ResourceLocation typeId, int syncId, Component title, FriendlyByteBuf buf, CallbackInfo ci) {
        if(typeId.getNamespace().equals(TravelersBackpack.MODID) && ReplayCompat.isInReplay()) {
            buf.release();
            ci.cancel();
        }
    }
}