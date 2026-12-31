package dev.tiansuluo.client;

import dev.tiansuluo.Tiansuluo;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Tiansuluo.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    static final net.minecraft.client.KeyMapping STYLE=new net.minecraft.client.KeyMapping(
        "key.tiansuluo.style",org.lwjgl.glfw.GLFW.GLFW_KEY_K,"key.categories.tiansuluo");
    @SubscribeEvent public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent e){e.register(STYLE);}
    @SubscribeEvent
    public static void itemProperties(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(dev.tiansuluo.BondTools.MONITOR.get(),CrewScreen::new));
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(dev.tiansuluo.BondTools.MENU.get(),BondScreen::new));
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Tiansuluo.LINEAGE.get(),LineageScreen::new));
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Tiansuluo.FITTING.get(),TopScreen::new));
        event.enqueueWork(()->{
            for(var item:java.util.List.of(dev.tiansuluo.Kitchen.Dish.EGG.item.get(),Tiansuluo.HEAD.get().asItem(),
                Tiansuluo.SHELL.get().asItem(),Tiansuluo.FRAGMENT.get().asItem(),Tiansuluo.MAT.get().asItem()))
                net.minecraft.client.renderer.item.ItemProperties.register(item,Tiansuluo.id("plain"),
                    (s,w,p,seed)->w!=null&&Tiansuluo.detailed()?0f:1f);
        });
        event.enqueueWork(()->net.minecraft.client.renderer.item.ItemProperties.register(
            Tiansuluo.SPAWN_EGG.get(), Tiansuluo.id("egg_variant"),
            (stack,level,entity,seed)->Tiansuluo.eggVariant(stack).ordinal()/16f));
        event.enqueueWork(()->net.minecraft.client.renderer.item.ItemProperties.register(
            Tiansuluo.POUCH.get(), Tiansuluo.id("filled"),
            (stack,level,entity,seed)->stack.getTagElement("PackedTop")!=null?1f:0f));
        event.enqueueWork(()->net.minecraft.client.renderer.item.ItemProperties.register(
            Tiansuluo.HEAD.get().asItem(), Tiansuluo.id("leader"),
            (stack,level,entity,seed)->dev.tiansuluo.Trophy.Head.isLeader(stack)?1f:0f));
    }

    @SubscribeEvent
    public static void onReload(net.minecraftforge.client.event.RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) resources ->
            ToolExtensions.clearCache());
    }
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(dev.tiansuluo.Kitchen.type.get(),KitchenRenderer::new);
        e.registerEntityRenderer(Tiansuluo.TOP.get(), TopRenderer::new);
        e.registerEntityRenderer(Tiansuluo.BALL.get(), EggRenderer::new);
        e.registerEntityRenderer(Tiansuluo.BIG.get(), BigTiansuluoRenderer::new);
        e.registerEntityRenderer(Tiansuluo.MOB.get(), TiansuluoRenderer::new);
        e.registerEntityRenderer(Tiansuluo.REMAINS.get(), RemainsRenderer::new);
        e.registerBlockEntityRenderer(Tiansuluo.DISPLAY.get(), RemainsRenderer.Display::new);
        e.registerEntityRenderer(Tiansuluo.PROJECTILE.get(), ctx -> new ThrownItemRenderer<>(ctx, .48f, false));
    }
}
