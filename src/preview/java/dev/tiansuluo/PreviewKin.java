package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.InteractionHand.*;
import static dev.tiansuluo.TiansuluoEntity.Variant.*;

/** Staged demonstrations in the preview world only. Production actions drive each shot. */
final class PreviewKin {
    static TiansuluoEntity mouse,tongue,mother;
    static ItemEntity loot;
    static EggBall shell;
    static ForageGoal crop;
    static Mob husk;
    static int y;
    static BlockPos at(int x,int z){return new BlockPos(x,y,z);}
    static void look(TiansuluoEntity m,float yaw){
        m.setYRot(yaw);m.setYHeadRot(yaw);m.setYBodyRot(yaw);
    }
    static TiansuluoEntity place(ServerLevel w,double x,TiansuluoEntity.Variant v){
        var m=PreviewBonds.make(w,at((int)x,0));m.setPos(x,y,.5);m.variant(v);look(m,180);return m;
    }
    static void clear(ServerLevel w){
        for(var e:w.getEntitiesOfClass(Entity.class,new AABB(at(0,0)).inflate(14)))if(!(e instanceof ServerPlayer))e.discard();
        for(int x=-5;x<=5;x++){
            w.setBlockAndUpdate(at(x,0),Blocks.AIR.defaultBlockState());
            w.setBlockAndUpdate(at(x,0).below(),Blocks.BIRCH_PLANKS.defaultBlockState());
        }
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        y=w.getMinBuildHeight()+5;
        if(t==1){
            w.setDayTime(5200);p.teleportTo(w,6,y,3,90,0);
            for(int x=-8;x<=8;x++)for(int z=-7;z<=5;z++){
                var q=at(x,z);
                if(Math.abs(z)<=1)w.setBlockAndUpdate(q.below(),Blocks.BIRCH_PLANKS.defaultBlockState());
                if(z==3)for(int j=0;j<3;j++)w.setBlockAndUpdate(q.above(j),Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));
                if(z==2&&Math.abs(x)==3)w.setBlockAndUpdate(q,Blocks.POPPY.defaultBlockState());
            }
            var a=place(w,1.32,NORMAL);mouse=place(w,.5,MOUSE);tongue=place(w,-.32,TONGUE);
            a.expressions.show(a,TiansuluoEntity.Face.NORMAL,70);
            mouse.expressions.show(mouse,TiansuluoEntity.Face.STAR,70);
            tongue.expressions.show(tongue,TiansuluoEntity.Face.HUNGRY,70);
            System.out.println("TSL kin size="+mouse.getBbWidth()+","+mouse.getBbHeight()+" speed="+mouse.getAttributeValue(Attributes.MOVEMENT_SPEED));
        }
        if(t==62){
            clear(w);p.teleportTo(w,-3.7,y,.5,-90,0);
            mouse=place(w,3.1,MOUSE);look(mouse,90);
            mouse.bond.set(p,Bond.PARTNER,Bond.FOLLOW);
            for(int i=0;i<=1;i++)w.setBlockAndUpdate(at(i,0),Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP));
        }
        if(t==79)mouse.setNoAi(false);
        if(t==110)mouse.expressions.show(mouse,TiansuluoEntity.Face.SCARED,20);
        if(t>=79&&t<126&&t%5==0)System.out.println("TSL kin crawl "+t+" x="+mouse.getX()+" y="+mouse.getBbHeight());
        if(t==126){
            clear(w);p.teleportTo(w,6,y,3,90,0);
            tongue=place(w,2.0,TONGUE);look(tongue,90);
            for(int z=-1;z<=1;z++)w.setBlockAndUpdate(at(0,z),Blocks.OAK_FENCE.defaultBlockState());
            w.setBlockAndUpdate(at(-2,0).below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
            w.setBlockAndUpdate(at(-2,0),Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));
        }
        if(t==146){crop=new ForageGoal(tongue);boolean ready=crop.canUse();if(ready)crop.start();System.out.println("TSL kin ready "+ready);}
        if(t>=146&&t<160)crop.tick();
        if(t==168)System.out.println("TSL kin harvest "+tongue.fatness()+" "+w.getBlockState(at(-2,0)));
        if(t==186){
            clear(w);for(int z=-1;z<=1;z++)w.setBlockAndUpdate(at(0,z),Blocks.AIR.defaultBlockState());
            p.teleportTo(w,2.8,y,.5,90,0);tongue=place(w,1.72,TONGUE);look(tongue,90);
            tongue.bond.set(p,Bond.PARTNER,Bond.FOLLOW);
            loot=new ItemEntity(w,-.92,y+.1,.5,new ItemStack(Items.DIAMOND,3));loot.setDeltaMovement(0,0,0);loot.setNoPickUpDelay();w.addFreshEntity(loot);
        }
        if(t==205)tongue.setNoAi(false);
        if(t==214||t==232)System.out.println("TSL kin loot "+loot.isAlive()+" mouth "+tongue.mouth()+" player "+p.getInventory().countItem(Items.DIAMOND));
        if(t==244){
            clear(w);p.teleportTo(w,5,y,3,90,0);tongue=place(w,2,TONGUE);look(tongue,90);
            husk=EntityType.HUSK.create(w);husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);husk.moveTo(-1.4,y,.5,-90,0);w.addFreshEntity(husk);
        }
        if(t==262)tongue.skills.pull(husk);
        if(t>=262&&t<286&&t%4==0)System.out.println("TSL kin enemy "+t+" x="+husk.getX()+" motion="+husk.getDeltaMovement());
        if(t==298){
            clear(w);mother=place(w,1.28,ALBINO);
            mother.expressions.show(mother,TiansuluoEntity.Face.NORMAL,1);
            p.setItemInHand(MAIN_HAND,new ItemStack(Items.WHEAT));
            w.setBlockAndUpdate(at(0,0),Den.NEST.get().defaultBlockState());
        }
        if(t==315)mother.mobInteract(p,MAIN_HAND);
        if(t==378){
            p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
            for(var ball:w.getEntitiesOfClass(ItemEntity.class,new AABB(at(1,0)).inflate(4))){
                if(!ball.getItem().is(Tiansuluo.EGG.get()))continue;
                if(shell==null){
                    shell=new EggBall(Tiansuluo.BALL.get(),w);shell.setItem(ball.getItem().copyWithCount(1));
                    shell.moveTo(.5,y+Den.Nest.BED,.5,180,0);shell.place(w.getGameTime()+52);w.addFreshEntity(shell);
                    System.out.println("TSL kin egg "+shell.getItem().getTag());
                }
                ball.discard();
            }
        }
        if(t==450)for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(at(0,0)).inflate(4)))
            System.out.println("TSL kin kinship "+m.lineage.report().getString());
    }
    static final int[] times={45,93,156,213,267,332,402,448};
    static final String[] labels={"size","crawl","tongue","loot","enemy","eat","egg","baby"};
    static void client(Minecraft mc,int t,int last){
        if(t<62)PreviewBonds.cam(mc,.5,.62,-1.82,0,7);
        else if(t<126)PreviewBonds.cam(mc,.85,.53,-3.78,0,3);
        else if(t<186)PreviewBonds.cam(mc,.28,1.14,-3.65,0,8);
        else if(t<244)PreviewBonds.cam(mc,.33,.72,-2.65,0,6);
        else if(t<298)PreviewBonds.cam(mc,.25,1.48,-3.8,0,8);
        else PreviewBonds.cam(mc,.86,.79,-1.37,0,13);
        for(int i=0;i<times.length;i++)if(last<times[i]&&t>=times[i])Preview.save(mc,labels[i]);
        if(t>=32&&t<460)Preview.save(mc,"frame"+(1000+t));
        if(t>=470)mc.stop();
    }
}
