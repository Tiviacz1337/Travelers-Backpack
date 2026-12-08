package com.tiviacz.travelersbackpack.inventory.upgrades.stonecutter;

import com.tiviacz.travelersbackpack.client.screens.BackpackScreen;
import com.tiviacz.travelersbackpack.client.screens.widgets.UpgradeWidgetBase;
import com.tiviacz.travelersbackpack.client.screens.widgets.WidgetElement;
import com.tiviacz.travelersbackpack.inventory.upgrades.Point;
import com.tiviacz.travelersbackpack.inventory.upgrades.ResultArrowElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.StonecutterRecipe;

import java.util.List;

public class StonecutterWidget extends UpgradeWidgetBase<StonecutterUpgrade> {
    private final ResultArrowElement resultArrowElement;
    public final WidgetElement arrowElement = new WidgetElement(new Point(74, 25), new Point(12, 12));
    public final WidgetElement craftArrowElement = new WidgetElement(new Point(35, 25), new Point(8, 12));
    private int startIndex = 0;
    private boolean displayRecipes;
    private float scrollOffs;
    private boolean scrolling;

    public StonecutterWidget(BackpackScreen screen, StonecutterUpgrade upgrade, Point pos) {
        super(screen, upgrade, pos, new Point(0, 0), "screen.travelersbackpack.stonecutter_upgrade");
        this.resultArrowElement = new ResultArrowElement(screen, this, this.arrowElement);
        upgrade.registerUpdateListener(this::containerChanged);
        if(upgrade.hasInputItem()) {
            containerChanged();
        }
    }

    @Override
    public void renderBg(GuiGraphics guiGraphics, int x, int y, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, x, y, mouseX, mouseY);
        if(isTabOpened()) {
            this.resultArrowElement.renderBg(guiGraphics, x, y, mouseX, mouseY);
            guiGraphics.blit(BackpackScreen.TABS_2, pos.x() + craftArrowElement.pos().x(), pos.y() + craftArrowElement.pos().y(), 72, 105, craftArrowElement.size().x(), craftArrowElement.size().y());

            int xo = this.pos.x();
            int yo = this.pos.y();
            int sy = (int)(41.0F * this.scrollOffs);
            int spriteX = this.isScrollBarActive() ? 48 : 60;
            int spriteY = 105;
            int scrollerXStart = xo + 74;
            int scrollerYStart = yo + 44;
            guiGraphics.blit(BackpackScreen.TABS_2, scrollerXStart, scrollerYStart + sy, spriteX, spriteY, 12, 15);

            int endIndex = this.startIndex + 12;
            int x2 = pos.x() + 7;
            int y2 = pos.y() + 43;
            this.renderButtons(guiGraphics, mouseX, mouseY, x2, y2, endIndex);
            this.renderRecipes(guiGraphics, x2, y2, endIndex);
        }
    }

    @Override
    public ResourceLocation getBackgroundTexture() {
        return BackpackScreen.TABS_2;
    }

    private void containerChanged() {
        this.displayRecipes = this.upgrade.hasInputItem();
        this.scrollOffs = 0.0F;
        this.startIndex = 0;
    }

    private boolean isScrollBarActive() {
        return this.displayRecipes && this.getUpgrade().getNumRecipes() > 12;
    }

    private void renderButtons(GuiGraphics guiGraphics, int xm, int ym, int x, int y, int endIndex) {
        for(int index = this.startIndex; index < endIndex && index < this.upgrade.getNumRecipes(); index++) {
            int posIndex = index - this.startIndex;
            int posX = x + posIndex % 4 * 16;
            int row = posIndex / 4;
            int posY = y + row * 18 + 2;
            int spriteX;
            if(index == this.upgrade.getSelectedRecipeIndex()) {
                spriteX = 16;
            } else if(xm >= posX && ym >= posY && xm < posX + 16 && ym < posY + 18) {
                spriteX = 32;
            } else {
                spriteX = 0;
            }

            int textureY = posY - 1;
            guiGraphics.blit(BackpackScreen.TABS_2, posX, textureY, spriteX, 105, 16, 18);
        }
    }

    private void renderRecipes(GuiGraphics guiGraphics, int x, int y, int endIndex) {
        List<RecipeHolder<StonecutterRecipe>> visibleRecipes = this.upgrade.getRecipes();
        RegistryAccess registryAccess = this.screen.getScreenPlayer().level().registryAccess();

        for(int index = this.startIndex; index < endIndex && index < visibleRecipes.size(); index++) {
            int posIndex = index - this.startIndex;
            int posX = x + posIndex % 4 * 16;
            int row = posIndex / 4;
            int posY = y + row * 18 + 2;
            guiGraphics.renderItem(visibleRecipes.get(index).value().getResultItem(registryAccess), posX, posY);
        }
    }

    @Override
    public void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if(isTabOpened()) {
            this.resultArrowElement.renderTooltip(guiGraphics, mouseX, mouseY);
            if(this.displayRecipes) {
                int edgeLeft = this.getWidgetSizeAndPos()[0] + 7;
                int edgeTop = this.getWidgetSizeAndPos()[1] + 42;
                int endIndex = this.startIndex + 12;
                List<RecipeHolder<StonecutterRecipe>> visibleRecipes = this.getUpgrade().getRecipes();

                for(int index = this.startIndex; index < endIndex && index < visibleRecipes.size(); index++) {
                    int posIndex = index - this.startIndex;
                    int itemLeft = edgeLeft + posIndex % 4 * 16;
                    int itemRight = edgeTop + posIndex / 4 * 18 + 2;
                    if(mouseX >= itemLeft && mouseX < itemLeft + 16 && mouseY >= itemRight && mouseY < itemRight + 18) {
                        RegistryAccess registryAccess = this.screen.getScreenPlayer().level().registryAccess();
                        ItemStack buttonIcon = visibleRecipes.get(index).value().getResultItem(registryAccess);
                        guiGraphics.renderTooltip(this.screen.getFont(), buttonIcon, mouseX, mouseY);
                    }
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(isTabOpened()) {
            if(this.resultArrowElement.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if(this.displayRecipes) {
                int xo = this.getWidgetSizeAndPos()[0] + 7;
                int yo = this.getWidgetSizeAndPos()[1] + 42;
                int endIndex = this.startIndex + 12;

                for(int index = this.startIndex; index < endIndex; index++) {
                    int posIndex = index - this.startIndex;
                    double xx = mouseX - (xo + posIndex % 4 * 16);
                    double yy = mouseY - (yo + posIndex / 4 * 18);
                    if(xx >= 0.0 && yy >= 0.0 && xx < 16.0 && yy < 18.0 && this.upgrade.clickMenuButton(this.screen.getScreenPlayer(), index)) {
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
                        Minecraft.getInstance().gameMode.handleInventoryButtonClick(this.screen.getMenu().containerId, index);
                        return true;
                    }
                }

                xo = this.getWidgetSizeAndPos()[0] + 74;
                yo = this.getWidgetSizeAndPos()[1] + 46;
                if(mouseX >= xo && mouseX < xo + 12 && mouseY >= yo && mouseY < yo + 54) {
                    this.scrolling = true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if(isTabOpened() && this.scrolling && this.isScrollBarActive()) {
            int yscr = this.pos.y() + 46;
            int yscr2 = yscr + 54;
            this.scrollOffs = ((float)mouseY - yscr - 7.5F) / (yscr2 - yscr - 15.0F);
            this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            this.startIndex = (int)(this.scrollOffs * this.getOffscreenRows() + 0.5) * 4;
            return true;
        } else {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.scrolling = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if(super.mouseScrolled(x, y, scrollX, scrollY)) {
            return true;
        }

        if(this.isScrollBarActive()) {
            int offscreenRows = this.getOffscreenRows();
            float scrolledDelta = (float)scrollY / offscreenRows;
            this.scrollOffs = Mth.clamp(this.scrollOffs - scrolledDelta, 0.0F, 1.0F);
            this.startIndex = (int)(this.scrollOffs * offscreenRows + 0.5) * 4;
        }

        return true;
    }

    protected int getOffscreenRows() {
        return (this.upgrade.getNumRecipes() + 4 - 1) / 4 - 3;
    }
}