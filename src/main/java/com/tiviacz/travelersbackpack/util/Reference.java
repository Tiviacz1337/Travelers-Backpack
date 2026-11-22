package com.tiviacz.travelersbackpack.util;

import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

public class Reference {
    //Fluid Constants
    public static final int POTION = 250;

    //Screen IDs
    /**
     * @deprecated Use {@link com.tiviacz.travelersbackpack.inventory.OpenContext#ITEM} instead.
     */
    @Deprecated
    public static final int ITEM_SCREEN_ID = 1;
    /**
     * @deprecated Use {@link com.tiviacz.travelersbackpack.inventory.OpenContext#EQUIPPED} instead.
     */
    @Deprecated
    public static final int WEARABLE_SCREEN_ID = 2;
    /**
     * @deprecated Use {@link com.tiviacz.travelersbackpack.inventory.OpenContext#BLOCK_ENTITY} instead.
     */
    @Deprecated
    public static final int BLOCK_ENTITY_SCREEN_ID = 3;

    //Translation Keys
    public static final String NO_SPACE = "action.travelersbackpack.unequip_nospace";
    public static final String DEPLOY = "action.travelersbackpack.deploy_sleeping_bag";

    public static final List<EntityType> ALLOWED_TYPE_ENTRIES = new ArrayList<>();
}