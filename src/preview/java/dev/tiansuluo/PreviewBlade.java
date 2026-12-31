package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;

final class PreviewBlade {
    static SpinningTop top;
    static Skeleton enemy;
    static void server(int t,ServerLevel w,ServerPlayer p,TiansuluoEntity a,TiansuluoEntity b,TiansuluoEntity c) {
        int y=w.getMinBuildHeight()+4;
        var hand=InteractionHand.MAIN_HAND;
        if(t==2) {
            a.discard(); b.discard(); c.discard();
            for(int z=1;z<=14;z++) for(int x=-3;x<=3;x++) {
                var pos=new BlockPos(x,y,z);
                w.setBlockAndUpdate(pos,(Math.abs(x)==3 ? Blocks.OAK_PLANKS : z<6 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK).defaultBlockState());
                if(z>=6) w.setBlockAndUpdate(pos.above(),Blocks.GRASS_BLOCK.defaultBlockState());
                if(x==-3) {
                    w.setBlockAndUpdate(pos.above(z>=6?2:1),Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
                    if(z%3==0) w.setBlockAndUpdate(pos.above(z>=6?3:2),Blocks.LANTERN.defaultBlockState());
                }
            }
            p.getAbilities().flying=true; p.onUpdateAbilities();
            p.teleportTo(w,.5,y+1,.35,0,30);
            top=Tiansuluo.TOP.get().create(w);
            top.prepare(2,null,false);
            top.moveTo(.5,y+1,2.65,180,0);
            top.claim(p);
            w.addFreshEntity(top);
            p.getInventory().setItem(1,new ItemStack(Tiansuluo.IRON_RING.get(),2));
            p.getInventory().setItem(2,new ItemStack(Tiansuluo.DIAMOND_RING.get()));
            p.getInventory().setItem(3,new ItemStack(Tiansuluo.WHIP.get()));
            p.inventoryMenu.broadcastChanges();
            enemy=EntityType.SKELETON.create(w);
            enemy.moveTo(.5,y+2,8,180,0);
            enemy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
            enemy.setNoAi(true);
            w.addFreshEntity(enemy);
        }
        if(t==13) p.interactOn(top,hand);
        if(t==59) {
            System.out.println("TSL blade installed="+top.blade()+" diamond left="+p.getInventory().countItem(Tiansuluo.DIAMOND_RING.get()));
            p.closeContainer();
        }
        if(t==79) {
            p.getInventory().selected=3;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(3));
            p.setXRot(0);
            p.interactOn(top,hand);
        }


        if(t>=79 && t%3==0) System.out.println("TSL track "+t+" "+top.position()+" spin="+top.spin()+" hp="+enemy.getHealth()+" using="+p.isUsingItem());
    }
}
