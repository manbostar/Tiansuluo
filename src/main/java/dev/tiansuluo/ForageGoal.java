package dev.tiansuluo;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.ForgeEventFactory;

final class ForageGoal extends Goal {
    private final TiansuluoEntity mob;
    private BlockPos crop;
    private int nextScan, nextPath, deadline, bites;
    ForageGoal(TiansuluoEntity mob) {
        this.mob=mob;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    static boolean ripe(BlockState state) {
        return (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
            || state.is(Blocks.BEETROOTS)) && ((CropBlock)state.getBlock()).isMaxAge(state);
    }
    @Override public boolean canUse() {
        if (mob.bond.bound() || mob.errand.resident() || mob.tickCount<nextScan || !mob.farm.canRaid()) return false;
        // A newly spawned mob cannot plan a ground path before landing.
        if(!mob.onGround())return false;
        nextScan=mob.tickCount+70+mob.getRandom().nextInt(50);
        if (!ForgeEventFactory.getMobGriefingEvent(mob.level(),mob)) return false;
        int radius=Tiansuluo.FORAGE_RANGE.get();
        int attempts=0;
        for (BlockPos pos:BlockPos.withinManhattan(mob.blockPosition(),radius,1,radius)) {
            if (mob.distanceToSqr(Vec3.atCenterOf(pos))>radius*radius || !mob.level().hasChunkAt(pos)
                    || !ripe(mob.level().getBlockState(pos))) continue;
            // A fenced field must not cause hundreds of path searches per animal.
            if (++attempts>3) break;
            if(mob.skills.crop(pos)){crop=pos.immutable();return true;}
            var path=mob.getNavigation().createPath(pos,0);
            if (path!=null && path.canReach()) {
                crop=pos.immutable();
                return true;
            }
        }
        return false;
    }
    @Override public boolean canContinueToUse() {
        return !mob.bond.bound() && crop!=null && mob.tickCount<deadline && mob.farm.canRaid() && mob.level().hasChunkAt(crop)
            && ripe(mob.level().getBlockState(crop));
    }
    @Override public void start() {
        nextPath=bites=0;
        deadline=mob.tickCount+140;
    }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void tick() {
        if (crop==null) return;
        Vec3 target=Vec3.atCenterOf(crop);
        mob.getLookControl().setLookAt(target.x,target.y,target.z,32,28);
        if (mob.distanceToSqr(target)>1.55 && !mob.skills.crop(crop)) {
            bites=0;
            if (mob.tickCount>=nextPath) {
                mob.getNavigation().moveTo(target.x,crop.getY(),target.z,1.08);
                nextPath=mob.tickCount+18;
            }
        } else {
            mob.getNavigation().stop();
            if(bites==0)mob.sneakMeal();
            if (bites==5 && mob.longTongue())mob.lick(target);
            if (++bites>=(mob.mouse()?7:12)) {
                harvest(mob,crop);
                crop=null;
            }
        }
    }
    static boolean harvest(TiansuluoEntity mob,BlockPos pos) {
        var food=pick(mob,pos);
        if(food==null)return false;
        mob.farm.eat((ServerLevel)mob.level(),food,true);
        return true;
    }
    static net.minecraft.world.item.Item pick(TiansuluoEntity mob,BlockPos pos) {
        if (!(mob.level() instanceof ServerLevel w) || !mob.farm.canRaid() || !w.hasChunkAt(pos)
                || (mob.distanceToSqr(Vec3.atCenterOf(pos))>1.55 && !mob.skills.crop(pos)) || !w.getWorldBorder().isWithinBounds(pos)
                || !ForgeEventFactory.getMobGriefingEvent(w,mob)) return null;
        BlockState state=w.getBlockState(pos);
        if (!ripe(state) || !mob.skills.crop(pos) && w.clip(new ClipContext(mob.getEyePosition(),Vec3.atCenterOf(pos),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob)).getType()!=HitResult.Type.MISS) return null;
        CropBlock plant=(CropBlock)state.getBlock();
        // Reset in place. A second mouth in the same tick sees a seedling, never a second serving.
        if (!w.setBlockAndUpdate(pos,plant.getStateForAge(0))) return null;
        if(!mob.mouse())w.levelEvent(2001,pos,Block.getId(state));
        if(state.is(Blocks.WHEAT))return net.minecraft.world.item.Items.WHEAT;
        if(state.is(Blocks.BEETROOTS))return net.minecraft.world.item.Items.BEETROOT;
        return plant.asItem();
    }
    @Override public void stop() { crop=null; mob.getNavigation().stop(); }
}
