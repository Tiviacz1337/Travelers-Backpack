package com.tiviacz.travelersbackpack.util;

import com.mojang.datafixers.util.Pair;
import com.tiviacz.travelersbackpack.components.Slots;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.items.HoseItem;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class ItemStackUtils {
    public static final StreamCodec<RegistryFriendlyByteBuf, DataComponentMap> DATA_COMPONENT_MAP_STREAM_CODEC = TypedDataComponent.STREAM_CODEC.apply(ByteBufCodecs.list()).map(list -> {
        DataComponentMap.Builder mapBuilder = DataComponentMap.builder();
        list.forEach(component -> mapBuilder.set((DataComponentType<Object>)component.type(), component.value()));
        return mapBuilder.build();
    }, map -> map.stream().toList());

    public static boolean isSameItemSameTags(ItemStack stack1, ItemStack stack2) {
        //Hose patch
        if(stack1.getItem() instanceof HoseItem && stack1.is(stack2.getItem())) return true;

        return isSameItemSameComponents(stack1, stack2);
    }

    public static boolean isSameItemSameComponents(ItemStack pStack, ItemStack pOther) {
        if(!pStack.is(pOther.getItem())) {
            return false;
        } else {
            return pStack.isEmpty() && pOther.isEmpty() || checkComponentsIgnoreDamage(pStack.getComponents(), pOther.getComponents());
        }
    }

    public static boolean checkComponentsIgnoreDamage(DataComponentMap map, DataComponentMap other) {
        Set<DataComponentType<?>> types = new HashSet<>(map.keySet());
        Set<DataComponentType<?>> otherTypes = new HashSet<>(other.keySet());
        types.remove(DataComponents.DAMAGE);
        otherTypes.remove(DataComponents.DAMAGE);
        if(!types.equals(otherTypes)) {
            return false;
        }
        for(DataComponentType<?> type : types) {
            if(!Objects.equals(map.get(type), other.get(type))) {
                return false;
            }
        }
        return true;
    }

    public static DataComponentMap createDataComponentMap(ItemStack serverDataHolder, DataComponentType... dataComponentTypes) {
        //Reduce size only if heavy data is synced, reduceSize works on a copy
        List<DataComponentType> types = Arrays.asList(dataComponentTypes);
        if(types.contains(ModDataComponents.BACKPACK_CONTAINER.get()) || types.contains(ModDataComponents.SLOTS.get())) {
            serverDataHolder = reduceSize(serverDataHolder);
        }
        DataComponentMap.Builder mapBuilder = DataComponentMap.builder();
        for(DataComponentType type : dataComponentTypes) {
            if(!serverDataHolder.has(type)) continue;
            mapBuilder.set(type, serverDataHolder.get(type));
        }
        return mapBuilder.build();
    }

    public static ItemStack reduceSize(ItemStack backpack) {
        ItemStack backpackCopy = backpack.copy();
        if(backpackCopy.has(ModDataComponents.BACKPACK_CONTAINER)) {
            backpackCopy.remove(ModDataComponents.BACKPACK_CONTAINER);
        }
        //Client needs only visual representation, no need to send the whole data
        if(backpackCopy.has(ModDataComponents.SLOTS)) {
            Slots slots = backpackCopy.get(ModDataComponents.SLOTS);
            List<Pair<Integer, Pair<ItemStack, Boolean>>> memorizedStacksHeavy = slots.memory();
            List<Pair<Integer, Pair<ItemStack, Boolean>>> reduced = new ArrayList<>();

            for(Pair<Integer, Pair<ItemStack, Boolean>> outerPair : memorizedStacksHeavy) {
                int index = outerPair.getFirst();
                ItemStack memorizedStack = outerPair.getSecond().getFirst();
                boolean matchComponents = outerPair.getSecond().getSecond();
                ItemStack innerStack = matchComponents ? memorizedStack.copy() : new ItemStack(memorizedStack.getItem(), memorizedStack.getCount());
                if(innerStack.isEmpty()) {
                    continue;
                }
                reduced.add(Pair.of(index, Pair.of(innerStack, matchComponents)));
            }
            backpackCopy.set(ModDataComponents.SLOTS, new Slots(slots.unsortables(), reduced));
        }
        return backpackCopy;
    }
}