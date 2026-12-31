package dev.tiansuluo;

import java.util.EnumSet;
import net.minecraft.core.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;

final class Porter extends Goal {
    final TiansuluoEntity mob;
    int pathAt,retry,attack;
    BlockPos goal;
    Porter(TiansuluoEntity m){mob=m;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    @Override public boolean canUse(){
        return mob.bond!=null && mob.bond.bound() && mob.bond.calm();
    }
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){goal=null;pathAt=0;}
    @Override public void stop(){mob.getNavigation().stop();}
    static boolean reachable(TiansuluoEntity m,BlockPos pos){
        if(pos.closerToCenterThan(m.position(),1.8))return true;
        var path=m.getNavigation().createPath(pos,1);
        return path!=null&&path.canReach();
    }
    boolean near(BlockPos pos){
        if(pos.closerToCenterThan(mob.position(),1.8)){
            mob.getNavigation().stop();mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));return true;
        }
        if(!mob.onGround()&&!mob.isInWater())return false;
        if(!pos.equals(goal)||mob.tickCount>=pathAt){
            goal=pos;pathAt=mob.tickCount+24;
            var path=mob.getNavigation().createPath(pos,1);
            if(path!=null&&path.canReach())mob.getNavigation().moveTo(path,1.08);
            else {mob.bond.status=4;pathAt+=60;}
        }
        return false;
    }
    static int slot(BarrelBlockEntity b,ItemStack cargo){
        int empty=-1;
        for(int i=0;i<b.getContainerSize();i++){
            var stack=b.getItem(i);
            if(stack.isEmpty()){if(empty<0)empty=i;}
            else if(ItemStack.isSameItemSameTags(stack,cargo)&&stack.getCount()<stack.getMaxStackSize())return i;
        }
        return empty;
    }
    private static int room(BarrelBlockEntity b,int i,ItemStack stack){
        return Math.min(stack.getMaxStackSize(),b.getMaxStackSize())-b.getItem(i).getCount();
    }
    static boolean load(Bond bond,BarrelBlockEntity a,BarrelBlockEntity b){
        if(bond.carrying()||a==b)return false;
        boolean stock=false;
        for(int i=0;i<a.getContainerSize();i++){
            var stack=a.getItem(i);
            if(stack.isEmpty())continue;
            stock=true;int dst=slot(b,stack);
            if(dst<0)continue;
            bond.overload=bond.braced()&&bond.power()==15;
            int max=(bond.braced()?(bond.overload?16:10):8)*(bond.mob.mouse()?2:1);
            // Consolidate bulk loads exclusively on the two adjacent excavation output routes.
            var box=bond.panel();
            if(box!=null&&box.site.enabled()&&box.bound.contains(bond.mob.getUUID())
                &&(a.getBlockPos().equals(box.getBlockPos().relative(Station.face(box,Station.ORE)))
                ||a.getBlockPos().equals(box.getBlockPos().relative(Station.face(box,Station.ROCK)))))
                max=stack.getMaxStackSize();
            int take=Math.min(max,room(b,dst,stack));
            if(take<=0)continue;
            var goods=a.removeItem(i,take);
            if(goods.isEmpty())continue;
            bond.mob.parcel(goods);a.setChanged();bond.returning=false;bond.status=2;
            return true;
        }
        bond.status=stock?3:1;
        return false;
    }
    static void unload(Bond bond,BarrelBlockEntity dst){
        var goods=bond.mob.parcel().copy();
        if(goods.isEmpty())return;
        int i=slot(dst,goods);
        if(i>=0){
            var existing=dst.getItem(i).copy();
            int n=Math.min(goods.getCount(),room(dst,i,goods));
            if(existing.isEmpty())existing=goods.split(n);else{existing.grow(n);goods.shrink(n);}
            dst.setItem(i,existing);dst.setChanged();
            bond.mob.parcel(goods.isEmpty()?ItemStack.EMPTY:goods);
        }
        if(goods.isEmpty()){
            if(!bond.returning)bond.completed();
            bond.returning=false;bond.status=0;
        }else {bond.returning=true;bond.status=3;}
    }
    private void work(Bond b,Player p){
        if(b.from==null||b.to==null||!b.here().equals(b.world)||p==null||(!b.carrying()&&!b.canWork())){
            mob.getNavigation().stop();b.status=5;return;
        }
        if(mob.tickCount<retry)return;
        if(!p.isAlive()||p.isSpectator()||!mob.level().hasChunkAt(b.from)||!mob.level().hasChunkAt(b.to)){
            b.status=5;mob.getNavigation().stop();return;
        }
        if(b.braced() && (b.cooling||b.wear<=0||b.resist>=100)){mob.getNavigation().stop();b.status=5;return;}
        if(!b.carrying()){
            if(!near(b.from))return;
            if(!BondTools.accessible(p,b.from)||!BondTools.accessible(p,b.to)){
                retry=mob.tickCount+80;b.status=4;return;
            }
            var a=(BarrelBlockEntity)mob.level().getBlockEntity(b.from);
            var dst=(BarrelBlockEntity)mob.level().getBlockEntity(b.to);
            if(!load(b,a,dst))retry=mob.tickCount+60;
        }else {
            var at=b.returning?b.from:b.to;
            if(!near(at))return;
            if(!BondTools.accessible(p,at)){b.returning=true;b.status=4;retry=mob.tickCount+30;return;}
            unload(b,(BarrelBlockEntity)mob.level().getBlockEntity(at));
            retry=mob.tickCount+(b.returning?80:b.resist>=70?60:12);
        }
    }
    @Override public void tick(){
        Bond b=mob.bond;Player p=b.player();
        if(b.paused()){mob.getNavigation().stop();b.status=5;b.crew.reset();return;}
        if(b.working() && b.order!=Bond.MARCH && b.order!=Bond.SENTRY && TraitEffects.dazzled(mob)
            && mob.tickCount%4==0)return;
        if(Uprising.contract(mob)){
            if(!b.canWork(p)){mob.getNavigation().stop();return;}
            if(mob.tickCount%4==0)Manor.work((net.minecraft.server.level.ServerLevel)mob.level(),mob);
            return;
        }
        if(b.special()){b.crew.tick(p);return;}
        if(b.field()){b.yard.tick(p);return;}
        if(b.order==Bond.HAUL){work(b,p);return;}
        if(b.order==Bond.WAIT||p==null||!p.isAlive()||p.isSpectator()){mob.getNavigation().stop();return;}
        if(b.order==Bond.FOLLOW&&mob.skills.fetch(p))return;
        LivingEntity target=p;
        LivingEntity attacker=p.getLastHurtByMob();
        if(b.order==Bond.GUARD&&attacker instanceof Enemy&&attacker.isAlive()&&attacker.level()==mob.level()
            && !p.isAlliedTo(attacker)&&attacker.distanceToSqr(p)<=100 && p.tickCount-p.getLastHurtByMobTimestamp()<200)
            target=attacker;
        mob.getLookControl().setLookAt(target,35,30);
        if(target!=p)mob.skills.pull(target);
        else if(mob.distanceToSqr(p)>3 && mob.skills.crawl(p.position()))return;
        if(mob.distanceToSqr(target)>(target==p?(b.carrying()?2.25:5):1.65)){
            if(mob.tickCount>=pathAt){
                mob.getNavigation().moveTo(target,1.32);pathAt=mob.tickCount+12;
            }
        }else{
            mob.getNavigation().stop();
            if(target!=p&&mob.tickCount>=attack&&mob.hasLineOfSight(target)){
                mob.doHurtTarget(target);attack=mob.tickCount+20;
            }
        }
    }
}
