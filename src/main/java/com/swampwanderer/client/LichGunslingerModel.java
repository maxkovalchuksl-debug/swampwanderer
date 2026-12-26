package com.swampwanderer.client;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.entity.LichGunslingerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

public class LichGunslingerModel extends DefaultedEntityGeoModel<LichGunslingerEntity> {
    public LichGunslingerModel() {
        super(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "lich_gunslinger"));
    }
}
