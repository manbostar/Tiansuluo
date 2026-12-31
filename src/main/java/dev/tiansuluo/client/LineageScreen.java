package dev.tiansuluo.client;

import dev.tiansuluo.LineageMenu;
import dev.tiansuluo.Tiansuluo;
import dev.tiansuluo.TiansuluoEntity.Variant;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class LineageScreen extends AbstractContainerScreen<LineageMenu> {
    private static final int INK=0xff193f40,PAPER=0xfffff5da,HONEY=0xffffca59,MUTED=0xff66746e;
    private final Variant[] types=Variant.values();
    private final ItemStack[] icons=new ItemStack[types.length];
    private final ItemStack feather=new ItemStack(Items.FEATHER);

    LineageScreen(LineageMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=310;
        imageHeight=222;
        for(var v:types)if(v.bit()!=0)icons[v.ordinal()]=Tiansuluo.variantEgg(v);
    }
    private Component label(String key,Object... args){
        return Component.translatable("gui.tiansuluo.line."+key,args);
    }
    private void text(GuiGraphics g,int x,int y,int width,Component c,int color){
        WorkLabels.draw(g,font,x,y,width,c,color);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g);
        super.render(g,x,y,partial);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        var pose=g.pose();
        pose.pushPose();
        pose.translate(leftPos,topPos,0);
        g.fill(2,3,312,225,0x66000000);
        g.fill(0,0,310,222,INK);
        g.fill(2,26,308,202,PAPER);
        g.renderItem(feather,7,5);
        text(g,28,9,133,title,PAPER);
        text(g,165,9,72,label("gen",menu.generation()),PAPER);
        text(g,240,9,63,label("grade",menu.tier()),HONEY);
        for(int i=0;i<3;i++){
            int x=9+i*101;
            int form=menu.ancestor(2-i);
            g.fill(x,33,x+90,64,i==2?0xffffdf8e:0xffece5cf);
            text(g,x+5,37,80,label(i==0?"grand":i==1?"parent":"self"),MUTED);
            text(g,x+5,51,80,LineageMenu.form(form),form<0?MUTED:INK);
            if(i<2)text(g,x+93,45,7,Component.literal(">"),MUTED);
        }
        text(g,11,72,79,label("stability",menu.stability()),INK);
        g.fill(91,73,191,79,0xffd9cfb8);
        g.fill(91,73,91+menu.stability(),79,menu.stability()>=50?0xff419786:0xffd68c40);
        text(g,204,72,95,label("streak",menu.streak()),INK);
        int row=0;
        for(var v:types){
            if((menu.mask()&v.bit())==0)continue;
            int y=88+row++*29;
            g.fill(9,y,301,y+27,0xfffffcf0);
            g.fill(9,y,11,y+27,0xffdfac53);
            g.renderItem(icons[v.ordinal()],14,y+5);
            text(g,34,y+9,52,Component.translatable("trait.tiansuluo."+v.key()),INK);
            text(g,90,y+3,207,Component.translatable("benefit.tiansuluo."+v.key()),0xff206857);
            text(g,90,y+15,207,Component.translatable("defect.tiansuluo."+v.key()),0xffa34032);
        }
        for(;row<3;row++){
            int y=88+row*29;
            g.fill(9,y,301,y+27,0xfff3ebd4);
            text(g,17,y+9,275,label("vacant",row+1),MUTED);
        }
        text(g,11,182,288,menu.yieldLevel()>menu.grade()?label("legacy",menu.yieldLevel()):label("help"),MUTED);
        text(g,11,208,288,menu.odds(),HONEY);
        pose.popPose();
    }
}
