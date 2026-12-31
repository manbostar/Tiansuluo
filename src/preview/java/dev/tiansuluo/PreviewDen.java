package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.entity.decoration.ArmorStand;

// Isolated art test: a material swatch and a doorway. Never exported as a world structure.
final class PreviewDen {
    private static void cam(Minecraft mc,double x,double h,double z,float yaw,float pitch) {
        var c=new ArmorStand(mc.level,0,0,0);
        c.moveTo(x,mc.level.getMinBuildHeight()+5+h-c.getEyeHeight(),z,yaw,pitch);
        c.setOldPosAndRot(); c.yHeadRotO=c.yHeadRot=yaw;
        PreviewStudio.tripod=c;
    }
    static String client(Minecraft mc,int t,int last) {
        if(last<15 && t>=15) {
            CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(),true,mc.level.registryAccess());
            var items=Den.TAB.get().getDisplayItems();
            var bad=mc.getModelManager().getMissingModel();
            int errors=0;
            for(var stack:items) if(mc.getItemRenderer().getModel(stack,mc.level,mc.player,0)==bad) errors++;
            for(var k:Den.BLOCKS.getEntries()) for(var state:k.get().getStateDefinition().getPossibleStates())
                if(mc.getBlockRenderer().getBlockModel(state)==bad) errors++;
            System.out.println("TSL den items="+items.size()+" blocks="+Den.BLOCKS.getEntries().size()+" missing="+errors);
            cam(mc,0,3.0,-4.8,0,6);
        }
        if(last<40 && t>=40) return "gallery";
        if(last<45 && t>=45) cam(mc,1.45,1.78,1.95,-22,21);
        if(last<65 && t>=65) return "nest";
        if(last<70 && t>=70) cam(mc,-1.8,2.35,1.05,19,14);
        if(last<88 && t>=88) return "pantry";
        if(last<95 && t>=95) cam(mc,-4.4,2.4,-1.8,-28,6);
        if(last<112 && t>=112) return "beam";
        if(last<117 && t>=117) cam(mc,1.5,1.13,3.6,-33,17);
        if(last<143 && t>=143) return "eggs";
        return null;
    }
    private static void put(ServerLevel w,int x,int y,int z,BlockState s) {
        var pos=new BlockPos(x,w.getMinBuildHeight()+4+y,z);
        w.setBlockAndUpdate(pos,Block.updateFromNeighbourShapes(s,w,pos));
    }
    static void setUp(ServerLevel w,ServerPlayer p,TiansuluoEntity a,TiansuluoEntity b,TiansuluoEntity c) {
        int floor=w.getMinBuildHeight()+5;
        p.getAbilities().flying=true; p.onUpdateAbilities();
        p.teleportTo(w,0,floor+6,1,0,20);
        var wood=Den.POST.get().defaultBlockState();
        var beam=wood.setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
        var joint=Den.JOINT.get().defaultBlockState();
        var mud=Den.DAUB.get().defaultBlockState();
        var brick=Den.BRICKS.get().defaultBlockState();
        var weave=Den.WEAVE.get().defaultBlockState();
        var lamp=Den.LAMP.get().defaultBlockState();
        var mash=Den.STORE.get().defaultBlockState();
        var step=Den.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
        for(int x=-10;x<=9;x++) {
            boolean post=x==-2 || x==1 || x==-6 || x==5;
            for(int z=-2;z<=10;z++) put(w,x,0,z,z>4 && (x<-1 || x>0)?weave:brick);
            for(int y=1;y<=7;y++) {
                put(w,x,y,10,y==1?brick:mud);
                if((x==-1||x==0) && y<4) continue;
                put(w,x,y,7,y==4?(post?joint:beam):y>4?mud:post?wood:y==1?brick:mud);
            }
            if(x==-4 || x==3)put(w,x,3,7,lamp);
            if(x>=-6 && x<6) {
                put(w,x,4,6,step.setValue(StairBlock.HALF,Half.TOP));
                put(w,x,5,6,Den.SLAB.get().defaultBlockState());
            }
        }
        put(w,-1,2,10,lamp); put(w,0,2,10,lamp);
        for(int x=-5;x<=-3;x++) {
            put(w,x,1,6,mash);
            put(w,x,1,5,x==-3?step:mash);
            if(x!=-3) put(w,x,2,6,x==-4?Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.NORTH):mash);
        }
        for(int x=-6;x<=-4;x++) put(w,x,1,4,Den.WALL.get().defaultBlockState());
        put(w,-3,1,4,Den.SLAB.get().defaultBlockState());
        for(int z=1;z<7;z++)for(int x=-1;x<=0;x++)put(w,x,1,z,Den.MAT.get().defaultBlockState());
        for(int x=2;x<=4;x++) {
            put(w,x,1,5,Den.NEST.get().defaultBlockState());
            if(x==4) continue;
            var egg=Tiansuluo.BALL.get().create(w);
            egg.moveTo(x+.5,floor+Den.Nest.BED,5.5,155,0);
            egg.place(w.getGameTime()+1200);
            w.addFreshEntity(egg);
        }
        for(int x=2;x<=4;x++)put(w,x,1,6,Den.MAT.get().defaultBlockState());
        a.moveTo(3.53,floor+.0625,6.46,160,0);a.setYHeadRot(160);a.setYBodyRot(160);
        b.moveTo(-2,floor,4.48,199,0);b.setYHeadRot(199);b.setYBodyRot(199);
        c.moveTo(1.30,floor,4.55,169,0);c.setYHeadRot(169);c.setYBodyRot(169);
        var big=Tiansuluo.BIG.get().create(w);
        big.setNoAi(true);big.moveTo(0,floor+.0625,6.34,180,0);big.setYHeadRot(180);big.setYBodyRot(180);
        w.addFreshEntity(big);
    }
}
