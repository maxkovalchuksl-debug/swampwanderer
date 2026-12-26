package com.swampwanderer.client;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.entity.GoblinSlayerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the Goblin Slayer Tank miniboss wearing the real Goblin Slayer T1 3D armor set
 * and paired Steel Partisan & Heater Shield.
 */
public class GoblinSlayerRenderer extends HumanoidMobRenderer<GoblinSlayerEntity, HumanoidModel<GoblinSlayerEntity>> {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/entity/goblin_slayer.png");

    public GoblinSlayerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new HumanoidArmorLayer<>(
            this,
            new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
            ctx.getModelManager()
        ));
    }

    @Override
    public ResourceLocation getTextureLocation(GoblinSlayerEntity entity) {
        return TEXTURE;
    }
}
