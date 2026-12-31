package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;

final class PreviewImplant {
    private static TiansuluoEntity actor;
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;
        if(t==1){
            w.setDayTime(4800);
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                w.setBlockAndUpdate(new BlockPos(x,y-1,z),((x==0&&z==0)?Blocks.STRIPPED_SPRUCE_WOOD:Blocks.SPRUCE_PLANKS).defaultBlockState());
                if(Math.abs(x)==5||Math.abs(z)==5)for(int h=0;h<4;h++){
                    var block=(x*z%3==0?Blocks.STRIPPED_DARK_OAK_LOG:h==1?Blocks.DARK_OAK_PLANKS:Den.DAUB.get());
                    w.setBlockAndUpdate(new BlockPos(x,y+h,z),block.defaultBlockState());
                }
            }
            for(int x:new int[]{-3,3})for(int z:new int[]{-3,3}){
                w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.BARREL.defaultBlockState());
                w.setBlockAndUpdate(new BlockPos(x,y+1,z),Blocks.LANTERN.defaultBlockState());
            }
            p.teleportTo(w,.5,y,-3,0,15);
            actor=PreviewBonds.make(w,new BlockPos(0,y,0));
            actor.setYRot(0);actor.setYHeadRot(0);actor.setYBodyRot(0);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BondTools.FRAME.get()));
        }
        if(t==12){
            actor.mobInteract(p,InteractionHand.MAIN_HAND);
            if(!(p.containerMenu instanceof BondMenu m)||!m.clickMenuButton(p,7))throw new IllegalStateException("No menu");
        }
        if(t==58){
            if(!(p.containerMenu instanceof BondMenu m)||!m.clickMenuButton(p,4)||!actor.implanting())throw new IllegalStateException("Install failed");
            p.teleportTo(w,4,y,4,0,0);
        }
        if(t==195 && (actor.implanting()||actor.face()!=TiansuluoEntity.Face.CRYING))throw new IllegalStateException("Implant state");
        if(t==284){
            for(int i=0;i<3;i++)actor.farm.eat(w,net.minecraft.world.item.Items.WHEAT,false);
        }
        if(t==306){
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.SHEARS));
            actor.mobInteract(p,InteractionHand.MAIN_HAND);
            if(!actor.shorn())throw new IllegalStateException("Shears not applied");
        }
        if(t%20==0)System.out.println("TSL implant "+t+" left="+actor.implantLeft()+" badge="+actor.badge()+" face="+actor.face()+" yaw="+actor.yBodyRot);
    }
    static String client(Minecraft mc,int t,int last){
        if(t<58)return null;
        if(t>=280){
            PreviewBonds.cam(mc,.5,.55,-.87,0,10);
            if(t>=298&&last<298)return "wide";
            if(t>=320&&last<320)return "shorn";
            return null;
        }
        if(t<186){
            double alpha=.30*Math.sin(Math.max(0,Math.min(Math.PI,(t-82)*.044)));
            double radius=t<70?1.18-.032*(t-58):.796;
            PreviewBonds.cam(mc,.5+radius*Math.sin(alpha),.377,.5-radius*Math.cos(alpha),(float)Math.toDegrees(alpha),8);
        }else{
            double k=Math.min(1,(t-186)/54.);
            double angle=Math.PI*k*k*(3-2*k);
            double radius=1.37-.574*Math.exp(-k*9);
            PreviewBonds.cam(mc,.5+radius*Math.sin(angle),.377+.12*k,.5-radius*Math.cos(angle),(float)Math.toDegrees(angle),7);
        }
        return t>=60&&t<278&&t/2>last/2?String.format(java.util.Locale.ROOT,"%03d",t):null;
    }
}
