package dev.tiansuluo;

import java.util.UUID;
import static dev.tiansuluo.TiansuluoEntity.Variant.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

/** Rebuild transient modifiers on load. Never change the animal's stored base attributes. */
final class TraitEffects {
    private static final AttributeModifier FRAGILE=effect("101","Mouse constitution",-.20);
    private static final AttributeModifier LIGHT=effect("102","Albino glare",-.25);
    private static final AttributeModifier CLIMB=effect("103","Uphill roll",-.30);
    private static final AttributeModifier WEIGHT=new AttributeModifier(
        id("104"),"Ball inertia",.40,ADDITION);
    private static final AttributeModifier SMALL=effect("105","Dwarf constitution",-.25);
    private static final AttributeModifier BULK=effect("106","Giant stride",-.18);
    private static final AttributeModifier SOAKED=effect("107","Soaked coat",-.35);
    private static final AttributeModifier PADDLE=effect("108","Wet feet",-.25);
    private static UUID id(String code){return UUID.fromString("f2b706a2-7071-4e03-8d8a-815e1490b"+code);}
    private static AttributeModifier effect(String code,String name,double n){
        return new AttributeModifier(id(code),name,n,MULTIPLY_TOTAL);
    }
    private static void toggle(AttributeInstance stat,AttributeModifier effect,boolean on){
        if(stat==null || stat.hasModifier(effect)==on)return;
        if(on)stat.addTransientModifier(effect);
        else stat.removeModifier(effect.getId());
    }
    static void apply(TiansuluoEntity m){
        toggle(m.getAttribute(Attributes.MAX_HEALTH),FRAGILE,m.mouse());
        toggle(m.getAttribute(Attributes.MAX_HEALTH),SMALL,m.has(DWARF));
        toggle(m.getAttribute(Attributes.MOVEMENT_SPEED),BULK,m.has(GIANT));
        if(m.getHealth()>m.getMaxHealth())m.setHealth(m.getMaxHealth());
        toggle(m.getAttribute(Attributes.KNOCKBACK_RESISTANCE),WEIGHT,m.round());
        // Only sample light and rain on the first server tick, after chunk generation.
    }
    static void motion(TiansuluoEntity m){
        if(m.isPassenger() || m.isNoGravity())return;
        var velocity=m.getDeltaMovement();
        if(m.has(OILY) && m.isInWater() && !m.level().getBlockState(m.blockPosition()).is(net.minecraft.world.level.block.Blocks.BUBBLE_COLUMN) && velocity.y<.09){
            m.setDeltaMovement(velocity.x,Math.min(.09,velocity.y+.055),velocity.z);
        }else if(m.has(FLEECE) && !m.shorn() && !m.isInWaterRainOrBubble() && !m.isInLava() && velocity.y<0){
            m.fallDistance=0;
            if(velocity.y<-.12)m.setDeltaMovement(velocity.x,-.12,velocity.z);
        }
    }
    static boolean dazzled(TiansuluoEntity m){
        return m.albino() && m.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(LIGHT);
    }
    static void tick(TiansuluoEntity m,ServerLevel w){
        var speed=m.getAttribute(Attributes.MOVEMENT_SPEED);
        m.setMaxUpStep(m.has(MANYFOOT) && m.plush().lost()==0 && !m.plush().locked() && !m.stuffed()?1.0625f:.6f);
        toggle(speed,PADDLE,m.has(MANYFOOT) && m.isInWater());
        toggle(speed,SOAKED,m.has(FLEECE) && !m.shorn() && m.isInWaterRainOrBubble());
        toggle(speed,LIGHT,m.albino() && w.getMaxLocalRawBrightness(m.blockPosition())>=13);
        var path=m.getNavigation().getPath();
        toggle(speed,CLIMB,m.round() && !m.isInWater() &&
            ((path!=null && !path.isDone() && path.getNextNodePos().getY()>m.getBlockY()) ||
            m.getDeltaMovement().y>.04));
    }
}
