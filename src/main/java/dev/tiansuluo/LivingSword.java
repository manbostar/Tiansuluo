package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class LivingSword extends SwordItem {
    LivingSword() { super(Tiers.DIAMOND,14,-2.8f,new Properties()); }
    @Override public void initializeClient(java.util.function.Consumer<IClientItemExtensions> out) {
        out.accept(new dev.tiansuluo.client.ToolExtensions());
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack a,ItemStack b,boolean changed) {
        return changed || !a.is(b.getItem());
    }
    public static int grief(ItemStack stack,long now) {
        var t=stack.getTag();
        if (t==null || !t.contains("KinAt")) return 0;
        long elapsed=now-t.getLong("KinAt");
        if (elapsed<0 || elapsed>=400) return 0;
        return Math.max(0,t.getInt("Kin")-(int)Math.max(0,elapsed-280)/20);
    }
    @Override public boolean hurtEnemy(ItemStack stack,LivingEntity victim,LivingEntity owner) {
        if (victim.level() instanceof ServerLevel w) {
            long now=w.getGameTime();
            if (victim instanceof PlushState.Host) {
                int count=Math.min(5,grief(stack,now)+1);
                var tag=stack.getOrCreateTag();
                tag.putLong("KinAt",now); tag.putInt("Kin",count);
                if (count==5) {
                    Voice.CRY.react(w,owner.position(),1.26f);
                    w.sendParticles(ParticleTypes.SPLASH,owner.getX(),owner.getEyeY(),owner.getZ(),12,.52,.28,.52,.12);
                }
            }
            var dir=victim.position().subtract(owner.position()).multiply(1,0,1).normalize();
            victim.knockback(2.15,-dir.x,-dir.z);
            victim.hurtMarked=true;
            if(victim instanceof PlushState.Host)w.broadcastEntityEvent(victim,(byte)119);
            w.sendParticles(ParticleTypes.POOF,victim.getX(),victim.getY(.52),victim.getZ(),9,.27,.23,.27,.07);
            victim.playSound(Voice.SQUEEZE.get(),.85f,1.5f);
            victim.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK,.75f,.82f);
        }
        return super.hurtEnemy(stack,victim,owner);
    }
}
