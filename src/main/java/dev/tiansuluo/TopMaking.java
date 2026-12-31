package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.gameevent.GameEvent;

/** The living doll owns the work in progress. Only a successful core insertion replaces it. */
final class TopMaking {
    private final TiansuluoEntity doll;
    private final EntityDataAccessor<Byte> felt;
    private int hits, nextBeat;
    TopMaking(TiansuluoEntity doll,EntityDataAccessor<Byte> felt) { this.doll=doll; this.felt=felt; }
    float progress() { return doll.getEntityData().get(felt)/100f; }
    private boolean wet() { return progress()>0; }
    private void soak(int count) {
        hits=Mth.clamp(count,0,Tiansuluo.FELT_HITS.get());
        doll.getEntityData().set(felt,(byte)(10+90*hits/Tiansuluo.FELT_HITS.get()));
    }
    void write(CompoundTag tag) { if (wet()) tag.putInt("MilkPresses",hits); }
    void read(CompoundTag tag) {
        if (!doll.level().isClientSide && tag.contains("MilkPresses") && !doll.isBaby() && doll.plush().lost()==2)
            soak(tag.getInt("MilkPresses"));
        else { hits=0; doll.getEntityData().set(felt,(byte)0); }
    }
    static void tell(Player player,String key,Object... args) {
        player.displayClientMessage(Component.translatable("tip.tiansuluo."+key,args),true);
    }
    private void hint(Player p) {
        if (doll.plush().lost()<2) tell(p,"feet",doll.plush().lost());
        else if (!wet()) tell(p,"milk");
        else if (hits<Tiansuluo.FELT_HITS.get()) tell(p,"beat",hits,Tiansuluo.FELT_HITS.get());
        else tell(p,"insert");
    }
    private void puffs(ServerLevel w,int n) {
        w.sendParticles(ParticleTypes.ITEM_SNOWBALL,doll.getX(),doll.getY(.52),doll.getZ(),n,.18,.12,.18,.045);
    }
    boolean beat(Player p) {
        if (!wet() || doll.isBaby() || doll.plush().lost()!=2 || !p.getMainHandItem().isEmpty()) return false;
        if (!doll.isAlive() || doll.tickCount<nextBeat || !(doll.level() instanceof ServerLevel w)) return true;
        if (hits<Tiansuluo.FELT_HITS.get()) {
            nextBeat=doll.tickCount+5;
            soak(hits+1);
            puffs(w,10);
            doll.playSound(Voice.TAP.get(),.8f,.85f+.45f*progress());
            if (!doll.isSilent()) Voice.HURT.reaction(doll);
            if (hits==Tiansuluo.FELT_HITS.get()) doll.playSound(SoundEvents.NOTE_BLOCK_PLING.value(),.6f,1.6f);
        }
        hint(p);
        return true;
    }
    InteractionResult use(Player p,InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        boolean axe=Trophy.axe(stack), milk=stack.is(Items.MILK_BUCKET), core=stack.is(Tiansuluo.TOP_CORE.get());
        if (!axe && !milk && !core || p.isSpectator() || !doll.isAlive() || doll.isBaby()) return InteractionResult.PASS;
        if (!(doll.level() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
        int lost=doll.plush().lost();
        if (axe && lost<2) {
            if (p.getCooldowns().isOnCooldown(stack.getItem())) return InteractionResult.CONSUME;
            doll.plush().lose(lost+1);
            if(w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT))
                doll.spawnAtLocation(Kitchen.Dish.TOE.stack());
            doll.reportAttack(w,p);
            if (lost==0) doll.startle(p);
            doll.gameEvent(GameEvent.SHEAR,p);
            p.getCooldowns().addCooldown(stack.getItem(),6);
            stack.hurtAndBreak(1,p,who->who.broadcastBreakEvent(hand));
        } else if (milk && lost==2 && !wet()) {
            soak(0);
            if (!p.getAbilities().instabuild) p.setItemInHand(hand,ItemUtils.createFilledResult(stack,p,new ItemStack(Items.BUCKET)));
            doll.playSound(SoundEvents.BUCKET_EMPTY,.75f,1.15f);
            puffs(w,16);
        } else if (core && lost==2 && wet() && hits>=Tiansuluo.FELT_HITS.get()) {
            var top=Tiansuluo.TOP.get().create(w);
            if (top==null) return InteractionResult.FAIL;
            top.moveTo(doll.getX(),doll.getY(),doll.getZ(),doll.getYRot(),0);
            top.mouse(doll.mouse());
            top.prepare(doll.fatness(),doll.getCustomName(),doll.isSilent());
            if (doll.isPassenger() || doll.isVehicle() || !top.fits(w) || !w.addFreshEntity(top)) {
                tell(p,"space");
                return InteractionResult.CONSUME;
            }
            if (!p.getAbilities().instabuild) stack.shrink(1);
            if (doll.isLeashed()) doll.dropLeash(true,true);
            puffs(w,24);
            top.claim(p);
            top.freshlyMade();
            doll.discard();
            top.playSound(SoundEvents.ANVIL_USE,.32f,1.85f);
            tell(p,"ready");
            return InteractionResult.CONSUME;
        }
        hint(p);
        return InteractionResult.CONSUME;
    }
}
