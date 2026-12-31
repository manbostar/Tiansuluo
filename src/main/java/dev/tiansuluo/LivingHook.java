package dev.tiansuluo;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import java.util.List;

/** Short grapple. Both endpoints use velocity, never teleport or teleport through obstacles. */
final class LivingHook extends Item {
    LivingHook(){super(new Properties().durability(240));}
    @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag f){
        lines.add(Component.translatable("tip.tiansuluo.hook"));
    }
    static void tug(Vec3 to,Entity who,double force){
        if(who instanceof LivingEntity living)force*=1-Math.min(1,living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if(force<=0)return;
        var impulse=to.subtract(who.position()).normalize().scale(force);
        who.push(impulse.x,Math.min(.86,impulse.y+.13),impulse.z);who.hurtMarked=true;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player p,InteractionHand hand){
        var s=p.getItemInHand(hand);
        if(p.isSpectator())return InteractionResultHolder.pass(s);
        if(!(world instanceof ServerLevel w))return InteractionResultHolder.success(s);
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(14));
        var block=w.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        end=block.getLocation();
        Entity target=null;
        double best=eye.distanceToSqr(end);
        for(var e:w.getEntities(p,new AABB(eye,end).inflate(.4))){
            if(!e.isAlive()||e.isSpectator()||e.isPassenger())continue;
            if(e instanceof ItemEntity i){
                if(!FieldSkills.available(i,p))continue;
            }else if(!(e instanceof Enemy && e instanceof LivingEntity) || e instanceof Player || p.isAlliedTo(e))continue;
            var intersection=e.getBoundingBox().inflate(.18).clip(eye,end);
            if(intersection.isEmpty()||!SpinningTop.visible(p,eye,e.getBoundingBox().getCenter()))continue;
            double d=eye.distanceToSqr(intersection.get());
            if(d<best){best=d;target=e;}
        }
        if(target!=null){
            end=target.getBoundingBox().getCenter();
            tug(p.getEyePosition(),target,target instanceof ItemEntity?Math.min(1.7,.5+Math.sqrt(best)*.10):.92);
        }else if(block.getType()==HitResult.Type.BLOCK && best>2.25
            && w.getWorldBorder().isWithinBounds(block.getBlockPos()) && !p.isPassenger()){
            tug(end.add(0,.4,0),p,1.16);
        }else return InteractionResultHolder.pass(s);
        var a=eye.add(0,-.21,0);
        var pink=new DustParticleOptions(new Vector3f(1,.22f,.36f),.83f);
        int steps=2+(int)(a.distanceTo(end)*6);
        for(int j=1;j<=steps;j++){
            var q=a.lerp(end,j/(double)steps);
            w.sendParticles(pink,q.x,q.y,q.z,1,.003,.003,.003,0);
        }
        p.playSound(SoundEvents.FISHING_BOBBER_RETRIEVE,.65f,1.28f);
        p.getCooldowns().addCooldown(this,24);
        s.hurtAndBreak(1,p,v->v.broadcastBreakEvent(hand));
        return InteractionResultHolder.consume(s);
    }
}
