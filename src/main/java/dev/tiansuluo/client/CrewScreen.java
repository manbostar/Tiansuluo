package dev.tiansuluo.client;

import static net.minecraft.network.chat.Component.translatable;
import dev.tiansuluo.WorkText;
import dev.tiansuluo.CrewMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class CrewScreen extends AbstractContainerScreen<CrewMenu> {
    private static final int MINT=0xff6df5d4,INK=0xffe8f4fa,MUTE=0xff9bbaca,GOLD=0xffffc66d;
    private final Button[] keys=new Button[61];
    private int page=-1;
    CrewScreen(CrewMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=312;imageHeight=222;
    }
    private Component tr(String k,Object... args){return translatable("gui.tiansuluo.crew."+k,args);}
    private void key(int i,int x,int y,int w){
        keys[i]=addRenderableWidget(Button.builder(Component.empty(),b->{
            if(i>=58){
                page=i==58?(page<0?0:-1):Math.floorMod(page+(i==59?-1:1),4);
                update();return;
            }
            int id=i>=5&&i<=40?i+page*4:i;
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);
        }).bounds(leftPos+x,topPos+y,w,17).build());
    }
    @Override protected void init(){
        super.init();key(0,8,26,65);key(1,75,26,54);key(58,232,3,72);
        key(2,131,26,49);key(3,182,26,58);key(4,242,26,62);
        for(int i=0;i<4;i++){
            key(53+i,8+75*i,151,72);
            key(5+i,237,64+23*i,32);key(21+i,271,64+23*i,33);key(37+i,198,64+23*i,37);
        }
        key(57,250,175,54);key(59,232,158,34);key(60,269,158,35);update();
    }
    private void label(int i,Component s){keys[i].setMessage(s);}
    private int v(int i){return menu.site(i);}
    private String size(){return v(0)+" × "+v(1);}
    private void update(){
        boolean stop=menu.val(0)>0,plan=page<0;
        label(58,tr(plan?"roster":"plan"));
        label(0,tr(stop?"resume_all":"pause_all"));
        label(1,menu.val(1)>0?tr("direct"):tr("power",menu.val(5)));
        label(2,tr("heading",WorkText.direction(menu.val(2))));
        label(3,tr("length",menu.val(3)));label(4,tr(menu.val(4)>0?"stairs":"level"));
        for(int i=2;i<=4;i++)keys[i].active=stop;
        label(53,Component.literal(size()));label(54,tr("lining"+v(2)));
        label(55,tr(v(3)>0?"ice":"plain"));label(56,tr(v(4)>0?"lamps":"auto"));
        label(57,tr("review"));
        for(int i=53;i<=57;i++){keys[i].visible=plan;keys[i].active=stop;}
        keys[59].visible=keys[60].visible=!plan;
        label(59,Component.literal("<"));label(60,Component.literal(">"));
        for(int i=0;i<4;i++){
            int n=i+4*page;
            boolean show=!plan&&n<menu.val(6);
            keys[5+i].visible=keys[21+i].visible=show;
            keys[37+i].visible=show&&(menu.row(n,1)==7||menu.row(n,1)==13);
            if(!show)continue;
            keys[21+i].active=keys[37+i].active=stop;
            label(5+i,tr(menu.row(n,2)>0?"resume":"pause"));label(21+i,tr("remove"));
            label(37+i,tr(menu.row(n,1)==7?"probe":"dig"));
        }
    }
    @Override protected void containerTick(){update();}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float dt){renderBackground(g);super.render(g,x,y,dt);}
    private void line(GuiGraphics g,int x,int y,int width,Component text,int color){
        WorkLabels.draw(g,font,leftPos+x,topPos+y,width,text,color);
    }
    private void rect(GuiGraphics g,int x,int y,int w,int h,int color){
        g.fill(leftPos+x,topPos+y,leftPos+x+w,topPos+y+h,color);
    }
    private void diagram(GuiGraphics g){
        rect(g,8,48,144,98,0xff0b1926);
        for(int x=12;x<152;x+=10)rect(g,x,48,1,98,0xff152b3a);
        for(int y=51;y<146;y+=10)rect(g,8,y,144,1,0xff152b3a);
        int w=v(0),h=v(1),s=w>5?10:11,x=69-w*s/2,y=105-h*s/2;
        int rim=switch(v(2)){case 1->0xffa1b5c1;case 2->0xff708495;case 3->0xffc1d2d6;case 4->0xffdb8362;default->0xff366376;};
        for(int d=20;d>=0;d--){
            int a=x+d,b=y-d*3/4;
            rect(g,a-5,b-5,s*w+10,s*h+10,d==0?rim:d%5==0?0xff507a89:0xff284153);
            rect(g,a,b,s*w,s*h,0xff0d2331);
            if(d>0){
                rect(g,a,b,s*w,1,0xff264a60);rect(g,a+s*w-1,b,1,s*h,0xff1d4151);
            }
        }
        for(int i=0;i<w;i++){
            for(int j=0;j<h;j++){
                int a=x+i*s,b=y+(h-1-j)*s;
                boolean remaining=(v(20+j)&(1<<i))!=0;
                rect(g,a,b,s-1,s-1,remaining?0xffc6823f:0xff195161);
                rect(g,a,b,s-1,1,remaining?GOLD:MINT);
            }
            if(v(3)>0&&Math.abs(i-w/2)<=1)rect(g,x+i*s,y+s*h,s-1,5,0xff68ceff);
        }
        if(v(4)>0){
            for(int edge:new int[]{0,w-1}){
                rect(g,x+edge*s+2,y+h*s-6,3,6,0xff9a663e);rect(g,x+edge*s+2,y+h*s-8,3,3,GOLD);
                if(w<9)break;
            }
        }
        line(g,13,52,65,Component.literal(size()),INK);
    }
    private void plan(GuiGraphics g){
        diagram(g);
        int len=Math.max(1,menu.val(3)),n=v(5);
        line(g,160,51,143,tr("progress",n,len,(n*100)/len),MINT);
        rect(g,160,64,143,4,0xff375164);
        if(n>0)rect(g,160,64,143*n/len,4,MINT);
        for(int i=16;i<len;i+=16)rect(g,160+143*i/len,64,1,4,0xff102836);
        line(g,160,73,144,tr("segment",Math.min(n/16+1,(len+15)/16),(len+15)/16,
            v(16)<0||v(12)>0&&v(12)!=20&&n<len?"—":v(16)/60+"m "+v(16)%60+"s"),INK);
        line(g,160,88,144,tr("yield",v(6),v(8)),INK);
        line(g,160,103,144,tr("stock",menu.total(9),v(15),v(25)),INK);
        line(g,160,118,144,tr("built",v(7),v(11)),INK);
        line(g,160,133,144,tr("left",v(13),v(14)),GOLD);
        Component status=v(17)==0?tr("classic"):menu.val(0)>0?tr("paused"):menu.val(5)==0?tr("offline"):
            n>=len?WorkText.status(14):tr("front",n+1,WorkText.status(v(12)==0?10:v(12)));
        line(g,10,178,236,status,v(12)>0&&n<len?GOLD:MINT);
        line(g,10,193,292,tr("hint"),INK);
        line(g,10,207,292,tr("edit"),MUTE);
    }
    private void roster(GuiGraphics g){
        int[] xs={10,49,82,137,165};String[] labels={"id","job","status","tool","shift"};
        for(int i=0;i<5;i++)line(g,xs[i],51,i==2?53:32,tr(labels[i]),MUTE);
        for(int i=0;i<4;i++){
            int y=64+i*23,n=i+4*page;
            rect(g,8,y-2,296,21,i%2==0?0xff203c4b:0xff162e3d);
            if(n>=menu.val(6)){line(g,11,y+4,130,tr("vacant"),MUTE);continue;}
            int job=menu.row(n,1),charge=menu.row(n,4);
            line(g,10,y+4,37,tr("worker",menu.row(n,0)),INK);
            if(job<0){line(g,49,y+4,135,tr("unloaded"),GOLD);continue;}
            line(g,49,y+4,32,WorkText.job(job),MINT);
            line(g,82,y+4,53,menu.val(0)+menu.row(n,2)>0?tr("paused"):WorkText.status(menu.row(n,3)),GOLD);
            line(g,137,y+4,26,menu.row(n,5)>0?Component.literal(""+menu.row(n,5)):tr("no_tool"),INK);
            line(g,165,y+4,31,charge<0?tr("brace",-1-charge):tr("time",charge),INK);
        }
        line(g,10,162,170,tr("storage"),INK);line(g,192,162,35,Component.literal((page+1)+" / 4"),MINT);
        for(int i=0;i<5;i++){
            int side=i==4?4:i==3?5:(menu.val(2)+i+3)%4;
            line(g,10+i*59,180,56,tr("port",WorkText.direction(side),WorkText.port(i)),(menu.val(7)&(1<<i))!=0?MINT:MUTE);
        }
        line(g,10,194,292,tr("assign"),INK);line(g,10,207,292,tr("roles"),MUTE);
    }
    @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){
        rect(g,-1,-1,314,224,0xff539394);rect(g,0,0,312,222,0xff112635);rect(g,0,0,312,22,0xff1b4150);
        line(g,10,7,216,tr("banner",menu.val(6)),MINT);
        if(page<0)plan(g);else roster(g);
    }
}
