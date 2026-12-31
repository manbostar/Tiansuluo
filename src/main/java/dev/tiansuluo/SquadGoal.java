package dev.tiansuluo;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Short-lived orders are intentionally absent from saves and network data. */
final class SquadGoal extends Goal {
    enum Phase { FREE, RALLY, FLANK, BITE }
    private final TiansuluoEntity mob;
    private BigTiansuluoEntity leader;
    private LivingEntity enemy;
    private int expires, started, nextPath, nextBite;
    static final byte SWING=120,SHOT=121;
    private int fireAt,nextCall;
    private double slot;
    private Phase phase=Phase.FREE;

    SquadGoal(TiansuluoEntity mob) {
        this.mob=mob;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    Phase phase() { return phase; }
    boolean active() { return phase!=Phase.FREE; }
    boolean accept(BigTiansuluoEntity boss,LivingEntity target,int index,int count) {
        if (leader!=null && leader!=boss && valid()) return false;
        expires=mob.tickCount+100;
        if (leader==boss && enemy==target) return false; // Renewal never restarts the rally.
        leader=boss;
        enemy=target;
        mob.setTarget(target);
        fireAt=0;
        started=mob.tickCount;
        nextPath=0;
        slot=Math.atan2(boss.getZ()-target.getZ(),boss.getX()-target.getX())
            +2*Math.PI*((index+.5)/count-.5);
        phase=Phase.RALLY;
        mob.getNavigation().stop();
        return true;
    }
    private boolean valid() {
        return !Uprising.rebel(mob)&&!mob.isBaby() && !mob.plush().locked() && leader!=null && leader.isAlive() && !leader.isRemoved() && !leader.isNoAi()
            && leader.level()==mob.level() && leader.getTarget()==enemy && mob.tickCount<expires
            && leader.validEnemy(enemy) && !mob.isAlliedTo(enemy) && mob.distanceToSqr(leader)<32*32;
    }
    void dismiss(){
        phase=Phase.FREE;leader=null;enemy=null;fireAt=0;mob.setTarget(null);mob.getNavigation().stop();
    }
    void expireIfNeeded() {
        if (active() && !valid()) {
            if (leader!=null && leader.isDeadOrDying())
                mob.lostLeaderAt=mob.level().getGameTime()+47;
            phase=Phase.FREE;
            leader=null;
            if (mob.getTarget()==enemy) mob.setTarget(null);
            enemy=null;
            mob.getNavigation().stop();
        }
    }
    @Override public boolean canUse() { return active() && !mob.isOnFire() && !mob.isFreezing(); }
    @Override public boolean canContinueToUse() { return canUse() && valid(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void stop() { fireAt=0; mob.getNavigation().stop(); }
    @Override public void tick() {
        if (!valid() || !canUse()) return;
        int now=mob.tickCount;
        int elapsed=now-started;
        mob.getLookControl().setLookAt(phase==Phase.RALLY ? leader : enemy,40,25);
        int role=mob.marine();
        double dist=mob.distanceToSqr(enemy);
        if(role==16){
            if(mob.isInWater()&&now>=nextCall){
                nextCall=now+100;Voice.say(mob,147);
                mob.playSound(net.minecraft.sounds.SoundEvents.TRIDENT_RETURN,.55f,1.4f);
                for(var diver:mob.level().getEntitiesOfClass(TiansuluoEntity.class,mob.getBoundingBox().inflate(18),
                        d->d.marine()==2&&mob.post!=null&&mob.post.equals(d.post))){
                    diver.order(leader,enemy,0,2);
                    diver.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,80,1));
                }
            }
            role=2;
        }
        if(role==15&&dist>5&&elapsed<65){
            var shot=mob.level().getEntitiesOfClass(TiansuluoEntity.class,mob.getBoundingBox().inflate(12),
                g->g.marine()==3&&mob.post!=null&&mob.post.equals(g.post)&&g.isAlive()).stream().findFirst().orElse(null);
            if(shot!=null){
                if(elapsed<8)Voice.say(mob,146);
                var screen=shot.position().add(enemy.position().subtract(shot.position()).normalize().scale(1.35));
                mob.getLookControl().setLookAt(enemy,14,25);
                if(mob.position().distanceToSqr(screen)>.55)mob.getNavigation().moveTo(screen.x,screen.y,screen.z,1.3);
                else mob.getNavigation().stop();
                return;
            }
        }
        if(role==3 && (dist>6 || mob.isPassenger() || fireAt!=0)){
            boolean clear=dist<324 && mob.hasLineOfSight(enemy);
            if(!clear)fireAt=0;
            mob.getLookControl().setLookAt(enemy,60,60);
            if(!mob.isPassenger()){
                if(clear && dist<180)mob.getNavigation().stop();
                else if(now>=nextPath){mob.getNavigation().moveTo(enemy,1.15);nextPath=now+14;}
            }
            if(now>=nextBite && clear){
                if(fireAt==0){
                    fireAt=now+14;
                    Voice.say(mob,166);mob.level().broadcastEntityEvent(mob,SWING);
                    return;
                }
                if(now<fireAt)return;
                fireAt=0;
                mob.level().broadcastEntityEvent(mob,SHOT);
                if(mob.level() instanceof net.minecraft.server.level.ServerLevel w){
                    Vec3 muzzle=mob.getEyePosition().add(mob.getLookAngle().scale(.86));
                    w.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,muzzle.x,muzzle.y,muzzle.z,7,.07,.06,.07,.025);
                }
                var shot=new RoeProjectileEntity(mob.level(),mob);
                var v=enemy.getEyePosition().subtract(shot.position());
                shot.shoot(v.x,v.y+v.horizontalDistance()*.11,v.z,1.35f,4f);
                mob.level().addFreshEntity(shot);
                mob.playSound(net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST,.6f,.75f);
                nextBite=now+62+mob.getRandom().nextInt(20);
            }
            return;
        }
        // The diver draws a target into the line. The spearman holds it for the sword.
        if(role==2 && now>=nextBite && dist>5 && dist<30 && mob.hasLineOfSight(enemy)){
            var path=enemy.getEyePosition().subtract(mob.getEyePosition());
            mob.level().broadcastEntityEvent(mob,SWING);
            if(mob.level() instanceof net.minecraft.server.level.ServerLevel w)
                for(int i=1;i<14;i++){
                    var at=mob.getEyePosition().add(path.scale(i/14.0));
                    w.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,at.x,at.y,at.z,1,0,0,0,0);
                }
            if(mob.doHurtTarget(enemy)){
                var pull=path.normalize().scale(-.62);
                enemy.push(pull.x,.14,pull.z);
                enemy.hurtMarked=true;
            }
            nextBite=now+55;
        }
        if(role==2 && mob.isInWater() && dist>3){
            mob.getNavigation().stop();
            var v=enemy.position().subtract(mob.position());
            double depth=dist>12?-.95:.45;
            mob.setDeltaMovement(v.add(0,depth,0).normalize().scale(.28));
            if(now%5==0 && mob.level() instanceof net.minecraft.server.level.ServerLevel w)
                w.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE,mob.getX(),mob.getY(.65),mob.getZ(),4,.12,.1,.12,0);
            return;
        }
        if(role==4 && mob.isInWater() && dist>3){
            mob.getNavigation().stop();
            var v=enemy.position().subtract(mob.position()).multiply(1,0,1).normalize().scale(dist>42?.17:0);
            mob.setDeltaMovement(v.x,mob.getDeltaMovement().y,v.z);
            return;
        }
        if(role==6 && phase==Phase.RALLY && elapsed<26){
            var screen=leader.position().add(enemy.position().subtract(leader.position()).normalize().scale(1.7));
            if(now>=nextPath){mob.getNavigation().moveTo(screen.x,screen.y,screen.z,1.35);nextPath=now+6;}
            if(dist>6)return;
            phase=Phase.BITE;
        }
        if(role==5 && elapsed>=26 && dist<16)phase=Phase.BITE;
        if (phase==Phase.RALLY && elapsed>=26) {
            phase=Phase.FLANK;
            nextPath=0;
        }
        if (phase==Phase.RALLY) {
            if (mob.distanceToSqr(leader)<2.2*2.2) mob.getNavigation().stop();
            else if (now>=nextPath) {
                mob.getNavigation().moveTo(leader,1.55);
                nextPath=now+8;
            }
            return;
        }
        if (phase==Phase.FLANK) {
            double angle=Math.atan2(mob.getZ()-enemy.getZ(),mob.getX()-enemy.getX());
            double turn=Math.IEEEremainder(slot-angle,2*Math.PI);
            if (elapsed>=88 || (Math.abs(turn)<.48 && mob.distanceToSqr(enemy)<4.2*4.2)) {
                phase=Phase.BITE;
                nextPath=0;
            } else {
                // Limit each chord so distant slots go around the player, not through them.
                if (now>=nextPath) {
                    double step=angle+Math.max(-1.15,Math.min(1.15,turn));
                    mob.getNavigation().moveTo(enemy.getX()+3*Math.cos(step),enemy.getY(),
                        enemy.getZ()+3*Math.sin(step),1.55);
                    nextPath=now+7+Math.floorMod(mob.getId(),3);
                }
                return;
            }
        }
        mob.skills.pull(enemy);
        double reach=(role==6?2.15:role==2||role==7?1.55:1.07)+enemy.getBbWidth()*.5;
        if (mob.distanceToSqr(enemy)<=reach*reach && mob.getSensing().hasLineOfSight(enemy)) {
            mob.getNavigation().stop();
            if (now>=nextBite) {
                nextBite=now+(role==5?13:role==7?32:23);
                Voice.say(mob,switch(role){case 1->164;case 2->165;case 5->168;case 6->169;case 7->170;default->0;});
                if(role>0)mob.level().broadcastEntityEvent(mob,SWING);
                Vec3 dir=enemy.position().subtract(mob.position()).multiply(1,0,1).normalize();
                mob.push(dir.x*.18,.11,dir.z*.18);
                if(mob.doHurtTarget(enemy)){
                    if(role==1||role==7||role==15)enemy.knockback(role==7?1.25:.85,mob.getX()-enemy.getX(),mob.getZ()-enemy.getZ());
                    if(role==6)enemy.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,22,1));
                }
            }
        } else if (now>=nextPath) {
            mob.getNavigation().moveTo(enemy,1.45);
            nextPath=now+8;
        }
    }
}
