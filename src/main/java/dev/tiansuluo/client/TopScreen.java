package dev.tiansuluo.client;

import dev.tiansuluo.TopMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class TopScreen extends AbstractContainerScreen<TopMenu> {
    private final Button[] buttons=new Button[6];
    private final ItemStack[] parts=new ItemStack[6];
    private static final int[] tint={0,0xffc6d3f0,0xff55ded0,0xffff8f45,0xffb9a4cf,0xffa4df80};
    private static final String[] notes={"","iron","diamond","flame","heavy","spring"};
    TopScreen(TopMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);
        imageWidth=272; imageHeight=222;
        for(int i=1;i<=5;i++) parts[i]=new ItemStack(TopMenu.part(i));
    }
    private Component label(String name) { return Component.translatable("menu.tiansuluo."+name); }
    private int row(int i) { return 26+(i-1)*34+(i>3?6:0); }
    @Override protected void init() {
        super.init();
        for(int i=1;i<=5;i++) {
            int k=i;
            buttons[i]=addRenderableWidget(Button.builder(label("install"),b->{
                if(minecraft.gameMode!=null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.action(k));
            }).bounds(leftPos+202,topPos+row(i)+6,60,20).build());
        }
        updateButtons();
    }
    private void updateButtons() {
        for(int i=1;i<=5;i++) {
            int old=menu.fitted(i);
            buttons[i].active=old==i || menu.count(i)>0;
            buttons[i].setMessage(label(old==i?"remove":old!=0?"swap":"install"));
        }
    }
    @Override protected void containerTick() { updateButtons(); }
    @Override public void render(GuiGraphics g,int x,int y,float dt) {
        renderBackground(g);
        super.render(g,x,y,dt);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        int x=leftPos,y=topPos;
        g.fill(x-1,y-1,x+273,y+223,0xff191623);
        g.fill(x,y,x+272,y+222,0xff82644b);
        g.fill(x+2,y+2,x+270,y+220,0xff28232a);
        g.fill(x+3,y+3,x+269,y+22,0xff483438);
        for(int i=1;i<=5;i++) {
            int dy=y+row(i);
            g.fill(x+6,dy,x+266,dy+32,menu.fitted(i)==i?0xff32463c:0xff38353b);
            g.fill(x+6,dy,x+8,dy+32,tint[i]);
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        g.drawString(font,title,11,8,0xffffcc60);
        for(int i=1;i<=5;i++) {
            int y=row(i);
            g.renderItem(parts[i],14,y+8);
            g.drawString(font,parts[i].getHoverName().copy().append("  ×"+menu.count(i)),36,y+5,tint[i]);
            if (menu.fitted(i)==i) g.drawString(font,label("installed"),153,y+5,0xffadf599);
            g.drawString(font,label(notes[i]),36,y+18,0xffded7cf,false);
        }
        g.drawCenteredString(font,label("refund"),136,206,0xffd8c6aa);
    }
}
