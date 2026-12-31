package dev.tiansuluo.client;

import static net.minecraft.network.chat.Component.translatable;
import dev.tiansuluo.WorkText;
import dev.tiansuluo.BondMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class BondScreen extends AbstractContainerScreen<BondMenu> {
    private final Button[] actions=new Button[7];
    private int hold;
    BondScreen(BondMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=292;imageHeight=216;
    }
    private int n(int i){return menu.value(i);}
    private void submit(int id){
        if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
    }
    private void button(int id,int col,int row,int width,Component title){
        actions[id]=addRenderableWidget(Button.builder(title,b->{if(id!=4)submit(id);})
            .bounds(leftPos+12+col,topPos+133+row*25,width,20).build());
    }
    @Override protected void init(){
        super.init();
        button(0,0,0,86,translatable("gui.tiansuluo.bond.start"));
        button(1,91,0,86,WorkText.job(1));
        button(2,182,0,86,translatable("gui.tiansuluo.bond.wait"));
        button(3,0,1,86,translatable("gui.tiansuluo.bond.pair"));
        button(5,91,1,86,translatable("gui.tiansuluo.bond.release"));
        button(6,182,1,86,translatable("gui.tiansuluo.bond.collect"));
        button(4,0,2,268,translatable("gui.tiansuluo.bond.brace"));
        update();
    }
    private void update(){
        boolean ok=n(11)==0,own=n(15)>0,frame=n(3)==4,clear=n(12)==0;
        actions[0].active=ok&&clear&&n(13)==2&&n(4)<4;
        actions[0].setMessage(n(19)>0&&n(20)>=4
            ?translatable("gui.tiansuluo.bond.assign",WorkText.job(n(20)))
            :translatable("gui.tiansuluo.bond.start"));
        actions[2].setMessage(n(4)>=4?translatable("gui.tiansuluo.bond.stop"):translatable("gui.tiansuluo.bond.wait"));
        actions[1].active=ok&&clear&&!frame&&(n(2)>=50||n(3)==3);
        actions[2].active=own;
        actions[3].active=ok&&clear&&(n(3)==3||(!frame&&n(2)>=80&&n(16)>0&&n(13)==3));
        actions[3].setMessage(n(3)==3?WorkText.job(2):translatable("gui.tiansuluo.bond.tag"));
        actions[5].active=own&&clear&&!frame;actions[6].active=own&&!clear;
        actions[4].active=ok&&n(13)==1&&n(3)==0;
        actions[4].setMessage(hold>0
            ?translatable("gui.tiansuluo.bond.progress",Math.min(100,hold*100/44))
            :translatable("gui.tiansuluo.bond.hold"));
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&actions[4].active&&actions[4].isMouseOver(x,y)){hold=1;submit(7);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseReleased(double x,double y,int button){hold=0;return super.mouseReleased(x,y,button);}
    @Override protected void containerTick(){
        if(hold>0&&(!actions[4].active||!actions[4].isHovered()||!minecraft.isWindowActive()))hold=0;
        if(hold>0&&++hold>=44){hold=0;submit(4);}
        update();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){renderBackground(g);super.render(g,mx,my,dt);}
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    private void line(GuiGraphics g,int y,Component text,int color){
        WorkLabels.draw(g,font,leftPos+14,topPos+y,264,text,color);
    }
    private Component shift(boolean frame){
        if(!frame)return translatable("gui.tiansuluo.bond.time",(n(5)+19)/20);
        if(n(6)==0)return translatable("gui.tiansuluo.bond.fault");
        if(n(17)>0)return translatable("gui.tiansuluo.bond.cooling");
        if(n(4)>=4||n(19)>0)
            return n(9)==15?translatable("gui.tiansuluo.bond.overload"):translatable("gui.tiansuluo.bond.control");
        return n(9)==15?translatable("gui.tiansuluo.bond.boosted"):translatable("gui.tiansuluo.bond.normal");
    }
    private Component hint(boolean frame){
        if(n(18)>0){
            var stage=n(18)>90?translatable("gui.tiansuluo.bond.open"):
                n(18)>56?translatable("gui.tiansuluo.bond.spring"):translatable("gui.tiansuluo.bond.stitch");
            return translatable("gui.tiansuluo.bond.countdown",stage,(n(18)+19)/20);
        }
        if(n(11)==2)return translatable("gui.tiansuluo.bond.resident");
        if(n(11)==1)return translatable("gui.tiansuluo.bond.locked");
        if(n(4)>=7)return translatable("gui.tiansuluo.bond.station");
        if(n(4)>=4)return translatable("gui.tiansuluo.bond.pen");
        if(n(19)==2)return translatable("gui.tiansuluo.bond.jobs");
        if(n(19)>0)return translatable("gui.tiansuluo.bond.offhand");
        return frame?translatable("gui.tiansuluo.bond.route"):translatable("gui.tiansuluo.bond.pay");
    }
    @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){
        int x=leftPos,y=topPos;
        g.fill(x-2,y-2,x+294,y+218,0xff291d19);g.fill(x,y,x+292,y+216,0xffffefd3);
        g.fill(x,y,x+292,y+26,0xff23483f);
        WorkLabels.draw(g,font,x+14,y+8,176,translatable("gui.tiansuluo.bond.heading",
            WorkText.role(n(3)),WorkText.job(n(4))),0xffffe498);
        WorkLabels.draw(g,font,x+194,y+8,84,menu.address(),0xffffe498);
        line(g,34,translatable("gui.tiansuluo.bond.stats",menu.score(),n(2),
            n(16)>0?translatable("gui.tiansuluo.bond.yes"):translatable("gui.tiansuluo.bond.no")),0xff523422);
        g.fill(x+14,y+49,x+278,y+53,0xffdbc7a2);g.fill(x+14,y+49,x+14+n(2)*264/100,y+53,0xff489788);
        boolean frame=n(3)==4;
        line(g,61,frame?translatable("gui.tiansuluo.bond.metrics",n(9),n(6),n(7),n(8))
            :translatable("gui.tiansuluo.bond.thresholds"),0xff523422);
        var cargo=n(4)>=4?translatable("gui.tiansuluo.bond.tool",n(21)):translatable("gui.tiansuluo.bond.cargo",n(12));
        line(g,78,translatable("gui.tiansuluo.bond.detail",cargo,WorkText.status(n(10)),shift(frame)),0xff245c52);
        line(g,96,hint(frame),0xff794227);
        line(g,112,n(19)>0&&!frame?translatable("gui.tiansuluo.bond.wage")
            :frame?translatable("gui.tiansuluo.bond.redstone"):translatable("gui.tiansuluo.bond.partner"),0xff794227);
    }
}
