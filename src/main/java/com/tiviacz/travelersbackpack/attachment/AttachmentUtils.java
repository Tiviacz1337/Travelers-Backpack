package com.tiviacz.travelersbackpack.attachment;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.init.ModAttachmentTypes;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tiviacz.travelersbackpack.item.TravelersBackpackItem;
import com.tiviacz.travelersbackpack.item.upgrade.UpgradeItem;
import io.wispforest.accessories.api.AccessoriesCapability;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class AttachmentUtils {
    public static Optional<BackpackAttachment> getAttachment(Player player) {
        if(player == null) {
            return Optional.empty();
        }
        return Optional.of(player.getData(ModAttachmentTypes.TRAVELERS_BACKPACK.get()));
    }

    public static void synchronise(Player player) {
        AttachmentUtils.getAttachment(player).ifPresent(BackpackAttachment::synchronise);
    }

    public static boolean isWearingBackpack(Player player) {
        if(TravelersBackpack.enableIntegration()) {
            if(TravelersBackpack.enableCurios()) {
                if(CuriosApi.getCuriosInventory(player).isPresent()) {
                    return CuriosApi.getCuriosInventory(player).get().isEquipped(t -> t.getItem() instanceof TravelersBackpackItem);
                }
            } else {
                if(AccessoriesCapability.get(player) != null) {
                    return AccessoriesCapability.get(player).isEquipped(t -> t.getItem() instanceof TravelersBackpackItem);
                }
            }
            return false;
        }
        return getAttachment(player).map(BackpackAttachment::hasBackpack).orElse(false);
    }

    public static ItemStack getWearingBackpack(Player player) {
        if(TravelersBackpack.enableIntegration()) {
            if(TravelersBackpack.enableCurios()) {
                return CuriosApi.getCuriosInventory(player).flatMap(inventory -> inventory.findFirstCurio(t -> t.getItem() instanceof TravelersBackpackItem)).map(slotResult -> slotResult.stack()).orElse(ItemStack.EMPTY);
            } else {
                AccessoriesCapability capability = AccessoriesCapability.get(player);
                if(capability != null) {
                    var reference = capability.getFirstEquipped(t -> t.getItem() instanceof TravelersBackpackItem);
                    if(reference != null) {
                        return reference.stack();
                    }
                }
            }
            return ItemStack.EMPTY;
        }
        return getAttachment(player).filter(BackpackAttachment::hasBackpack).map(BackpackAttachment::getBackpack).orElse(ItemStack.EMPTY);
    }

    public static void equipBackpack(Player player, ItemStack stack) {
        getAttachment(player).ifPresent(attachment -> {
            if(!isWearingBackpack(player)) { //Check integration
                attachment.equipBackpack(stack);
                if(attachment.hasBackpack()) {
                    player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, (1.0F + (player.level().getRandom().nextFloat() - player.level().getRandom().nextFloat()) * 0.2F) * 0.7F);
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
        return getAttachment(player).filter(BackpackAttachment::hasBackpack).map(BackpackAttachment::getWrapper).orElse(null);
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
        return getAttachment(player).filter(BackpackAttachment::hasBackpack).map(BackpackAttachment::getWrapper).orElse(null);
    }
}