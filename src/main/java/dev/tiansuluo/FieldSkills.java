package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.ForgeEventFactory;
import java.util.Comparator;

/** Short, local tasks. Never looks inside containers, loads a chunk or changes a work order. */
final class FieldSkills {
    private final TiansuluoEntity m;
    private ItemEntity mark;
    private int scan,expires,path,lash,steal,grabAt;
    private LivingEntity snag;
    private int retractAt;
    FieldSkills(TiansuluoEntity m){this.m=m;}
    double reach(){return Tiansuluo.TONGUE_REACH.get();}
    private boolean close(Vec3 point){return m.getEyePosition().distanceToSqr(point)<=reach()*reach();}
    // Food alone may pass the slats. Walls, full blocks and glass still block that ray.
    boolean touch(Vec3 point,boolean slats){
        if(!m.longTongue()||!close(point)||!m.level().hasChunkAt(BlockPos.containing(point)))return false;
        var ray=m.level().clip(new ClipContext(m.getEyePosition(),point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m){
            @Override public VoxelShape getBlockShape(BlockState state,net.minecraft.world.level.BlockGetter w,BlockPos pos){
                if(slats && (state.is(BlockTags.FENCES)||state.is(BlockTags.FENCE_GATES)))return Shapes.empty();
                return super.getBlockShape(state,w,pos);
            }
        });
        return ray.getType()==HitResult.Type.MISS;
    }
    boolean crop(BlockPos p){return touch(Vec3.atCenterOf(p),true);}
    static boolean food(ItemStack s){
        return Husbandry.produce(s)||s.is(Items.COOKED_COD)||s.is(Items.COOKED_SALMON)||s.is(Items.BAKED_POTATO)
            ||s.is(Items.COD)||s.is(Items.SALMON)||s.is(Den.MASH.get());
    }
    static boolean available(ItemEntity item,Player p){
        if(!item.isAlive()||item.hasPickUpDelay()||item.getItem().isEmpty()||item.getItem().hasCustomHoverName())return false;
        // Owner is the pickup restriction. Thrower is the person who dropped the stack.
        var t=item.saveWithoutId(new CompoundTag());
        if(t.hasUUID("Owner")&&(p==null||!p.getUUID().equals(t.getUUID("Owner"))))return false;
        return p==null||!t.hasUUID("Thrower")||p.getUUID().equals(t.getUUID("Thrower"));
    }
    static ItemStack take(ItemEntity item,int amount){
        ItemStack rest=item.getItem().copy();
        var cut=rest.split(amount);
        if(rest.isEmpty())item.discard();else item.setItem(rest);
        return cut;
    }
    private boolean allowedDrop(ItemEntity item,Player p){
        return item.level()==m.level()&&item.isAlive() && m.distanceToSqr(item)<=100 && item.distanceToSqr(p)<144
            &&(p.getOffhandItem().isEmpty()||p.getOffhandItem().is(item.getItem().getItem()))
            && available(item,p);
    }
    // Called only while following. The existing parcel slot already handles death,
    // pausing, dimension changes, saving and manual recovery by the owner.
    boolean fetch(Player p){
        if(!m.mouse()&&!m.longTongue())return false;
        if(m.bond.carrying()){
            mark=null;
            if(m.distanceToSqr(p)<4&&m.hasLineOfSight(p)){
                m.getNavigation().stop();
                if(m.tickCount>=scan){
                    var left=m.parcel().copy();
                    var inv=p.getInventory();
                    while(!left.isEmpty()){
                        int slot=inv.getSlotWithRemainingSpace(left);
                        if(slot<0)slot=inv.getFreeSlot();
                        if(slot<0)break;
                        var dest=inv.getItem(slot);
                        int n=Math.min(left.getCount(),Math.min(inv.getMaxStackSize(),left.getMaxStackSize())-dest.getCount());
                        if(n<=0)break;
                        if(dest.isEmpty())inv.setItem(slot,left.split(n));else{dest.grow(n);left.shrink(n);}
                        inv.setChanged();
                    }
                    m.parcel(left.isEmpty()?ItemStack.EMPTY:left);
                    scan=m.tickCount+24;
                    if(left.isEmpty())m.expressions.show(m,TiansuluoEntity.Face.SMUG,32);
                }
                return true;
            }
            return false;
        }
        if(m.distanceToSqr(p)>144||!ForgeEventFactory.getMobGriefingEvent(m.level(),m)){mark=null;return false;}
        if(mark==null && m.tickCount>=scan){
            scan=m.tickCount+22;
            var drops=m.level().getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(m.mouse()?10:reach(),3,m.mouse()?10:reach()),
                i->allowedDrop(i,p) && (m.mouse()||touch(i.getBoundingBox().getCenter(),food(i.getItem()))));
            mark=drops.stream().min(Comparator.comparingDouble(i->m.distanceToSqr(i)
                -(m.longTongue()&&Station.category(i.getItem())==Station.ORE?100:0))).orElse(null);
            expires=m.tickCount+100;path=grabAt=0;
        }
        if(mark==null)return false;
        if(m.tickCount>=expires||!mark.isAlive()||mark.distanceToSqr(p)>144){mark=null;return false;}
        var pos=mark.getBoundingBox().getCenter();
        m.getLookControl().setLookAt(mark,40,35);
        if(m.mouse() && m.distanceToSqr(mark)>1.08 && !touch(pos,food(mark.getItem()))){
            if(crawl(mark.position()))return true;
            if(m.tickCount>=path){
                path=m.tickCount+12;
                if(!m.getNavigation().moveTo(mark,1.20)){mark=null;return false;}
            }
            return true;
        }
        if(allowedDrop(mark,p) && (m.longTongue()?touch(pos,food(mark.getItem())):SpinningTop.visible(m,m.getEyePosition(),pos))){
            m.getNavigation().stop();
            if(m.longTongue()){
                if(grabAt==0){grabAt=m.tickCount+4;m.lick(pos);return true;}
                if(m.tickCount<grabAt)return true;
                if(m.tickCount>grabAt+1){mark=null;return false;}
            }
            m.parcel(take(mark,m.mouse()?16:8));
        }
        mark=null;scan=m.tickCount+12;
        return m.bond.carrying();
    }
    void interrupt(){mark=null;snag=null;grabAt=0;}
    void tick(ServerLevel w){
        if(snag!=null&&m.tickCount>=retractAt){
            var e=snag;snag=null;
            if(e.isAlive()&&e.level()==w&&!m.isAlliedTo(e)&&!m.isPanicking()&&!m.plush().locked()
                &&!(e instanceof Player p&&(p.isCreative()||p.isSpectator()))&&m.longTongue()
                && touch(e.getBoundingBox().getCenter(),false)) LivingHook.tug(m.position(),e,.62);
        }
        if(m.isNoAi()||m.isBaby()||!m.longTongue()&&!m.mouse()||!m.bond.calm())return;
        if(m.bond.bound()){
            if(m.longTongue()&&m.bond.order==Bond.TUNNEL&&m.tickCount>=scan&&m.bond.canWork()){
                scan=m.tickCount+26;
                gatherOre(w);
            }
            return;
        }
        if(m.tickCount<steal||m.errand.resident()||!m.farm.canRaid())return;
        steal=m.tickCount+45+m.getRandom().nextInt(40);
        if((m.mouse()&&!m.longTongue()&&m.getRandom().nextInt(3)!=0) || !ForgeEventFactory.getMobGriefingEvent(w,m))return;
        double r=m.longTongue()?reach():1.55;
        var item=w.getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(r,1.5,r),i->food(i.getItem())
            && available(i,null) && (!m.longTongue()?m.distanceToSqr(i)<r*r&&SpinningTop.visible(m,m.getEyePosition(),i.getBoundingBox().getCenter())
                :touch(i.getBoundingBox().getCenter(),true))).stream().min(Comparator.comparingDouble(i->m.distanceToSqr(i))).orElse(null);
        if(item!=null){
            if(m.longTongue())m.lick(item.getBoundingBox().getCenter());
            m.farm.eat(w,take(item,1).getItem(),true);
        }
    }
    private void gatherOre(ServerLevel w){
        var p=m.bond.player();var box=m.bond.panel();
        if(p==null||box==null||!ForgeEventFactory.getMobGriefingEvent(w,m))return;
        for(var item:w.getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(reach()),i->Station.category(i.getItem())==Station.ORE)){
            var dest=item.getBoundingBox().getCenter();
            if(!available(item,p)||!touch(dest,false))continue;
            var offer=item.getItem().copy();offer.setCount(Math.min(8,offer.getCount()));
            int sent=offer.getCount()-Station.send(p,box,offer.copy(),false).getCount();
            if(sent>0){take(item,sent);m.lick(dest);m.bond.completed(p);}
            break;
        }
    }
    void pull(LivingEntity enemy){
        if(!m.longTongue()||m.isBaby()||m.tickCount<lash||enemy==null||!enemy.isAlive()||enemy.level()!=m.level()
            ||enemy.isAlliedTo(m)||enemy instanceof PlushState.Host||enemy instanceof Player p && (p.isCreative()||p.isSpectator())
            ||m.distanceToSqr(enemy)<3.25||!touch(enemy.getBoundingBox().getCenter(),false))return;
        lash=m.tickCount+48;
        var point=enemy.getBoundingBox().getCenter();
        m.lick(point);
        snag=enemy;retractAt=m.tickCount+4;
    }
    // Vanilla navigation treats the whole upper-slab cell as obstructed. For a short
    // straight crawl, use normal collision-resolved movement and verify the floor.
    boolean crawl(Vec3 destination){
        if((!m.mouse()&&!m.has(TiansuluoEntity.Variant.DWARF))||!m.onGround()||Math.abs(m.getY()-destination.y)>.52)return false;
        double height=m.mouse()?.434*m.sizeFactor():m.getBbHeight();
        double radius=m.getBbWidth()*.5;
        if(height>.5)return false;
        Vec3 d=destination.subtract(m.position()).multiply(1,0,1);
        double length=d.length();
        if(length<.55||length>12)return false;
        Vec3 unit=d.normalize();boolean tunnel=false;
        // Open ground is the common case. Only sweep the route if a low ceiling is nearby.
        for(double t=0;t<Math.min(length,3);t+=.45){
            BlockPos q=BlockPos.containing(m.position().add(unit.scale(t)));
            if(!m.level().hasChunkAt(q))return false;
            if(!m.level().getBlockState(q).getCollisionShape(m.level(),q).isEmpty()){tunnel=true;break;}
        }
        if(!tunnel)return false;
        for(double t=.22;t<length;t+=.22){
            Vec3 at=m.position().add(unit.scale(t));
            BlockPos base=BlockPos.containing(at);
            if(!m.level().hasChunkAt(base)||!m.level().getFluidState(base).isEmpty())return false;
            var floor=m.level().getBlockState(base.below());
            if(!floor.isFaceSturdy(m.level(),base.below(),net.minecraft.core.Direction.UP)||floor.is(Blocks.MAGMA_BLOCK))return false;
            if(!m.level().noCollision(m,new AABB(at.x-radius,at.y+.01,at.z-radius,at.x+radius,at.y+height,at.z+radius)))return false;
        }
        m.getNavigation().stop();m.getMoveControl().setWantedPosition(destination.x,m.getY(),destination.z,1.15);
        return true;
    }
}
