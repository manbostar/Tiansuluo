package dev.tiansuluo;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class EggBall extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Float> FACING=SynchedEntityData.defineId(EggBall.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DUE=SynchedEntityData.defineId(EggBall.class,EntityDataSerializers.LONG);
    public EggBall(EntityType<? extends EggBall> type,Level level) { super(type,level); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DUE,0L);
        entityData.define(FACING,0f);
    }
    @Override protected Item getDefaultItem() { return Tiansuluo.EGG.get(); }
    void place(long deadline) {
        entityData.set(DUE,deadline);
        entityData.set(FACING,getYRot());
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
    }
    public float facing() { return entityData.get(FACING); }
    public boolean resting() { return entityData.get(DUE)!=0; }
    public long remaining() { return entityData.get(DUE)-level().getGameTime(); }
    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putLong("HatchAt",entityData.get(DUE));
        t.putFloat("NestYaw",facing());
    }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.getLong("HatchAt")!=0) {
            place(t.getLong("HatchAt"));
            entityData.set(FACING,t.getFloat("NestYaw"));
        }
    }
    @Override public void tick() {
        super.tick();
        if (isRemoved() || !(level() instanceof ServerLevel world)) return;
        if (!resting()) { if (tickCount>200) discard(); return; }
        if (world.noCollision(this,getBoundingBox().move(0,-.04,0))) {
            spawnAtLocation(getItem().copyWithCount(1)); discard(); return;
        }
        if (remaining()==50 || remaining()==16) playSound(SoundEvents.TURTLE_EGG_CRACK,.7f,1.4f);
        if (remaining()<=0) open(world,true,position());
    }
    @Override protected void onHit(HitResult hit) {
        if (resting() || isRemoved() || !(level() instanceof ServerLevel world)) return;
        Vec3 pos=hit.getLocation();
        if (hit instanceof BlockHitResult b) pos=pos.add(Vec3.atLowerCornerOf(b.getDirection().getNormal()).scale(.22));
        open(world,random.nextInt(4)==0,pos);
    }
    private void open(ServerLevel w,boolean hatch,Vec3 pos) {
        if (hatch) {
            var m=Tiansuluo.MOB.get().create(w);
            if (m!=null) {
                m.hatch(getItem());
                float yaw=resting()?facing():random.nextFloat()*360;
                m.moveTo(pos.x,pos.y,pos.z,yaw,0);
                m.setYBodyRot(yaw); m.setYHeadRot(yaw);
                if (w.noCollision(m) && w.addFreshEntity(m)) m.setDeltaMovement(0,.21,0);
                else if (resting()) spawnAtLocation(getItem().copyWithCount(1));
            }
        }
        w.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Tiansuluo.EGG.get())),
            pos.x,pos.y+.14,pos.z,15,.11,.07,.11,.08);
        playSound(hatch?SoundEvents.TURTLE_EGG_HATCH:SoundEvents.TURTLE_EGG_BREAK,.8f,1.35f);
        discard();
    }
    static final class Roe extends Item {
        Roe() { super(new Properties()); }
        @Override public void appendHoverText(ItemStack s,Level level,java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag f){
            var t=s.getTagElement(Lineage.KEY);
            if(t!=null && Lineage.parentOf(t)>=0)lines.add(net.minecraft.network.chat.Component.translatable("tip.tiansuluo.parent",
                Lineage.summary(Lineage.parentOf(t)),t.getInt("Generation")));
        }
        @Override public InteractionResult useOn(UseOnContext ctx) {
            Player p=ctx.getPlayer();
            if (p==null || ctx.getClickedFace()!=Direction.UP || p.isShiftKeyDown()) return InteractionResult.PASS;
            Level w=ctx.getLevel();
            var pos=ctx.getClickedPos().above();
            boolean nest=w.getBlockState(pos.below()).is(Den.NEST.get());
            if (!p.mayUseItemAt(nest?pos.below():pos,Direction.UP,ctx.getItemInHand())
                || (!nest && !w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),Direction.UP)))
                return InteractionResult.FAIL;
            var egg=new EggBall(Tiansuluo.BALL.get(),w);
            egg.moveTo(pos.getX()+.5,nest?pos.getY()-1+Den.Nest.BED:pos.getY(),pos.getZ()+.5,p.getYRot()+180,0);
            if (!w.noCollision(egg) || !w.getEntitiesOfClass(EggBall.class,egg.getBoundingBox()).isEmpty())
                return InteractionResult.FAIL;
            if (!w.isClientSide) {
                egg.setItem(ctx.getItemInHand().copyWithCount(1));
                egg.place(w.getGameTime()+1200);
                if (!w.addFreshEntity(egg)) return InteractionResult.FAIL;
                if (!p.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
                egg.playSound(SoundEvents.CHICKEN_EGG,.75f,1.2f);
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand) {
            var stack=p.getItemInHand(hand);
            if (!w.isClientSide) {
                var egg=new EggBall(Tiansuluo.BALL.get(),w);
                egg.setItem(stack.copyWithCount(1));
                egg.setOwner(p);
                egg.setPos(p.getX(),p.getEyeY()-.1,p.getZ());
                egg.shootFromRotation(p,p.getXRot(),p.getYRot(),0,1.4f,1);
                if (!w.addFreshEntity(egg)) return InteractionResultHolder.fail(stack);
                if (!p.getAbilities().instabuild) stack.shrink(1);
                w.playSound(null,p.blockPosition(),SoundEvents.EGG_THROW,SoundSource.PLAYERS,.6f,1);
            }
            return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
        }
    }
}
