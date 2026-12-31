package dev.tiansuluo.client;

import dev.tiansuluo.*;
import net.minecraft.world.entity.LivingEntity;
import dev.tiansuluo.Remains.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.*;
import net.minecraft.world.inventory.InventoryMenu;

/** Local falling cloth and stuffing, capped across simultaneous bursts. */
public final class Fragments extends TextureSheetParticle {
    private final float spin;
    private static long tick;
    private static int left;

    private Fragments(ClientLevel world,LivingEntity m,String sprite,double dx,double dy,double dz,
                      float size,int duration,float weight) {
        super(world,m.getX(),m.getY(.45),m.getZ());
        setSprite(Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
            .apply(Tiansuluo.id("block/"+sprite)));
        if (m.isBaby()) { size*=Remains.TINY_SCALE; duration=Math.max(10,duration*2/3); }
        setSize(size*.9f,size);
        quadSize=size;
        xd=dx;yd=dy;zd=dz;
        gravity=weight;friction=.935f;
        lifetime=duration;
        spin=(random.nextFloat()-.5f)*.65f;
        oRoll=roll=spin*3;
    }
    @Override public void tick() {
        super.tick();
        oRoll=roll;
        if (!onGround) roll+=spin;
        else {xd*=.53;zd*=.53;}
    }
    @Override public float getQuadSize(float partial) {
        return quadSize*Math.min(1,Math.max(0,(lifetime-age-partial)/8));
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.TERRAIN_SHEET; }

    public static void burst(LivingEntity m,Kind kind) {
        if(!Tiansuluo.detailed())return;
        Minecraft mc=Minecraft.getInstance();
        if (!(m.level() instanceof ClientLevel world) || mc.player==null || mc.player.distanceToSqr(m)>40*40) return;
        if (tick!=world.getGameTime()) {tick=world.getGameTime();left=144;}
        var rng=world.random;
        boolean boom=kind==Kind.BLAST, flat=kind==Kind.FLAT, fire=kind==Kind.CHAR, water=kind==Kind.FLOAT;
        boolean big=m instanceof BigTiansuluoEntity;
        float scale=m.isBaby()?Remains.TINY_SCALE:1;
        int count=big?112:boom?54:flat?26:fire||water?17:kind.head()?24:15;
        count=Math.min(left,(int)(count*scale) >> mc.options.particles().get().getId());
        left-=count;
        for(int i=0;i<count;i++) {
            double a=i*2.39996+rng.nextFloat()*.4;
            double power=big?.32:flat?.11:boom?.235:.095;
            double speed=scale*power*(.55+rng.nextFloat()*.9);
            double x=Math.sin(a)*speed,z=Math.cos(a)*speed;
            double y=scale*(big?.29:flat?.03:boom?.21:.105)*(.3+rng.nextFloat()*1.55);
            if (water || fire) {
                var type=water?ParticleTypes.BUBBLE:(i%3==0?ParticleTypes.SMALL_FLAME:ParticleTypes.LARGE_SMOKE);
                world.addParticle(type,m.getRandomX(.8),m.getY(.45),m.getRandomZ(.8),x*.5,y,z*.5);
            } else if ((boom || flat) && i<2) {
                double side=i==0?-1:1;
                double yaw=Math.toRadians(m.yBodyRot);
                mc.particleEngine.add(new Fragments(world,m,"paw",Math.cos(yaw)*side*power*scale,.16*scale,
                    Math.sin(yaw)*side*power*scale,big?.18f:.111f,100+rng.nextInt(80),.64f));
            } else {
                int type=i%(big?13:7);
                var p=type==0?new Fragments(world,m,"oil",x,y,z,.054f,31,.61f)
                    :type<=2?new Fragments(world,m,"scrap",x,y,z,big?.115f:.062f,65+rng.nextInt(50),.32f)
                    :new Fragments(world,m,"tuft",x,y,z,(big?.083f:.04f)+rng.nextFloat()*(big?.085f:.049f),28+rng.nextInt(30),.155f);
                mc.particleEngine.add(p);
            }
        }
    }
}
