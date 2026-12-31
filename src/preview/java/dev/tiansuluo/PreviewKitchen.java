package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.InteractionHand;
import static dev.tiansuluo.PreviewKin.*;
import static dev.tiansuluo.Kitchen.Dish.*;

final class PreviewKitchen {
    static Kitchen.Tray griddle,plate,spit;
    static Kitchen.Tray counter(ServerLevel w,int x,int z,boolean iron){
        var pos=at(x,z);
        w.setBlockAndUpdate(pos.below(),(iron?Blocks.MAGMA_BLOCK:Blocks.SPRUCE_PLANKS).defaultBlockState());
        w.setBlockAndUpdate(pos,(iron?Kitchen.iron:Kitchen.plate).get().defaultBlockState());
        return (Kitchen.Tray)w.getBlockEntity(pos);
    }
    static void put(ServerPlayer p,Kitchen.Tray tray,int i,ItemStack s){
        p.setItemInHand(InteractionHand.MAIN_HAND,s);
        tray.serve(p,InteractionHand.MAIN_HAND,i);
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        if(t==1){
            PreviewKin.server(w,p,1);clear(w);
            for(int x=-4;x<=4;x++)for(int z=-2;z<=2;z++)
                w.setBlockAndUpdate(at(x,z).below(),Blocks.SPRUCE_PLANKS.defaultBlockState());
            var base=at(4,0);
            var hopper=Blocks.HOPPER.defaultBlockState();
            w.setBlockAndUpdate(base,hopper);
            w.setBlockAndUpdate(base.above(),Kitchen.plate.get().defaultBlockState());
            w.setBlockAndUpdate(base.above(2),hopper);
            w.setBlockAndUpdate(base.above(3),Kitchen.iron.get().defaultBlockState());
            w.setBlockAndUpdate(base.above(3).east(),Blocks.MAGMA_BLOCK.defaultBlockState());
            w.setBlockAndUpdate(base.above(4),hopper);
            w.setBlockAndUpdate(base.above().west(),hopper.setValue(HopperBlock.FACING,net.minecraft.core.Direction.EAST));
            ((net.minecraft.world.Container)w.getBlockEntity(base.above(4))).setItem(0,RAW.stack());
            ((net.minecraft.world.Container)w.getBlockEntity(base.above().west())).setItem(0,new ItemStack(WildGear.FLARE.material.get(),3));
            griddle=counter(w,0,0,true);plate=counter(w,1,0,false);
            put(p,griddle,0,RAW.stack());put(p,griddle,1,new ItemStack(Tiansuluo.EGG.get()));
            put(p,griddle,2,TOE.stack());put(p,griddle,3,new ItemStack(Tiansuluo.EGG.get()));
            counter(w,-1,0,false).setItem(0,EGG.stack());
            var cold=counter(w,-1,1,false);
            w.setBlockAndUpdate(at(-1,1).below(),Blocks.BLUE_ICE.defaultBlockState());
            put(p,cold,0,RAW.stack());
            put(p,cold,0,new ItemStack(Items.SHEARS));
            System.out.println("TSL ice "+cold.getItem(0));
            w.setBlockAndUpdate(at(0,1).below(),Blocks.MAGMA_BLOCK.defaultBlockState());
            w.setBlockAndUpdate(at(0,1),Kitchen.spit.get().defaultBlockState());
            spit=(Kitchen.Tray)w.getBlockEntity(at(0,1));
            put(p,spit,0,RAW.stack());
            counter(w,1,1,false).setItem(0,CAKE.stack());
        }
        if(t==126){
            put(p,griddle,0,ItemStack.EMPTY);
            put(p,plate,0,p.getMainHandItem());
            put(p,griddle,0,TOE.stack());
            System.out.println("TSL kitchen "+plate.getItem(0)+" "+griddle.getItem(1)+" "+griddle.getItem(2));
        }
        if(t==132||t==158||t==184){
            put(p,plate,0,new ItemStack(WildGear.FLARE.material.get()));
            System.out.println("TSL glaze "+plate.getItem(0));
        }
        if(t==235){
            System.out.println("TSL roast "+spit.getItem(0));
            System.out.println("TSL hoppers "+((net.minecraft.world.Container)w.getBlockEntity(at(4,0))).getItem(0));
            var second=counter(w,-4,0,false);
            second.setItem(0,ROAST.stack());
            for(int j=0;j<3;j++){
                second.setItem(1,new ItemStack(WildGear.FLARE.material.get()));
                for(int n=0;n<16;n++)second.tick();
            }
            System.out.println("TSL auto "+second.getItem(0)+" output="+second.canTakeItemThroughFace(0,second.getItem(0),net.minecraft.core.Direction.DOWN));
            var m=place(w,3,TiansuluoEntity.Variant.NORMAL);
            p.setItemInHand(InteractionHand.MAIN_HAND,PIE.stack());
            m.farm.interact(p,InteractionHand.MAIN_HAND);
            System.out.println("TSL pie trust="+m.bond.trust(p));
        }
    }
    static void client(Minecraft mc,int t,int last){
        mc.options.hideGui=true;mc.options.particles().set(net.minecraft.client.ParticleStatus.MINIMAL);mc.options.fov().set(43);mc.getToasts().clear();
        if(t==1||last<1)Tiansuluo.DETAIL.set(true);
        if(last<308&&t>=308)Tiansuluo.DETAIL.set(false);
        if(t<65)PreviewBonds.cam(mc,.5,1.62,-.31,0,59);
        else if(t<125)PreviewBonds.cam(mc,.5,1.04,.30,0,21);
        else if(t<197)PreviewBonds.cam(mc,1.5,1.04,-.24,0,48);
        else if(t<227)PreviewBonds.cam(mc,-.5,1.04,-.24,0,48);
        else if(t<263)PreviewBonds.cam(mc,-.5,1.16,.78,0,54);
        else PreviewBonds.cam(mc,.5,2.49,-1.16,0,46);
        if(last<30&&t>=30)Preview.save(mc,"early");
        if(last<84&&t>=84)Preview.save(mc,"spit");
        if(last<164&&t>=164)Preview.save(mc,"pour");
        if(last<213&&t>=213)Preview.save(mc,"egg");
        if(last<243&&t>=243)Preview.save(mc,"sashimi");
        if(last<287&&t>=287)Preview.save(mc,"table");
        if(last<329&&t>=329)Preview.save(mc,"simple");
        if(t>=15&&t<341)Preview.save(mc,"frame"+t);
        if(t>351)mc.stop();
    }
}
