package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.InteractionHand.*;

/** Close side view of real work orders in the disposable preview world. */
final class PreviewNeck {
    static TiansuluoEntity worker;
    static void post(ServerLevel w,ServerPlayer p,BlockPos c,Item tool){
        worker=PreviewBonds.make(w,c);
        if(tool==Items.DIAMOND_PICKAXE)worker.setPos(.5,c.getY(),.39);
        worker.setYRot(0);worker.setYBodyRot(0);worker.setYHeadRot(0);
        worker.bond.adjust(p,65);
        p.setItemInHand(MAIN_HAND,new ItemStack(BondTools.CARD.get()));
        p.setItemInHand(OFF_HAND,new ItemStack(tool));
        PreviewYard.mark(p,c.offset(-4,0,-4));PreviewYard.mark(p,c.offset(4,0,4));
        System.out.println("TSL motion "+worker.bond.command(p,0,p.getMainHandItem()));
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;
        var c=new BlockPos(0,y,0);
        if(t==1){
            w.setDayTime(2300);p.teleportTo(w,3.8,y,3.5,140,0);
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                var tile=c.offset(x,0,z);
                var floor=x==0?Blocks.SMOOTH_STONE:Blocks.STONE_BRICKS;
                w.setBlockAndUpdate(tile.below(),floor.defaultBlockState());
                if(Math.max(Math.abs(x),Math.abs(z))==4)w.setBlockAndUpdate(tile,Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            post(w,p,c,Items.DIAMOND_PICKAXE);
        }
        if(t==25)worker.setNoAi(false);
        if(t==46||t==77)w.setBlockAndUpdate(c.south(),(t==77?Blocks.IRON_ORE:Blocks.STONE).defaultBlockState());
        if(t==74||t==103){
            for(var drop:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(c).inflate(4)))drop.discard();
        }
        if(t==122){
            worker.discard();w.setBlockAndUpdate(c.south(),Blocks.AIR.defaultBlockState());
            for(var drop:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(c).inflate(4)))drop.discard();
            post(w,p,c,Items.DIAMOND_SWORD);worker.setNoAi(false);
        }
        if(t==142){
            var target=EntityType.HUSK.create(w);target.setNoAi(true);
            target.moveTo(.5,y,1.44,180,0);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            w.addFreshEntity(target);
        }
    }
    static void client(Minecraft mc,int t){
        if(t<122)PreviewBonds.cam(mc,2.76,.84,1.58,106,5);
        else PreviewBonds.cam(mc,3.21,1.15,1.84,104,5);
    }
}
