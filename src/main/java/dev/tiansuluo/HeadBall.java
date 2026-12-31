package dev.tiansuluo;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Soft contacts for a loose toy. A player never climbs onto an invisible step or gets pushed back. */
final class HeadBall {
    private final Remains head;
    private int lastThud=-10, lastKick=-10, lastTouch=-10;
    private int sampledId=-1, sampledAt=-10;
    private Vec3 sample=Vec3.ZERO;
    boolean rolling;

    HeadBall(Remains head) { this.head=head; }

    void thud() {
        if (head.tickCount-lastThud<5) return;
        lastThud=head.tickCount;
        head.playSound(SoundEvents.WOOL_HIT,.38f,.83f+head.level().random.nextFloat()*.21f);
    }

    private void shoot(Vec3 direction,double power,double lift) {
        if (head.tickCount-lastKick<4) return;
        lastKick=head.tickCount;
        head.launch(direction.scale(power).add(0,lift,0),true);
        thud();
    }

    void kick(Player player) {
        Vec3 aim=Vec3.directionFromRotation(0,player.getYRot());
        shoot(aim,player.isSprinting()?.54:.39,player.isSprinting()?.24:.17);
    }

    void touch(Player player) {
        // Sample the approach while the player is still outside the head. On a dedicated
        // server a walking player's horizontal delta movement can be zero between packets.
        Vec3 feet=player.position();
        Vec3 step=sampledId==player.getId() && head.tickCount-sampledAt==1
            ? feet.subtract(sample) : player.getDeltaMovement();
        sampledAt=head.tickCount;
        sampledId=player.getId();
        sample=feet;
        if (feet.y-head.getY()>.12 || head.getY()-feet.y>.31*head.pieceScale()) return;
        Vec3 normal=away(player);
        double range=player.getBbWidth()*.5+(head.crawling()?.15:.19)*head.pieceScale();
        if (normal.horizontalDistanceSqr()>range*range) return;
        int gap=head.tickCount-lastTouch;
        lastTouch=head.tickCount;
        if (gap<3 || head.tickCount-lastKick<4) return;
        if (normal.lengthSqr()<1e-6) normal=Vec3.directionFromRotation(0,player.getYRot());
        else normal=normal.normalize();
        Vec3 v=head.getDeltaMovement();
        double speed=v.dot(normal);
        if (speed>.07) return; // Already travelling away from the foot.
        boolean sprint=player.isSprinting();
        if (step.dot(normal)<.025 && speed<-.045 && !sprint) {
            reflect(normal,speed);
            return;
        }
        // Walking on a wriggling head is still a squeeze. Running into it launches it.
        if (head.crawling() && !sprint) return;
        Vec3 travel=step.multiply(1,0,1);
        if (travel.dot(normal)>.025)
            normal=normal.scale(.60).add(travel.normalize().scale(.40)).normalize();
        shoot(normal,sprint?.51:.235,sprint?.215:.068);
    }

    private Vec3 away(Entity other) {
        return head.position().subtract(other.position()).multiply(1,0,1);
    }
    private void reflect(Vec3 normal,double speed) {
        Vec3 v=head.getDeltaMovement().subtract(normal.scale(1.62*speed));
        head.launch(v,false);
        if (speed<-.10) thud();
    }
    void bump(Mob mob) {
        Vec3 n=away(mob).normalize();
        double speed=head.getDeltaMovement().dot(n);
        if (speed<-.015) reflect(n,speed);
        else if (speed<=0 && mob.getDeltaMovement().dot(n)>.02)
            head.launch(n.scale(.115).add(0,.05,0),false);
    }

    // Sweep the actual block-clipped segment, so fast passes cannot skip a resting head.
    // Transfer the normal component only. Restitution .68 keeps glancing shots off-axis.
    void collide(Vec3 from) {
        Vec3 path=head.position().subtract(from);
        double length2=path.lengthSqr();
        if (length2<.0001) return;
        var box=head.getBoundingBox().expandTowards(path.reverse()).inflate(.06);
        Remains target=null;
        double first=1;
        Vec3 axis=Vec3.ZERO;
        for (var other:head.level().getEntitiesOfClass(Remains.class,box,
                r->r!=head && r.isAlive() && r.kind().head())) {
            Vec3 start=from.subtract(other.position());
            double along=start.dot(path);
            if (along>=0) continue;
            double separation=.19*(head.pieceScale()+other.pieceScale());
            double discriminant=along*along-length2*(start.lengthSqr()-separation*separation);
            if (discriminant<0) continue;
            double t=Math.max(0,(-along-Math.sqrt(discriminant))/length2);
            if (t>first) continue;
            Vec3 n=start.add(path.scale(t)).normalize();
            if (head.getDeltaMovement().subtract(other.getDeltaMovement()).dot(n)>=-.01) continue;
            target=other;
            axis=n;
            first=t;
        }
        if (target==null) return;
        Vec3 v=head.getDeltaMovement(), u=target.getDeltaMovement();
        double impulse=-.84*v.subtract(u).dot(axis);
        Vec3 transfer=axis.scale(impulse);
        head.setPos(from.add(path.scale(first)));
        head.launch(v.add(transfer),false);
        target.launch(u.subtract(transfer),false);
        if (impulse>.075) thud();
    }
}
