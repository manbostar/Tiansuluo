package dev.tiansuluo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.client.book.gui.GuiBookEntry;
import vazkii.patchouli.common.book.BookRegistry;

// Development-only. Browse every spread in the new, disposable preview world.
@Mod.EventBusSubscriber(modid=Tiansuluo.ID,value=Dist.CLIENT)
public final class PreviewGuide {
    private record Spread(ResourceLocation id,int page) {}
    private static final ResourceLocation BOOK=Tiansuluo.id("field_notes");
    private static final List<Spread> spreads=new ArrayList<>();
    private static int time;
    private static boolean done;

    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e) {
        if(done || e.phase!=TickEvent.Phase.END || !"guide".equals(System.getProperty("tiansuluo.preview"))) return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || mc.getOverlay()!=null || mc.player.tickCount<65) return;
        var server=mc.getSingleplayerServer();
        if(server==null || !server.getWorldData().getLevelName().startsWith("TSL-guide-")) return;
        var api=PatchouliAPI.get();
        int t=time++;
        try {
            if(t==0) {
                var b=BookRegistry.INSTANCE.books.get(BOOK);
                var content=b.getContents();
                if(content.isErrored()) throw new IllegalStateException("Guide loading failed",content.getException());
                var book=api.getBookStack(BOOK);
                var normal=Trophy.Head.stack(false);
                var large=Trophy.Head.stack(true);
                System.out.println("TSL guide "+book.getHoverName().getString()+" chapters="+content.categories.size()+" entries="+content.entries.size());
                for(var stack:List.of(book,normal,large)) {
                    var model=mc.getItemRenderer().getModel(stack,mc.level,mc.player,0);
                    System.out.println("TSL item "+stack.getHoverName().getString()+" sprite="+model.getParticleIcon().contents().name());
                }
                CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(),true,mc.level.registryAccess());
                var heads=BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.FUNCTIONAL_BLOCKS).getDisplayItems()
                        .stream().filter(s->s.is(Tiansuluo.HEAD.get().asItem())).toList();
                var guides=BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.TOOLS_AND_UTILITIES).getDisplayItems()
                        .stream().filter(s->s.is(book.getItem()) && s.hasTag() && BOOK.toString().equals(s.getTag().getString("patchouli:book"))).count();
                System.out.println("TSL creative heads="+heads.size()+" large="+heads.stream().filter(Trophy.Head::isLeader).count()+" guide="+guides);
                content.entries.values().stream().sorted(Comparator.comparing(a->a.getId().getPath())).forEach(a->{
                    for(int i=0;i<a.getPages().size();i+=2) spreads.add(new Spread(a.getId(),i));
                });
                api.openBookGUI(BOOK);
            }
            if(t==15) shot(mc,"cover");
            if(t<22) return;
            int index=(t-22)/12;
            if(index>=spreads.size()) {
                System.out.println("TSL guide reviewed "+spreads.size()+" spreads");
                done=true;
                mc.setScreen(null);
                mc.stop();
                return;
            }
            var spread=spreads.get(index);
            if((t-22)%12==0) api.openBookEntry(BOOK,spread.id(),spread.page());
            if((t-22)%12==9) {
                if(!(mc.screen instanceof GuiBookEntry page) || !page.getEntry().getId().equals(spread.id()) ||
                        page.getSpread()!=spread.page()/2) throw new IllegalStateException("Wrong spread "+spread);
                shot(mc,spread.id().getPath()+"-"+spread.page());
            }
        } catch(Exception error) {
            error.printStackTrace();
            done=true;
            mc.stop();
        }
    }
    private static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"guide-"+name+".png",mc.getMainRenderTarget(),
            result->System.out.println("TSL screenshot "+result.getString()));
    }
}
