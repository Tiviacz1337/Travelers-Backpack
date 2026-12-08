package com.tiviacz.travelersbackpack.capability;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.items.TravelersBackpackItem;
import com.tiviacz.travelersbackpack.items.upgrades.UpgradeItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.function.Predicate;
import java.util.function.Supplier;

public class CapabilityUtils {
    public static LazyOptional<ITravelersBackpack> getCapability(Player player) {
        if(player == null) {
            return LazyOptional.empty();
        }
        return player.getCapability(TravelersBackpackCapability.TRAVELERS_BACKPACK_CAPABILITY, TravelersBackpackCapability.DEFAULT_FACING);
    }

    public static void synchronise(Player player) {
        CapabilityUtils.getCapability(player).ifPresent(ITravelersBackpack::synchronise);
    }

    public static boolean isWearingBackpack(Player player) {
        if(TravelersBackpack.enableIntegration()) {
            if(CuriosApi.getCuriosInventory(player).isPresent()) {
                if(CuriosApi.getCuriosInventory(player).resolve().isPresent()) {
                    return CuriosApi.getCuriosInventory(player).resolve().get().isEquipped(t -> t.getItem() instanceof TravelersBackpackItem);
                }
            }
            return false;
        }
        return getCapability(player).resolve().map(ITravelersBackpack::hasBackpack).orElse(false);
    }

    public static ItemStack getWearingBackpack(Player player) {
        if(TravelersBackpack.enableIntegration()) {
            return CuriosApi.getCuriosInventory(player).resolve().flatMap(inventory -> inventory.findFirstCurio(t -> t.getItem() instanceof TravelersBackpackItem)).map(slotResult -> slotResult.stack()).orElse(ItemStack.EMPTY);
        }
        return getCapability(player).resolve().filter(ITravelersBackpack::hasBackpack).map(ITravelersBackpack::getBackpack).orElse(ItemStack.EMPTY);
    }

    public static void equipBackpack(Player player, ItemStack stack) {
        getCapability(player).ifPresent(attachment -> {
            if(!isWearingBackpack(player)) { //Check integration
                attachment.equipBackpack(stack);
                if(attachment.hasBackpack()) {
                    player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1.0F, (1.0F + (player.level().random.nextFloat() - player.level().random.nextFloat()) * 0.2F) * 0.7F);
                }
            }
        });
    }

    @Nullable
    public static BackpackWrapper getBackpackWrapper(Player player, ItemStack stack) {
        return getBackpackWrapper(player, stack, LOAD_ALL.get());
    }

    @Nullable
    public static BackpackWrapper getBackpackWrapper(Player player, ItemStack stack, int[] dataLoad) {
        if(TravelersBackpack.enableIntegration()) {
            if(isWearingBackpack(player)) {
                return BackpackWrapper.getBackpackWrapper(player, stack, dataLoad);
            }
            return null;
        }
        return getCapability(player).resolve().filter(ITravelersBackpack::hasBackpack).map(ITravelersBackpack::getWrapper).orElse(null);
    }

    //Artificial wrapper for actions that do not require loading items
    @Nullable
    public static BackpackWrapper getBackpackWrapperArtificial(Player player) {
        return getBackpackWrapper(player, NO_ITEMS.get());
    }

    //Fully loaded wrapper
    @Nullable
    public static BackpackWrapper getBackpackWrapper(Player player) {
        return getBackpackWrapper(player, LOAD_ALL.get());
    }

    public static final Supplier<int[]> LOAD_ALL = () -> new int[]{1, 1, 1};
    public static final Supplier<int[]> NO_ITEMS = () -> new int[]{0, 0, 0};
    public static final Supplier<int[]> STORAGE_ONLY = () -> new int[]{1, 0, 0};
    public static final Supplier<int[]> UPGRADES_ONLY = () -> new int[]{0, 1, 0};
    public static final Supplier<int[]> TOOLS_ONLY = () -> new int[]{0, 0, 1};

    public static final Predicate<UpgradeItem> ALL_UPGRADES = upgradeItem -> true;

    @Nullable
    public static BackpackWrapper getBackpackWrapper(Player player, int[] dataLoad) {
        if(TravelersBackpack.enableIntegration()) {
            ItemStack backpack = getWearingBackpack(player);
            if(!backpack.isEmpty()) {
                return BackpackWrapper.getBackpackWrapper(player, backpack, dataLoad);
            }
            return null;
        }
        return getCapability(player).resolve().filter(ITravelersBackpack::hasBackpack).map(ITravelersBackpack::getWrapper).orElse(null);
    }
}