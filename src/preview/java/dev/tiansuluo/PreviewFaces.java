package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import dev.tiansuluo.TiansuluoEntity.*;

/** Disposable pose reel. Does not register commands or add any production overrides. */
final class PreviewFaces {
    static final TiansuluoEntity[] row=new TiansuluoEntity[4];
    static final Face[][] lineup={
        {Face.NORMAL,Face.STARTLED,Face.WINK,Face.LOVE},
        {Face.HUNGRY,Face.SUSPICIOUS,Face.STAR,Face.SMUG},
        {Face.JOY,Face.CHEW,Face.RELIEF,Face.SLEEPY},
        {Face.SCARED,Face.SAD,Face.CRYING,Face.SOBBING},
        {Face.ANGRY,Face.DIRTY,Face.FOCUS,Face.CALM}};
    static final String[] names={"group","tongue","mouse","albino","round","looks1","looks2","looks3","looks4","looks5","baby","food","meal","hearts"};
    static final int[] shots={47,68,107,144,183,225,257,289,321,353,391,442,466,490};
    static double x(int i){return .5+(1.5-i)*.84;}
    static void turn(TiansuluoEntity m,float yaw){
        m.setYRot(yaw);m.setYBodyRot(yaw);m.setYHeadRot(yaw);
    }
    static void pose(int page){
        for(int i=0;i<4;i++)row[i].expressions.show(row[i],lineup[page][i],205);
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;
        var c=new BlockPos(0,y,0);
        if(t==1){
            w.setDayTime(5500);p.teleportTo(w,5,y,4,150,0);
            for(int x=-7;x<=7;x++)for(int z=-6;z<=6;z++){
                var tile=c.offset(x,0,z);
                var floor=Math.abs(x)<=3 && Math.abs(z)<=1?Blocks.BIRCH_PLANKS:Blocks.GRASS_BLOCK;
                w.setBlockAndUpdate(tile.below(),floor.defaultBlockState());
                if(z==3||z==4)w.setBlockAndUpdate(tile,Blocks.AZALEA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
                if(z==4)w.setBlockAndUpdate(tile.above(),(x%3==0?Blocks.FLOWERING_AZALEA_LEAVES:Blocks.AZALEA_LEAVES).defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
                if(z==-1)w.setBlockAndUpdate(tile,Blocks.LIGHT.defaultBlockState());
                if(z==2 && Math.abs(x)==3)w.setBlockAndUpdate(tile,(x%3==0?Blocks.POPPY:Blocks.OXEYE_DAISY).defaultBlockState());
            }
            for(int i=0;i<4;i++){
                var egg=Tiansuluo.variantEgg(Variant.values()[i+1]);
                var m=row[i]=Tiansuluo.MOB.get().spawn(w,egg,p,c.offset(2-i,0,0),net.minecraft.world.entity.MobSpawnType.SPAWN_EGG,false,false);
                m.setNoAi(true);m.setOnGround(true);m.setPos(x(i),y,.5);turn(m,180+(i-1.5f)*10);
                System.out.println("TSL faces "+m.variant()+" "+m.getX());
            }
            pose(0);
        }
        if(t>=52&&t<204){
            int i=(t-52)/38;
            for(int n=0;n<4;n++)row[n].setPos(x(i)+(i-n)*1.58,y,.5);
            float spin=(t-52)%38/37f;
            turn(row[i],180+(i==1?110:32)*turnPhase(spin));
        }
        if(t>=204 && t<364 && (t-204)%32==0){
            for(int i=0;i<4;i++){row[i].setPos(x(i),y,.5);row[i].variant(Variant.NORMAL);turn(row[i],180+(i-1.5f)*10);}
            pose((t-204)/32);
        }
        if(t==364){
            for(int i=0;i<4;i++){
                var m=row[i];m.setAge(-5000);m.variant(Variant.values()[i+1]);
                m.setPos(.5+(1.5-i)*.47,y,.5);
            }
            pose(0);
        }
        if(t==408){
            for(int i=0;i<4;i++){
                var m=row[i];m.setAge(0);m.setPos(x(i),y,.5);
                m.expressions.show(m,Face.NORMAL,1);
            }
            p.teleportTo(w,.5,y,-3.4,0,0);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WHEAT,8));
        }
        if(t==450){
            for(var m:row)m.mobInteract(p,InteractionHand.MAIN_HAND);
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        }
    }
    private static float turnPhase(float v){return (float)Math.sin(v*Math.PI);}
    static void client(Minecraft mc,int t,int last){
        if(t>=52 && t<204){
            int i=(t-52)/38;
            PreviewBonds.cam(mc,x(i),.492,-.92,0,5);
        }else if(t>=364&&t<408)PreviewBonds.cam(mc,.5,.45,-1.32,0,8);
        else PreviewBonds.cam(mc,.5,.74,-2.52,0,7);
        for(int i=0;i<shots.length;i++)if(last<shots[i] && t>=shots[i])Preview.save(mc,names[i]);
        if(t>=34 && t<500)Preview.save(mc,"frame"+(1000+t));
        if(t>=514)mc.stop();
    }
}
