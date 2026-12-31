package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

final class PreviewField {
    static void tick(int t, ServerLevel world, ServerPlayer p, TiansuluoEntity... original) {
        int y=world.getMinBuildHeight()+4;
        if(t==3) {
            for(var old:original) old.discard();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Tiansuluo.SPAWN_EGG.get(),16));
        }
        if(t==20) {
            var base=new BlockPos(0,y,3);
            var target=new BlockHitResult(Vec3.atCenterOf(base).add(0,.5,0),Direction.UP,base,false);
            var item=p.getMainHandItem();
            item.useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,target));
            for(var m:world.getEntitiesOfClass(TiansuluoEntity.class,new AABB(base).inflate(2))) {
                System.out.println("TSL egg face="+m.face()+" pos="+m.position());
            }
        }
        if(t==82) {
            var chunk = new ChunkPos(1,1);
            var center=chunk.getMiddleBlockPosition(y);
            var biome=world.getBiome(center);
            var box=new AABB(center).inflate(10);
            var rng=RandomSource.create(82342L);
            // Repeat vanilla population rolls in one isolated plains chunk instead
            // of flying across hundreds of chunks. No direct entity placement.
            for(int i=1;i<=700;i++) {
                NaturalSpawner.spawnMobsForChunkGeneration(world,biome,chunk,rng);
                var group=world.getEntitiesOfClass(TiansuluoEntity.class,box);
                for(var mob:world.getEntitiesOfClass(Mob.class,box)) {
                    if(!(mob instanceof TiansuluoEntity)) mob.discard();
                }
                if(group.isEmpty()) continue;
                System.out.println("TSL worldgen "+biome.unwrapKey()+" count="+group.size()+" trial="+i);
                AABB bounds=group.get(0).getBoundingBox();
                for(var m:group) {
                    System.out.println("TSL natural "+m.position()+" face="+m.face());
                    bounds=bounds.minmax(m.getBoundingBox());
                }
                var point=bounds.getCenter();
                double d=Math.max(4.5,Math.max(bounds.getXsize()*1.1,bounds.getZsize()*1.65));
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(world,point.x,point.y+d*.55-1.62,point.z+d,180,28);
                return;
            }
            System.out.println("TSL no worldgen "+biome.unwrapKey()+" brightness="+world.getMaxLocalRawBrightness(center));
        }
    }
}
