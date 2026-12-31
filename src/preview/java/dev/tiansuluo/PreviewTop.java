package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

final class PreviewTop {
    private static final InteractionHand H=InteractionHand.MAIN_HAND;
    private static SpinningTop toy;
    private static net.minecraft.world.entity.monster.Husk target;
    static void tick(int t,ServerLevel w,ServerPlayer p,TiansuluoEntity a,TiansuluoEntity m,TiansuluoEntity c) {
        int y=w.getMinBuildHeight()+4;
        if(t==2) {
            a.discard(); c.discard();
            for(int z=2;z<11;z++) for(int x=-2;x<=2;x++) {
                var floor=new BlockPos(x,y,z);
                w.setBlockAndUpdate(floor,(Math.abs(x)==2?Blocks.DARK_OAK_PLANKS:z%3==0?
                    Blocks.STRIPPED_SPRUCE_WOOD:Blocks.SPRUCE_PLANKS).defaultBlockState());
                if(x==-2 || z==9) w.setBlockAndUpdate(floor.above(),(z==9?Blocks.OAK_PLANKS:Blocks.OAK_LEAVES).defaultBlockState());
                if(x==-2 && z%3==0) w.setBlockAndUpdate(floor.above(2),Blocks.LANTERN.defaultBlockState());
            }
            m.moveTo(.5,y+1,2.55,180,0);
            p.teleportTo(w,.5,y,.5,0,8);
            p.getInventory().setItem(0,new ItemStack(Items.IRON_AXE));
            p.getInventory().setItem(1,new ItemStack(Items.MILK_BUCKET));
            p.getInventory().setItem(3,new ItemStack(Tiansuluo.TOP_CORE.get()));
            p.getInventory().setItem(4,new ItemStack(Tiansuluo.WHIP.get()));
            p.getInventory().setItem(5,new ItemStack(Tiansuluo.POUCH.get()));
        }
        if(t==24 || t==39 || t==54 || t==93) {
            if(t==54) select(p,1);
            if(t==93) select(p,3);
            p.swing(H,true);
            p.interactOn(m,H);
            System.out.println("TSL top work "+t+" lost="+m.plush().lost()+" progress="+m.feltProgress()+" alive="+m.isAlive());
        }
        if(t==62) select(p,2);
        if(t==65 || t==74 || t==83) {
            p.swing(H,true);
            p.attack(m);
            System.out.println("TSL press "+m.feltProgress());
        }
        if(t==95) {
            var toys=w.getEntitiesOfClass(SpinningTop.class,m.getBoundingBox().inflate(2));
            if(toys.isEmpty()) { System.out.println("TSL no toy"); return; }
            toy=toys.get(0);
            select(p,4);
        }
        if(toy==null) return;
        if(t==116) {
            target=EntityType.HUSK.create(w);
            target.moveTo(.5,y+1,6.7,180,0);
            target.setNoAi(true);
            w.addFreshEntity(target);
        }
        if(t==129) {
            p.swing(H,true);
            p.interactOn(toy,H);
            System.out.println("TSL strike speed "+toy.getDeltaMovement());
        }
        if(t==131) {
            p.getAbilities().flying=true;
            p.onUpdateAbilities();
            p.teleportTo(w,7.0,y+2.6,5.65,90,18);
        }
        if(t>=131 && t<174 && t%2==0) System.out.println("TSL lane "+t+" z="+toy.getZ()+" target hp="+target.getHealth());
        if(t==162) {
            select(p,5);
            p.teleportTo(w,2.5,y+1,toy.getZ()-.42,88,33);
        }
        if(t>=174 && t<=177 && toy.isAlive()) {
            p.swing(H,true);
            p.interactOn(toy,H);
            System.out.println("TSL collected "+p.getMainHandItem().getTag());
        }
        if(t==181) p.teleportTo(w,.5,y,.5,0,8);
        if(t==191) {
            var floor=new BlockPos(0,y,2);
            var hit=new BlockHitResult(Vec3.atBottomCenterOf(floor.above()),Direction.UP,floor,false);
            p.swing(H,true);
            p.getMainHandItem().useOn(new UseOnContext(p,H,hit));
            var list=w.getEntitiesOfClass(SpinningTop.class,new AABB(floor).inflate(1));
            System.out.println("TSL released "+list.size()+" pouch "+p.getMainHandItem().getTag());
        }
        if(t==199) {
            target.discard();
            var big=Tiansuluo.TOP.get().create(w);
            big.moveTo(1.55,y+1,2.74,161,0);
            big.prepare(4,null,false);
            w.addFreshEntity(big);
            var plain=Tiansuluo.MOB.get().create(w);
            plain.moveTo(-.47,y+1,2.74,198,0);
            plain.setYHeadRot(198); plain.setYBodyRot(198); plain.setNoAi(true);
            w.addFreshEntity(plain);
            p.teleportTo(w,.5,y,-.10,0,6.7f);
        }
    }
    private static void select(ServerPlayer p,int slot) {
        p.getInventory().selected=slot;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
    }
}
