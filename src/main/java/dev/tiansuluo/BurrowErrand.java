package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;

/** A single lease in the store coordinates residents without a global entity search or chunk tickets. */
final class BurrowErrand extends Goal {
    private enum Phase { HOME, FOOT, UP, PICK, BACK, DOWN, STORE }
    private final TiansuluoEntity mob;
    private BlockPos depot,field;
    private Rotation orientation;
    private String dimension;
    private int check,pathAt,deadline,pause;
    private long rest;
    private Phase phase=Phase.HOME;
    private static final String WORKER="TslForager", UNTIL="TslLease", READY="TslNextTrip";

    BurrowErrand(TiansuluoEntity t) {mob=t;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    boolean resident(){return depot!=null;}
    boolean inside(Vec3 p){
        return !resident() || p==null || (p.y<depot.getY()+1.5 && depot.closerToCenterThan(p,10));
    }
    void bind(BlockPos store,Rotation r){
        dimension=mob.level().dimension().location().toString();
        depot=store.immutable();orientation=r;
        mob.setPersistenceRequired();
    }
    private BlockPos at(int x,int y,int z){
        return depot.offset(new BlockPos(x-12,y-1,z-15).rotate(orientation));
    }
    private boolean eligible(){
        return resident() && mob.isAlive() && !mob.isBaby() && !mob.isPanicking() && !mob.isBegging()
            && mob.getTarget()==null && !mob.isOnFire() && !mob.plush().locked() && !mob.stuffed()
            && mob.plush().lost()<2 && !mob.isPassenger() && !mob.isLeashed();
    }
    private boolean cargo(){return Husbandry.produce(mob.getMainHandItem());}
    private BarrelBlockEntity barrel(){
        if(depot==null||!mob.level().hasChunkAt(depot))return null;
        return mob.level().getBlockEntity(depot) instanceof BarrelBlockEntity b?b:null;
    }
    private boolean owns(CompoundTag t){
        return t.hasUUID(WORKER) && t.getUUID(WORKER).equals(mob.getUUID());
    }
    private void leave(){
        if(cargo()) {
            mob.spawnAtLocation(mob.getMainHandItem().copy());
            mob.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
        depot=null;
    }
    @Override public boolean canUse(){
        if(!resident()||mob.tickCount<check||!eligible())return false;
        check=mob.tickCount+26+mob.getRandom().nextInt(20);
        if(!dimension.equals(mob.level().dimension().location().toString())||!depot.closerToCenterThan(mob.position(),48)){
            leave();return false;
        }
        if(!mob.level().hasChunkAt(depot))return false;
        BarrelBlockEntity b=barrel();
        if(b==null){leave();return false;}
        long time=mob.level().getGameTime();
        // Carrying residents and stragglers can go home even at night or with crop damage disabled.
        if(cargo() || mob.getY()>depot.getY()+1.45 || !depot.closerToCenterThan(mob.position(),10)){
            if(mob.getY()>depot.getY()+6.5)phase=Phase.BACK;
            else if(mob.getY()>depot.getY()+1.45 || !depot.closerToCenterThan(mob.position(),10))phase=Phase.DOWN;
            else phase=Phase.STORE;
            return true;
        }
        if(time<rest || !mob.level().isDay() || !mob.farm.canRaid() || !mob.getMainHandItem().isEmpty())return false;
        CompoundTag t=b.getPersistentData();
        if(time<t.getLong(READY)||(!owns(t)&&time<t.getLong(UNTIL)))return false;
        // Do not schedule a trip if the stock barrel has no room.
        boolean space=false;
        for(int i=0;i<b.getContainerSize();i++)if(b.getItem(i).isEmpty()){space=true;break;}
        if(!space || !mob.level().hasChunkAt(at(9,10,3)))return false;
        t.putUUID(WORKER,mob.getUUID());t.putLong(UNTIL,time+1000);b.setChanged();
        phase=Phase.FOOT;return true;
    }
    @Override public boolean canContinueToUse(){
        return phase!=Phase.HOME && eligible() && mob.tickCount<deadline && barrel()!=null;
    }
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){deadline=mob.tickCount+900;pathAt=0;pause=0;field=null;}
    private void go(Phase next){phase=next;pathAt=0;pause=0;mob.getNavigation().stop();}
    private boolean walk(BlockPos p,double radius){
        if(!mob.level().hasChunkAt(p))return false;
        Vec3 v=Vec3.atBottomCenterOf(p);
        mob.getLookControl().setLookAt(v.x,v.y+.4,v.z,32,28);
        if(mob.position().distanceToSqr(v)<radius*radius){
            mob.getNavigation().stop();return true;
        }
        if(mob.tickCount>=pathAt){
            var path=mob.getNavigation().createPath(p,0);
            if(path!=null)mob.getNavigation().moveTo(path,1.12);
            pathAt=mob.tickCount+22;
        }
        return false;
    }
    private BlockPos search(){
        // Inspect a small bank first. If it is bare, forage close to the entrance.
        int radius=Tiansuluo.FORAGE_RANGE.get(),attempts=0;
        for(int pass=0;pass<2;pass++){
            var center=pass==0?at(15,10,5):at(9,10,3);
            int range=pass==0?5:radius;
            for(BlockPos p:BlockPos.withinManhattan(center,range,pass,range)){
                if(!mob.level().hasChunkAt(p)||!ForageGoal.ripe(mob.level().getBlockState(p)))continue;
                if(++attempts>5)return null;
                var path=mob.getNavigation().createPath(p,0);
                if(path!=null&&path.canReach())return p.immutable();
            }
        }
        return null;
    }
    @Override public void tick(){
        switch(phase){
            case FOOT->{if(walk(at(9,1,13),.85))go(Phase.UP);}
            case UP->{if(walk(at(9,10,3),.85)){
                field=mob.farm.canRaid()?search():null;
                go(field==null?Phase.BACK:Phase.PICK);
            }}
            case PICK->{
                if(!mob.farm.canRaid() || !mob.level().isDay() || !mob.level().hasChunkAt(field)
                    || !ForageGoal.ripe(mob.level().getBlockState(field))) {go(Phase.BACK);break;}
                if(walk(field,.97) && ++pause>=14){
                    Item crop=ForageGoal.pick(mob,field);
                    if(crop!=null){
                        mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(crop));
                        mob.setDropChance(EquipmentSlot.MAINHAND,2f);
                        mob.playSound(SoundEvents.CROP_BREAK,.45f,1.2f);
                    }
                    go(Phase.BACK);
                }
            }
            case BACK->{if(walk(at(9,10,3),.9))go(Phase.DOWN);}
            case DOWN->{if(walk(at(9,1,13),1.05))go(Phase.STORE);}
            case STORE->{if(!cargo() || walk(at(11,1,15),.85)){
                if(cargo())deposit();
                go(Phase.HOME);
            }}
            default->{}
        }
    }
    private void deposit(){
        var b=barrel();
        if(b==null)return;
        var carried=mob.getMainHandItem();
        int slot=-1;
        for(int i=0;i<b.getContainerSize();i++){
            var stack=b.getItem(i);
            if(stack.isEmpty()){if(slot<0)slot=i;}
            else if(ItemStack.isSameItemSameTags(stack,carried) && stack.getCount()<stack.getMaxStackSize()){slot=i;break;}
        }
        if(slot<0)mob.spawnAtLocation(carried.copy());
        else {
            var stack=b.getItem(slot).copy();
            if(stack.isEmpty())stack=carried.copy();else stack.grow(1);
            b.setItem(slot,stack);
        }
        mob.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        mob.playSound(SoundEvents.BARREL_CLOSE,.44f,1.22f);
        ((ServerLevel)mob.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER,depot.getX()+.5,
            depot.getY()+.9,depot.getZ()+.5,6,.25,.15,.25,0);
    }
    @Override public void stop(){
        mob.getNavigation().stop();
        var b=barrel();
        int cooldown=Math.max(Tiansuluo.DISPATCH_DELAY.get(),Tiansuluo.RAID_DELAY.get());
        if(b!=null && owns(b.getPersistentData())){
            var t=b.getPersistentData();
            t.remove(WORKER);t.remove(UNTIL);
            t.putLong(READY,mob.level().getGameTime()+cooldown);
            b.setChanged();
        }
        rest=mob.level().getGameTime()+cooldown*2L;
        check=mob.tickCount+50;phase=Phase.HOME;
    }
    void write(CompoundTag t){
        if(!resident())return;
        t.putLong("BurrowDepot",depot.asLong());t.putString("BurrowWorld",dimension);
        t.putByte("BurrowTurn",(byte)orientation.ordinal());t.putLong("BurrowRest",rest);
    }
    void read(CompoundTag t){
        depot=null;
        if(!t.contains("BurrowDepot"))return;
        depot=BlockPos.of(t.getLong("BurrowDepot"));dimension=t.getString("BurrowWorld");
        orientation=Rotation.values()[t.getByte("BurrowTurn")&3];rest=t.getLong("BurrowRest");
    }
}
