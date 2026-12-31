package dev.tiansuluo.client;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class GunExtensions implements IClientItemExtensions {
    private GunRenderer renderer;
    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer==null) renderer=new GunRenderer();
        return renderer;
    }
}
