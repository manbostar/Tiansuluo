package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public final class RoeProjectileEntity extends ThrowableItemProjectile {
    public RoeProjectileEntity(EntityType<? extends RoeProjectileEntity> type, Level level) {
        super(type, level);
    }

    public RoeProjectileEntity(Level level, LivingEntity owner) {
        super(Tiansuluo.PROJECTILE.get(), owner, level);
    }

    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity e){
        if(getOwner() instanceof TiansuluoEntity && e instanceof PlushState.Host)return false;
        return super.canHitEntity(e);
    }
    @Override protected Item getDefaultItem() { return Tiansuluo.AMMO.get(); }
    @Override protected float getGravity() { return .025f; }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) return;
        if (level().isClientSide && tickCount>1) {
            for (int i=0; i<3; i++) {
                double f=i/3.0;
                level().addParticle(ParticleTypes.SNOWFLAKE, xo+(getX()-xo)*f,
                    yo+(getY()-yo)*f, zo+(getZ()-zo)*f, 0, .005, 0);
            }
        } else if (!level().isClientSide && tickCount >= 100) discard();
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || hit.getType()==HitResult.Type.MISS) return;
        if(getOwner() instanceof TiansuluoEntity){
            if(hit instanceof EntityHitResult h)h.getEntity().hurt(damageSources().thrown(this,getOwner()),3f);
            server.sendParticles(ParticleTypes.SNOWFLAKE,getX(),getY(),getZ(),8,.1,.1,.1,.03);
            discard();
            return;
        }
        if (hit instanceof EntityHitResult entityHit) {
            entityHit.getEntity().hurt(damageSources().thrown(this, getOwner()), 5f);
        }
        // Only the practice doll should react. Leave target blocks and buttons unchanged.
        if (hit instanceof BlockHitResult block) {
            var state=server.getBlockState(block.getBlockPos());
            if (state.is(Tiansuluo.STATUE.get())) state.onProjectileHit(server,state,block,this);
        }
        // Keep the origin off the solid face so the impact wall does not occlude its own blast.
        var pos=hit.getLocation();
        if (hit instanceof BlockHitResult block)
            pos=pos.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(.08));
        server.explode(this, pos.x, pos.y, pos.z, 1.1f, Tiansuluo.BREAK_BLOCKS.get() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        server.sendParticles(ParticleTypes.POOF, pos.x,pos.y,pos.z, 9, .13,.12,.13,.045);
        server.playSound(null, pos.x,pos.y,pos.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS,.6f,1.4f);
        discard();
    }
}
