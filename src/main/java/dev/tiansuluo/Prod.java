package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

final class Prod extends Item {
    Prod() { super(new Properties().durability(256)); }
    @Override public void initializeClient(java.util.function.Consumer<IClientItemExtensions> out) {
        out.accept(new dev.tiansuluo.client.ToolExtensions());
    }
    static boolean accepts(LivingEntity target) { return target instanceof PlushState.Host || target instanceof Pig; }
    @Override public InteractionResult interactLivingEntity(ItemStack s,Player p,LivingEntity target,InteractionHand hand) {
        return apply(s,p,target,hand,1);
    }
    static InteractionResult apply(ItemStack s,Player p,LivingEntity target,InteractionHand hand,int damage) {
        if (!accepts(target)) return InteractionResult.PASS;
        if (p.getCooldowns().isOnCooldown(s.getItem()) || !target.isAlive() || p.isSpectator()) return InteractionResult.FAIL;
        if (!(target.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
        if (target instanceof PlushState.Host plush) plush.plush().shock();
        target.hurt(p.damageSources().playerAttack(p),damage);
        if (target instanceof Pig pig) {
            var dest=net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(pig,10,4,p.position());
            if (dest!=null) pig.getNavigation().moveTo(dest.x,dest.y,dest.z,1.65);
        }
        target.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT,.34f,2f);
        w.sendParticles(ParticleTypes.ELECTRIC_SPARK,target.getX(),target.getY(.52),target.getZ(),27,.23,.26,.23,.28);
        p.getCooldowns().addCooldown(s.getItem(),100);
        s.hurtAndBreak(1,p,e->e.broadcastBreakEvent(hand));
        return InteractionResult.CONSUME;
    }
}
