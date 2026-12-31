package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.tiansuluo.Abbey.*;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class Manor {
    private static BarrelBlockEntity store(ServerLevel w,Mob m){
        var p=at(m,-6,-6);
        return w.hasChunkAt(p)&&w.getBlockEntity(p) instanceof BarrelBlockEntity b?b:null;
    }
    private static void gate(ServerLevel w,Mob m,int x,int z,boolean open){
        var pos=at(m,x,z);
        if(!w.hasChunkAt(pos))return;
        var state=w.getBlockState(pos);
        var key=BlockStateProperties.OPEN;
        if(state.getBlock() instanceof FenceGateBlock&&state.getValue(key)!=open)
            w.setBlockAndUpdate(pos,state.setValue(key,open));
    }
    static void check(ServerLevel w,Mob m){
        var t=site(w,center(m),false);
        boolean worker=m instanceof Villager||m instanceof TiansuluoEntity a&&a.marine()==13;
        if(t.getBoolean("Revolt")&&!t.getBoolean("Won")&&m instanceof TiansuluoEntity a){
            if(a.marine()==10){
                unload(a);a.getNavigation().stop();return;
            }
            if(a.marine()==1||a.marine()==6||a.marine()==7||a.marine()==5){
                if(Uprising.rebel(a))return;
                data(a).putBoolean("Rebel",true);a.setTarget(null);a.setCustomName(msg("ally"));
            }
        }
        if(worker?t.getBoolean("Freed"):t.getBoolean("Won")){
            if(m instanceof TiansuluoEntity a){
                unload(a);
                if(!worker&&!Uprising.rebel(a)){a.standDown(w);return;}
                if(Uprising.rebel(a))Voice.say(a,182);
                if(worker&&!t.getBoolean("Revolt"))Voice.say(a,157);
                a.enlist(null,0);a.setTarget(null);
                if(worker&&t.hasUUID("Rescuer")&&w.getPlayerByUUID(t.getUUID("Rescuer")) !=null)
                    a.bond.adjust(w.getPlayerByUUID(t.getUUID("Rescuer")),35);
            }else{
                m.setNoAi(false);m.setCustomName(null);
            }
            m.getNavigation().stop();
            m.getPersistentData().remove("FloatingCotton");
            w.sendParticles(ParticleTypes.HAPPY_VILLAGER,m.getX(),m.getY(.9),m.getZ(),6,.2,.25,.2,0);
            return;
        }
        if(m instanceof Villager v)row(w,v);
        if(m instanceof TiansuluoEntity a&&a.marine()==12){
            boolean open=t.getBoolean("Freed")||w.getDayTime()%24000>=5800&&w.getDayTime()%24000<6200&&a.getTarget()==null;
            if(!t.contains("Open")||open!=t.getBoolean("Open")){
                site(w,center(m)).putBoolean("Open",open);
                for(int x=-1;x<=1;x++)gate(w,a,x,16,open);
                a.playSound(SoundEvents.BELL_BLOCK,.6f,.85f);
            }
        }
    }
    @SubscribeEvent public static void free(PlayerInteractEvent.RightClickBlock e){
        var p=e.getEntity();
        if(!(e.getLevel() instanceof ServerLevel w)||p.isSpectator()||!e.getItemStack().is(Tiansuluo.DEED.get()))return;
        var post=e.getPos();
        if(!w.getBlockState(post).is(Blocks.BELL))return;
        var crew=w.getEntitiesOfClass(Mob.class,new AABB(post).inflate(30),m->kind(m)==3&&center(m).equals(post));
        if(crew.isEmpty())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        var t=site(w,post);
        if(t.getBoolean("Freed"))return;
        if(!p.isCreative())e.getItemStack().shrink(1);
        liberate(w,p,post,crew);
    }
    static void open(ServerLevel w,Mob actor){
        gate(w,actor,-14,-6,true);
        for(int i=-1;i<=1;i++)gate(w,actor,i,16,true);
    }
    static void liberate(ServerLevel w,Player p,BlockPos post,java.util.List<Mob> crew){
        var t=site(w,post);
        t.putBoolean("Freed",true);t.putUUID("Rescuer",p.getUUID());
        open(w,crew.get(0));
        for(var m:crew)if(!(m instanceof BigTiansuluoEntity))check(w,m);
        Milestones.award(p,t.getBoolean("Revolt")?"revolt":"liberate");Bond.change(p,-12);
        p.displayClientMessage(msg("freed"),false);
    }
    private static boolean harvest(ServerLevel w,BlockPos p){
        var crop=w.getBlockState(p);
        if(!crop.is(Blocks.WHEAT)||crop.getValue(CropBlock.AGE)<7||!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return false;
        return w.setBlockAndUpdate(p,crop.setValue(CropBlock.AGE,0));
    }
    // Villagers walk a single marked row. Their ordinary brain resumes on release.
    private static void row(ServerLevel w,Villager v){
        if(!w.isDay())return;
        var d=data(v);
        int lane=d.getInt("Lane"),z=3+d.getInt("Row")%7;
        var p=at(v,lane,z);
        if(!w.hasChunkAt(p))return;
        Vec3 dir=Vec3.atBottomCenterOf(p).subtract(v.position()).multiply(1,0,1);
        if(dir.lengthSqr()>1){
            v.setYRot((float)Math.toDegrees(Math.atan2(-dir.x,dir.z)));
            v.setDeltaMovement(dir.normalize().scale(.09));
            return;
        }
        v.setDeltaMovement(Vec3.ZERO);
        if(harvest(w,p))Block.popResource(w,p,new ItemStack(Items.WHEAT));
        d.putInt("Row",(z-2)%7);
    }
    static void unload(TiansuluoEntity a){
        if(!a.parcel().isEmpty()){
            a.spawnAtLocation(a.parcel().copy());a.parcel(ItemStack.EMPTY);
        }
    }
    static void work(ServerLevel w,TiansuluoEntity a){
        var d=location(a);
        var bin=store(w,a);
        boolean claimed=Uprising.contract(a);
        if(claimed&&(bin==null||!BondTools.accessible(a.bond.player(),bin.getBlockPos())))return;
        if(bin==null||!w.isDay())return;
        if(!a.parcel().isEmpty()){
            if(!walk(a,at(a,-6,-5),1.18))return;
            var cargo=a.parcel();
            for(int i=0;i<bin.getContainerSize();i++){
                var s=bin.getItem(i);
                if(s.isEmpty())bin.setItem(i,cargo.copy());
                else if(ItemStack.isSameItemSameTags(s,cargo)&&s.getCount()+cargo.getCount()<=s.getMaxStackSize())s.grow(cargo.getCount());
                else continue;
                bin.setChanged();a.parcel(ItemStack.EMPTY);if(claimed)a.bond.completed();return;
            }
            return;
        }
        int lane=d.getInt("Lane");
        if(lane==-5){
            var items=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(at(a,-16,2),at(a,9,10).above(2)),i->i.getItem().is(Items.WHEAT)&&!i.hasPickUpDelay());
            if(items.isEmpty())return;
            var item=items.get(0);
            if(walk(a,item.blockPosition(),1.25)){
                a.parcel(item.getItem().copy());item.discard();
            }
            return;
        }
        for(int i=0;i<4;i++){
            int n=d.getInt("Next")%42;
            var pos=at(a,lane+n%6,3+n/6);
            if(!w.hasChunkAt(pos))return;
            var crop=w.getBlockState(pos);
            if(crop.is(Blocks.WHEAT)&&crop.getValue(CropBlock.AGE)==7){
                if(!walk(a,pos,1.2))return;
                if((!claimed||w.mayInteract(a.bond.player(),pos))&&harvest(w,pos)){
                    if(!claimed&&a.getRandom().nextInt(8)==0)Voice.say(a,178);
                    a.parcel(new ItemStack(Items.WHEAT));
                    w.broadcastEntityEvent(a,Yard.ACTION);
                }
            }
            d.putInt("Next",(n+1)%42);
            if(!a.parcel().isEmpty())return;
        }
    }
    static void deliver(ServerLevel w,TiansuluoEntity a){
        if(!a.parcel().isEmpty()&&a.tickCount%80<2)Voice.say(a,172);
        var d=data(a);
        var boss=w.getEntitiesOfClass(BigTiansuluoEntity.class,new AABB(a.post).inflate(28),
            b->b.isAlive()&&b.watch!=null&&b.watch.bell.equals(a.post)).stream().findFirst().orElse(null);
        if(boss==null||data(boss).getBoolean("Charge")){
            unload(a);return;
        }
        if(d.getLong("Rest")>w.getGameTime())return;
        if(a.parcel().isEmpty()){
            if(boss.getHealth()>=boss.getMaxHealth()||!walk(a,at(a,-6,-5),1.25))return;
            var bin=store(w,a);
            if(bin!=null)for(int i=0;i<bin.getContainerSize();i++)if(bin.getItem(i).is(Items.WHEAT)){
                a.parcel(bin.removeItem(i,1));break;
            }
        }else if(walk(a,boss.blockPosition(),1.28)&&a.hasLineOfSight(boss)){
            boss.heal(9);a.parcel(ItemStack.EMPTY);
            boss.playSound(SoundEvents.PLAYER_BURP,.9f,.65f);
            data(boss).putLong("Meal",w.getGameTime()+180);
            d.putLong("Rest",w.getGameTime()+80);
        }
    }
    static boolean seated(BigTiansuluoEntity b){
        return b.watch!=null&&kind(b)==3&&!data(b).getBoolean("Charge");
    }
    static void lord(ServerLevel w,BigTiansuluoEntity b){
        var d=data(b);
        var post=center(b);
        long now=w.getGameTime();
        b.steward(d.getBoolean("Yield")?3:d.getBoolean("Charge")?2:1);
        if(d.getBoolean("Yield")){
            b.setTarget(null);b.cancelHammer();b.getNavigation().stop();return;
        }
        var p=w.getNearestPlayer(b.getX(),b.getY(),b.getZ(),14,e->e instanceof Player a&&foe(a));
        if(b.getTarget()==null&&p!=null&&b.hasLineOfSight(p))b.alarm(p);
        if(b.getTarget()==null||b.getHealth()>=b.getMaxHealth())return;
        if(!d.contains("Meal")){
            Voice.say(b,154);
            d.putLong("Meal",now+240);
            if(b.getTarget() instanceof Player a)a.displayClientMessage(msg("rice"),false);
        }
        if(seated(b)&&(now>=d.getLong("Meal")||b.getHealth()<=.6*b.getMaxHealth())){
            Voice.say(b,155);d.putBoolean("Charge",true);b.playSound(SoundEvents.SHIELD_BLOCK,.85f,1.5f);
            if(b.getTarget() instanceof Player a)a.displayClientMessage(msg("charge"),false);
        }
        if(!seated(b)&&b.getHealth()<=b.getMaxHealth()*.28&&site(w,post).getBoolean("Freed")){
            var bin=store(w,b);
            if(!w.hasChunkAt(at(b,-6,-6))||bin!=null&&bin.countItem(Items.WHEAT)>0)return;
            Voice.say(b,156);b.steward(3);d.putBoolean("Yield",true);b.setCustomName(msg("yield"));
            b.setTarget(null);b.cancelHammer();b.getNavigation().stop();
        }
    }
    static void win(BigTiansuluoEntity b){
        var s=site((ServerLevel)b.level(),center(b));
        if(s.getBoolean("Won"))return;
        s.putBoolean("Won",true);
        var seal=new ItemStack(Tiansuluo.SEAL.get());
        Uprising.stamp(seal,(ServerLevel)b.level(),center(b));b.spawnAtLocation(seal);
        if(!s.getBoolean("Freed"))b.spawnAtLocation(Tiansuluo.DEED.get());
    }
}
