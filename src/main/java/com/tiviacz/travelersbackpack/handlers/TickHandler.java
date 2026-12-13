package com.tiviacz.travelersbackpack.handlers;

import com.tiviacz.travelersbackpack.attachment.AttachmentUtils;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.item.TravelersBackpackItem;
import com.tiviacz.travelersbackpack.util.Supporters;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public class TickHandler {
    private static int nextSupportersFetch = 0;
    private static final int BACKPACK_COUNT_CHECK_COOLDOWN = 100;

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if(nextSupportersFetch > server.getTickCount()) {
                return;
            }
            nextSupportersFetch = server.getTickCount() + (20 * 60 * 60); //Fetch every hour
            Supporters.updateSupporters();
        });

        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if(!TravelersBackpackConfig.serverSpec.isLoaded()) return;

            if(level.getGameTime() % BACKPACK_COUNT_CHECK_COOLDOWN != 0 || !TravelersBackpackConfig.SERVER.slownessDebuff.tooManyBackpacksSlowness.get()) {
                return;
            }

            int maxNumberOfBackpacks = TravelersBackpackConfig.SERVER.slownessDebuff.maxNumberOfBackpacks.get();
            double slownessPerExcessBackpack = TravelersBackpackConfig.SERVER.slownessDebuff.slownessPerExcessedBackpack.get();

            level.players().forEach(player -> {
                if(player.isCreative() || player.isSpectator()) return;

                int numberOfBackpacks = checkBackpacksForSlowness(player);
                if(numberOfBackpacks == 0) return;

                if(numberOfBackpacks > maxNumberOfBackpacks) {
                    int numberOfSlownessLevels = Math.min(10, (int)Math.ceil((numberOfBackpacks - maxNumberOfBackpacks) * slownessPerExcessBackpack));
                    if(numberOfSlownessLevels > 0) {
                        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BACKPACK_COUNT_CHECK_COOLDOWN * 2, numberOfSlownessLevels - 1, false, false));
                    }
                }
            });
        });
    }

    private static int checkBackpacksForSlowness(Player player) {
        int backpacks = 0;

        if(AttachmentUtils.isWearingBackpack(player)) {
            backpacks++;
        }

        for(int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            if(player.getInventory().getNonEquipmentItems().get(i).getItem() instanceof TravelersBackpackItem) {
                backpacks++;
            }
        }
        if(player.getOffhandItem().getItem() instanceof TravelersBackpackItem) {
            backpacks++;
        }
        return backpacks;
    }
}