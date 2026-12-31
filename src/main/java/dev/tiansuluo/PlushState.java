package dev.tiansuluo;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Low two bits are permanent limb loss. The remaining flags describe temporary poses. */
public final class PlushState {
    interface Host { PlushState plush(); }
    private final Mob mob;
    private final EntityDataAccessor<Byte> key;
    private static final UUID LIMP=UUID.fromString("febc214b-6da3-45c5-a420-457c89e1d87b");
    private long shockEnd, foldEnd, nextFeed, layAt, nextSpray, nextPat;
    PlushState(Mob mob,EntityDataAccessor<Byte> key) { this.mob=mob; this.key=key; }
    private long now() { return mob.level().getGameTime(); }
    public int lost() { return mob.getEntityData().get(key)&3; }
    public boolean shocked() { return (mob.getEntityData().get(key)&4)!=0; }
    public boolean folded() { return (mob.getEntityData().get(key)&8)!=0; }
    public boolean locked() { return shocked() || folded() || lost()==2 && mob instanceof TiansuluoEntity; }
    private void sync(int lost) {
        byte bits=(byte)(lost | (now()<shockEnd?4:now()<foldEnd?8:0));
        mob.getEntityData().set(key,bits);
        if (locked()) {
            mob.getNavigation().stop();
            mob.setJumping(false);
            mob.setXxa(0); mob.setYya(0); mob.setZza(0);
            mob.setSpeed(0);
        }
        if ((locked() || lost==2 && !(mob instanceof BigTiansuluoEntity b&&b.blade())) && mob instanceof BigTiansuluoEntity boss) boss.cancelHammer();
    }
    void checkBoss() {
        float ratio=mob.getHealth()/mob.getMaxHealth();
        if (mob.isAlive()) lose(ratio<.15f ? 2 : ratio<.5f ? 1 : 0);
    }
    private void pace() {
        var speed=mob.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(LIMP);
        if (lost()>0) speed.addTransientModifier(new AttributeModifier(LIMP,"Lost feet",
            lost()==1 ? -.39 : mob instanceof BigTiansuluoEntity ? -.80 : -1,AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    void lose(int count) {
        if (count<=lost() || !mob.isAlive() || !(mob.level() instanceof ServerLevel w)) return;
        int before=lost();
        sync(count);
        pace();
        mob.playSound(SoundEvents.WOOL_BREAK,.8f,.72f);
        if (!mob.isSilent()) Voice.CRY.reaction(mob);
        for (int i=before;i<count;i++) {
            var side=Vec3.directionFromRotation(0,mob.yBodyRot+90).scale((i==0?1:-1)*mob.getBbWidth()*.28);
            w.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.ORANGE_WOOL.defaultBlockState()),
                mob.getX()+side.x,mob.getY(.09),mob.getZ()+side.z,14,.09,.06,.09,.14);
        }
    }
    void shock() {
        shockEnd=now()+70;
        foldEnd=0;
        sync(lost());
    }
    void pat(Player player) {
        if (!mob.isAlive() || now()<nextPat || shocked()) return;
        nextPat=now()+10;
        if(mob instanceof BigTiansuluoEntity boss){
            boss.patted(player);
            return;
        }
        if (mob.getHealth()>1) {
            mob.setHealth(Math.max(1,mob.getHealth()-.5f));
            if (mob instanceof TiansuluoEntity small) small.reportAttack((ServerLevel)mob.level(),player);
        }

        mob.playSound(Voice.TAP.get(),.7f,1.25f);
        int roll=mob.getRandom().nextInt(100);
        if (roll<55 || mob.isBaby() || roll<80 && (now()<nextSpray || layAt!=0)) {
            foldEnd=now()+24;
            sync(lost());
            if (!mob.isSilent()) Voice.CRY.reaction(mob);
        } else if (roll<80) {
            nextSpray=now()+1200;
            lay(true);
        } else if (mob instanceof TiansuluoEntity m) m.startle(player);

    }
    InteractionResult interact(Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (stack.is(Tiansuluo.PROD.get())) return Prod.apply(stack,player,mob,hand,1);
        if (!stack.is(Items.BAKED_POTATO) && !stack.is(Items.COD) && !stack.is(Items.COOKED_COD)
            && !stack.is(Items.SALMON) && !stack.is(Items.COOKED_SALMON)) return InteractionResult.PASS;
        if (!mob.isAlive() || shocked()) return InteractionResult.FAIL;
        if (!(mob.level() instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        boolean showHearts=true;
        if (mob instanceof TiansuluoEntity m && m.isBaby()) {
            m.farm.babyMeal(world);
            m.expressions.meal(m,false);
            m.setAge(Math.min(0,m.getAge()+Math.max(20,-m.getAge()/10)));
        } else {
            boolean canLay=now()>=nextFeed && layAt==0;
            boolean cooked=stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON) || stack.is(Items.BAKED_POTATO);
            if (mob instanceof TiansuluoEntity adult) {
                if ((!canLay && !cooked) || !adult.farm.hungry()) return InteractionResult.FAIL;
                adult.farm.eat(world,stack.getItem(),false);
                adult.bond.fed(player);
            } else if (!canLay) return InteractionResult.FAIL;
            showHearts=canLay;
            if (canLay) {
                layAt=now()+60;
                nextFeed=layAt+4800;
            }
        }
        if (!player.getAbilities().instabuild) stack.shrink(1);
        if (showHearts) world.sendParticles(ParticleTypes.HEART,mob.getX(),mob.getY(1.1),mob.getZ(),6,.25,.12,.25,.03);
        if (mob.isBaby() || mob instanceof BigTiansuluoEntity) mob.playSound(SoundEvents.GENERIC_EAT,.6f,1.25f);
        return InteractionResult.CONSUME;
    }
    void fedCrop(){
        if(layAt==0 && now()>=nextFeed){layAt=now()+60;nextFeed=layAt+4800;}
    }
    private void lay(boolean spray) {
        int count=1+mob.getRandom().nextInt(2);
        for (int i=0;i<count;i++) {
            Vec3 back=Vec3.directionFromRotation(0,mob.yBodyRot+180+(i==0?-1:1)*(spray?65:20));
            var egg=new ItemEntity(mob.level(),mob.getX(),mob.getY(.35),mob.getZ(),
                !spray&&mob instanceof TiansuluoEntity m?m.lineage.lay(m):new ItemStack(Tiansuluo.EGG.get()));
            egg.setDeltaMovement(back.scale(spray?.38:.15).add(0,.2,0));
            egg.setDefaultPickUpDelay();
            mob.level().addFreshEntity(egg);
        }
        mob.playSound(SoundEvents.CHICKEN_EGG,.8f,spray?1.5f:1f);
    }
    void tick() {
        if (mob.level().isClientSide) {
            if (shocked() && mob.tickCount%2==0)
                mob.level().addParticle(ParticleTypes.ELECTRIC_SPARK,mob.getRandomX(1),mob.getRandomY(),mob.getRandomZ(1),0,.12,0);
            return;
        }
        if (shocked() || folded()) sync(lost());
        if (shocked() || lost()==2 && mob instanceof TiansuluoEntity) {
            Vec3 v=mob.getDeltaMovement();
            if (v.horizontalDistanceSqr()>0) mob.setDeltaMovement(0,v.y,0);
        }
        if (layAt!=0 && now()>=layAt) { layAt=0; lay(false); }
    }
    void write(CompoundTag t) {
        t.putByte("LostFeet",(byte)lost());
        t.putLong("StunnedUntil",shockEnd); t.putLong("FoldUntil",foldEnd);
        t.putLong("NextFeed",nextFeed); t.putLong("LayAt",layAt); t.putLong("NextSpray",nextSpray);
    }
    void read(CompoundTag t) {
        shockEnd=t.getLong("StunnedUntil"); foldEnd=t.getLong("FoldUntil");
        nextFeed=t.getLong("NextFeed"); layAt=t.getLong("LayAt"); nextSpray=t.getLong("NextSpray");
        sync(Math.max(0,Math.min(2,t.getByte("LostFeet"))));
        pace();
    }
}
