package dev.tiansuluo.client;

import dev.tiansuluo.Tiansuluo;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID,value=Dist.CLIENT)
public final class StyleKeys {
    @SubscribeEvent public static void key(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        while(ClientEvents.STYLE.consumeClick()){
            if(mc.player==null||mc.screen!=null)continue;
            boolean allowed=Tiansuluo.ALLOW_DETAIL.get();
            if(allowed){
                Tiansuluo.DETAIL.set(!Tiansuluo.DETAIL.get());
                Tiansuluo.DETAIL.save();
            }
            mc.player.displayClientMessage(Component.translatable("tip.tiansuluo.style."+
                (!allowed?"locked":Tiansuluo.detailed()?"full":"plain")),true);
        }
    }
}
