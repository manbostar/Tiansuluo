package dev.tiansuluo;

import java.util.ArrayDeque;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Each tick is on the server. Nearby mobs share a quiet period, even if the speaker runs away. */
final class Voice {
    static final DeferredRegister<SoundEvent> EVENTS =
        DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Tiansuluo.ID);
    // Private entity events on our own two entity types. Identical declaration order on both sides.
    private static final int FIRST=-120;
    private static final byte STOP=-121;
    private static final java.util.List<Voice> lines=new java.util.ArrayList<>();
    private final byte channel;
    static final Voice HATCH = new Voice("hatch", 80, .67f);
    static final Voice IDLE = new Voice("idle", 50, .40f);
    static final Voice WATCH = new Voice("watch", 50, .48f);
    static final Voice HURT = new Voice("hurt", 40, .69f);
    static final Voice ALARM = new Voice("alarm", 74, .72f);
    static final Voice LEAK = new Voice("leak", 88, .62f);
    static final Voice FIRE = new Voice("fire", 88, .79f);
    static final Voice RELIEF = new Voice("relief", 77, .59f);
    static final Voice BOW = new Voice("bow", 96, .69f);
    static final Voice PLEAD = new Voice("plead", 78, .61f);
    static final Voice CRY = new Voice("cry", 40, .43f);
    static final Voice PRESS = new Voice("press", 40, .65f);
    static final Voice DOLL = new Voice("squeeze", 40, .62f);
    static final RegistryObject<SoundEvent> TAP = EVENTS.register("block.doll.tap",
        () -> SoundEvent.createVariableRangeEvent(Tiansuluo.id("block.doll.tap")));
    static final RegistryObject<SoundEvent> SQUEEZE = EVENTS.register("item.gun.squeeze",
        () -> SoundEvent.createVariableRangeEvent(Tiansuluo.id("item.gun.squeeze")));
    static final Voice OVERHEAT = new Voice("overheat", 60, .85f);
    static final Voice STEAL=new Voice("steal",60,.46f);
    static final Voice CAUGHT=new Voice("caught",72,.54f);
    static final Voice STUFFED=new Voice("stuffed",52,.58f);
    static final Voice SHEAR=new Voice("shear",67,.6f);
    static final Voice RALLY=new Voice("rally",56,.58f);
    static final Voice ORPHAN=new Voice("orphan",40,.55f);
    static final Voice SHAPE=new Voice("shape",40,.6f);
    static final Voice SPIN=new Voice("spin",44,.62f);
    static final Voice WHIP=new Voice("whip",40,.51f);
    static final Voice DEATH=new Voice("death",40,.77f);
    static final Voice KIND=new Voice("kind",55,.46f), WARY=new Voice("wary",55,.46f),
        BIG_KIND=new Voice("big_kind",60,.5f), BIG_WARY=new Voice("big_wary",60,.5f),
        HIRE=new Voice("hire",60,.5f), PAIR=new Voice("pair",60,.5f),
        DELIVERY=new Voice("delivery",55,.45f), BRACE=new Voice("brace",60,.5f), FAULT=new Voice("fault",60,.5f);
    private static final Voice[] extra=new Voice[221];
    static {
        for(int i=141;i<extra.length;i++)if(i!=201)extra[i]=new Voice("line_"+i,80,.64f);
    }
    static void say(LivingEntity m,int n){
        if(n==0||!(m.level() instanceof ServerLevel w)||m.isSilent()||!m.isAlive())return;
        long now=w.getGameTime();
        var tags=m.getPersistentData();
        if(tags.getInt("LastSpoken")==n&&now<tags.getLong("RepeatAfter"))return;
        if(m instanceof TiansuluoEntity small&&small.voiceUntil>now)return;
        if(extra[n].reaction(w,m.position(),1,m)){
            tags.putInt("LastSpoken",n);tags.putLong("RepeatAfter",now+320);
            if(m instanceof TiansuluoEntity t)t.voiceUntil=now+100;
        }
    }
    static Voice idle(TiansuluoEntity m){
        if(m.getRandom().nextBoolean())return IDLE;
        return switch(m.variant()){
            case MOUSE->extra[193]; case TONGUE->extra[194];
            case ALBINO->m.level().isDay()&&m.level().canSeeSky(m.blockPosition())?extra[195]:IDLE;
            case ROUND->m.getDeltaMovement().horizontalDistanceSqr()>.002?extra[196]:IDLE;
            case MANYFOOT->extra[197]; case GIANT->extra[198]; case DWARF->extra[199];
            case FLEECE->extra[200];default->IDLE;
        };
    }
    // Block events use their own slots, never reserve mob event bytes.
    private static final java.util.List<RegistryObject<SoundEvent>> dishes=java.util.stream.Stream.of("cold","hot","egg","roast","oil")
        .flatMap(k->java.util.stream.Stream.of(k+"_01",k+"_02"))
        .map(k->"voice.line_"+k)
        .map(path->EVENTS.register(path,()->SoundEvent.createVariableRangeEvent(Tiansuluo.id(path)))).toList();
    static void kitchen(net.minecraft.world.level.Level level,net.minecraft.core.BlockPos pos,int slot){
        if(!(level instanceof ServerLevel w)||!Tiansuluo.ALLOW_DETAIL.get()||!Tiansuluo.VOICES.get())return;
        long now=w.getGameTime();
        var nearby=calls.computeIfAbsent(w,ignored->new ArrayDeque<>());
        nearby.removeIf(c->c.groupUntil<=now);
        Vec3 at=Vec3.atCenterOf(pos);
        for(Call c:nearby)if(at.distanceToSqr(c.position)<=100&&c.until>now)return;
        nearby.addLast(new Call(at,now+100,Group.NORMAL,now+100,-1));
        w.blockEvent(pos,w.getBlockState(pos).getBlock(),2,slot);
    }
    static void dishSound(net.minecraft.world.level.Level level,net.minecraft.core.BlockPos pos,int slot){
        if(level.isClientSide&&slot>=0&&slot<dishes.size()&&Tiansuluo.detailed())
            level.playLocalSound(pos,dishes.get(slot).get(),SoundSource.BLOCKS,.52f,1,false);
    }
    private final RegistryObject<SoundEvent> event;
    private final int length;
    private final float volume;

    private Voice(String key, int length, float volume) {
        int code=FIRST+lines.size();
        // -51 belongs to the head-tool animation.
        if(code>=Yard.ACTION)code++;
        if(code>=0)throw new IllegalStateException("No more voice channels");
        channel=(byte)code;
        lines.add(this);
        this.length=key.startsWith("line_")?Math.max(length,100):Math.max(length,switch(key){case "kind","wary","big_kind","big_wary","hire","pair","delivery","brace","fault"->85;default->0;});
        this.volume=volume;
        String path="voice."+key;
        event=EVENTS.register(path, () -> SoundEvent.createVariableRangeEvent(Tiansuluo.id(path)));
    }

    // Short effects on detached props keep their positional sound. Living mob dialogue always
    // carries an entity id, even when two identical voices play at the same coordinates.
    static boolean receive(LivingEntity mob,byte id) {
        if(id==Yard.ACTION)return false;
        int index=id-FIRST-(id>Yard.ACTION?1:0);
        if (id!=STOP && (index<0 || index>=lines.size())) return false;
        if (mob.level().isClientSide) {
            Voice line=id==STOP?null:lines.get(index);
            float pitch=mob.isBaby()?1.5f:mob instanceof BigTiansuluoEntity?.88f:1f;
            dev.tiansuluo.client.MobVoices.replace(mob,line==null?null:line.event.get(),
                line==null?0:line.volume*(mob instanceof TiansuluoEntity t&&t.mouse()?.45f:1f),pitch,line==DEATH);
        }
        return true;
    }
    static void finish(LivingEntity mob) {
        if (!(mob.level() instanceof ServerLevel w)) return;
        boolean audible=!mob.isSilent() && Tiansuluo.VOICES.get();
        w.broadcastEntityEvent(mob,audible?DEATH.channel:STOP);
        if (audible) {
            long now=w.getGameTime();
            var nearby=calls.computeIfAbsent(w,ignored->new ArrayDeque<>());
            nearby.removeIf(c->c.groupUntil<=now || c.speaker==mob.getId());
            long end=now+(mob instanceof BigTiansuluoEntity?46:40);
            nearby.addLast(new Call(mob.position(),end,Group.NORMAL,end,mob.getId()));
            if (mob instanceof TiansuluoEntity small) small.voiceUntil=end;
        }
    }
    void gun(ServerLevel world, Player holder) {
        if (Tiansuluo.VOICES.get() && !holder.isSilent()) {
            world.playSound(null,holder.getX(),holder.getY(),holder.getZ(), event.get(),
                SoundSource.PLAYERS,volume,1f);
        }
    }

    private enum Group { NORMAL, CHAT, BEGGING, PRESS }

    private Group group() {
        if (this==IDLE || this==extra[193] || (channel>=extra[194].channel && channel<=extra[200].channel) || this==WATCH || this==KIND || this==WARY) return Group.CHAT;
        if (this==BOW || this==PLEAD) return Group.BEGGING;
        return Group.NORMAL;
    }

    static int chatInterval(net.minecraft.util.RandomSource random) {
        return 900+random.nextInt(901);
    }

    // The short lock applies to all lines. The longer lock only blocks voices of the same kind.
    private record Call(Vec3 position, long until, Group group, long groupUntil,int speaker) {}
    private static final WeakHashMap<ServerLevel,ArrayDeque<Call>> calls = new WeakHashMap<>();

    // The short footstep sob can interrupt the initial farewell. Nearby steps share one lock.
    boolean react(ServerLevel world,Vec3 at,float pitch) {
        return reaction(world,at,pitch,null);
    }
    void reaction(LivingEntity mob) {
        if (!mob.isSilent() && mob.isAlive() && mob.level() instanceof ServerLevel w)
            reaction(w,mob.position(),1,mob);
    }
    private boolean reaction(ServerLevel world,Vec3 at,float pitch,LivingEntity speaker) {
        if (!Tiansuluo.VOICES.get()) return false;
        long now=world.getGameTime();
        var nearby=calls.computeIfAbsent(world,ignored -> new ArrayDeque<>());
        nearby.removeIf(c -> c.groupUntil<=now);
        for (Call c:nearby) {
            if (c.until<=now || at.distanceToSqr(c.position)>100) continue;
            if (this!=PRESS || c.group==Group.PRESS) return false;
        }
        nearby.addLast(new Call(at,now+length,this==PRESS?Group.PRESS:Group.NORMAL,now+length,speaker==null?-1:speaker.getId()));
        if (speaker!=null) {
            world.broadcastEntityEvent(speaker,channel);
            return true;
        }
        world.playSound(null,at.x,at.y,at.z,event.get(),this==DOLL?SoundSource.BLOCKS:SoundSource.NEUTRAL,
            this==CRY?.34f:volume,pitch);
        return true;
    }

    boolean speak(TiansuluoEntity mob) {
        if (mob.isSilent() || !mob.isAlive() || !Tiansuluo.VOICES.get()
                || !(mob.level() instanceof ServerLevel world)) return false;
        long now=world.getGameTime();
        if (mob.voiceUntil>now) return false;
        var nearby=calls.computeIfAbsent(world, ignored -> new ArrayDeque<>());
        Group kind=group();
        nearby.removeIf(c -> c.groupUntil<=now);
        for (Call c:nearby) {
            if (mob.distanceToSqr(c.position)>100) continue;
            if (c.group==kind && now<c.groupUntil) {
                if (kind==Group.BEGGING) mob.nextPlea=c.groupUntil;
                return false;
            }
            if (now<c.until) return false;
        }
        // Retain the short crowd cooldown for urgent reactions, but never follow a long
        // hurt line with a mid-sentence sob on the same doll.
        mob.voiceUntil=now+(this==HURT?85:length);
        long groupUntil=switch (kind) {
            case CHAT -> mob.nextChat=now+chatInterval(mob.getRandom());
            case BEGGING -> mob.nextPlea=now+100+mob.getRandom().nextInt(61);
            case NORMAL, PRESS -> now+length;
        };
        nearby.addLast(new Call(mob.position(),now+length,kind,groupUntil,mob.getId()));
        world.broadcastEntityEvent(mob,channel);
        return true;
    }
}
