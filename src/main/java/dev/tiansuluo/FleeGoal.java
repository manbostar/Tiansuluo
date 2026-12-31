package dev.tiansuluo;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** Keep vanilla water seeking. Flock bystanders have a threat but no last attacker. */
final class FleeGoal extends PanicGoal {
    private final TiansuluoEntity runner;

    FleeGoal(TiansuluoEntity runner) {
        super(runner, 1.65);
        this.runner = runner;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override protected boolean shouldPanic() {
        return runner.isPanicking() || runner.isOnFire() || runner.isFreezing();
    }

    @Override protected boolean findRandomPosition() {
        Vec3 danger = runner.danger();
        if (runner.isBaby() && !runner.isOnFire() && !runner.isFreezing()) {
            var guardian=Nursery.guardian(runner,danger);
            if (guardian!=null && runner.distanceToSqr(guardian)>1.44) {
                posX=guardian.getX(); posY=guardian.getY(); posZ=guardian.getZ();
                return true;
            }
        }
        if (danger == null || danger.distanceToSqr(runner.position()) < .01)
            return super.findRandomPosition();
        Vec3 target = LandRandomPos.getPosAway(runner, 8, 3, danger);
        // In a cramped space try a second path before accepting a sideways detour.
        if (target == null || target.distanceToSqr(danger) <= runner.distanceToSqr(danger))
            target = LandRandomPos.getPosAway(runner, 6, 2, danger);
        if (target == null) return super.findRandomPosition();
        posX = target.x;
        posY = target.y;
        posZ = target.z;
        return true;
    }

    @Override public boolean canContinueToUse() {
        return shouldPanic() && super.canContinueToUse();
    }

    @Override public void start() {
        super.start();
        if (runner.isOnFire()) runner.getNavigation().setSpeedModifier(1.95);
    }

    @Override public void stop() {
        super.stop();
        runner.getNavigation().stop();
    }
}
