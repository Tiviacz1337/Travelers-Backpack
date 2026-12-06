package com.tiviacz.travelersbackpack.inventory.upgrades;

import com.tiviacz.travelersbackpack.util.StacksHandlerUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

public abstract class FilterSettingsBase {
    protected List<ItemStack> filterItems;
    protected List<String> filterTags = new ArrayList<>();
    protected List<TagKey<Item>> tags = new ArrayList<>();
    protected List<Integer> filterSettings;
    protected Supplier<ItemStacksResourceHandler> storage;
    protected HolderLookup.Provider access;
    private final int slotLimit;

    public FilterSettingsBase(Supplier<ItemStacksResourceHandler> storage, List<ItemStack> items, List<Integer> filterSettings, HolderLookup.Provider access, int slotLimit) {
        this(storage, items, filterSettings, List.of(), access, slotLimit);
    }

    public FilterSettingsBase(Supplier<ItemStacksResourceHandler> storage, List<ItemStack> items, List<Integer> filterSettings, List<String> filterTags, HolderLookup.Provider access, int slotLimit) {
        this.filterItems = items;
        this.filterTags = filterTags;
        this.filterSettings = filterSettings;
        this.storage = storage;
        this.access = access;
        this.slotLimit = slotLimit;

        reloadItemTags();
    }

    public abstract boolean matchesFilter(@Nullable Player player, ItemStack stack);

    public List<Integer> getSettings() {
        return this.filterSettings;
    }

    public boolean isTagFilter() {
        return false;
    }

    public boolean compareModId(ItemStack stack, ItemStack other) {
        if(this.access != null) {
            return stack.getItem().getCreatorModId(this.access, stack).equals(other.getItem().getCreatorModId(this.access, other));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(BuiltInRegistries.ITEM.getKey(other.getItem()).getNamespace());
    }

    public Stream<ItemStack> streamStorageContents() {
        List<ItemStack> arrayList = new ArrayList<>();
        ItemStacksResourceHandler storage = this.storage.get();
        for(int i = 0; i < StacksHandlerUtils.getSlots(storage); i++) {
            if(!StacksHandlerUtils.getStackInSlot(storage, i).isEmpty()) {
                arrayList.add(StacksHandlerUtils.getStackInSlot(storage, i));
            }
        }
        return arrayList.stream();
    }

    public void reloadItemTags() {
        this.tags.clear();
        if(this.filterTags != null) {
            this.filterTags.forEach(string -> {
                Identifier id = Identifier.tryParse(string);
                if(id == null) return;

                TagKey<Item> tagKey = TagKey.create(Registries.ITEM, id);
                if(!tags.contains(tagKey)) {
                    tags.add(tagKey);
                }
            });
        }
    }

    public void updateFilter(@Nullable List<ItemStack> items) {
        if(items == null) return;
        this.filterItems = items.stream().limit(this.slotLimit).filter(stack -> !stack.isEmpty()).toList();
    }

    public void updateFilterTags(List<String> tags) {
        if(tags == null) return;
        this.filterTags = new ArrayList<>(tags);
        reloadItemTags();
    }

    public void updateSettings(List<Integer> settings) {
        this.filterSettings = settings;
    }

    public List<ItemStack> getFilterItems() {
        return this.filterItems;
    }

    public List<String> getFilterTags() {
        return this.filterTags;
    }

    public List<String> getAddableTags() {
        List<String> addableTags = new ArrayList<>();
        ItemStack stack = ItemStack.EMPTY;
        if(filterItems != null && !filterItems.isEmpty()) {
            stack = filterItems.get(0);
        }
        if(!stack.isEmpty()) {
            stack.tags().forEach(tag -> addableTags.add(tag.location().toString()));
        }
        addableTags.removeAll(this.filterTags);
        return addableTags;
    }
}