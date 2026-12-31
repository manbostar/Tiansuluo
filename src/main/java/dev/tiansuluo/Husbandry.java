package dev.tiansuluo;

import java.util.UUID;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;

final class Husbandry {
    private static final UUID WEIGHT=UUID.fromString("03dce621-f241-4b61-bea1-731279d42190");
    private final TiansuluoEntity mob;
    private final EntityDataAccessor<Byte> key;
    private int mealsToRegrow;
    private boolean salivaReady;
    private long nextMeal, digestAt, nextRaid;
    private double appliedPenalty=-1;
    Husbandry(TiansuluoEntity mob,EntityDataAccessor<Byte> key) { this.mob=mob; this.key=key; }

    int stage() { return mob.getEntityData().get(key)&7; }
    boolean shorn() { return (mob.getEntityData().get(key)&8)!=0; }
    private long now() { return mob.level().getGameTime(); }

    private void apply(int stage) {
        mob.getEntityData().set(key,(byte)(stage | (mealsToRegrow>0?8:0)));
        var speed=mob.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(WEIGHT);
        appliedPenalty=Tiansuluo.FAT_PENALTY.get();
        // Independent multiplier leaves the persistent lost-foot modifier intact.
        if (stage>0) speed.addTransientModifier(new AttributeModifier(WEIGHT,"Fleece weight",
            stage==4?-1:-appliedPenalty*stage/3,AttributeModifier.Operation.MULTIPLY_TOTAL));
        if (stage==4) {
            mob.getNavigation().stop();
            mob.setJumping(false);
            mob.setXxa(0); mob.setZza(0); mob.setSpeed(0);
        }
    }
    boolean hungry() {
        return !mob.isBaby() && mob.isAlive() && !mob.plush().shocked() && !mob.isOnFire()
            && stage()<4 && now()>=nextMeal && mob.getTarget()==null && !mob.isPanicking() && !mob.isBegging();
    }
    boolean canRaid() {
        return hungry() && now()>=nextRaid && !mob.plush().locked() && !mob.isInWaterOrBubble()
            && Tiansuluo.STEAL_CROPS.get() && mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    static boolean produce(ItemStack food) {
        return food.is(Items.WHEAT) || food.is(Items.CARROT) || food.is(Items.POTATO) || food.is(Items.BEETROOT);
    }
    InteractionResult interact(Player p, InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if (!mob.isAlive() || p.isSpectator()) return InteractionResult.PASS;
        if (stack.getItem() instanceof ShearsItem) {
            if (p.isShiftKeyDown() || shorn() || mob.isOnFire()) return InteractionResult.FAIL;
            if (!(mob.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
            mealsToRegrow=2;
            mob.expressions.show(mob,mob.isBaby()?TiansuluoEntity.Face.SOBBING:TiansuluoEntity.Face.SAD,60);
            apply(stage());
            mob.spawnAtLocation(new ItemStack(Tiansuluo.FLUFF.get(),mob.isBaby()?1:stage()>=2?3:2));
            mob.lineage.clip(mob);
            mob.playSound(SoundEvents.SHEEP_SHEAR,.85f,1.18f);
            mob.gameEvent(GameEvent.SHEAR,p);
            Voice.SHEAR.speak(mob);
            w.sendParticles(ParticleTypes.ITEM_SNOWBALL,mob.getX(),mob.getY(.55),mob.getZ(),12,.22,.14,.22,.045);
            stack.hurtAndBreak(1,p,who->who.broadcastBreakEvent(hand));
            return InteractionResult.CONSUME;
        }
        if (mob.isBaby())return InteractionResult.PASS;
        for(var d:Kitchen.Dish.values())if(d.kind()&&d.is(stack)){
            if(!(mob.level() instanceof ServerLevel w))return InteractionResult.SUCCESS;
            if(!hungry())return InteractionResult.FAIL;
            eat(w,stack.getItem(),false);
            mob.heal(d==Kitchen.Dish.RICE?5:2);
            mob.bond.fed(p,d==Kitchen.Dish.PIE?20:15,2);
            w.sendParticles(ParticleTypes.HEART,mob.getX(),mob.getY(1.05),mob.getZ(),4,.13,.08,.13,.01);
            if(!p.getAbilities().instabuild)stack.shrink(1);
            return InteractionResult.CONSUME;
        }
        if (stack.is(Items.GLASS_BOTTLE) && !p.isShiftKeyDown()) {
            if (!(mob.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
            if (!salivaReady) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("tip.tiansuluo.feed_mash"),true);
                return InteractionResult.CONSUME;
            }
            salivaReady=false;
            p.setItemInHand(hand,ItemUtils.createFilledResult(stack,p,new ItemStack(Den.SPIT.get())));
            mob.playSound(SoundEvents.BOTTLE_FILL,.7f,1.25f);
            return InteractionResult.CONSUME;
        }
        if (stack.is(Den.MASH.get())) {
            if (!(mob.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
            if (salivaReady || !hungry()) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    salivaReady?"tip.tiansuluo.bottle_ready":"tip.tiansuluo.wait_meal"),true);
                return InteractionResult.CONSUME;
            }
            mob.bond.fed(p);
            mob.expressions.meal(mob,false);
            salivaReady=true;
            nextMeal=now()+Tiansuluo.MEAL_DELAY.get();
            if (!p.getAbilities().instabuild) stack.shrink(1);
            mob.playSound(SoundEvents.GENERIC_EAT,.55f,1.22f);
            mob.gameEvent(GameEvent.EAT);
            w.sendParticles(ParticleTypes.SPLASH,mob.getX(),mob.getY(.6),mob.getZ(),6,.14,.04,.14,.02);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("tip.tiansuluo.bottle_ready"),true);
            return InteractionResult.CONSUME;
        }
        if (!produce(stack)) return InteractionResult.PASS;
        if (!(mob.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
        if (!hungry()) return InteractionResult.FAIL;
        eat(w,stack.getItem(),false);
        mob.plush().fedCrop();
        mob.bond.fed(p);
        if (!p.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }
    void eat(ServerLevel world, Item item,boolean stolen) {
        if(stolen)mob.sneakMeal();
        mob.expressions.meal(mob,stolen);
        int next=Math.min(4,stage()+1);
        nextMeal=now()+Tiansuluo.MEAL_DELAY.get();
        if (stolen) nextRaid=now()+Tiansuluo.RAID_DELAY.get();
        if (mealsToRegrow>0 && --mealsToRegrow==0)
            world.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY(.76),mob.getZ(),7,.22,.12,.22,0);
        digestAt=now()+(next==4?Tiansuluo.REST_TICKS.get():Tiansuluo.DIGEST_TICKS.get());
        apply(next);
        mob.playSound(next==4?SoundEvents.PLAYER_BURP:SoundEvents.GENERIC_EAT,.52f,next==4?1.35f:1.22f);
        if(!stolen||!mob.mouse())mob.gameEvent(GameEvent.EAT);
        if (next==4) Voice.STUFFED.speak(mob);
        else if (stolen) {
            var viewer=world.getNearestPlayer(mob,6);
            boolean seen=viewer!=null && viewer.hasLineOfSight(mob)
                && viewer.getLookAngle().dot(mob.getBoundingBox().getCenter().subtract(viewer.getEyePosition()).normalize())>.8;
            if(!mob.mouse()||seen)(seen?Voice.CAUGHT:Voice.STEAL).speak(mob);
        }
        world.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(item)),mob.getX(),mob.getY(.58),mob.getZ(),6,.12,.08,.12,.035);
    }
    void babyMeal(ServerLevel w){
        if(mealsToRegrow>0 && --mealsToRegrow==0){
            apply(0);
            w.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY(.76),mob.getZ(),5,.1,.08,.1,0);
        }
    }
    void wake() {
        if (stage()!=4) return;
        apply(3);
        digestAt=now()+Tiansuluo.DIGEST_TICKS.get();
        nextMeal=Math.max(nextMeal,now()+Tiansuluo.MEAL_DELAY.get());
    }
    void tick(ServerLevel world) {
        int n=stage();
        if (n==0) return;
        if (n==4 && (mob.isOnFire() || mob.isInWaterOrBubble() || mob.isFreezing())) { wake(); return; }
        if (mob.tickCount%40==0 && appliedPenalty!=Tiansuluo.FAT_PENALTY.get()) apply(n);
        if (now()<digestAt) return;
        // A meal can only be digested once. Never replay multiple drops after a chunk reload.
        apply(n-1);
        if (n==4) nextMeal=Math.max(nextMeal,now()+Tiansuluo.MEAL_DELAY.get());
        digestAt=n==1?0:now()+Tiansuluo.DIGEST_TICKS.get();
        if (n>=2 && world.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            mob.spawnAtLocation(Tiansuluo.BROWN_COTTON.get());
            mob.playSound(SoundEvents.CHICKEN_EGG,.43f,.78f);
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.BROWN_WOOL.defaultBlockState()),
                mob.getX(),mob.getY(.2),mob.getZ(),5,.16,.04,.16,.04);
        }
    }
    void write(CompoundTag t) {
        t.putBoolean("SalivaReady",salivaReady);
        t.putByte("Fatness",(byte)stage());
        t.putByte("FleeceMeals",(byte)mealsToRegrow);
        t.putLong("DigestAt",digestAt);
        t.putLong("NextMeal",nextMeal);
        t.putLong("NextRaid",nextRaid);
    }
    void read(CompoundTag t) {
        salivaReady=!mob.isBaby() && t.getBoolean("SalivaReady");
        mealsToRegrow=Mth.clamp(t.getByte("FleeceMeals"),0,2);
        nextMeal=t.getLong("NextMeal"); nextRaid=t.getLong("NextRaid"); digestAt=t.getLong("DigestAt");
        apply(mob.isBaby()?0:Mth.clamp(t.getByte("Fatness"),0,4));
    }
}
