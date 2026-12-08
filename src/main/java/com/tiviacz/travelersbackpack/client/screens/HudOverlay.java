package com.tiviacz.travelersbackpack.client.screens;

import com.mojang.blaze3d.platform.Window;
import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.component.ComponentUtils;
import com.tiviacz.travelersbackpack.components.RenderInfo;
import com.tiviacz.travelersbackpack.config.TravelersBackpackConfig;
import com.tiviacz.travelersbackpack.init.ModDataHelper;
import com.tiviacz.travelersbackpack.inventory.FluidTank;
import com.tiviacz.travelersbackpack.inventory.FluidVariantWrapper;
import com.tiviacz.travelersbackpack.items.HoseItem;
import com.tiviacz.travelersbackpack.util.NbtHelper;
import com.tiviacz.travelersbackpack.util.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

public class HudOverlay {
    public static final ResourceLocation OVERLAY = new ResourceLocation(TravelersBackpack.MODID, "textures/gui/overlay.png");
    private static final AnimatedTank LEFT_TANK = new AnimatedTank();
    private static final AnimatedTank RIGHT_TANK = new AnimatedTank();

    public static void renderOverlay(GuiGraphics guiGraphics, float partialTicks) {
        if(TravelersBackpackConfig.getConfig().client.overlay.enableOverlay && !Minecraft.getInstance().options.hideGui && ComponentUtils.isWearingBackpack(Minecraft.getInstance().player) && Minecraft.getInstance().gameMode.getPlayerMode() != GameType.SPECTATOR) {
            Player player = Minecraft.getInstance().player;
            Window window = Minecraft.getInstance().getWindow();
            ItemStack stack = ComponentUtils.getWearingBackpack(player);

            int x = window.getGuiScaledWidth() - TravelersBackpackConfig.getConfig().client.overlay.offsetX;
            int y = window.getGuiScaledHeight() - TravelersBackpackConfig.getConfig().client.overlay.offsetY;

            RenderInfo info = NbtHelper.getOrDefault(stack, ModDataHelper.RENDER_INFO, RenderInfo.EMPTY);
            if(!info.hasTanks()) {
                LEFT_TANK.reset();
                RIGHT_TANK.reset();
                return;
            }

            FluidVariantWrapper rightFluid = info.getRightFluidStack();
            RIGHT_TANK.render(guiGraphics, rightFluid, rightFluid.getAmount(), info.getCapacity(), x + 1, y, 21, 8);

            FluidVariantWrapper leftFluid = info.getLeftFluidStack();
            LEFT_TANK.render(guiGraphics, leftFluid, leftFluid.getAmount(), info.getCapacity(), x - 11, y, 21, 8);

            int tankSel = 0;
            if(player != null && player.getMainHandItem().getItem() instanceof HoseItem) {
                tankSel = HoseItem.getHoseTank(player.getMainHandItem());
            }

            guiGraphics.blit(OVERLAY, x, y, (tankSel == 2) ? 0 : 10, 0, 10, 23);
            guiGraphics.blit(OVERLAY, x - 12, y, (tankSel == 1) ? 0 : 10, 0, 10, 23);
        }
    }

    public static void drawGuiTank(GuiGraphics guiGraphics, FluidTank tank, int startX, int startY, int height, int width) {
        RenderHelper.renderScreenTank(guiGraphics, tank, startX, startY, 0, height, width);
    }
}