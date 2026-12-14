package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ParrotRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Parrot;

public class ManaWrenRenderer extends ParrotRenderer {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/mana_wren.png");

    public ManaWrenRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Parrot wren) {
        return TEXTURE;
    }
}
