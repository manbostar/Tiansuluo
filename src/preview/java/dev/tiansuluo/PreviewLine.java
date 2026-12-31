package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.InteractionHand.*;
import static dev.tiansuluo.PreviewKin.*;

/** Select siblings for a photographed family. Only loaded in the disposable preview world. */
final class PreviewLine {
    private static TiansuluoEntity subject;
    private static ItemStack egg;
    private static Lineage matching(Lineage l,int target){
        var random=RandomSource.create(382);
        for(int i=0;i<2000;i++){
            var child=l.child(random);
            if(child.traits()==target)return child;
        }
        throw new IllegalStateException("Use default preview inheritance settings");
    }
    private static TiansuluoEntity show(ServerLevel w,double x,Lineage l){
        var m=place(w,x,Lineage.first(l.traits()));
        m.applyLineage(l);
        m.expressions.show(m,TiansuluoEntity.Face.NORMAL,220);
        return m;
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        if(t==1){
            PreviewKin.server(w,p,1);clear(w);
            var one=Lineage.founder(2);
            var two=matching(one,6);
            var three=matching(two,7);
            show(w,1.32,one);show(w,.5,two);subject=show(w,-.32,three);
            egg=new ItemStack(Tiansuluo.EGG.get());
            matching(three,14).write(egg.getOrCreateTagElement(Lineage.KEY));
            System.out.println("TSL family "+subject.lineage+" hp="+subject.getMaxHealth()+" egg="+egg.getTag());
        }
        if(t==44){
            // Verify the saved snapshot in a separate, unspawned animal without editing a player world.
            var restored=Tiansuluo.MOB.get().create(w);
            var tag=subject.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            restored.load(tag);restored.load(tag);
            System.out.println("TSL reloaded "+restored.lineage+" hp="+restored.getMaxHealth());
            var old=new net.minecraft.nbt.CompoundTag();
            old.putString("Variant","albino");old.putInt("Tier",3);old.putInt("Generation",5);
            var legacy=Lineage.read(old);
            var migrated=new net.minecraft.nbt.CompoundTag();
            legacy.write(migrated);
            System.out.println("TSL legacy "+Lineage.read(migrated)+" yield="+Lineage.read(migrated).yieldLevel());
        }
        if(t==55){
            p.setItemInHand(MAIN_HAND,new ItemStack(Items.FEATHER));
            subject.mobInteract(p,MAIN_HAND);
        }
        if(t==91)p.closeContainer();
        if(t==99){
            p.setItemInHand(MAIN_HAND,new ItemStack(Tiansuluo.MOON.get()));
            p.setItemInHand(OFF_HAND,egg);
            p.getMainHandItem().use(w,p,MAIN_HAND);
        }
        if(t==135){
            p.closeContainer();clear(w);
            p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
            show(w,1.36,Lineage.founder(11));show(w,-.36,Lineage.founder(13));
            w.setBlockAndUpdate(at(0,0),Den.NEST.get().defaultBlockState());
            var shell=new EggBall(Tiansuluo.BALL.get(),w);
            shell.setItem(egg.copy());
            shell.moveTo(.5,y+Den.Nest.BED,.5,180,0);shell.place(w.getGameTime()+39);w.addFreshEntity(shell);
        }
        if(t==178)for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(at(0,0)).inflate(4))){
            if(m.isBaby()){
                m.setNoAi(true);look(m,180);
                System.out.println("TSL hatched "+m.lineage+" hp="+m.getMaxHealth());
            }
        }
    }
    static void client(Minecraft mc,int t,int last){
        PreviewBonds.cam(mc,.5,.66,-1.82,0,7);
        mc.options.hideGui=mc.screen==null;
        mc.getToasts().clear();
        if(last<39&&t>=39)Preview.save(mc,"family");
        if(last<78&&t>=78)Preview.save(mc,"chart");
        if(last<121&&t>=121)Preview.save(mc,"egg");
        if(last<159&&t>=159)Preview.save(mc,"nest");
        if(last<201&&t>=201)Preview.save(mc,"baby");
        if(t>=219)mc.stop();
    }
}
