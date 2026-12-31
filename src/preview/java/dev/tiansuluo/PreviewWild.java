package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.InteractionHand.*;
import static dev.tiansuluo.PreviewKin.*;
import static dev.tiansuluo.TiansuluoEntity.Variant.*;

final class PreviewWild {
    static TiansuluoEntity show(ServerLevel w,double x,int traits){
        var mob=place(w,x,NORMAL);
        mob.applyLineage(Lineage.founder(traits));
        mob.expressions.show(mob,TiansuluoEntity.Face.NORMAL,130);
        return mob;
    }
    static void use(ServerLevel w,ServerPlayer p,WildGear kind){
        var s=new ItemStack(kind.equipment.get());
        p.setItemInHand(MAIN_HAND,s);
        System.out.println("TSL wild "+kind+" "+s.use(w,p,MAIN_HAND).getResult());
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        if(t==1){
            PreviewKin.server(w,p,1);
            var old=new net.minecraft.nbt.CompoundTag();
            old.putString("Variant","mouse");old.putInt("Tier",3);
            var egg=new ItemStack(Tiansuluo.EGG.get());
            var line=Lineage.read(old);
            line.write(egg.getOrCreateTagElement(Lineage.KEY));
            System.out.println("TSL wild legacy "+Lineage.read(egg.getTagElement(Lineage.KEY)));
            var counts=new int[4];
            Tiansuluo.mixedEggs((stack,visibility)->{
                var saved=Lineage.read(stack.getTagElement("EntityTag"));
                counts[saved.rank()]++;
                for(int j=0;j<24;j++)saved=saved.child(w.random);
            });
            System.out.println("TSL wild eggs "+counts[2]+" / "+counts[3]);
            clear(w);
            show(w,2.37,MANYFOOT.bit());show(w,1.37,GIANT.bit());
            show(w,.48,DWARF.bit());show(w,-.28,FLEECE.bit());show(w,-1.24,OILY.bit());
        }
        if(t==66){
            clear(w);
            show(w,1.53,GIANT.bit()|MANYFOOT.bit()|FLEECE.bit());
            mother=show(w,.45,OILY.bit()|FLEECE.bit()|ALBINO.bit());
            show(w,-.38,DWARF.bit()|MOUSE.bit()|ROUND.bit());
        }
        if(t==123)LineageMenu.inspect(p,mother.lineage,false);
        if(t==170){
            p.closeContainer();
            p.setItemInHand(MAIN_HAND,new ItemStack(Items.SHEARS));
            mother.farm.interact(p,MAIN_HAND);
            for(var item:w.getEntitiesOfClass(ItemEntity.class,new AABB(at(0,0)).inflate(4)))
                System.out.println("TSL harvest "+item.getItem());
            clear(w);
            p.teleportTo(w,.5,y,-.5,0,24);
            p.setItemInHand(OFF_HAND,new ItemStack(Items.DIAMOND));
            var stone=new ItemEntity(w,-2,y+.15,.5,new ItemStack(Items.STONE));stone.setDeltaMovement(0,0,0);stone.setNoPickUpDelay();w.addFreshEntity(stone);
            p.getAbilities().flying=false;p.onUpdateAbilities();
            for(int x=-5;x<=5;x++){
                for(int z=-3;z<6;z++)w.setBlockAndUpdate(at(x,z).below(),net.minecraft.world.level.block.Blocks.BIRCH_PLANKS.defaultBlockState());
                for(int h=0;h<=3;h++)w.setBlockAndUpdate(at(x,3).above(h),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            husk=EntityType.HUSK.create(w);
            husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
            husk.moveTo(.5,y,1.4,180,0);w.addFreshEntity(husk);
            loot=new ItemEntity(w,2,y+.15,.5,new ItemStack(Items.DIAMOND,3));loot.setDeltaMovement(0,0,0);loot.setNoPickUpDelay();w.addFreshEntity(loot);
        }
        if(t==185){
            System.out.println("TSL wild diamond "+loot.position()+" visibility="+p.hasLineOfSight(loot)+" eligible="+FieldSkills.available(loot,p)+" p="+p.position());
            use(w,p,WildGear.FETCH);
            System.out.println("TSL wild gems="+p.getInventory().countItem(Items.DIAMOND));
        }
        if(t==188){
            p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
            use(w,p,WildGear.FLARE);
            System.out.println("TSL wild uncollected "+w.getEntitiesOfClass(ItemEntity.class,new AABB(at(0,0)).inflate(4)).stream().map(ItemEntity::getItem).toList());
        }
        if(t==203){
            System.out.println("TSL wild husk "+husk.position()+" grounded="+husk.onGround()+" inv="+husk.invulnerableTime+" hp="+husk.getHealth());
            use(w,p,WildGear.SLAM);
        }
        if(t==207)System.out.println("TSL wild hp="+husk.getHealth()+" y="+husk.getY()+" burning="+husk.isOnFire()+" z="+husk.getZ());
        if(t==211)use(w,p,WildGear.STEP);
        if(t==217){
            System.out.println("TSL wild leap "+p.position());
            use(w,p,WildGear.FLOAT);
            System.out.println("TSL wild effects "+p.getActiveEffects());
        }
    }
    static void client(Minecraft mc,int t,int last){
        mc.options.fov().set(43);
        PreviewBonds.cam(mc,.5,.82,t<70?-3.32:-2.19,0,t<70?6:8);
        mc.options.hideGui=mc.screen==null;
        mc.getToasts().clear();
        if(t>=171)PreviewBonds.cam(mc,-4.2,1.86,-.65,-69,9);
        if(last<193&&t>=193)Preview.save(mc,"fire");
        if(last<209&&t>=209)Preview.save(mc,"slam");
        if(last<45&&t>=45)Preview.save(mc,"lineup");
        if(last<103&&t>=103)Preview.save(mc,"mixed");
        if(last<150&&t>=150)Preview.save(mc,"chart");
        if(t>=232)mc.stop();
    }
}
