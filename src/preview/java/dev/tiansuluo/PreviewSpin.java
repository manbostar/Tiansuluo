package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;

final class PreviewSpin {
    static SpinningTop top;
    static Skeleton enemy;
    static void server(int t,ServerLevel w,ServerPlayer p,TiansuluoEntity a,TiansuluoEntity b,TiansuluoEntity c) {
        int y=w.getMinBuildHeight()+4;
        var hand=InteractionHand.MAIN_HAND;
        if(t==2) {
            a.discard(); b.discard(); c.discard();
            for(int z=1;z<=14;z++) for(int x=-3;x<=3;x++) {
                var pos=new BlockPos(x,y,z);
                w.setBlockAndUpdate(pos,(Math.abs(x)==3 ? Blocks.OAK_PLANKS : Blocks.GRASS_BLOCK).defaultBlockState());
                if(z>=6) for(int h=1;h<=2;h++) w.setBlockAndUpdate(pos.above(h),Blocks.GRASS_BLOCK.defaultBlockState());
                if(x==-3) {
                    w.setBlockAndUpdate(pos.above(z>=6?3:1),Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
                    if(z%3==0) w.setBlockAndUpdate(pos.above(z>=6?4:2),Blocks.LANTERN.defaultBlockState());
                }
            }
            p.getAbilities().flying=true; p.onUpdateAbilities();
            p.teleportTo(w,.5,y+1,.35,0,30);
            top=Tiansuluo.TOP.get().create(w);
            top.prepare(2,null,false);
            top.moveTo(.5,y+1,2.65,180,0);
            top.claim(p);
            w.addFreshEntity(top);
            for(int n=3;n<=5;n++) p.getInventory().setItem(n-2,new ItemStack(TopMenu.part(n)));
            var whip=new ItemStack(Tiansuluo.WHIP.get());
            for(var key:WhipMagic.REGISTRY.getEntries()) whip.enchant(key.get(),key.get().getMaxLevel());
            p.getInventory().setItem(4,whip);
            p.inventoryMenu.broadcastChanges();
            enemy=EntityType.SKELETON.create(w);
            enemy.moveTo(.5,y+3,8,180,0);
            enemy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.LEATHER_HELMET));
            enemy.setNoAi(true);
            w.addFreshEntity(enemy);
        }
        if(t==13) p.interactOn(top,hand);
        if(t==55) {
            System.out.println("TSL installed "+top.blade()+" / "+top.weighted()+" / "+top.spring());
            p.closeContainer();
        }
        if(t==79) {
            p.getInventory().selected=4;
            p.interactOn(top,hand);
        }
        // Stage the second shot without resetting any spin, heat, or recovery timers.
        if(t==101) {
            top.moveTo(.5,y+1,2.65,180,0);
            top.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            top.hasImpulse=true;
            p.getInventory().selected=0;
        }
        if(t>=79 && (t%10==0 || t==86)) System.out.println("TSL spin "+t+" "+top.position()+" spin="+top.spin()+" hp="+enemy.getHealth()+" dizzy="+top.dizzy()+" hot="+top.overheated());
    }
}
