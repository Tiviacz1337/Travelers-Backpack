package com.tiviacz.travelersbackpack.mixin;

import com.tiviacz.travelersbackpack.common.BackpackAbilities;
import com.tiviacz.travelersbackpack.common.ServerActions;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModItems;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity {
    @Shadow
    @Final
    private Abilities abilities;

    protected PlayerMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(at = @At(value = "TAIL"), method = "tick")
    private void abilityTick(CallbackInfo info) {
        if((Object)this instanceof Player player) {
            ItemStack backpack = ComponentUtils.getWearingBackpack(player);

            if(!backpack.isEmpty()) {
                BackpackWrapper.tick(backpack, player, false);
            }

            if(player.level().isClientSide || player.tickCount % 20 != 0) return;

            if(backpack.isEmpty() || !BackpackAbilities.isAbilityEnabledInConfig(backpack)) {
                ServerActions.runAbilitiesRemoval(player);
            }
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "attack")
    private void attack(Entity target, CallbackInfo ci) {
        if(TravelersBackpackConfig.getConfig().backpackAbilities.enableBackpackAbilities) {
            if((Object)this instanceof Player player) {
                BackpackAbilities.beeAbility(player, target);
                BackpackAbilities.witherAbility(player, target);
                BackpackAbilities.wardenAbility(player, target);
            }
        }
    }

    @Inject(method = "getFlyingSpeed", at = @At(value = "RETURN"), cancellable = true)
    protected void getFlyingSpeed(CallbackInfoReturnable<Float> cir) {
        if((Object)this instanceof Player player) {
            if(BackpackAbilities.ABILITIES.checkBackpack(player, ModItems.FOX_TRAVELERS_BACKPACK)) {
                if(!this.abilities.flying || this.isPassenger()) {
                    cir.setReturnValue(this.isSprinting() ? 0.025999999F + 0.013F : 0.02F + 0.013F);
                }
            }
        }
    }
}