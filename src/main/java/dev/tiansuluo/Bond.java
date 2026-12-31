package dev.tiansuluo;

import static net.minecraft.network.chat.Component.translatable;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import static dev.tiansuluo.BondTools.*;

final class Bond {
    static final int FREE=0,HIRED=1,FRIEND=2,PARTNER=3,BRACED=4;
    static final int WAIT=0,FOLLOW=1,GUARD=2,HAUL=3,FARM=4,DIG=5,SENTRY=6,TUNNEL=7,LIGHT=8,SORT=9,MARCH=10,BUILD=12,PROBE=13;
    final Crew crew;
    boolean special(){return order>=TUNNEL&&order<=MARCH||order==BUILD||order==PROBE;}
    boolean equipped(){return field()||special();}
    final Yard yard;
    boolean inPassage(){return controlKey!=null&&(order==TUNNEL||order==LIGHT||order==BUILD||order==PROBE);}
    boolean field(){return order>=FARM&&order<=SENTRY;}
    boolean working(){return equipped()||order==HAUL;}
    final TiansuluoEntity mob;
    private CompoundTag people=new CompoundTag();
    UUID owner,controlKey;
    BlockPos from,to,control;
    String world="";
    int kind,order,shift,wear=100,heat,resist,wearSteps,workTicks,restTicks;
    int status,signal,lastSignal,joy;
    boolean cooling,returning,delivered,overload;
    long nextCalm;
    Bond(TiansuluoEntity mob){this.mob=mob;yard=new Yard(this);crew=new Crew(this);}
    long now(){return mob.level().getGameTime();}
    String here(){return mob.level().dimension().location().toString();}
    boolean bound(){return owner!=null;}
    boolean mine(Player p){return p!=null && p.getUUID().equals(owner);}
    boolean braced(){return mob.level().isClientSide?mob.badge()>=2:kind==BRACED;}
    boolean carrying(){return !mob.parcel().isEmpty();}
    boolean calm(){return !mob.plush().locked() && !mob.isOnFire() && !mob.isPanicking() && !mob.isBegging() &&
        !mob.isLeaking() && !mob.stuffed() && mob.getTarget()==null && !mob.isPassenger() && !mob.isLeashed();}
    static int score(Player p){
        var data=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return data.contains("TslReputation")?data.getInt("TslReputation"):100;
    }
    static void change(Player p,int delta){
        if(p.level().isClientSide||p.isSpectator())return;
        var tag=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        tag.putInt("TslReputation",Mth.clamp(score(p)+delta,-1000000,1000000));
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,tag);
    }
    static Component address(Player p){return address(score(p));}
    static Component address(int n){
        if(n>=10000)return translatable("work.tiansuluo.address.legend");
        if(n<=-9900)return translatable("work.tiansuluo.address.benefactor");
        return n<100?translatable("work.tiansuluo.address.kind"):n>100?translatable("work.tiansuluo.address.cruel"):translatable("work.tiansuluo.address.neutral");
    }
    static Voice greeting(Player p){return score(p)<100?Voice.KIND:score(p)>100?Voice.WARY:Voice.WATCH;}
    static void greet(LivingEntity m,Player p){
        if(score(p)==100)return;
        if(m instanceof TiansuluoEntity t)greeting(p).speak(t);
        else (score(p)<100?Voice.BIG_KIND:Voice.BIG_WARY).reaction(m);
    }
    private CompoundTag record(Player p){
        String id=p.getStringUUID();
        if(!people.contains(id))people.put(id,new CompoundTag());
        return people.getCompound(id);
    }
    boolean peopleWorked(Player p){return people.getCompound(p.getStringUUID()).getBoolean("Worked");}
    int trust(Player p){return people.getCompound(p.getStringUUID()).getInt("Trust");}
    void adjust(Player p,int n){record(p).putInt("Trust",Mth.clamp(trust(p)+n,0,100));}
    void fed(Player p){fed(p,10,1);}
    void fed(Player p,int trustGain,int kindness){
        if(mob.isBaby()||mob.level().isClientSide || (bound()&&!mine(p)))return;
        joy=40;
        if(braced()){
            if(now()>=nextCalm && resist>0){resist=Math.max(0,resist-12);nextCalm=now()+1200;tell(p,translatable("message.tiansuluo.bond.soothe",resist));}
            return;
        }
        var t=record(p);
        if(now()<t.getLong("NextGift"))return;
        t.putLong("NextGift",now()+600);adjust(p,trustGain);change(p,-kindness);
        tell(p,translatable("message.tiansuluo.bond.trust",address(p),trust(p),score(p)));
    }
    void hit(Player p){
        adjust(p,-12);
        if(mine(p)&&!braced()&&!carrying()&&trust(p)<20)release();
    }
    static final class Roster extends SavedData {
        CompoundTag entries=new CompoundTag();
        static Roster get(ServerLevel w){
            return w.getServer().overworld().getDataStorage().computeIfAbsent(t->{Roster r=new Roster();r.entries=t.getCompound("Pairs");return r;},Roster::new,"tiansuluo_partners");
        }
        boolean join(Player p,TiansuluoEntity m){
            String k=p.getStringUUID();
            var list=entries.getCompound(k);
            if(list.size()>=2&&!list.contains(m.getStringUUID()))return false;
            list.putBoolean(m.getStringUUID(),true);entries.put(k,list);setDirty();return true;
        }
        void remove(UUID id,TiansuluoEntity m){
            var list=entries.getCompound(id.toString());list.remove(m.getStringUUID());
            if(list.isEmpty())entries.remove(id.toString());setDirty();
        }
        @Override public CompoundTag save(CompoundTag t){t.put("Pairs",entries);return t;}
    }
    InteractionResult interact(Player p,InteractionHand hand){
        var held=p.getItemInHand(hand);
        boolean frame=held.is(FRAME.get()),kit=held.is(KIT.get()),shear=held.is(Items.SHEARS)&&p.isShiftKeyDown()&&braced();
        boolean open=held.is(CARD.get())||frame||(p.isShiftKeyDown()&&
            (held.isEmpty()||held.is(Items.NAME_TAG)||held.is(Den.MASH.get())));
        if(!open&&!kit&&!shear){
            if(bound()&&(Trophy.axe(held)||held.is(Tiansuluo.TOP_CORE.get())||held.is(Items.MILK_BUCKET))){
                tell(p,translatable("message.tiansuluo.bond.release_first"));return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        }
        if(mob.level().isClientSide)return InteractionResult.SUCCESS;
        if(p.isSpectator()||mob.isBaby()){tell(p,translatable("message.tiansuluo.bond.adults_only"));return InteractionResult.CONSUME;}
        if(kit||shear){
            if(mob.implanting())tell(p,translatable("message.tiansuluo.bond.stitching"));
            else if(!mine(p)||!braced())tell(p,translatable("message.tiansuluo.bond.brace_owner"));
            else if(order!=WAIT||carrying())tell(p,translatable("message.tiansuluo.bond.unload_first"));
            else if(shear){
                var item=new ItemStack(FRAME.get());item.setDamageValue(100-wear);
                item.getOrCreateTag().putInt("WearSteps",wearSteps);
                release();p.getInventory().placeItemBackInInventory(item);
                held.hurtAndBreak(1,p,x->x.broadcastBreakEvent(hand));change(p,-2);
                tell(p,translatable("message.tiansuluo.bond.removed"));
            } else if(wear>=100)tell(p,translatable("message.tiansuluo.bond.intact"));
            else {wear=Math.min(100,wear+25);if(!p.getAbilities().instabuild)held.shrink(1);
                mob.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE,.5f,1.2f);tell(p,translatable("message.tiansuluo.bond.durability",wear));}
        }else {
            if(held.isEmpty()&&!braced())greet(mob,p);
            p.openMenu(new SimpleMenuProvider((id,inv,who)->new BondMenu(id,inv,this,hand),translatable("gui.tiansuluo.bond.title")));
        }
        return InteractionResult.CONSUME;
    }
    void set(Player p,int k,int mode){
        mob.getPersistentData().remove("Plantation");
        if(equipped()&&mode<FARM)yard.takeOff(p);
        if(mode<HAUL)disconnect();
        owner=p.getUUID();kind=k;order=mode;world=here();status=0;mob.setPersistenceRequired();
        mob.getNavigation().stop();sync();
    }
    void release(){
        mob.getPersistentData().remove("Plantation");
        if(owner!=null && kind==PARTNER)Roster.get((ServerLevel)mob.level()).remove(owner,mob);
        disconnect();
        yard.takeOff(player());mob.implantTicks(0);
        control=null;controlKey=null;owner=null;from=to=null;shift=0;kind=order=status=0;
        returning=delivered=false;signal=lastSignal=0;sync();mob.getNavigation().stop();
    }
    void disconnect(){
        Panel box=panel();
        if(box!=null)box.unlink(mob.getUUID());
        control=null;controlKey=null;
    }
    void commandAtStation(Player p){
        yard.takeOff(p);disconnect();order=WAIT;status=0;mob.getNavigation().stop();
    }
    boolean paused(){
        if(control==null)return false;
        var b=panel();
        return b==null||b.stop||!b.bound.contains(mob.getUUID())||b.paused.contains(mob.getUUID());
    }
    void died(){
        yard.takeOff(null);
        if(carrying()){mob.spawnAtLocation(mob.parcel().copy());mob.parcel(ItemStack.EMPTY);}
        if(bound())release();
    }
    int signal(){return signal;}
    Panel panel(){
        if(control==null||!here().equals(world)||!mob.level().hasChunkAt(control))return null;
        return mob.level().getBlockEntity(control) instanceof Panel b&&b.key.equals(controlKey)&&b.mine(owner)?b:null;
    }
    int power(){
        var panel=panel();
        return panel!=null && panel.bound.contains(mob.getUUID()) && (special()||control.closerToCenterThan(mob.position(),40))?panel.power():0;
    }
    Player player(){return owner==null?null:mob.level().getPlayerByUUID(owner);}
    boolean canWork(){return canWork(player());}
    boolean canWork(Player p){
        return !mob.implanting() && working() && !paused() && mine(p) && p.level()==mob.level() && p.isAlive()&&!p.isSpectator() && world.equals(here()) &&
            (braced()?power()>0 && wear>0 && !cooling && resist<100:shift>0);
    }
    private void sync(){
        mob.badge(braced()?signal>=8?3:2:kind==PARTNER?1:0);
    }
    void tick(){
        if(joy>0)joy--;
        if(!bound())return;
        if(mob.implanting()){
            switch(TiansuluoEntity.IMPLANT_TICKS-mob.implantLeft()){
                case 10 -> mob.playSound(SoundEvents.SHEEP_SHEAR,.42f,.92f);
                case 48 -> mob.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE,.4f,1.45f);
                case 80,92,104 -> mob.playSound(SoundEvents.WOOL_HIT,.35f,1.3f);
                case 119 -> mob.playSound(SoundEvents.WOOL_PLACE,.45f,1.1f);
            }
            return;
        }
        if(!here().equals(world)){yard.takeOff(null);order=WAIT;return;}
        boolean active=canWork()&&(!special()||status!=14)&&(!field()||Uprising.contract(mob)||yard.check())&&calm()&&(special()||from!=null&&to!=null&&mob.level().hasChunkAt(from)&&mob.level().hasChunkAt(to)&&
            (from.closerToCenterThan(mob.position(),20)||to.closerToCenterThan(mob.position(),20)));
        if(!braced()&&working() && active && --shift==0){
            if(!carrying())finish();
        }
        if(working()&&!braced()&&shift==0&&!carrying())finish();
        if(!braced())return;
        if(active&&mob.tickCount%1400==0){
            if(order==FARM)Voice.say(mob,207);
            else if(order==TUNNEL)Voice.say(mob,mob.level().getMaxLocalRawBrightness(mob.blockPosition())<6?206:209);
        }
        if(active) {
            if(workTicks==0)Voice.say(mob,210);
            if(workTicks%1800==1350)Voice.say(mob,208);
            if(workTicks%1800==900)Voice.say(mob,score(player())>100&&workTicks>1800?214:211+mob.getRandom().nextInt(2));
            workTicks++;restTicks=0;
            boolean hot=power()==15;
            if(workTicks%(hot?200:1200)==0)resist=Math.min(100,resist+(hot?4:1));
            if(workTicks%20==0)heat=Mth.clamp(heat+(hot?4:-1),0,100);
            if(heat>=100){cooling=true;resist=Math.min(100,resist+8);if(mob.getRandom().nextBoolean())Voice.FAULT.speak(mob);else Voice.say(mob,213);}
        }else{
            if(restTicks==40&&workTicks>200&&!cooling)Voice.say(mob,215);
            if(++restTicks%20==0)heat=Math.max(0,heat-5);
            if(heat<=40)cooling=false;
            if(restTicks%200==0)resist=Math.max(0,resist-3);
        }
        if(heat>=80 && mob.tickCount%10==0)((ServerLevel)mob.level()).sendParticles(ParticleTypes.SMOKE,mob.getX(),mob.getY(1),mob.getZ(),2,.1,.07,.1,.01);
        signal=wear==0||cooling||resist>=100?15:heat>=80||resist>=40?8:active?4:0;
        if(signal!=lastSignal){lastSignal=signal;sync();var b=panel();if(b!=null)b.changed();}
    }
    private void finish(){
        if(kind==HIRED)release();else {yard.takeOff(player());order=WAIT;status=0;}
    }
    void completed(){completed(player());}
    void completed(Player p){
        if(!braced())mob.expressions.show(mob,TiansuluoEntity.Face.SMUG,30);
        if(braced()){
            if(overload||++wearSteps>=8){wear=Math.max(0,wear-1);if(!overload)wearSteps=0;}
        }else if(!delivered && p!=null){
            delivered=true;record(p).putBoolean("Worked",true);
            Milestones.award(p,"shift");
            var r=record(p);
            if(now()>=r.getLong("NextWork")){
                adjust(p,5);change(p,-2);r.putLong("NextWork",now()+24000);
            }
            if(order==HAUL)Voice.DELIVERY.speak(mob);
        }
    }
    private boolean validPoint(Player p,BlockPos at){
        return at!=null && at.closerToCenterThan(mob.position(),17) && BondTools.accessible(p,at);
    }
    private Component assign(Player p,ItemStack card){
        if(!card.is(CARD.get()))return translatable("message.tiansuluo.job.card");
        var t=card.getTagElement("Route");
        boolean enclosed=t!=null&&t.contains("Corner");
        if(equipped())return translatable("message.tiansuluo.job.stop");
        boolean route=t!=null&&(t.contains("A")||enclosed);
        boolean station=t!=null&&t.contains("Box");
        if(!route){
            int job=Crew.job(p.getOffhandItem());
            if(job==0||!station&&job!=MARCH)return translatable("message.tiansuluo.job.route");
            if(p.getMainHandItem()!=card)return translatable("message.tiansuluo.job.hands");
            if(station&&(!t.hasUUID("User")||!p.getUUID().equals(t.getUUID("User"))||!here().equals(t.getString("World"))))return translatable("message.tiansuluo.job.box");
            return post(p,t,job,null,null,null);
        }
        if(enclosed){
            if(!t.contains("Far")||!t.hasUUID("User")||!p.getUUID().equals(t.getUUID("User"))||
               !here().equals(t.getString("World")))return translatable("message.tiansuluo.job.pen");
            if(p.getMainHandItem()!=card)return translatable("message.tiansuluo.job.pen_hands");
            if(Yard.job(p.getOffhandItem())==0)return translatable("message.tiansuluo.job.tool");
        }
        if(!enclosed&&(t==null||!t.contains("A")||!t.contains("B")||!t.hasUUID("User")||!p.getUUID().equals(t.getUUID("User"))||
                !here().equals(t.getString("World"))))return translatable("message.tiansuluo.job.barrels");
        var a=BlockPos.of(t.getLong(enclosed?"Corner":"A"));
        var b=BlockPos.of(t.getLong(enclosed?"Far":"B"));
        BlockPos store=enclosed&&t.contains("Store")?BlockPos.of(t.getLong("Store")):null;
        if(enclosed){
            if(!Yard.size(a,b)||!Yard.inside(a,b,mob.blockPosition())||!Yard.closed(mob.level(),a,b))
                return translatable("message.tiansuluo.job.enclose");
            if(store!=null&&(!Yard.inside(a,b,store)||!BondTools.accessible(p,store)))return translatable("message.tiansuluo.job.store");
        }else if(a.equals(b)||a.distSqr(b)>256||!validPoint(p,a)||!validPoint(p,b))return translatable("message.tiansuluo.job.range");
        if(!enclosed&&(!Porter.reachable(mob,a)||!Porter.reachable(mob,b)))return translatable("message.tiansuluo.job.blocked");
        return post(p,t,enclosed?Yard.job(p.getOffhandItem()):HAUL,a,b,store);
    }
    private Component post(Player p,CompoundTag t,int job,BlockPos a,BlockPos b,BlockPos store){
        boolean hasBox=t!=null&&t.contains("Box");
        int wage=p.getInventory().findSlotMatchingItem(new ItemStack(Den.MASH.get()));
        if(!braced()&&(trust(p)<20||shift<=0&&!p.getAbilities().instabuild&&wage<0))
            return translatable("message.tiansuluo.job.wage");
        if(hasBox||braced()){
            if(!hasBox||!t.hasUUID("Key"))return translatable("message.tiansuluo.job.select_box");
            var c=BlockPos.of(t.getLong("Box"));
            if(!mob.level().hasChunkAt(c)||!mob.level().mayInteract(p,c)||!(mob.level().getBlockEntity(c) instanceof Panel panel)||
                !panel.mine(p.getUUID())||!panel.key.equals(t.getUUID("Key"))||!c.closerToCenterThan(mob.position(),36)
                ||a!=null&&(a.distSqr(c)>1024||b.distSqr(c)>1024||job!=HAUL&&!Yard.covered(a,b,c)))return translatable("message.tiansuluo.job.coverage");
            if(!panel.bound.contains(mob.getUUID())&&panel.bound.size()>=Tunnel.CAP)return translatable("message.tiansuluo.job.full");
            var old=panel();
            if(old!=null&&old!=panel)old.unlink(mob.getUUID());
            control=c;controlKey=panel.key;panel.bound.add(mob.getUUID());panel.changed();
        }else disconnect();
        if(!braced()){
            if(shift<=0){
                if(!p.getAbilities().instabuild)p.getInventory().removeItem(wage,1);
                shift=6000;delivered=false;
                Voice.HIRE.speak(mob);
            }
        }
        from=a;to=b;returning=false;
        if(job!=HAUL){
            crew.reset();yard.equip(p,store);
            if(job==SORT)mob.headTool(ItemStack.EMPTY);
            set(p,kind==FREE?HIRED:kind,job);
            return translatable("message.tiansuluo.job.assigned",WorkText.job(job));
        }
        set(p,kind==FREE?HIRED:kind,HAUL);
        return braced()?translatable("message.tiansuluo.job.paired"):mob.mouse()?translatable("message.tiansuluo.job.mouse"):translatable("message.tiansuluo.job.accepted");
    }
    Component command(Player p,int code,ItemStack held){
        if(p.isSpectator()||mob.isBaby()||!mob.isAlive()||mob.distanceToSqr(p)>36)return translatable("message.tiansuluo.bond.closer");
        if(bound()&&!mine(p))return translatable("message.tiansuluo.bond.owner_only");
        if(mob.errand.resident())return translatable("message.tiansuluo.bond.resident");
        if(code==6 && mine(p)&&carrying()){
            var cargo=mob.parcel().copy();mob.parcel(ItemStack.EMPTY);returning=false;order=WAIT;
            p.getInventory().placeItemBackInInventory(cargo);return translatable("message.tiansuluo.bond.recovered");
        }
        if(code==2&&mine(p)){yard.takeOff(p);order=WAIT;status=0;mob.getNavigation().stop();return translatable("message.tiansuluo.bond.waiting");}
        if(carrying())return translatable("message.tiansuluo.bond.unload");
        if(code==5){
            if(!mine(p)||braced())return translatable("message.tiansuluo.bond.remove_brace");
            release();return translatable("message.tiansuluo.bond.released");
        }
        if(!calm())return translatable("message.tiansuluo.bond.unsafe");
        if(code==0)return assign(p,held);
        if(code==4){
            if(bound()||!held.is(FRAME.get())||mob.plush().lost()!=0)return translatable("message.tiansuluo.bond.needs_feet");
            wear=Mth.clamp(100-held.getDamageValue(),0,100);
            wearSteps=Mth.clamp(held.getOrCreateTag().getInt("WearSteps"),0,7);
            if(!p.getAbilities().instabuild)held.shrink(1);
            adjust(p,-40);change(p,20);set(p,BRACED,WAIT);
            Milestones.award(p,"brace");
            mob.implantTicks(TiansuluoEntity.IMPLANT_TICKS);
            // Face away so the player can see the back opening.
            float yaw=(float)Math.toDegrees(Math.atan2(p.getX()-mob.getX(),mob.getZ()-p.getZ()));
            mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);
            Voice.BRACE.speak(mob);
            return translatable("message.tiansuluo.bond.installing");
        }
        if(braced())return translatable("message.tiansuluo.bond.braced");
        if(code==1){
            if(kind!=PARTNER&&trust(p)<50)return translatable("message.tiansuluo.bond.trust_follow");
            set(p,kind==PARTNER?PARTNER:FRIEND,FOLLOW);return mob.mouse()||mob.longTongue()?translatable("message.tiansuluo.bond.fetch"):translatable("message.tiansuluo.bond.follow");
        }
        if(code==3){
            if(kind==PARTNER){yard.takeOff(p);disconnect();order=GUARD;return translatable("message.tiansuluo.bond.guard");}
            if(trust(p)<80||!record(p).getBoolean("Worked"))return translatable("message.tiansuluo.bond.trust_partner");
            if(!held.is(Items.NAME_TAG))return translatable("message.tiansuluo.bond.name_tag");
            if(!Roster.get((ServerLevel)mob.level()).join(p,mob))return translatable("message.tiansuluo.bond.full");
            if(!p.getAbilities().instabuild)held.shrink(1);
            change(p,-5);set(p,PARTNER,FOLLOW);Milestones.award(p,"partner");Voice.PAIR.speak(mob);return translatable("message.tiansuluo.bond.partner");
        }
        return translatable("message.tiansuluo.bond.unavailable");
    }
    void write(CompoundTag t){
        t.put("Relations",people.copy());
        t.putInt("Resist",resist);t.putInt("Heat",heat);t.putBoolean("Cooling",cooling);t.putLong("CalmAt",nextCalm);
        if(!bound())return;
        if(braced()&&mob.implanting())t.putInt("Sewing",mob.implantLeft());
        t.putUUID("Owner",owner);t.putString("World",world);t.putInt("Kind",kind);t.putInt("Order",order);t.putInt("Shift",shift);
        t.putInt("Wear",wear);t.putInt("Steps",wearSteps);t.putInt("WorkTicks",workTicks);t.putInt("RestTicks",restTicks);
        t.putBoolean("Returned",returning);t.putBoolean("Delivered",delivered);t.putBoolean("Overload",overload);
        if(from!=null&&to!=null){t.putLong("From",from.asLong());t.putLong("To",to.asLong());}
        if(control!=null){t.putLong("Control",control.asLong());t.putUUID("Key",controlKey);}
        if(Uprising.contract(mob))t.put("Estate",mob.getPersistentData().getCompound("Plantation").copy());
        else if(equipped())yard.save(t);
        if(carrying())t.put("Cargo",mob.parcel().save(new CompoundTag()));
    }
    void read(CompoundTag t){
        people=t.getCompound("Relations").copy();resist=t.getInt("Resist");heat=t.getInt("Heat");cooling=t.getBoolean("Cooling");nextCalm=t.getLong("CalmAt");
        if(!t.hasUUID("Owner"))return;
        owner=t.getUUID("Owner");world=t.getString("World");kind=t.getInt("Kind");order=t.getInt("Order");shift=t.getInt("Shift");
        wear=t.getInt("Wear");wearSteps=t.getInt("Steps");workTicks=t.getInt("WorkTicks");restTicks=t.getInt("RestTicks");
        returning=t.getBoolean("Returned");delivered=t.getBoolean("Delivered");overload=t.getBoolean("Overload");
        if(t.contains("From")&&t.contains("To")){from=BlockPos.of(t.getLong("From"));to=BlockPos.of(t.getLong("To"));}
        if(t.hasUUID("Key")){control=BlockPos.of(t.getLong("Control"));controlKey=t.getUUID("Key");}
        if(braced())mob.implantTicks(t.getInt("Sewing"));
        if(t.contains("Estate"))mob.getPersistentData().put("Plantation",t.getCompound("Estate").copy());
        else if(equipped())yard.read(t);
        if(t.contains("Cargo"))mob.parcel(ItemStack.of(t.getCompound("Cargo")));sync();
    }
}
