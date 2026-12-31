package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;
import static dev.tiansuluo.Bond.*;
import static dev.tiansuluo.BondTools.Panel;

/** The excavated passage is the progress record. Never follow veins past its side walls. */
final class Crew {
    final Bond b;
    final TiansuluoEntity m;
    int next,hit,pathAt;
    BlockPos focus;
    LivingEntity foe;
    Crew(Bond bond){b=bond;m=b.mob;}
    static int job(ItemStack item){
        if(item.isEmpty())return SORT;
        if(Tunnel.brick(item))return BUILD;
        if(item.is(Items.TORCH))return LIGHT;
        if(item.getItem() instanceof SwordItem)return MARCH;
        return Yard.job(item)==DIG?TUNNEL:0;
    }
    static int material(BlockState s){
        if(s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(Tags.Blocks.ORES)||s.is(Blocks.COBBLESTONE)
            ||s.is(Blocks.COBBLED_DEEPSLATE)||s.is(Blocks.TUFF)||s.is(Blocks.CALCITE))return 1;
        if(s.is(Blocks.DIRT)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.SAND)||s.is(Blocks.RED_SAND)
            ||s.is(Blocks.CLAY)||s.is(Blocks.GRAVEL)||s.is(Blocks.COARSE_DIRT))return 2;
        return 0;
    }
    static int danger(Level w,BlockPos pos){
        int reason=0;
        for(Direction face:Direction.values()){
            var q=pos.relative(face);
            if(!w.hasChunkAt(q))return 19;
            var state=w.getBlockState(q);
            if(state.getFluidState().is(FluidTags.LAVA)||state.is(Blocks.MAGMA_BLOCK)||state.is(BlockTags.FIRE))return 11;
            if(!state.getFluidState().isEmpty()||face==Direction.UP&&state.getBlock() instanceof FallingBlock)reason=12;
        }
        return reason;
    }
    void reset(){next=pathAt=hit=0;focus=null;foe=null;}
    void waitFor(int status,int ticks){
        if(status!=b.status)Voice.say(m,status==11?203:status==3?205:0);
        m.getNavigation().stop();reset();b.status=status;next=m.tickCount+ticks;
    }
    void face(Vec3 v){
        m.getLookControl().setLookAt(v);
        Vec3 delta=v.subtract(m.position());
        if(delta.horizontalDistanceSqr()>.03){
            float angle=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            m.setYRot(angle);m.setYHeadRot(angle);m.setYBodyRot(angle);
        }
    }
    private boolean ready(BlockPos target){
        return ready(target,null);
    }
    private boolean ready(BlockPos target,BlockPos stand){
        if(!target.equals(focus)){focus=target;hit=pathAt=0;}
        boolean below=target.getY()<m.getBlockY()&&b.order==TUNNEL;
        if(!target.closerToCenterThan(m.getEyePosition(),1.95)||!b.yard.visible(target,below?.94:.5)){
            b.status=20;hit=0;
            if(m.tickCount>=pathAt){
                pathAt=m.tickCount+15;
                var path=stand==null?m.getNavigation().createPath(target,1):m.getNavigation().createPath(stand,0);
                if(stand!=null&&stand.closerToCenterThan(m.position(),1.0)&&m.level().getFluidState(stand).isEmpty()&&danger(m.level(),stand)!=11){
                    m.getMoveControl().setWantedPosition(stand.getX()+.5,stand.getY(),stand.getZ()+.5,1);
                    pathAt=m.tickCount+3;return false;
                }
                if(path==null||!path.canReach()){waitFor(4,25);return false;}
                for(int i=0;i<path.getNodeCount();i++){
                    BlockPos q=path.getNodePos(i);
                    if(!m.level().hasChunkAt(q)||m.level().getFluidState(q).is(FluidTags.LAVA)
                        ||danger(m.level(),q)==11){waitFor(11,35);return false;}
                }
                m.getNavigation().moveTo(path,1.16);
            }
            return false;
        }
        m.getNavigation().stop();b.status=10;face(Vec3.atCenterOf(target));
        if(hit==0){hit=m.tickCount+5;m.expressions.show(m,TiansuluoEntity.Face.FOCUS,22);m.level().broadcastEntityEvent(m,Yard.ACTION);}
        return m.tickCount>=hit;
    }
    void complete(Player p,int delay){
        b.overload=b.braced()&&b.power()==15;b.completed(p);
        if(b.order==MARCH||b.order==TUNNEL||b.order==PROBE){
            var tool=m.headTool().copy();
            tool.hurtAndBreak(1,m,e->e.playSound(net.minecraft.sounds.SoundEvents.ITEM_BREAK,.65f,1));
            m.headTool(tool);
            if(tool.isEmpty()){if(b.order==TUNNEL)Voice.say(m,204);b.order=WAIT;waitFor(9,10);return;}
        }
        waitFor(10,b.overload?delay/2:delay);
    }
    private boolean valid(Player p,LivingEntity e){
        return e!=null&&e instanceof Enemy&&!(e instanceof Player)&&e.isAlive()&&e.level()==m.level()
            &&e.distanceToSqr(p)<100&&!p.isAlliedTo(e)&&!m.isAlliedTo(e)&&m.hasLineOfSight(e);
    }
    private boolean designated(Player p,LivingEntity e){
        if(e==null||e!=p.getLastHurtMob()||p.tickCount-p.getLastHurtMobTimestamp()>=160
            ||e==m||e instanceof Player||!e.isAlive()||e.isSpectator()||e.level()!=m.level()
            ||e.distanceToSqr(p)>16*16||p.isAlliedTo(e)||m.isAlliedTo(e)||!m.canAttack(e))return false;
        if(e instanceof TiansuluoEntity a&&(a.bond.bound()||Uprising.rebel(a)||a.marine()==13))return false;
        if(e instanceof BigTiansuluoEntity big&&big.steward()==3)return false;
        return !(e instanceof OwnableEntity pet&&pet.getOwnerUUID()!=null);
    }
    private void march(Player p){
        var marked=p.getLastHurtMob();
        if(foe==null&&m.tickCount<next)return;
        if(m.distanceToSqr(p)<=144&&designated(p,marked)){
            if(foe!=marked){foe=marked;hit=pathAt=0;}
        }else if(m.distanceToSqr(p)>144||!valid(p,foe)){
            foe=null;hit=0;
            if(m.distanceToSqr(p)<=144&&m.tickCount>=next){
                LivingEntity enemy=p.getLastHurtByMob();
                if(valid(p,enemy)&&p.tickCount-p.getLastHurtByMobTimestamp()<160)foe=enemy;
                else for(var e:m.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(8),e->valid(p,e)))
                    if(foe==null||m.distanceToSqr(e)<m.distanceToSqr(foe))foe=e;
                next=m.tickCount+10;
            }
        }
        if(foe!=null)m.skills.pull(foe);
        LivingEntity goal=foe==null?p:foe;b.status=foe==null?20:10;
        m.getLookControl().setLookAt(goal,35,30);
        if(m.distanceToSqr(goal)>(foe==null?4:3.24)){
            hit=0;
            if(m.tickCount>=pathAt){m.getNavigation().moveTo(goal,1.4);pathAt=m.tickCount+10;}
        }else{
            m.getNavigation().stop();
            if(foe==null||!m.hasLineOfSight(foe)){hit=0;return;}
            face(foe.position());
            if(hit==0){hit=m.tickCount+5;m.expressions.show(m,TiansuluoEntity.Face.FOCUS,22);m.level().broadcastEntityEvent(m,Yard.ACTION);}
            else if(m.tickCount>=hit){
                if(foe.hurt(m.damageSources().mobAttack(m),2+((SwordItem)m.headTool().getItem()).getDamage())){if(foe==p.getLastHurtMob())Milestones.award(p,"assist");complete(p,14);}
                else waitFor(7,5);
            }
        }
    }
    private void mine(Player p,Panel box,BlockPos q,BlockPos stand){
        mine(p,box,q,stand,false);
    }
    void mine(Player p,Panel box,BlockPos q,BlockPos stand,boolean scheduled){
        var w=(ServerLevel)m.level();var s=w.getBlockState(q);var tool=m.headTool();
        int mat=material(s);
        if(mat==0||s.hasBlockEntity()||s.getDestroySpeed(w,q)<0){waitFor(16,40);return;}
        if((mat==2)!=(tool.getItem() instanceof ShovelItem)||mat==1&&!tool.isCorrectToolForDrops(s)){waitFor(13,18);return;}
        int reason=danger(w,q);if(reason!=0){waitFor(reason,35);return;}
        if(!scheduled&&!ready(q,stand))return;
        if(!w.mayInteract(p,q)||!w.getWorldBorder().isWithinBounds(q)||MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(w,q,s,p))
            ||w.getBlockState(q)!=s||danger(w,q)!=0){waitFor(16,30);return;}
        boolean drops=w.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS);
        var loot=Block.getDrops(s,w,q,null,m,tool);
        if(drops&&!Station.fits(p,box,loot)){waitFor(3,30);return;}
        if(!w.destroyBlock(q,false,m)){waitFor(16,30);return;}
        if(s.is(Tags.Blocks.ORES)&&Bond.score(p)<100)Voice.say(m,202);
        if(scheduled)box.site.mined(s,drops?loot.stream().mapToInt(ItemStack::getCount).sum():0);
        if(drops)for(var item:loot)if(!item.isEmpty())Block.popResource(w,q,Station.send(p,box,item,false));
        complete(p,scheduled?6:14);
    }
    private void light(Player p,Panel box,BlockPos q){
        var w=(ServerLevel)m.level();
        var src=Station.port(p,box,Station.SUPPLY);
        int slot=Station.first(src,true);
        if(slot<0){waitFor(15,30);return;}
        if(!ready(q,q))return;
        var torch=Blocks.TORCH.defaultBlockState();
        if(!w.isEmptyBlock(q)||!torch.canSurvive(w,q)||!b.yard.replace(w,p,q,torch)){waitFor(16,30);return;}
        src.extractItem(slot,1,false);complete(p,12);
    }
    private void dig(Player p,Panel box){
        var w=m.level();boolean light=b.order==LIGHT;
        if(!p.mayBuild()||!ForgeEventFactory.getMobGriefingEvent(w,m)){waitFor(16,40);return;}
        for(int i=1;i<=box.length;i++){
            boolean step=box.stairs&&i%3==0;
            var foot=box.getBlockPos().relative(box.heading,i).below(box.stairs?i/3:0);
            if(!w.hasChunkAt(foot)){waitFor(19,40);return;}
            if(w.isOutsideBuildHeight(foot.above(step?2:1))||w.isOutsideBuildHeight(foot.below())||!w.getWorldBorder().isWithinBounds(foot)){waitFor(16,40);return;}
            // The first column is the entry. Leave a usable route back to the controller.
            var floor=w.getBlockState(foot.below());
            if(floor.getFluidState().is(FluidTags.LAVA)||floor.is(Blocks.MAGMA_BLOCK)){waitFor(11,35);return;}
            if(!floor.isFaceSturdy(w,foot.below(),Direction.UP)){waitFor(17,35);return;}
            for(int j=step?2:1;j>=0;j--){
                var q=foot.above(j);var s=w.getBlockState(q);
                if(!s.getFluidState().isEmpty()){waitFor(s.getFluidState().is(FluidTags.LAVA)?11:12,35);return;}
                if(!s.isAir()&&!s.is(Blocks.TORCH)){
                    if(light)waitFor(20,15);else mine(p,box,q,i==1?null:foot.relative(box.heading.getOpposite()).above(step?1:0));
                    return;
                }
            }
            if(light&&i%6==2&&w.isEmptyBlock(foot)){
                int risk=danger(w,foot);
                if(risk!=0)waitFor(risk,40);else light(p,box,foot);
                return;
            }
            if(!light&&m.headTool().getItem() instanceof PickaxeItem){
                for(Direction d:new Direction[]{box.heading.getClockWise(),box.heading.getCounterClockWise()})
                    for(int j=0;j<2;j++){
                        var side=foot.relative(d).above(j);
                        if(w.hasChunkAt(side)&&w.getBlockState(side).is(Tags.Blocks.ORES)
                            &&m.headTool().isCorrectToolForDrops(w.getBlockState(side))){
                            mine(p,box,side,foot);return;
                        }
                    }
            }
        }
        waitFor(14,60);
    }
    void tick(Player p){
        if(!b.canWork(p)){waitFor(5,0);return;}
        if(job(m.headTool())!=b.order&&!(b.order==PROBE&&m.headTool().getItem() instanceof PickaxeItem)){b.yard.takeOff(p);b.order=WAIT;waitFor(9,0);return;}
        if(m.tickCount<next&&b.order!=MARCH)return;
        if(b.order==MARCH){march(p);return;}
        var box=b.panel();if(box==null){waitFor(5,20);return;}
        if(b.order==SORT){
            if(ready(box.getBlockPos(),box.getBlockPos().relative(box.heading))){
                int status=Station.sort(p,box);
                if(status==10)complete(p,15);else waitFor(status,30);
            }
        }else if(box.site.enabled())box.site.work(this,p);
        else if(b.order==BUILD||b.order==PROBE)waitFor(5,30);
        else dig(p,box);
    }
}
