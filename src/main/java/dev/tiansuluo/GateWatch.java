package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;

final class GateWatch {
    final BigTiansuluoEntity boss;
    final BlockPos bell;
    final ServerBossEvent bar=new ServerBossEvent(Component.translatable("gate.tiansuluo.role0"),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.NOTCHED_10);
    final Map<UUID,Long> deadlines=new HashMap<>();
    Rotation rotation;
    int volley;
    GateWatch(BigTiansuluoEntity boss,BlockPos bell){
        this.boss=boss;
        this.bell=bell;
        boss.restrictTo(bell,9);
    }
    private String pass(){return "GatePass/"+boss.getUUID();}
    boolean pay(Player p,net.minecraft.world.InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(!stack.is(Den.MASH.get())&&!stack.is(Tiansuluo.PASS.get()))return false;
        if(p.level().isClientSide)return true;
        long now=p.level().getGameTime();
        if(boss.getTarget()==p)Voice.say(boss,160);
        if(boss.getTarget()==p)p.displayClientMessage(Component.translatable("gate.tiansuluo.late"),true);
        else if(p.getPersistentData().getLong(pass())<=now){
            if(!p.isCreative()&&stack.is(Den.MASH.get())&&!deposit(stack)){
                Voice.say(boss,161);p.displayClientMessage(Component.translatable("gate.tiansuluo.full"),true);
                return true;
            }
            p.getPersistentData().putLong(pass(),now+12000);
            Milestones.award(p,"toll");deadlines.remove(p.getUUID());Voice.say(boss,stack.is(Den.MASH.get())?142:159);
            if(!p.isCreative())stack.shrink(1);
            boss.playSound(SoundEvents.PLAYER_BURP,.7f,.8f);
            p.displayClientMessage(Component.translatable("gate.tiansuluo.paid"),false);
        }
        return true;
    }
    private boolean deposit(net.minecraft.world.item.ItemStack fee){
        // Legacy captains have no rotation, identify their larder by its hay cap.
        // Never load a chunk for a payment.
        var w=boss.level();
        for(int x:new int[]{-5,5})for(Rotation turn:Rotation.values()){
            if(rotation!=null && rotation!=turn)continue;
            var at=bell.offset(new BlockPos(x,0,5).rotate(turn));
            if(rotation==null&&(!w.hasChunkAt(at)||!w.getBlockState(at.above(2)).is(Blocks.HAY_BLOCK)))continue;
            if(!w.hasChunkAt(at)||!(w.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel))continue;
            for(int i=0;i<barrel.getContainerSize();i++){
                var slot=barrel.getItem(i);
                if(slot.isEmpty())barrel.setItem(i,fee.copyWithCount(1));
                else if(net.minecraft.world.item.ItemStack.isSameItemSameTags(slot,fee)&&slot.getCount()<slot.getMaxStackSize())slot.grow(1);
                else continue;
                barrel.setChanged();
                return true;
            }
        }
        return false;
    }
    void ring(LivingEntity attacker){
        deadlines.clear();if(boss.blade()){Voice.say(boss,143);Milestones.victory(attacker,"gate_fight");}
        if(attacker instanceof Player p){
            p.getPersistentData().remove(pass());
            p.displayClientMessage(Component.translatable("gate.tiansuluo.alarm"),false);
        }
        if(boss.level().getBlockState(bell).is(Blocks.BELL))
            ((BellBlock)Blocks.BELL).attemptToRing(boss.level(),bell,null);
        else boss.playSound(SoundEvents.BELL_BLOCK,.85f,.9f);
        volley=boss.tickCount+60;
    }
    void tick(ServerLevel w){
        if(boss.tickCount%10!=0)return;
        boolean manor=Abbey.kind(boss)==3;
        if(manor){
            bar.setName(Abbey.msg("lord"));
            Manor.lord(w,boss);
        }
        var players=w.getEntitiesOfClass(ServerPlayer.class,new AABB(bell).inflate(28),p->p.isAlive()&&!p.isSpectator());
        bar.setProgress(boss.getHealth()/boss.getMaxHealth());
        bar.setVisible(boss.getTarget()!=null);
        for(var p:List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
        long now=w.getGameTime();
        Set<UUID> visitors=new HashSet<>();
        for(var p:players){
            if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            if(manor||boss.getTarget()!=null||p.isCreative()||w.getDifficulty()==Difficulty.PEACEFUL
               ||!bell.closerToCenterThan(p.position(),11)||p.getPersistentData().getLong(pass())>now||!boss.hasLineOfSight(p))continue;
            visitors.add(p.getUUID());
            long left=deadlines.computeIfAbsent(p.getUUID(),id->now+240)-now;
            if(left==240)Voice.say(boss,141);
            if(left<=0)boss.alarm(p);
            else p.displayClientMessage(Component.translatable("gate.tiansuluo.toll",(left+19)/20),true);
        }
        deadlines.keySet().retainAll(visitors);
        if(boss.getTarget()!=null && boss.getHealth()<=boss.getMaxHealth()/2 && boss.tickCount>=volley){
            volley=boss.tickCount+100;if(!manor)Voice.say(boss,145);
            boss.playSound(SoundEvents.SHIELD_BLOCK,.75f,1.45f);
            for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,boss.getBoundingBox().inflate(16),
                    m->bell.equals(m.post)&&m.marine()!=13&&m.marine()!=10&&m.isAlive()))
                m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,60,1));
        }
    }
}
