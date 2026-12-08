package com.tiviacz.travelersbackpack.mixin.compat;

import com.mojang.datafixers.util.Pair;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Pseudo
@Mixin(targets = "com.corosus.watut.PlayerStatusManagerServer", remap = false)
public class WatutPlayerStatusManagerServerMixin {
    //Fixes Traveler's Backpack and WATUT compatibility issue that caused error console log (Most noticeable in Prominence II: Hasturian Era Modpack)
    @Inject(method = "processInventorySnapshots(Ljava/util/List;Ljava/util/List;)Lcom/mojang/datafixers/util/Pair;", at = @At("HEAD"), cancellable = true, require = 0)
    private void travelersbackpack$skipChangedSlotCount(List<ItemStack> pre, List<ItemStack> post, CallbackInfoReturnable<Pair<List<ItemStack>, List<ItemStack>>> cir) {
        if(pre.size() != post.size()) {
            cir.setReturnValue(Pair.of(new ArrayList<>(), new ArrayList<>()));
        }
    }
}
