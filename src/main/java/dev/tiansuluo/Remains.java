package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Short-lived pieces. No pathfinding, health AI, saving, multiple loot rolls or flock membership. */
public final class Remains extends Entity {
    public enum Kind {
        SHELL(600), ROLL(600), BLAST(600), CRAWL(300), CHAR(300), FLAT(600), FLOAT(600), HUSK(600);
        public final int life;
        Kind(int life) { this.life=life; }
        public boolean head() { return this==ROLL || this==BLAST || this==CRAWL; }
    }
    static final int BURST=100;
    static final int LIMIT=12;
    static final int STOPS=240;
    private static final Kind[] KINDS=Kind.values();
    // The source entity may already be gone when a player begins tracking a loose piece.
    private static final EntityDataAccessor<Byte> SOURCE=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.BYTE);
    public static final float TINY_SCALE=.52f, LEADER_SCALE=1.8f/.7f;
    public boolean tiny() { return entityData.get(SOURCE)==1; }
    public boolean leader() { return entityData.get(SOURCE)==2; }
    public float pieceScale() { return tiny()?TINY_SCALE:leader()?LEADER_SCALE:1; }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(pieceScale());
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> field) {
        super.onSyncedDataUpdated(field);
        if (field==SOURCE) refreshDimensions();
    }
    private static final EntityDataAccessor<Byte> FORM=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> BORN=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Quaternionf> SPIN=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<Integer> PLAY_UNTIL=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SOOT=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> TAKE=SynchedEntityData.defineId(Remains.class,EntityDataSerializers.BOOLEAN);
    private final Quaternionf lastSpin=new Quaternionf();
    private HeadBall ball; // Server only. Shells, mats and other decorations never need ball physics.
    private int bounces;
    private double tx,ty,tz;
    private int steps;
    private static final byte PRESSED=118;
    private int lastContact=-20, lastPress=-20;
    public float compression(float partial) {
        float t=(tickCount-lastPress+partial)/9;
        return t>=1 || !crawling() ? 0 : t<.2f ? t*5 : (1-t)*(1-t)*1.5625f;
    }

    public Remains(EntityType<? extends Remains> type,Level level) { super(type,level); }
    @Override protected void defineSynchedData() {
        entityData.define(SOURCE,(byte)0);
        entityData.define(FORM,(byte)0);
        entityData.define(BORN,0);
        entityData.define(SPIN,new Quaternionf());
        entityData.define(PLAY_UNTIL,0);
        entityData.define(SOOT,0f);
        entityData.define(TAKE,false);
    }
    public Kind kind() { return KINDS[entityData.get(FORM)]; }
    public int age() { return Math.max(0,(int)level().getGameTime()-entityData.get(BORN)); }
    public float soot() { return entityData.get(SOOT); }
    public Quaternionf rotation(float partial) { return lastSpin.slerp(entityData.get(SPIN),partial,new Quaternionf()); }
    public int lifetime() { return Math.max(kind().life,entityData.get(PLAY_UNTIL)); }
    private HeadBall ball() {
        if (ball==null) ball=new HeadBall(this);
        return ball;
    }
    void launch(Vec3 speed,boolean kicked) {
        setDeltaMovement(speed);
        bounces=0;
        hurtMarked=true;
        ball().rolling=true;
        if (kicked) entityData.set(PLAY_UNTIL,age()+600);
    }
    private void turn(Vec3 movement) {
        float d=(float)movement.horizontalDistance();
        if (d<.0001f) return;
        // World-space rotation about the axis perpendicular to the actual path, including bank shots.
        var q=new Quaternionf().rotationAxis(d/(.19f*pieceScale()),(float)movement.z/d,0,-(float)movement.x/d);
        entityData.set(SPIN,q.mul(entityData.get(SPIN)).normalize());
    }
    public boolean crawling() { return kind()==Kind.CRAWL && age()<STOPS; }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean isPushable() { return isAlive() && kind().head(); }
    @Override public void push(Entity other) {
        // Players have a separate playerTouch callback which also sees approaching feet.
        if (!level().isClientSide && isPushable() && !crawling() && other instanceof Mob mob
                && mob.isAlive() && !mob.noPhysics) ball().bump(mob);
    }
    @Override public boolean displayFireAnimation() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    static Kind choose(DamageSource source,boolean burning,float hit,float chance) {
        if (source.is(DamageTypeTags.IS_DROWNING)) return Kind.FLOAT;
        if (source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() instanceof RoeProjectileEntity)
            return Kind.BLAST;
        if (source.is(DamageTypeTags.IS_FIRE) || burning) return Kind.CHAR;
        if (source.is(DamageTypeTags.IS_FALL)) return Kind.FLAT;
        if (source.getEntity()!=null && chance<(hit>=7 ? .25f : .12f)) return Kind.CRAWL;
        return hit>=7 ? Kind.ROLL : Kind.SHELL;
    }

    static void breakApart(ServerLevel world,TiansuluoEntity doll,DamageSource source,float hit) {
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)) return;
        Kind kind=choose(source,doll.isOnFire(),hit,doll.getRandom().nextFloat());
        Vec3 from=source.getSourcePosition();
        Vec3 impulse=from==null ? Vec3.ZERO : doll.position().subtract(from).multiply(1,0,1).normalize();
        if (impulse.lengthSqr()<.01) impulse=Vec3.directionFromRotation(0,doll.yBodyRot);
        if (source.getDirectEntity() instanceof LivingEntity wielder && wielder.getMainHandItem().is(Tiansuluo.SWORD.get())
                && (kind==Kind.CRAWL || kind==Kind.ROLL)) {
            kind=Kind.ROLL;
            impulse=impulse.scale(3.25);
        }
        scatter(world,doll,kind,impulse);
    }

    static void dropScraps(LivingEntity doll,boolean blast,boolean scatter) {
        int count=blast ? 3+doll.getRandom().nextInt(3) : 1+doll.getRandom().nextInt(2);
        if (!scatter) {
            doll.spawnAtLocation(new ItemStack(Tiansuluo.FRAGMENT.get(),count));
            return;
        }
        double angle=doll.getRandom().nextDouble()*Math.PI*2;
        for (int i=0;i<count;i++) {
            var piece=doll.spawnAtLocation(new ItemStack(Tiansuluo.FRAGMENT.get()),doll.getBbHeight()*.36f);
            if (piece!=null) piece.setDeltaMovement(.21*Math.sin(angle),.18+doll.getRandom().nextDouble()*.15,.21*Math.cos(angle));
            angle+=Math.PI*2/count;
        }
    }

    static void scatter(ServerLevel world,LivingEntity doll,Kind kind,Vec3 direction) {
        world.broadcastEntityEvent(doll,(byte)(BURST+kind.ordinal()));
        if (!doll.isSilent()) {
            var s=switch(kind) {
                case CHAR -> SoundEvents.FIRE_EXTINGUISH;
                case FLOAT -> SoundEvents.GENERIC_SPLASH;
                case FLAT -> SoundEvents.SLIME_SQUISH;
                case SHELL -> SoundEvents.WOOL_FALL;
                default -> SoundEvents.WOOL_BREAK;
            };
            world.playSound(null,doll.blockPosition(),s,SoundSource.NEUTRAL,.66f,kind==Kind.FLAT?.63f:.84f);
        }
        boolean loot=!doll.isBaby() && world.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT);
        if (loot && doll instanceof BigTiansuluoEntity && kind==Kind.BLAST) dropScraps(doll,true,true);
        if (kind==Kind.FLAT && loot && doll.getRandom().nextFloat()<.15f)
            doll.spawnAtLocation(Tiansuluo.MAT.get());
        var near=new java.util.ArrayList<Remains>(LIMIT);
        world.getEntities(Tiansuluo.REMAINS.get(),doll.getBoundingBox().inflate(24),Entity::isAlive,near,LIMIT);
        if (near.size()>=LIMIT) return;
        piece(world,doll,kind,direction,loot);
        if (kind.head() && kind!=Kind.BLAST && near.size()+1<LIMIT)
            piece(world,doll,Kind.HUSK,direction,loot);

    }

    private static Remains piece(ServerLevel world,LivingEntity m,Kind k,Vec3 dir,boolean loot) {
        var r=new Remains(Tiansuluo.REMAINS.get(),world);
        r.entityData.set(SOURCE,(byte)(m instanceof BigTiansuluoEntity?2:m.isBaby()?1:0));
        r.entityData.set(FORM,(byte)k.ordinal());
        r.entityData.set(BORN,(int)world.getGameTime());
        r.entityData.set(SOOT,m instanceof TiansuluoEntity small ? small.burnFraction() : 0f);
        r.entityData.set(TAKE,loot && k!=Kind.CHAR && k!=Kind.FLAT);
        r.setSilent(m.isSilent());
        double speed=switch(k) {
            case BLAST -> .34;
            case ROLL -> .245;
            case CRAWL -> .048;
            default -> 0;
        };
        float yaw=k.head()?(float)Math.toDegrees(Math.atan2(-dir.x,dir.z)):m.yBodyRot;
        r.moveTo(m.getX(),m.getY()+(k.head()?m.getBbHeight()*.515:.01),m.getZ(),yaw,0);
        r.setDeltaMovement(dir.scale(speed).add(0,k==Kind.BLAST?.29:k.head()?.145:0,0).scale(r.tiny()?TINY_SCALE:1));
        world.addFreshEntity(r);
        return r;
    }

    // Vanilla tracking packets carry the position. Only the server resolves contacts.
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int ticks,boolean teleport) {
        if (!level().isClientSide || teleport || distanceToSqr(x,y,z)>9) {
            steps=0;
            setPos(x,y,z);
        } else {
            tx=x; ty=y; tz=z; steps=2;
        }
        setYRot(yaw);
    }

    @Override public void tick() {
        super.tick();
        int age=age();
        Kind k=kind();
        if (level().isClientSide) {
            if (steps>0) {
                setPos(getX()+(tx-getX())/steps,getY()+(ty-getY())/steps,getZ()+(tz-getZ())/steps);
                steps--;
            }
            if(!Tiansuluo.detailed())return;
            if (k.head()) lastSpin.slerp(entityData.get(SPIN),.94f);
            if (k==Kind.CHAR && age<290 && age%4==0) {
                level().addParticle(ParticleTypes.SMOKE,getRandomX(.7),getY()+.18*pieceScale(),getRandomZ(.7),0,.024,0);
                if (age%16==0) level().addParticle(ParticleTypes.SMALL_FLAME,getRandomX(.6),getY()+.09*pieceScale(),getRandomZ(.6),0,.008,0);
            }
            if (crawling() && age%8==0) {
                level().addParticle(ParticleTypes.ITEM_SNOWBALL,getX(),getY()+.04*pieceScale(),getZ(),0,.006,0);
                if(age%24==0) level().addParticle(ParticleTypes.FALLING_HONEY,getX(),getY()+.07*pieceScale(),getZ(),0,0,0);
            }
            if(k==Kind.FLOAT && isInWater() && age<80 && age%5==0)
                level().addParticle(ParticleTypes.BUBBLE,getX(),getY()+.02,getZ(),0,.04,0);
            return;
        }
        if (age>=lifetime()) {
            if (k==Kind.CHAR) burst(true);
            else discard();
            return;
        }
        Vec3 v=getDeltaMovement();
        boolean floating=k==Kind.FLOAT && isInWater();
        if (floating) {
            double lift=Mth.clamp(getFluidHeight(FluidTags.WATER)-.12,-.18,.36);
            v=new Vec3(v.x*.88,Mth.clamp((v.y+lift*.10)*.74,-.04,.065),v.z*.88);
        } else {
            if (crawling() && age==48 && !isSilent()) Voice.CRY.react((ServerLevel)level(),position(),tiny()?1.5f:.91f);
            if (crawling() && !ball().rolling && onGround() && age>60) {
                double push=Math.max(0,Math.sin((age-60)*Math.PI/12));
                double stride=pieceScale()*.044*push*push*(age<=160?1:(STOPS-age)/80.);
                v=Vec3.directionFromRotation(0,getYRot()).scale(stride).add(0,v.y,0);
            }
            v=v.add(0,-.037,0);
        }
        Vec3 before=position();
        move(MoverType.SELF,v);
        boolean rolling=k.head() && (!crawling() || ball().rolling);
        double x=v.x,z=v.z,y=v.y;
        if (horizontalCollision) {
            boolean hitX=Math.abs(getX()-before.x-v.x)>.0001;
            boolean hitZ=Math.abs(getZ()-before.z-v.z)>.0001;
            if (rolling && (hitX && Math.abs(x)>.10 || hitZ && Math.abs(z)>.10)) ball().thud();
            if (hitX) x*=rolling?-.68:-.46;
            if (hitZ) z*=rolling?-.68:-.46;
            if (crawling() && !rolling) setYRot(getYRot()+100);
        }
        if (verticalCollision) {
            y=onGround() && k.head() && bounces<2 && v.y<-.065 ? -v.y*.49 : 0;
            if (y>0) {
                bounces++;
                if (rolling && y>.085) ball().thud();
            }
        }
        double drag=onGround()?(rolling?.875:.76):.976;
        if (Math.abs(x)+Math.abs(z)<(rolling?.009:.002)) {x=0;z=0;}
        setDeltaMovement(x*drag,y*.98,z*drag);
        if (rolling) {
            ball().collide(before);
            turn(position().subtract(before));
            if (crawling() && onGround() && getDeltaMovement().lengthSqr()<.0016) ball().rolling=false;
        }
        if (crawling() && !ball().rolling) {
            var q=entityData.get(SPIN);
            if (Math.abs(q.w)<.99999f)
                entityData.set(SPIN,new Quaternionf(q).slerp(new Quaternionf(),.32f));
        }
    }

    // Vanilla playerTouch is a broad proximity query. Only accept actual feet on the same floor.
    @Override public void playerTouch(Player player) {
        if (!(level() instanceof ServerLevel world) || !isPushable()
                || player.isSpectator() || !player.isAlive() || !player.onGround()
                || player.getAbilities().flying || player.isPassenger()) return;
        if (!player.isShiftKeyDown()) ball().touch(player);
        if (!crawling() || !onGround() || Math.abs(player.getY()-getY())>.12
                || !getBoundingBox().deflate(.045,0,.045).intersects(player.getBoundingBox())) return;
        int gap=tickCount-lastContact;
        lastContact=tickCount;
        if (gap<3 || tickCount-lastPress<10) return;
        lastPress=tickCount;
        world.broadcastEntityEvent(this,PRESSED);
        if (!isSilent()) {
            playSound(SoundEvents.WOOL_HIT,.55f,1.32f);
            Voice.PRESS.react(world,position(),tiny()?1.5f:1.03f+random.nextFloat()*.09f);
        }
    }

    @Override public void handleEntityEvent(byte event) {
        if(event==117){
            if(Tiansuluo.detailed())for(int i=0;i<22*pieceScale();i++)
                level().addParticle(ParticleTypes.ITEM_SNOWBALL,getRandomX(.7),getY(.4),getRandomZ(.7),0,.09,0);
            return;
        }
        if (event!=PRESSED) { super.handleEntityEvent(event); return; }
        if (!crawling()||!Tiansuluo.detailed()) return;
        lastPress=tickCount;
        Vec3 front=Vec3.directionFromRotation(0,getYRot());
        Vec3 side=new Vec3(front.z,0,-front.x);
        for (int i=0;i<8;i++) {
            double s=i%2==0 ? -1 : 1;
            Vec3 eye=position().add(front.scale(.18*pieceScale())).add(side.scale(.08*s*pieceScale()));
            double speed=s*(.04+.05*random.nextDouble());
            level().addParticle(ParticleTypes.SPLASH,eye.x,eye.y+.15*pieceScale(),eye.z,
                speed*side.x,.06+.06*random.nextDouble(),speed*side.z);
        }
    }

    private void burst(boolean ash) {
        ServerLevel world=(ServerLevel)level();
        double s=pieceScale();
        if(!ash)world.broadcastEntityEvent(this,(byte)117);
        if(ash)world.sendParticles(ParticleTypes.ASH,getX(),getY()+.13*s,getZ(),
            (int)(22*s),.18*s,.08*s,.18*s,.06*s);
        if (ash) world.sendParticles(ParticleTypes.SMOKE,getX(),getY()+.1*s,getZ(),(int)(11*s),.12*s,.07*s,.12*s,.03*s);
        playSound(ash?SoundEvents.FIRE_EXTINGUISH:SoundEvents.WOOL_BREAK,.55f,1.22f);
        discard();
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        if (isRemoved() || amount<=0 || source.is(DamageTypeTags.IS_FIRE) || isInvulnerableTo(source)) return false;
        if (source.is(DamageTypeTags.IS_EXPLOSION) && age()<5) return false;
        if (!level().isClientSide) {
            if (kind().head() && source.getDirectEntity() instanceof Player player
                    && player.getMainHandItem().isEmpty() && !source.is(DamageTypeTags.IS_EXPLOSION)) {
                if (!player.isSpectator()) ball().kick(player);
            } else burst(kind()==Kind.CHAR);
        }
        return true;
    }

    @Override public InteractionResult interact(Player player,InteractionHand hand) {
        var tool=player.getItemInHand(hand);
        boolean peel=Trophy.axe(tool)
            && (kind()==Kind.HUSK || kind()==Kind.SHELL || kind()==Kind.FLOAT);
        if (!entityData.get(TAKE) || !player.isShiftKeyDown() || (!tool.isEmpty() && !peel)
                || player.isSpectator() || !isAlive() || crawling() || age()<10
                || !level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))
            return InteractionResult.PASS;
        if (!level().isClientSide) {
            ItemStack drop=peel?new ItemStack(Tiansuluo.HIDE.get()):
                kind().head()?Trophy.Head.stack(leader()):new ItemStack(Tiansuluo.SHELL.get());
            if (peel) {
                tool.hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
                playSound(SoundEvents.AXE_STRIP,.85f,1.2f);
            }
            if (!player.getInventory().add(drop)) player.drop(drop,false);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
