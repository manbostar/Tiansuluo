package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.tiansuluo.Abbey.*;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class Uprising {
    static boolean rebel(TiansuluoEntity a){
        return a.getPersistentData().contains("FloatingCotton")&&data(a).getBoolean("Rebel");
    }
    static boolean shields(TiansuluoEntity a,net.minecraft.world.damagesource.DamageSource src){
        if(a.marine()!=15||src.getSourcePosition()==null||src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD))return false;
        var dir=src.getSourcePosition().subtract(a.position()).multiply(1,0,1).normalize();
        if(net.minecraft.world.phys.Vec3.directionFromRotation(0,a.yBodyRot).dot(dir)<.55)return false;
        Voice.say(a,180);if(a.tickCount%10==0)a.playSound(SoundEvents.SHIELD_BLOCK,.5f,1.1f);
        return true;
    }
    static void defend(ServerLevel w,TiansuluoEntity a){
        var b=w.getEntitiesOfClass(BigTiansuluoEntity.class,new AABB(a.post).inflate(30),
            m->kind(m)==3&&center(m).equals(a.post)&&m.isAlive()&&m.steward()!=3).stream().findFirst().orElse(null);
        if(b==null){a.getNavigation().stop();return;}
        if(a.tickCount%120<4)Voice.say(a,153);
        a.getLookControl().setLookAt(b,40,30);
        if(a.distanceToSqr(b)>4)a.getNavigation().moveTo(b,1.26);
        else if(w.getGameTime()>=data(a).getLong("Hit")&&a.hasLineOfSight(b)){
            data(a).putLong("Hit",w.getGameTime()+34);
            w.broadcastEntityEvent(a,SquadGoal.SWING);
            b.hurt(a.damageSources().mobAttack(a),3);
        }
    }
    static void clerk(ServerLevel w,TiansuluoEntity a){
        if(a.getLastHurtByMob()!=null||data(a).getLong("Alarm")>w.getGameTime())
            walk(a,at(a,0,-15),1.4);
        else walk(a,at(a,-5,-9),1);
    }
    static void privateBook(TiansuluoEntity a){
        if(a.marine()!=17||kind(a)!=3||!(a.level() instanceof ServerLevel w))return;
        var s=site(w,a.post);
        if(!s.getBoolean("Book")||w.getGameTime()>=s.getLong("NextCopy")){
            s.putLong("NextCopy",w.getGameTime()+1200);
            s.putBoolean("Book",true);
            var book=new ItemStack(Tiansuluo.SECRET.get());
            Voice.say(a,a.getLastHurtByMob()==null?151:179);stamp(book,w,a.post);a.spawnAtLocation(book);
        }
    }
    static void stamp(ItemStack stack,ServerLevel w,BlockPos post){
        var t=stack.getOrCreateTag();t.putLong("Manor",post.asLong());t.putString("World",w.dimension().location().toString());
    }
    static boolean matches(ItemStack stack,ServerLevel w,BlockPos post){
        var t=stack.getTag();
        return t!=null&&t.contains("Manor")&&t.getLong("Manor")==post.asLong()&&t.getString("World").equals(w.dimension().location().toString());
    }
    static boolean contract(TiansuluoEntity a){
        return a.bond.order==Bond.FARM&&a.bond.braced()&&a.getPersistentData().contains("Plantation");
    }
    private static void claim(ServerLevel w,Player p,ItemStack stamp,BondTools.Panel box){
        if(!box.mine(p.getUUID())||!p.mayBuild()||!w.mayInteract(p,box.getBlockPos()))return;
        if(!stamp.hasTag()||!stamp.getTag().contains("Manor")){p.displayClientMessage(msg("oldseal"),true);return;}
        var post=BlockPos.of(stamp.getTag().getLong("Manor"));
        if(!matches(stamp,w,post)||post.distSqr(box.getBlockPos())>64||!w.hasChunkAt(post)){
            p.displayClientMessage(msg("range"),true);return;
        }
        var state=site(w,post);
        if(!state.getBoolean("Won")||state.getBoolean("Freed")||state.getBoolean("Taken")){
            p.displayClientMessage(msg("locked"),true);return;
        }
        var crew=w.getEntitiesOfClass(Mob.class,new AABB(post).inflate(32),a->kind(a)==3&&post.equals(center(a))&&a.isAlive());
        var workers=crew.stream().filter(a->a instanceof TiansuluoEntity).map(a->(TiansuluoEntity)a)
            .filter(a->a.marine()==13&&!a.bond.bound()&&a.plush().lost()==0).toList();
        int n=workers.size();
        List<ItemStack> frames=p.getInventory().items.stream().filter(s->s.is(BondTools.FRAME.get())&&s.getDamageValue()<100).toList();
        if(n==0||box.bound.size()+n>Tunnel.CAP||!p.isCreative()&&frames.size()<n){
            p.displayClientMessage(msg("frames",n),false);return;
        }
        Manor.open(w,workers.get(0));
        state.putBoolean("Taken",true);state.putBoolean("Freed",true);
        for(int i=0;i<n;i++){
            var a=workers.get(i);var b=a.bond;
            var coord=data(a).copy();
            a.getPersistentData().remove("FloatingCotton");
            a.enlist(null,0);a.setTarget(null);a.getNavigation().stop();
            if(!p.isCreative()){
                var f=frames.get(i);b.wear=Math.max(1,100-f.getDamageValue());
                b.wearSteps=Math.min(7,Math.max(0,f.getOrCreateTag().getInt("WearSteps")));f.shrink(1);
            }
            b.control=box.getBlockPos();b.controlKey=box.key;box.bound.add(a.getUUID());
            b.from=post;b.to=box.getBlockPos();b.set(p,Bond.BRACED,Bond.FARM);
            a.getPersistentData().put("Plantation",coord);
            Voice.say(a,158);a.implantTicks(TiansuluoEntity.IMPLANT_TICKS);
        }
        for(var m:crew)if(kind(m)==3&&!(m instanceof BigTiansuluoEntity))Manor.check(w,m);
        box.changed();Milestones.award(p,"seize");Bond.change(p,20*n);
        p.displayClientMessage(msg("taken",n),false);
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getLevel() instanceof ServerLevel w)||e.getEntity().isSpectator()||e.getUseBlock()==net.minecraftforge.eventbus.api.Event.Result.DENY)return;
        var p=e.getEntity();var item=e.getItemStack();var pos=e.getPos();
        if(item.is(Tiansuluo.SEAL.get())&&w.getBlockEntity(pos) instanceof BondTools.Panel box){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);claim(w,p,item,box);return;
        }
        boolean copy=item.is(Items.PAPER)&&w.getBlockState(pos).is(Blocks.BARREL);
        boolean ring=item.is(Tiansuluo.SECRET.get())&&w.getBlockState(pos).is(Blocks.BELL);
        if(!copy&&!ring)return;
        var roster=w.getEntitiesOfClass(Mob.class,new AABB(pos).inflate(32),m->kind(m)==3&&
            (copy?at(m,-4,-9).equals(pos):center(m).equals(pos)));
        if(roster.isEmpty())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        var post=center(roster.get(0));var state=site(w,post);
        if(state.getBoolean("Freed")||state.getBoolean("Won")){p.displayClientMessage(msg("locked"),true);return;}
        if(copy){
            var ledger=new ItemStack(Tiansuluo.LEDGER.get());stamp(ledger,w,post);
            if(!p.isCreative())item.shrink(1);
            p.getInventory().placeItemBackInInventory(ledger);
            roster.stream().filter(m->m instanceof TiansuluoEntity a&&a.marine()==13).findFirst().ifPresent(m->Voice.say(m,152));Milestones.award(p,"ledger");p.displayClientMessage(msg("copied"),false);return;
        }
        var ledger=p.getInventory().items.stream().filter(s->s.is(Tiansuluo.LEDGER.get())&&matches(s,w,post)).findFirst().orElse(null);
        if(ledger==null||!matches(item,w,post)){p.displayClientMessage(msg("needbooks"),true);return;}
        long time=w.getDayTime()%24000;
        if(time<5000||time>7000){p.displayClientMessage(msg("noon"),false);return;}
        if(!p.isCreative()){item.shrink(1);ledger.shrink(1);}
        state.putBoolean("Revolt",true);
        Manor.liberate(w,p,post,roster);
        for(var m:roster)if(m instanceof BigTiansuluoEntity b){
            Voice.say(b,181);data(b).putBoolean("Charge",true);b.alarm(p);
        }
        w.playSound(null,pos,SoundEvents.BELL_BLOCK,net.minecraft.sounds.SoundSource.BLOCKS,1,.9f);
        p.displayClientMessage(msg("uprising"),false);
    }
}
