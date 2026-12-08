package com.tiviacz.travelersbackpack.network;

import com.tiviacz.travelersbackpack.common.ServerActions;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.init.ModNetwork;
import com.tiviacz.travelersbackpack.inventory.BackpackContainer;
import com.tiviacz.travelersbackpack.inventory.OpenContext;
import com.tiviacz.travelersbackpack.inventory.upgrades.anvil.AnvilUpgrade;
import com.tiviacz.travelersbackpack.inventory.upgrades.tanks.TankActions;
import com.tiviacz.travelersbackpack.util.PacketDistributorHelper;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

public record ServerboundActionTagPacket(CompoundTag actionTag) implements IPacket<ServerboundActionTagPacket> {
    public static ServerboundActionTagPacket decode(FriendlyByteBuf buffer) {
        CompoundTag actionTag = buffer.readNbt();
        return new ServerboundActionTagPacket(actionTag);
    }

    public void encode(ServerboundActionTagPacket message, FriendlyByteBuf buffer) {
        buffer.writeNbt(message.actionTag);
    }

    public static final int UPGRADE_TAB = 0;
    public static final int OPEN_SCREEN = 1;
    public static final int OPEN_BACKPACK = 2;
    public static final int SORTER = 3;
    public static final int SLEEPING_BAG = 4;
    public static final int FILL_TANK = 5;
    public static final int SWAP_TOOL = 6;
    public static final int TOGGLE_BUTTONS_VISIBILITY = 7;
    public static final int SHOW_TOOL_SLOTS = 8;
    public static final int REMOVE_UPGRADE = 9;
    public static final int OPEN_SETTINGS = 10;
    public static final int SWITCH_HOSE_MODE = 11;
    public static final int SWITCH_HOSE_TANK = 12;
    public static final int TOGGLE_VISIBILITY = 13;
    public static final int ABILITY_SLIDER = 14;
    public static final int EQUIP_BACKPACK = 15;
    public static final int SET_STACK = 16;
    public static final int PICK_ITEM = 17;
    public static final int ANVIL_NAME = 18;

    public static void handle(MinecraftServer server, ServerPlayer player, ServerGamePacketListenerImpl handler, FriendlyByteBuf buf, PacketSender responseSender) {
        ServerboundActionTagPacket message = decode(buf);

        server.execute(() -> {
            CompoundTag actionTag = message.actionTag();
            int actionType = actionTag.getInt("ActionType");
            switch(actionType) {
                case UPGRADE_TAB -> {
                    int slot = actionTag.getInt("Arg0");
                    boolean open = actionTag.getBoolean("Arg1");
                    int packetType = actionTag.getInt("Arg2");
                    boolean fromMenu = actionTag.get("Arg3") == null || actionTag.getBoolean("Arg3");
                    ServerActions.modifyUpgradeTab(player, slot, open, packetType, fromMenu);
                }
                case OPEN_SCREEN -> {
                    ItemStack backpack = ComponentUtils.getWearingBackpack(player);
                    if(!backpack.isEmpty()) {
                        BackpackContainer.openBackpack(player, backpack, OpenContext.EQUIPPED);
                    }
                }
                case OPEN_BACKPACK -> {
                    int index = actionTag.getInt("Arg0");
                    boolean fromSlot = actionTag.getBoolean("Arg1");
                    ServerActions.openBackpackFromSlot(player, index, fromSlot);
                }
                case SORTER -> {
                    int button = actionTag.getInt("Arg0");
                    boolean shiftPressed = actionTag.getBoolean("Arg1");
                    ServerActions.sortBackpack(player, button, shiftPressed);
                }
                case SLEEPING_BAG -> {
                    BlockPos pos = BlockPos.of(actionTag.getLong("Arg0"));
                    boolean isEquipped = actionTag.getBoolean("Arg1");
                    boolean isShiftPressed = actionTag.getBoolean("Arg2");
                    ServerActions.toggleSleepingBag(player, pos, isEquipped, isShiftPressed);
                }
                case FILL_TANK -> {
                    boolean leftTank = actionTag.getBoolean("Arg0");
                    TankActions.fillTank(player, leftTank);
                }
                case SWAP_TOOL -> {
                    int slot = actionTag.getInt("Arg0");
                    int button = actionTag.getInt("Arg1");
                    ServerActions.swapTool(player, slot, button);
                }
                case TOGGLE_BUTTONS_VISIBILITY -> ServerActions.toggleButtonsVisibility(player);
                case SHOW_TOOL_SLOTS -> {
                    boolean show = actionTag.getBoolean("Arg0");
                    ServerActions.showToolSlots(player, show);
                }
                case REMOVE_UPGRADE -> {
                    int slot = actionTag.getInt("Arg0");
                    ServerActions.removeBackpackUpgrade(player, slot);
                }
                case OPEN_SETTINGS -> {
                    int entityId = actionTag.getInt("Arg0");
                    boolean open = actionTag.getBoolean("Arg1");
                    ServerActions.openBackpackSettings(player, entityId, open);
                }
                case SWITCH_HOSE_MODE -> {
                    int mode = actionTag.getInt("Arg0");
                    ServerActions.switchHoseMode(player, mode);
                }
                case SWITCH_HOSE_TANK -> {
                    int tank = actionTag.getInt("Arg0");
                    ServerActions.toggleHoseTank(player, tank);
                }
                case TOGGLE_VISIBILITY -> ServerActions.toggleVisibility(player);
                case ABILITY_SLIDER -> {
                    boolean sliderValue = actionTag.getBoolean("Arg0");
                    ServerActions.switchAbilitySlider(player, sliderValue);
                }
                case EQUIP_BACKPACK -> {
                    boolean equip = actionTag.getBoolean("Arg0");
                    ServerActions.equipBackpack(player, equip);
                }
                case SET_STACK -> {
                    int type = actionTag.getInt("Arg0");
                    ItemStack stack = ItemStack.of(actionTag.getCompound("Arg1"));
                    int slot = actionTag.getInt("Arg2");
                    ServerActions.setStack(player, type, stack, slot);
                }
                case PICK_ITEM -> {
                    ItemStack stack = ItemStack.of(actionTag.getCompound("Arg0"));
                    ServerActions.pickItem(player, stack);
                }
                case ANVIL_NAME -> {
                    int slot = actionTag.getInt("Arg0");
                    String name = actionTag.getString("Arg1");
                    AnvilUpgrade.setName(player, slot, name);
                }
            }
        });
    }

    public static void create(int type, Object... args) {
        PacketDistributorHelper.sendToServer(new ServerboundActionTagPacket(createPacketTag(type, args)));
    }

    public static CompoundTag createPacketTag(int type, Object... args) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("ActionType", type);
        for(int i = 0; i < args.length; i++) {
            String argName = "Arg" + i;
            if(args[i] instanceof BlockPos blockPos) {
                tag.putLong(argName, blockPos.asLong());
            } else if(args[i] instanceof Boolean) {
                tag.putBoolean(argName, (boolean)args[i]);
            } else if(args[i] instanceof Byte) {
                tag.putByte(argName, (byte)args[i]);
            } else if(args[i] instanceof Integer) {
                tag.putInt(argName, (int)args[i]);
            } else if(args[i] instanceof Double) {
                tag.putDouble(argName, (double)args[i]);
            } else if(args[i] instanceof ItemStack itemstack) {
                tag.put(argName, itemstack.save(new CompoundTag()));
            } else if(args[i] instanceof String string) {
                tag.putString(argName, string);
            }
        }
        return tag;
    }

    @Override
    public ResourceLocation getPacketId() {
        return ModNetwork.ACTION_TAG_ID;
    }
}