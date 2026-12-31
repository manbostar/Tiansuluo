package dev.tiansuluo;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;

/** Rectangular pens use the two existing route positions, always in the worker's dimension. */
final class Yard {
    static final byte ACTION=-51;
    final Bond bond;
    final TiansuluoEntity mob;
    private BlockPos store,target;
    private LivingEntity enemy;
    private int next,scan,pathAt,deadline,checkAt,hitAt,skipUntil;
    private BlockPos blocked;
    private boolean valid;
    Yard(Bond b){bond=b;mob=b.mob;}
    static int job(ItemStack tool){
        Item item=tool.getItem();
        if(item instanceof HoeItem)return Bond.FARM;
        if(item instanceof PickaxeItem||item instanceof ShovelItem)return Bond.DIG;
        return item instanceof SwordItem?Bond.SENTRY:0;
    }
    static boolean size(BlockPos a,BlockPos b){
        if(a==null||b==null||a.getY()!=b.getY())return false;
        long dx=Math.abs((long)a.getX()-b.getX()),dz=Math.abs((long)a.getZ()-b.getZ());
        return dx>=3&&dx<=18&&dz>=3&&dz<=18;
    }
    static boolean covered(BlockPos a,BlockPos b,BlockPos box){
        return new BlockPos(a.getX(),a.getY(),b.getZ()).distSqr(box)<=1024
            &&new BlockPos(b.getX(),a.getY(),a.getZ()).distSqr(box)<=1024;
    }
    static boolean inside(BlockPos a,BlockPos b,BlockPos p){
        return p.getX()>Math.min(a.getX(),b.getX())&&p.getX()<Math.max(a.getX(),b.getX())
            &&p.getZ()>Math.min(a.getZ(),b.getZ())&&p.getZ()<Math.max(a.getZ(),b.getZ())
            &&Math.abs(p.getY()-a.getY())<=1;
    }
    private static boolean edge(Level w,BlockPos p,boolean side,boolean corner){
        if(!w.hasChunkAt(p)||!w.getWorldBorder().isWithinBounds(p))return false;
        BlockState state=w.getBlockState(p);
        return state.getBlock() instanceof FenceBlock || (!corner&&state.getBlock() instanceof FenceGateBlock
            &&!state.getValue(FenceGateBlock.OPEN)
            &&state.getValue(FenceGateBlock.FACING).getAxis()==(side?Direction.Axis.X:Direction.Axis.Z));
    }
    static boolean closed(Level w,BlockPos a,BlockPos b){
        if(!size(a,b))return false;
        int x0=Math.min(a.getX(),b.getX()),x1=Math.max(a.getX(),b.getX()),z0=Math.min(a.getZ(),b.getZ()),z1=Math.max(a.getZ(),b.getZ()),y=a.getY();
        for(int x=x0;x<=x1;x++)if(!edge(w,new BlockPos(x,y,z0),false,x==x0||x==x1)
            ||!edge(w,new BlockPos(x,y,z1),false,x==x0||x==x1))return false;
        for(int z=z0+1;z<z1;z++)if(!edge(w,new BlockPos(x0,y,z),true,false)||!edge(w,new BlockPos(x1,y,z),true,false))return false;
        return true;
    }
    boolean check(){
        if(!size(bond.from,bond.to)||!inside(bond.from,bond.to,mob.blockPosition()))return false;
        if(mob.tickCount>=checkAt){
            valid=closed(mob.level(),bond.from,bond.to);checkAt=mob.tickCount+8;
        }
        return valid;
    }
    private void clear(){
        target=null;enemy=null;hitAt=0;pathAt=0;mob.getNavigation().stop();
    }
    void equip(Player p,BlockPos barrel){
        clear();blocked=null;scan=next=checkAt=0;valid=false;store=barrel;
        mob.headTool(p.getOffhandItem().split(1));
    }
    void takeOff(Player p){
        if(mob.headTool().isEmpty())return;
        ItemStack tool=mob.headTool().copy();mob.headTool(ItemStack.EMPTY);clear();store=null;
        if(p!=null&&p.isAlive())p.getInventory().placeItemBackInInventory(tool);
        else mob.spawnAtLocation(tool);
    }
    void save(CompoundTag tag){
        tag.put("HeadTool",mob.headTool().save(new CompoundTag()));
        if(store!=null)tag.putLong("Store",store.asLong());
    }
    void read(CompoundTag tag){
        mob.headTool(ItemStack.of(tag.getCompound("HeadTool")));
        store=tag.contains("Store")?BlockPos.of(tag.getLong("Store")):null;
        if(mob.headTool().isEmpty()&&bond.order!=Bond.SORT)bond.order=Bond.WAIT;
    }
    private boolean inside(BlockPos pos){return inside(bond.from,bond.to,pos);}
    static Block crop(ItemStack s){
        if(s.is(Items.WHEAT_SEEDS))return Blocks.WHEAT;
        if(s.is(Items.CARROT))return Blocks.CARROTS;
        if(s.is(Items.POTATO))return Blocks.POTATOES;
        if(s.is(Items.BEETROOT_SEEDS))return Blocks.BEETROOTS;
        return null;
    }
    private int seed(BarrelBlockEntity barrel){
        if(barrel!=null)for(int i=0;i<barrel.getContainerSize();i++)if(crop(barrel.getItem(i))!=null)return i;
        return -1;
    }
    private boolean goal(BlockPos pos,boolean seeds){
        var state=mob.level().getBlockState(pos);
        if(state.hasBlockEntity()||!state.getFluidState().isEmpty())return false;
        if(bond.order==Bond.FARM){
            if(ForageGoal.ripe(state))return true;
            if(!state.isAir())return false;
            var ground=mob.level().getBlockState(pos.below());
            return ground.is(Blocks.DIRT)||ground.is(Blocks.GRASS_BLOCK)||(seeds&&ground.is(Blocks.FARMLAND));
        }
        if(state.getDestroySpeed(mob.level(),pos)<0)return false;
        if(mob.headTool().getItem() instanceof ShovelItem)
            return state.is(Blocks.DIRT)||state.is(Blocks.SAND)||state.is(Blocks.GRAVEL)||state.is(Blocks.CLAY)||state.is(Blocks.GRASS_BLOCK);
        return (state.is(BlockTags.BASE_STONE_OVERWORLD)||state.is(net.minecraftforge.common.Tags.Blocks.ORES)
             ||state.is(Blocks.COBBLESTONE)||state.is(Blocks.COBBLED_DEEPSLATE))
             &&mob.headTool().isCorrectToolForDrops(state);
    }
    private boolean enemy(LivingEntity e,Player p){
        return e instanceof Enemy && e.isAlive()&&e.level()==mob.level()&&!e.isAlliedTo(p)&&!e.isAlliedTo(mob)
            &&inside(e.blockPosition())&&!(e instanceof Player)&&mob.hasLineOfSight(e);
    }
    private void find(Player p,BarrelBlockEntity barrel){
        BlockPos a=bond.from,b=bond.to;
        if(bond.order==Bond.SENTRY){
            enemy=mob.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(0,2,0),e->enemy(e,p))
                .stream().min(Comparator.comparingDouble(e->mob.distanceToSqr(e))).orElse(null);
            if(enemy!=null)target=enemy.blockPosition();
            return;
        }
        int x0=Math.min(a.getX(),b.getX())+1,z0=Math.min(a.getZ(),b.getZ())+1;
        int width=Math.abs(a.getX()-b.getX())-1,length=Math.abs(a.getZ()-b.getZ())-1;
        int count=width*length*(bond.order==Bond.DIG?2:1);
        boolean seeds=seed(barrel)>=0||bond.order==Bond.FARM&&bond.control!=null&&Station.first(Station.port(p,bond.panel(),Station.SUPPLY),false)>=0;
        BlockPos best=null;
        double score=Double.POSITIVE_INFINITY;
        for(int i=0;i<count;i++){
            int n=(scan+i)%count;
            BlockPos pos=new BlockPos(x0+n%width,a.getY()+n/(width*length),z0+n/width%length);
            if(pos.equals(blocked)&&mob.tickCount<skipUntil||!goal(pos,seeds))continue;
            double cost=pos.distToCenterSqr(mob.position());
            if(bond.order==Bond.FARM&&ForageGoal.ripe(mob.level().getBlockState(pos)))cost-=400;
            if(cost<score){score=cost;best=pos;}
        }
        scan=(scan+1)%count;
        if(best!=null){target=best;return;}
        if(!seeds&&bond.order==Bond.FARM)bond.status=8;
    }
    boolean visible(BlockPos pos){return visible(pos,.5);}
    boolean visible(BlockPos pos,double height){
        Vec3 aim=Vec3.atBottomCenterOf(pos).add(0,height,0);
        var ray=mob.level().clip(new ClipContext(mob.getEyePosition(),aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mob));
        return ray.getType()==HitResult.Type.MISS||ray.getBlockPos().equals(pos);
    }
    private void deposit(ServerLevel w,BlockPos pos,BarrelBlockEntity barrel,ItemStack drop){
        if(barrel!=null)while(!drop.isEmpty()){
            int slot=Porter.slot(barrel,drop);if(slot<0)break;
            var existing=barrel.getItem(slot).copy();
            int limit=Math.min(barrel.getMaxStackSize(),drop.getMaxStackSize())-existing.getCount();
            if(limit<=0)break;
            if(existing.isEmpty())existing=drop.split(limit);
            else {int n=Math.min(drop.getCount(),limit);existing.grow(n);drop.shrink(n);}
            barrel.setItem(slot,existing);barrel.setChanged();
        }
        if(!drop.isEmpty())Block.popResource(w,pos,drop);
    }
    boolean replace(ServerLevel w,Player p,BlockPos pos,BlockState state){
        if(!w.mayInteract(p,pos)||!w.getWorldBorder().isWithinBounds(pos))return false;
        var snapshot=BlockSnapshot.create(w.dimension(),w,pos);
        if(!w.setBlock(pos,state,2))return false;
        if(ForgeEventFactory.onBlockPlace(p,snapshot,Direction.UP)){
            snapshot.restore(true,false);return false;
        }
        w.updateNeighborsAt(pos,state.getBlock());return true;
    }
    private boolean work(ServerLevel w,Player p,BarrelBlockEntity barrel){
        var pos=target;
        if(bond.order==Bond.SENTRY){
            if(enemy==null||!enemy(enemy,p)||mob.distanceToSqr(enemy)>3.24)return false;
            float damage=2+((SwordItem)mob.headTool().getItem()).getDamage();
            return enemy.hurt(w.damageSources().mobAttack(mob),damage);
        }
        int seed=seed(barrel);
        var box=bond.panel();
        var supplies=box!=null&&seed<0&&bond.order==Bond.FARM?Station.port(p,box,Station.SUPPLY):null;
        int slot=Station.first(supplies,false);
        if(!p.mayBuild()||!goal(pos,seed>=0||slot>=0)||(!visible(pos)&&!(bond.order==Bond.FARM&&ForageGoal.ripe(w.getBlockState(pos))&&mob.skills.crop(pos)))||!w.mayInteract(p,pos)||!ForgeEventFactory.getMobGriefingEvent(w,mob))return false;
        var state=w.getBlockState(pos);
        if(state.isAir()){
            if(!w.getBlockState(pos.below()).is(Blocks.FARMLAND)){
                if(!replace(w,p,pos.below(),Blocks.FARMLAND.defaultBlockState()))return false;
                mob.playSound(SoundEvents.HOE_TILL,.6f,1);return true;
            }
            if(seed<0&&slot<0)return false;
            var plant=crop(seed>=0?barrel.getItem(seed):supplies.getStackInSlot(slot)).defaultBlockState();
            if(!plant.canSurvive(w,pos)||!replace(w,p,pos,plant))return false;
            if(seed>=0){barrel.removeItem(seed,1);barrel.setChanged();}else supplies.extractItem(slot,1,false);
            mob.playSound(SoundEvents.CROP_PLANTED,.6f,1);return true;
        }
        var event=new BlockEvent.BreakEvent(w,pos,state,p);
        if(MinecraftForge.EVENT_BUS.post(event)||w.getBlockState(pos)!=state)return false;
        boolean harvest=bond.order==Bond.FARM;
        var tool=mob.headTool();
        List<ItemStack> loot=Block.getDrops(state,w,pos,null,mob,tool);
        if(!harvest&&Crew.danger(w,pos)!=0){bond.status=Crew.danger(w,pos);return false;}
        if(box!=null&&barrel==null&&!Station.fits(p,box,loot)){bond.status=3;return false;}
        if(!w.destroyBlock(pos,false,mob))return false;
        if(harvest){
            for(ItemStack drop:loot)if(crop(drop)==state.getBlock() && !drop.isEmpty()){
                var fresh=state.getBlock().defaultBlockState();
                if(w.isEmptyBlock(pos)&&fresh.canSurvive(w,pos)&&replace(w,p,pos,fresh))drop.shrink(1);
                break;
            }
        }
        if(w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS))
            for(var drop:loot)if(!drop.isEmpty())deposit(w,pos,barrel,box!=null&&barrel==null?Station.send(p,box,drop,false):drop);
        return true;
    }
    private void skip(int now){
        blocked=target;skipUntil=now+90;clear();next=now+12;if(bond.status!=3&&bond.status<11)bond.status=4;
    }
    void tick(Player p){
        if(!bond.canWork(p)||p==null){clear();bond.status=5;return;}
        if(!check()){clear();bond.status=6;return;}
        if(job(mob.headTool())!=bond.order){clear();bond.order=Bond.WAIT;bond.status=9;takeOff(p);return;}
        int now=mob.tickCount;
        if(now<next)return;
        ServerLevel w=(ServerLevel)mob.level();
        BarrelBlockEntity barrel=null;
        if(store!=null&&(target==null||hitAt>0&&now>=hitAt)){
            if(!inside(store)||!BondTools.accessible(p,store)){clear();bond.status=4;next=now+40;return;}
            barrel=(BarrelBlockEntity)w.getBlockEntity(store);
        }
        if(target==null){
            bond.status=7;find(p,barrel);
            if(target==null){next=now+(bond.order==Bond.SENTRY?10:35);return;}
            deadline=now+160;
        }
        if(now>=deadline){skip(now);return;}
        if(enemy!=null){
            if(!enemy(enemy,p)){clear();return;}
            mob.skills.pull(enemy);target=enemy.blockPosition();
        }
        mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
        boolean lick=bond.order==Bond.FARM && ForageGoal.ripe(w.getBlockState(target)) && mob.skills.crop(target);
        if(!lick && (!target.closerToCenterThan(mob.position(),1.85)||!visible(target))){
            hitAt=0;
            if(now>=pathAt&&mob.onGround()){
                var path=mob.getNavigation().createPath(target,1);
                if(path==null||!path.canReach()){skip(now);return;}
                for(int i=0;i<path.getNodeCount();i++)if(!inside(path.getNodePos(i))){skip(now);return;}
                mob.getNavigation().moveTo(path,1.18);pathAt=now+12;
            }
            return;
        }
        mob.getNavigation().stop();bond.status=10;
        var delta=Vec3.atCenterOf(target).subtract(mob.position());
        if(delta.horizontalDistanceSqr()>.05){
            float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);
        }
        if(hitAt==0){if(lick)mob.lick(Vec3.atCenterOf(target));mob.expressions.show(mob,TiansuluoEntity.Face.FOCUS,22);w.broadcastEntityEvent(mob,ACTION);hitAt=now+5;return;}
        if(now<hitAt)return;
        boolean fast=bond.braced()&&bond.power()==15;
        if(!closed(w,bond.from,bond.to)){
            valid=false;clear();bond.status=6;return;
        }
        if(work(w,p,barrel)){
            var tool=mob.headTool().copy();
            tool.hurtAndBreak(1,mob,e->e.playSound(SoundEvents.ITEM_BREAK,.65f,1));
            mob.headTool(tool);bond.overload=fast;bond.completed(p);
            if(tool.isEmpty()){bond.order=Bond.WAIT;bond.status=9;}
        }else {skip(now);return;}
        clear();next=now+(fast?7:bond.order==Bond.DIG?23:15);
    }
}
