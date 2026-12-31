package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import static dev.tiansuluo.Bond.*;
import static dev.tiansuluo.BondTools.Panel;

/** One foreman per controller. Only the open face is scheduled; the world is the inspection record. */
final class Tunnel {
    static final int CAP=16;
    static final int[] WIDTH={1,3,5,9}, HEIGHT={2,3,5,5};
    private static final Block[] LINING={null,Blocks.STONE,Blocks.COBBLESTONE,Blocks.STONE_BRICKS,Blocks.BRICKS};
    private static final TicketType<BlockPos> SITE=TicketType.create("tiansuluo_work",Comparator.<BlockPos>naturalOrder(),60);
    final Panel box;
    int section,trim,done,elapsed,dug,placed,ores,items,lamps,fault,missing;
    boolean ice,light;
    final int[] rows=new int[5];
    private record Task(BlockPos pos,BlockState was,int role,Block put,int lane){}
    private record Claim(UUID worker,long expires){}
    private final List<Task> jobs=new ArrayList<>();
    private final Map<BlockPos,Claim> claims=new HashMap<>();
    private int hazard,staff,idle,lastCount;
    private BlockPos rally;
    private long ticketAt,scanAt;
    Tunnel(Panel panel){box=panel;}
    static boolean brick(ItemStack item){
        return item.is(Items.STONE)||item.is(Items.COBBLESTONE)||item.is(Items.STONE_BRICKS)
            ||item.is(Items.BRICKS)||item.is(Items.BLUE_ICE);
    }
    boolean enabled(){return !box.stairs&&(section!=0||box.length>32||ice||trim>0||light);}
    int width(){return WIDTH[section];}
    int height(){return HEIGHT[section];}
    void reset(boolean clear){
        jobs.clear();claims.clear();Arrays.fill(rows,0);scanAt=ticketAt=0;
        done=elapsed=hazard=fault=missing=idle=0;
        if(clear)dug=placed=ores=items=lamps=0;
    }
    void save(CompoundTag t){
        t.putInt("Section",section);t.putInt("Lining",trim);t.putBoolean("IceLane",ice);t.putBoolean("Lamps",light);
        if(rally!=null)t.putLong("Rally",rally.asLong());
        t.putIntArray("Survey",new int[]{done,elapsed,dug,placed,ores,items,lamps});
    }
    void load(CompoundTag t){
        reset(true);section=Mth.clamp(t.getInt("Section"),0,3);trim=Mth.clamp(t.getInt("Lining"),0,4);
        ice=t.getBoolean("IceLane");light=t.getBoolean("Lamps");
        rally=t.contains("Rally")?BlockPos.of(t.getLong("Rally")):null;
        if(rally!=null&&rally.distSqr(box.getBlockPos())>270*270)rally=null;
        int[] a=t.getIntArray("Survey");
        if(a.length==7){done=Mth.clamp(a[0],0,box.length);elapsed=a[1];dug=a[2];placed=a[3];ores=a[4];items=a[5];lamps=a[6];}
    }
    private BlockPos at(int distance,int x,int y){
        return box.getBlockPos().relative(box.heading,distance).relative(box.heading.getClockWise(),x).above(y);
    }
    private boolean has(int role){return (staff&(1<<role))!=0;}
    void tick(ServerLevel w){
        if(!enabled()||done>=box.length||box.owner==null||box.bound.isEmpty())return;
        if(box.power()==0){jobs.clear();claims.clear();return;}
        Player p=w.getPlayerByUUID(box.owner);
        if(p==null||p.isSpectator()||!p.isAlive())return;
        long now=w.getGameTime();
        if(now>=ticketAt){
            if(box.paused.containsAll(box.bound))return;
            // A rolling 3x3 entity-ticking window. No saved forced chunks.
            w.getChunkSource().addRegionTicket(SITE,new ChunkPos(at(Math.max(0,done-4),0,0)),3,box.getBlockPos());
            // After reinspection or a plan change let the crew walk back from its last work face.
            if(rally!=null&&rally.distSqr(at(done,0,0))>144)
                w.getChunkSource().addRegionTicket(SITE,new ChunkPos(rally),3,box.getBlockPos());
            ticketAt=now+20;
        }
        if(now<scanAt)return;
        scanAt=now+4;
        staff=0;
        BlockPos tail=null;
        BlockPos face=at(done,0,0);
        for(UUID id:box.bound)if(w.getEntity(id) instanceof TiansuluoEntity m&&box.key.equals(m.bond.controlKey)
            &&m.bond.inPassage()&&m.bond.canWork(p)&&m.bond.calm()){
            staff|=1<<(m.headTool().getItem() instanceof ShovelItem?11:m.bond.order);
            if(tail==null||m.blockPosition().distSqr(face)>tail.distSqr(face))tail=m.blockPosition();
        }
        if(tail!=null&&tail.distSqr(box.getBlockPos())<270*270)rally=tail;
        if(staff==0){fault=5;jobs.clear();claims.clear();return;}
        claims.values().removeIf(c->c.expires<=now||box.paused.contains(c.worker));
        scan(w);
        if(hazard!=0){fault=hazard;jobs.clear();claims.clear();return;}
        if(jobs.isEmpty()){
            // Do not race past the slowest worker on an already open stretch.
            if(tail!=null&&tail.distSqr(face)>144){fault=20;elapsed+=4;return;}
            done++;elapsed+=4;idle=0;claims.clear();fault=done==box.length?14:0;
            if(done==box.length && width()>=5 && box.length>=64){
                Milestones.award(p,"tunnel");
                if(width()==9 && box.length==256) Milestones.award(p,"grand");
            }
            box.setChanged();return;
        }
        fault=0;
        for(Task task:jobs){
            if(!has(task.role)){
                fault=switch(task.role){case LIGHT->23;case BUILD->22;case 11->25;case PROBE->26;default->24;};
                break;
            }
        }
        if(fault==0)for(UUID id:box.bound)if(w.getEntity(id) instanceof TiansuluoEntity m&&m.bond.inPassage()
            &&m.bond.canWork(p)&&switch(m.bond.status){case 3,4,9,13,15,16,21->true;default->false;}){
            fault=m.bond.status;break;
        }
        int count=dug+placed+lamps;
        idle=lastCount==count?idle+4:0;lastCount=count;
        if(fault==0&&idle>120)fault=4;
        if(fault==0)elapsed+=4;
    }
    private void scan(ServerLevel w){
        jobs.clear();Arrays.fill(rows,0);hazard=missing=0;
        int half=width()/2,h=height(),n=done+1;
        for(int x=-half-1;x<=half+1;x++){
            BlockPos q=at(n,x,0);
            if(!w.hasChunkAt(q)){hazard=19;return;}
            if(!w.getWorldBorder().isWithinBounds(q)||w.isOutsideBuildHeight(q.below())||w.isOutsideBuildHeight(q.above(h))){hazard=16;return;}
        }
        for(int x=-half;x<=half;x++)for(int y=0;y<h;y++){
            BlockPos q=at(n,x,y);var s=w.getBlockState(q);
            if(s.isAir()||s.is(Blocks.TORCH))continue;
            rows[y]|=1<<(x+half);missing++;
            remove(w,q,s,x,TUNNEL);
        }
        if(missing>0||hazard!=0)return;
        for(int x=-half;x<=half;x++){
            surface(w,at(n,x,-1),x,true,ice&&Math.abs(x)<=1?Blocks.BLUE_ICE:LINING[trim]);
            surface(w,at(n,x,h),x,false,LINING[trim]);
        }
        for(int side:new int[]{-1,1})for(int y=0;y<h;y++)
            surface(w,at(n,side*(half+1),y),side*half,false,LINING[trim]);
        if((light||has(LIGHT))&&n%6==2&&jobs.isEmpty()&&hazard==0){
            lamp(w,n,-half);
            if(half>=4)lamp(w,n,half);
        }
    }
    private void lamp(ServerLevel w,int n,int lane){
        var q=at(n,lane,0);
        if(w.isEmptyBlock(q))jobs.add(new Task(q,w.getBlockState(q),LIGHT,Blocks.TORCH,lane));
    }
    private boolean unsafe(BlockState s){
        if(s.is(Blocks.MAGMA_BLOCK)||s.getFluidState().is(FluidTags.LAVA)){hazard=11;return true;}
        if(!s.getFluidState().isEmpty()||s.is(Blocks.FIRE)){hazard=12;return true;}
        return false;
    }
    private void surface(ServerLevel w,BlockPos q,int x,boolean floor,Block wanted){
        var s=w.getBlockState(q);
        if(unsafe(s)||wanted!=null&&s.is(wanted))return;
        if(q.getY()>=box.getBlockPos().getY()+height()&&s.getBlock() instanceof FallingBlock){hazard=12;return;}
        boolean vein=s.is(Tags.Blocks.ORES)&&has(PROBE);
        if(wanted==null&&!vein){
            if(!floor||s.isFaceSturdy(w,q,Direction.UP))return;
            if(!has(BUILD)){hazard=17;return;}
            wanted=Blocks.COBBLESTONE;
        }
        if(vein&&floor&&wanted==null&&!has(BUILD)){hazard=22;return;}
        if(wanted!=null&&!has(BUILD)){hazard=22;return;}
        if(!s.isAir())remove(w,q,s,x,vein?PROBE:TUNNEL);
        else if(wanted!=null)jobs.add(new Task(q,s,BUILD,wanted,x));
    }
    private void remove(ServerLevel w,BlockPos q,BlockState s,int x,int role){
        if(unsafe(s))return;
        int mat=Crew.material(s);
        if(mat==0||s.hasBlockEntity()||s.getDestroySpeed(w,q)<0){hazard=16;return;}
        int risk=Crew.danger(w,q);
        if(risk!=0){hazard=risk;return;}
        jobs.add(new Task(q,s,mat==2?11:role,null,x));
    }
    private Task choose(Crew c,ServerLevel w,int role){
        var m=c.m;long now=w.getGameTime();
        Task best=null;double low=Double.MAX_VALUE;
        int lane=Math.floorMod(m.getId(),width())-width()/2;
        for(var t:jobs){
            if(t.role!=role||!w.hasChunkAt(t.pos)||w.getBlockState(t.pos)!=t.was)continue;
            var claim=claims.get(t.pos);
            if(claim!=null&&claim.expires>now&&!claim.worker.equals(m.getUUID()))continue;
            if(t.put==null&&role!=11&&!m.headTool().isCorrectToolForDrops(t.was)){c.b.status=13;continue;}
            if(t.pos.equals(c.focus)){best=t;break;}
            double cost=2*Math.abs(lane-t.lane)+Vec3.atCenterOf(t.pos).subtract(m.position()).horizontalDistanceSqr();
            if(cost<low){low=cost;best=t;}
        }
        if(best!=null)claims.put(best.pos,new Claim(m.getUUID(),now+12));
        return best;
    }
    void work(Crew c,Player p){
        var m=c.m;var w=(ServerLevel)m.level();
        if(box.power()==0){c.waitFor(5,10);return;}
        if(done>=box.length){c.waitFor(14,30);return;}
        if(hazard!=0){c.waitFor(hazard,8);return;}
        if(!p.mayBuild()||!ForgeEventFactory.getMobGriefingEvent(w,m)){c.waitFor(16,35);return;}
        int role=m.headTool().getItem() instanceof ShovelItem?11:c.b.order;
        c.b.status=7;
        Task t=choose(c,w,role);
        if(t==null){
            if(c.b.status==13){c.waitFor(13,12);return;}
            int lane=Math.floorMod(m.getId(),width())-width()/2;
            if(m.distanceToSqr(Vec3.atCenterOf(at(Math.max(0,done-1),lane,0)))>6.25&&(done>1||m.distanceToSqr(Vec3.atCenterOf(box.getBlockPos()))>36))
                walk(c,at(Math.max(1,done-1),lane,0));
            else c.waitFor(7,3);
            return;
        }
        if(!t.pos.equals(c.focus)){c.focus=t.pos;c.hit=0;}
        Vec3 target=Vec3.atCenterOf(t.pos);
        if(target.subtract(m.position()).horizontalDistanceSqr()>10.24||Math.abs(m.getY()-box.getBlockPos().getY())>2.25){
            // The first row can still be solid. Approach from beside the ports instead.
            int side=t.lane<0?-1:1;
            walk(c,done==0?at(0,side*Math.max(2,Math.abs(t.lane)),0):at(done,t.lane,0));
            return;
        }
        m.getNavigation().stop();c.face(target);c.b.status=10;
        if(c.hit==0){
            c.hit=m.tickCount+5;m.expressions.show(m,TiansuluoEntity.Face.FOCUS,18);
            w.broadcastEntityEvent(m,Yard.ACTION);return;
        }
        if(m.tickCount<c.hit)return;
        claims.remove(t.pos);
        if(t.put==null)c.mine(p,box,t.pos,null,true);
        else place(c,p,w,t);
    }
    private void walk(Crew c,BlockPos dest){
        var m=c.m;c.b.status=20;c.hit=0;
        if(m.tickCount<c.pathAt)return;
        c.pathAt=m.tickCount+10;
        if(m.distanceToSqr(Vec3.atCenterOf(dest))>144)
            dest=BlockPos.containing(m.position().add(Vec3.atCenterOf(dest).subtract(m.position()).normalize().scale(10)));
        var path=m.getNavigation().createPath(dest,0);
        if(path==null||!path.canReach()&&path.getNodeCount()<=1){
            if(c.focus!=null)claims.remove(c.focus);
            c.waitFor(4,14);return;
        }
        for(int i=0;i<path.getNodeCount();i++){
            BlockPos q=path.getNodePos(i);
            if(!m.level().hasChunkAt(q)||m.level().getFluidState(q).is(FluidTags.LAVA)||Crew.danger(m.level(),q)==11){
                c.waitFor(11,20);return;
            }
        }
        m.getNavigation().moveTo(path,1.24);
    }
    private void place(Crew c,Player p,ServerLevel w,Task t){
        var state=t.put.defaultBlockState();
        int danger=Crew.danger(w,t.pos);
        if(danger!=0){c.waitFor(danger,20);hazard=danger;return;}
        if(!w.isEmptyBlock(t.pos)||!state.canSurvive(w,t.pos)||!w.isUnobstructed(state,t.pos,net.minecraft.world.phys.shapes.CollisionContext.empty())){
            c.waitFor(16,12);return;
        }
        for(int port:new int[]{Station.SUPPLY,Station.ROCK}){
            var src=Station.port(p,box,port);
            if(src==null)continue;
            for(int i=0;i<src.getSlots();i++){
                if(!src.getStackInSlot(i).is(t.put.asItem()))continue;
                ItemStack unit=src.extractItem(i,1,false);
                if(unit.isEmpty())continue;
                if(!c.b.yard.replace(w,p,t.pos,state)){
                    Block.popResource(w,box.getBlockPos().above(),src.insertItem(i,unit,false));c.waitFor(16,30);return;
                }
                if(t.role==LIGHT)lamps++;else placed++;
                box.setChanged();c.complete(p,6);return;
            }
        }
        c.waitFor(t.role==LIGHT?15:21,15);
    }
    void mined(BlockState s,int count){
        dug++;items+=count;if(s.is(Tags.Blocks.ORES))ores++;box.setChanged();
    }
    int pending(){return jobs.size();}
}
