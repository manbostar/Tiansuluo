package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.tiansuluo.Abbey.*;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class Mission {
    @SubscribeEvent public static void visit(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel w)||w.dimension()!=net.minecraft.world.level.Level.OVERWORLD
            ||!Tiansuluo.MISSIONS.get()||w.getGameTime()%600!=0||!w.isDay()||w.getDayTime()%24000>=10000)return;
        for(var p:w.players()){
            if(p.isSpectator()||!w.isVillage(p.blockPosition()))continue;
            var bell=w.getPoiManager().findClosest(t->t.is(PoiTypes.MEETING),p.blockPosition(),64,
                net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY).orElse(null);
            if(bell==null||w.isRaided(bell))continue;
            var record=site(w,bell);
            if(w.getGameTime()<record.getLong("NextVisit"))continue;
            record.putLong("NextVisit",w.getGameTime()+72000);
            if(w.random.nextInt(100)>=Tiansuluo.MISSION_CHANCE.get())continue;
            for(int i=0;i<24;i++){
                double angle=w.random.nextDouble()*Math.PI*2;
                var pos=bell.offset((int)(36*Math.cos(angle)),0,(int)(36*Math.sin(angle)));
                if(!w.hasChunkAt(pos))continue;
                var origin=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
                if(spawn(w,origin)){
                    for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(origin).inflate(3),a->kind(a)==4&&origin.equals(a.post))){
                        data(m).putLong("Village",bell.asLong());
                        m.restrictTo(bell,44);
                    }
                    break;
                }
            }
        }
    }
    static boolean spawn(ServerLevel w,BlockPos pos){
        for(int x=-1;x<=1;x++){
            var p=pos.offset(x,0,0);
            if(!w.hasChunkAt(p)||!w.getWorldBorder().isWithinBounds(p)||!w.isEmptyBlock(p)||!w.isEmptyBlock(p.above())
                ||!w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)
                ||w.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))return false;
        }
        int[] roles={10,11,6};
        for(int x=-1;x<=1;x++)Abbey.spawn(w,pos,net.minecraft.world.level.block.Rotation.NONE,new int[]{4,x,0,roles[x+1]});
        return true;
    }
    static void depart(ServerLevel w,TiansuluoEntity m){
        var d=data(m);
        if(!d.contains("Until"))d.putLong("Until",w.getGameTime()+12000);
        if(w.getGameTime()>=d.getLong("Until")||!w.isDay())m.discard();
    }
    static void idle(ServerLevel w,TiansuluoEntity m){
        var dest=m.post;
        if(data(m).contains("Village")){
            var bell=BlockPos.of(data(m).getLong("Village"));
            if(m.tickCount==1||m.getRestrictRadius()<40)m.restrictTo(bell,44);
            dest=bell.offset(data(m).getInt("Lane")*2,0,2);
        }
        if(w.hasChunkAt(dest)&&!dest.closerToCenterThan(m.position(),4))walk(m,dest,1);
        if(m.marine()!=11)return;
        var p=w.getNearestPlayer(m,10);
        if(p==null||!m.hasLineOfSight(p))return;
        m.getLookControl().setLookAt(p,35,30);
        var t=data(m);
        if(w.getGameTime()<t.getLong("NextLine"))return;
        t.putLong("NextLine",w.getGameTime()+320);
        var group=w.getEntitiesOfClass(TiansuluoEntity.class,p.getBoundingBox().inflate(9),a->a.bond.mine(p));
        String line=group.stream().anyMatch(a->a.bond.braced())?"brace":!group.isEmpty()?"friend":"sermon";
        Voice.say(m,line.equals("brace")?150:line.equals("friend")?173:149);p.displayClientMessage(msg(line),false);
    }
    static InteractionResult speak(TiansuluoEntity m,Player p,InteractionHand hand){
        if(m.level().isClientSide)return InteractionResult.SUCCESS;
        if(p.isSpectator()||data(m).getLong("Alarm")>m.level().getGameTime())return InteractionResult.CONSUME;
        var d=data(m);
        var held=p.getItemInHand(hand);
        if(held.is(Tiansuluo.DEED.get()))Voice.say(m,174);
        if(held.is(Tiansuluo.DEED.get()))p.displayClientMessage(msg("hint"),false);
        else if(held.isEmpty()){
            var key="Gift"+p.getUUID();
            if(!d.getBoolean(key)){
                d.putBoolean(key,true);
                p.getInventory().placeItemBackInInventory(new ItemStack(Den.MASH.get()));
            }
            Voice.say(m,175);p.displayClientMessage(msg("gift"),false);
        }else if(held.isEdible()||held.is(Items.WHEAT)||held.is(Den.MASH.get())){
            if(!p.isCreative())held.shrink(1);
            p.getInventory().placeItemBackInInventory(new ItemStack(Tiansuluo.PASS.get()));
            Milestones.award(p,"letter");Voice.say(m,176);p.displayClientMessage(msg("pass"),false);
        }
        return InteractionResult.CONSUME;
    }
}
