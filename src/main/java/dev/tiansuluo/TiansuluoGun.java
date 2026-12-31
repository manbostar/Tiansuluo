package dev.tiansuluo;

import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class TiansuluoGun extends Item implements GeoItem {
    public static final int INTERVAL=3, CAPACITY=16, COOLING=60;
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);

    public TiansuluoGun(Properties properties) { super(properties); }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new dev.tiansuluo.client.GunExtensions());
    }
    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !before.is(after.getItem());
    }

    // Server game time keeps cooldowns valid while the gun is dropped or moved between slots.
    public static long sinceShot(ItemStack gun,long now) {
        var tag=gun.getTag();
        return tag==null || !tag.contains("LastShot") ? 10000L : Math.max(0,now-tag.getLong("LastShot"));
    }
    public static int cooldown(ItemStack gun,long now) {
        var tag=gun.getTag();
        return tag==null || tag.getInt("Heat")<CAPACITY ? 0 : (int)Math.max(0, COOLING-sinceShot(gun,now));
    }
    public static int heat(ItemStack gun,long now) {
        var tag=gun.getTag();
        if (tag==null) return 0;
        int h=tag.getInt("Heat");
        if (h>=CAPACITY) return cooldown(gun,now)>0 ? CAPACITY : 0;
        return (int)Math.max(0, h-sinceShot(gun,now)/6);
    }
    public static boolean dry(ItemStack stack,long now) {
        return stack.hasTag() && stack.getTag().getLong("DryUntil")>now;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var held=player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this) || cooldown(held,level.getGameTime())>0)
            return InteractionResultHolder.fail(held);
        if (!level.isClientSide && !fire((ServerLevel)level,player,held,hand)) return InteractionResultHolder.fail(held);
        if (cooldown(held,level.getGameTime())==0) player.startUsingItem(hand);
        return InteractionResultHolder.consume(held);
    }
    @Override public void onUseTick(Level level, LivingEntity user, ItemStack held, int remaining) {
        if (level.isClientSide || !(user instanceof Player player)) return;
        int elapsed=getUseDuration(held)-remaining;
        if (elapsed>0 && elapsed%INTERVAL==0) {
            if (!fire((ServerLevel)level,player,held,player.getUsedItemHand()) || cooldown(held,level.getGameTime())>0)
                player.stopUsingItem();
        }
    }

    private boolean fire(ServerLevel level,Player player,ItemStack gun,InteractionHand hand) {
        long now=level.getGameTime();
        if (cooldown(gun,now)>0) return false;
        ItemStack ammo=ItemStack.EMPTY;
        if (!player.getAbilities().instabuild) {
            var inventory=player.getInventory();
            for(int i=0;i<inventory.getContainerSize();i++) {
                ItemStack stack=inventory.getItem(i);
                if(stack.is(Tiansuluo.AMMO.get())) { ammo=stack;break; }
            }
            if(ammo.isEmpty()) {
                if(!dry(gun,now)) {
                    gun.getOrCreateTag().putLong("DryUntil",now+18);
                    player.displayClientMessage(Component.translatable("message.tiansuluo.empty"),true);
                    level.playSound(null,player.blockPosition(),SoundEvents.DISPENSER_FAIL,SoundSource.PLAYERS,.38f,1.5f);
                }
                return false;
            }
        }
        var shot=new RoeProjectileEntity(level,player);
        Vec3 aim=player.getLookAngle(),eye=player.getEyePosition();
        Vec3 right=Vec3.directionFromRotation(0,player.getYRot()+90);
        boolean rightHand=(hand==InteractionHand.MAIN_HAND)==(player.getMainArm()==HumanoidArm.RIGHT);
        Vec3 muzzle=eye.add(aim.scale(.62)).add(right.scale(rightHand?.24:-.24))
            .add(right.cross(aim).scale(-.34));
        if(level.clip(new ClipContext(eye,muzzle,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player))
                .getType()!=HitResult.Type.MISS) muzzle=eye;
        Vec3 target=level.clip(new ClipContext(eye,eye.add(aim.scale(10)),ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,player)).getLocation();
        Vec3 delta=target.subtract(muzzle);
        if(delta.dot(aim)<.05) delta=aim;
        shot.setPos(muzzle);
        shot.shoot(delta.x,delta.y,delta.z,1.95f,.65f);
        if (!level.addFreshEntity(shot)) return false;
        if (!ammo.isEmpty()) ammo.shrink(1);
        int heat=heat(gun,now)+1;
        var tag=gun.getOrCreateTag();
        tag.putInt("Heat",heat);
        tag.putLong("LastShot",now);
        tag.remove("DryUntil");
        player.getCooldowns().addCooldown(this,heat>=CAPACITY?COOLING:INTERVAL);
        player.awardStat(Stats.ITEM_USED.get(this));
        level.playSound(null, player.getX(),player.getY(),player.getZ(),SoundEvents.EGG_THROW,
            SoundSource.PLAYERS,.72f,1.23f+level.random.nextFloat()*.19f);
        // Shorter than the 150 ms shot interval. Only overheating plays a spoken line.
        if (!player.isSilent()) level.playSound(null,player.getX(),player.getY(),player.getZ(),
            Voice.SQUEEZE.get(),SoundSource.PLAYERS,.24f,.97f+level.random.nextFloat()*.06f);
        if(heat>=12) level.sendParticles(ParticleTypes.SMOKE,muzzle.x,muzzle.y,muzzle.z,2,.045,.05,.045,.015);
        if(heat>=CAPACITY) {
            Voice.OVERHEAT.gun(level,player);
            level.playSound(null,player.blockPosition(),SoundEvents.FIRE_EXTINGUISH,SoundSource.PLAYERS,.55f,1.4f);
            player.displayClientMessage(Component.translatable("message.tiansuluo.hot"),true);
        }
        return true;
    }
}
