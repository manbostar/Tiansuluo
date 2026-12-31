package dev.tiansuluo;

import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.io.IOException;
import java.util.List;

// Isolated test scene. This class is excluded from the production mod.
final class PreviewStudio {
    static volatile boolean released;
    private static volatile String requested="farm1", scene="";
    private static volatile int start;
    private static String lastCommand="farm1";
    private static int previous;
    private static TiansuluoEntity burn, front, side;
    // Render from the tripod without stealing player movement for the network tick.
    static net.minecraft.world.entity.Entity tripod;
    private static BigTiansuluoEntity commander;
    private static Remains striker, receiver;
    private static int take(String id) { return Integer.parseInt(id.substring(4))%10; }

    static void client(Minecraft mc,int clock) {
        mc.options.hideGui=false;
        if (clock%8==0) {
            var file=Path.of("studio.txt");
            if(Files.exists(file)) try {
                String next=Files.readString(file).trim();
                if (!lastCommand.equals(next) && next.matches("(farm|wear|shell|roll|blast|crawl|char|flat|water|show|bow|gun|fire|items|trail|pieces|doll|step|punch|ball|rug|legion|hammer|portrait|cotton|nursery|loss|spark|blade|display|feed|mutiny|inspect|free|stop)[0-9]+")) {
                    lastCommand=next;
                    if(next.startsWith("stop")) { mc.stop();return; }
                    if(next.startsWith("inspect") || next.startsWith("gun") || next.startsWith("items") || next.startsWith("bow") || next.startsWith("wear"))
                        mc.reloadResourcePacks().thenRun(()->requested=next);
                    else requested=next;
                }
            } catch(IOException e){System.out.println(e);}
        }
        int t=clock-start;
        String id=scene;
        if (id.startsWith("farm")) {
            mc.options.hideGui=true;
            if (t<=12) {
                int shot=take(id);
                double y=mc.level.getMinBuildHeight()+5;
                mc.options.fov().set(30);
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,y,0);
                double distance=shot==1?5.35:shot==2?3.15:3.4;
                cam.moveTo(.5,y+.38+distance*.14-cam.getEyeHeight(),9-distance,0,8);
                cam.setOldPosAndRot();
                cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                tripod=cam;
            }
            if (t==35 || t==54 || t==75 || t==110) save(mc,id,t);
            return;
        }
        if (id.startsWith("inspect")) {
            tripod=null;
            boolean outside=t>=90 && t<126;
            mc.options.setCameraType(outside?CameraType.THIRD_PERSON_FRONT:CameraType.FIRST_PERSON);
            mc.options.hideGui=outside;
            mc.options.fov().set(outside?43:66);
            if (t>=20 && t<=86 && t%2==0 || t==108 || t==144 || t==154) save(mc,id,t);
            return;
        }
        if (id.matches("(nursery|loss|spark|blade|display|feed|mutiny)[0-9]+")) {
            boolean nursery=id.startsWith("nursery") || id.startsWith("feed"),tools=id.startsWith("blade")||id.startsWith("spark");
            boolean show=id.startsWith("display"), mutiny=id.startsWith("mutiny");
            mc.options.hideGui=!tools;
            if (tools) {
                tripod=null;
                mc.options.fov().set(66);
            } else if (t<=13) {
                double h=mc.level.getMinBuildHeight()+5;
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,h,0);
                mc.options.fov().set(nursery?30:show?30:mutiny?47:31);
                double eye=nursery?.60:show?1.58:mutiny?5.5:1.15;
                cam.moveTo(.5,h+eye-cam.getEyeHeight(),nursery?6.36:show?4.94:mutiny?1.37:3.83,0,nursery?7:show?1:mutiny?31:3);
                cam.setOldPosAndRot();cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                tripod=cam;
            }
            if (t>=20 && t<=162 && (t%2==0 || nursery && t>91 && t<121)) save(mc,id,t);
            return;
        }
        if (id.startsWith("ball")) {
            mc.options.hideGui=true;
            if (t<=15) {
                int i=take(id);
                boolean close=i==1;
                mc.options.fov().set(close?39:37);
                double y=mc.level.getMinBuildHeight()+5;
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,.5,y,2);
                cam.moveTo(close?1.2:.5,y+(close?.90:1.38)-cam.getEyeHeight(),close?6.15:3.6,0,close?11:9);
                cam.setOldPosAndRot();
                mc.setCameraEntity(cam);
            }
            if(t>=19 && t<=95) save(mc,id,t);
        }
        boolean action=id.startsWith("legion") || id.startsWith("hammer");
        boolean cotton=id.startsWith("cotton");
        boolean stillShot=cotton || id.startsWith("rug") || id.startsWith("portrait");
        if (!action && !stillShot) tripod=null;
        if (action || stillShot) {
            mc.options.hideGui=true;
            if (t<=13) {
                double h=mc.level.getMinBuildHeight()+5;
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,h,0);
                boolean alt=id.endsWith("2");
                if (cotton) {
                    mc.options.fov().set(alt?39:32);
                    cam.moveTo(alt?-1.5:.5,h+1.34-cam.getEyeHeight(),alt?3.4:3.24,alt?-21:0,4.8f);
                } else if (id.startsWith("rug")) {
                    mc.options.fov().set(alt ? 38 : 37);
                    cam.moveTo(alt?.5:-1.30,h+(alt?3.45:2.57)-cam.getEyeHeight(),alt?5.16:4.62,alt?0:-32,alt?56:37);
                } else if (id.startsWith("portrait")) {
                    mc.options.fov().set(36);
                    cam.moveTo(alt?1.7:.5,h+1.34-cam.getEyeHeight(),4.25,alt?14:0,6);
                } else if (id.startsWith("legion")) {
                    mc.options.fov().set(alt?50:48);
                    cam.moveTo(alt?5:.5,h+(alt?5:9.4)-cam.getEyeHeight(),alt?19:18.9,alt?155:180,alt?25:43);
                } else {
                    mc.options.fov().set(alt?44:38);
                    cam.moveTo(alt?-4:-6.6,h+2.55-cam.getEyeHeight(),alt?16:13,alt?-137:-100,alt?14:14);
                }
                cam.setOldPosAndRot();
                cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                tripod=cam;
            }
            if (cotton) {
                if (t>=22 && t<275 && t%10==0 || t>=275 && t<=510 && (t>=432 || t%2==0)) save(mc,id,t);
            } else if (action ? t>=19 && t<=132 : t==30 || t==52 || t==76) save(mc,id,t);
        }
        if (!action && !stillShot && !id.startsWith("step") && !id.startsWith("ball") && mc.getCameraEntity() instanceof net.minecraft.world.entity.decoration.ArmorStand)
            mc.setCameraEntity(mc.player);
        if (id.startsWith("pieces") || id.startsWith("doll")) {
            mc.options.hideGui=true;
            mc.options.fov().set(id.startsWith("pieces")?34:43);
            if (t==25 || t==42 || t==62 || t==74) save(mc,id,t);
        }
        if (id.startsWith("punch")) {
            mc.options.fov().set(41);
            if (t==34 || t==46 || t==58 || t==82 || t==94) {
                if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult target
                        && mc.level.getBlockState(target.getBlockPos()).is(Tiansuluo.STATUE.get())) {
                    mc.gameMode.startDestroyBlock(target.getBlockPos(),target.getDirection());
                    mc.player.swing(InteractionHand.MAIN_HAND);
                }
            }
            if (t>=19 && t<=123) save(mc,id,t);
        }
        if (id.startsWith("step")) {
            mc.options.hideGui=true;
            int take=Integer.parseInt(id.substring(4));
            if (t<=14) {
                mc.options.fov().set(take==2?39:34);
                double y=mc.level.getMinBuildHeight()+5;
                var camera=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,.5,y,4.3);
                camera.moveTo(.5,y+(take==3?1.04:.80)-camera.getEyeHeight(),take==2?4.0:4.3,0,take==3?27:20);
                camera.setOldPosAndRot();
                mc.setCameraEntity(camera);
            }
            if(t>=26 && t<=137) save(mc,id,t);
        }
        if (id.startsWith("free")) {
            mc.options.keyUse.setDown(false);
            mc.options.fov().set(70);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.pauseOnLostFocus=true;
            mc.options.framerateLimit().set(45);
            released=true;
            return;
        }
        if (t<previous) previous=-1;
        if (stage(id)) {
            mc.options.hideGui=true;
            if(t<=5) mc.options.fov().set(id.startsWith("wear")?38:id.startsWith("show")?45:
                (id.startsWith("blast")||id.startsWith("roll"))?48:32);
            boolean still=id.startsWith("wear")||id.startsWith("show");
            int end=id.startsWith("crawl")?289:id.startsWith("char")?112:99;
            if (still ? t==27||t==40||t==68 : t>=20 && t<=end && (t%2==0||t>29&&t<51)) save(mc,id,t);
        }
        if (id.startsWith("bow")) {
            mc.options.hideGui=true;
            if (t<=5) mc.options.fov().set(34);
            if (t>=19 && t<=158) save(mc,id,t);
        }
        if (id.startsWith("gun")) {
            mc.options.keyUse.setDown(t>=58 && t<118);
            if(t<=5) mc.options.fov().set(62);
            if(t>=41 && t<186) save(mc,id,t);
            if(t>=190 && t<212) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.options.fov().set(42);
            }
            if(t==204 || t==207) save(mc,id,t);
            if(t>=212 && t<218) { mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(62); }
        }
        if (id.startsWith("fire") || id.startsWith("trail")) {
            mc.options.hideGui=true;
            if(t<=5) mc.options.fov().set(id.startsWith("fire")?38:58);
            if(t>=20 && t<=135 && t%2==0) save(mc,id,t);
        }
        if(id.startsWith("items") && (t==22 || t==55 || t==70))save(mc,id,t);
        previous=t;
    }
    private static boolean stage(String id) {
        return id.matches("(wear|shell|roll|blast|crawl|char|flat|water|show)[0-9]+");
    }
    private static void save(Minecraft mc,String id,int t) {
        Screenshot.grab(mc.gameDirectory,id+"-tick"+t+".png",mc.getMainRenderTarget(),msg->{});
    }
    private static void setCut(ServerLevel w,int x,int y,int z,int cut) {
        w.setBlockAndUpdate(new BlockPos(x,y,z),Tiansuluo.FRAGMENT.get().defaultBlockState()
            .setValue(Trophy.FACING,net.minecraft.core.Direction.NORTH).setValue(Trophy.Fragment.CUT,cut));
    }
    private static TiansuluoEntity mob(ServerLevel world,double x,double y,double z) {
        var m=Tiansuluo.MOB.get().create(world);
        m.moveTo(x,y,z,180,0);m.setYHeadRot(180);m.setYBodyRot(180);
        m.setNoAi(true);
        world.addFreshEntity(m);
        return m;
    }
    // Set up a resting head. All motion after setup comes from the normal server tick.
    private static Remains ball(ServerLevel w,double x,double y,double z,boolean live) {
        var dummy=mob(w,x,y,z);
        dummy.setSilent(true);
        Remains.scatter(w,dummy,live?Remains.Kind.CRAWL:Remains.Kind.ROLL,new net.minecraft.world.phys.Vec3(0,0,-1));
        dummy.discard();
        var near=w.getEntitiesOfClass(Remains.class,dummy.getBoundingBox().inflate(.18));
        for (var piece:near) if(!piece.kind().head()) piece.discard();
        var part=near.stream().filter(r->r.kind().head()).findFirst().orElseThrow();
        part.setSilent(false);
        part.setPos(x,y,z);
        part.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        return part;
    }

    static void server(ServerLevel w,ServerPlayer p,int clock) {
        int y=w.getMinBuildHeight()+4;
        if(!scene.equals(requested)) {
            start=clock;scene=requested;
            System.out.println("TSL begin "+scene);
            p.closeContainer();
            w.getEntitiesOfClass(Remains.class,new AABB(-45,y-3,-45,45,y+30,45)).forEach(Remains::discard);
            p.setGameMode(GameType.CREATIVE);
            p.getInventory().clearContent();
            p.getInventory().selected=0;
            p.getCooldowns().removeCooldown(Tiansuluo.GUN.get());
            p.setHealth(20);
            for(var m:w.getEntitiesOfClass(Mob.class,new AABB(-45,y-3,-45,45,y+30,45)))m.discard();
            for(var item:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(-45,y-4,-45,45,y+30,45)))item.discard();
            for(int x=-10;x<=10;x++)for(int z=2;z<=35;z++) {
                for(int k=1;k<=3;k++) w.setBlockAndUpdate(new BlockPos(x,y-k,z),Blocks.DIRT.defaultBlockState());
                for(int k=1;k<=4;k++)w.setBlockAndUpdate(new BlockPos(x,y+k,z),Blocks.AIR.defaultBlockState());
                w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.GRASS_BLOCK.defaultBlockState());
            }
            p.teleportTo(w,.5,y,.5,0,4.1f);
            if (scene.startsWith("farm")) {
                w.getEntitiesOfClass(EggBall.class,new AABB(-12,y-1,2,12,y+8,20)).forEach(e->e.discard());
                int shot=take(scene);
                w.setDayTime(3500);
                for (int x=-8;x<=8;x++) {
                    for (int z=6;z<=12;z++) {
                        w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.BIRCH_PLANKS.defaultBlockState());
                    }
                    w.setBlockAndUpdate(new BlockPos(x,y+1,12),Blocks.SPRUCE_FENCE.defaultBlockState());
                    for (int z=13;z<=19;z++) {
                        w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.FARMLAND.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE,7));
                        w.setBlockAndUpdate(new BlockPos(x,y+1,z),((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).getStateForAge(7));
                    }
                }
                if (shot==1) {
                    for (int i=0;i<5;i++) {
                        var m=mob(w,2.4-i*.95,y+1,9);
                        for (int n=0;n<i;n++) m.farm.eat(w,Items.WHEAT,false);
                    }
                } else if (shot==2) {
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHEARS));
                    mob(w,1.25,y+1,9);
                    front=mob(w,.5,y+1,9);
                    front.mobInteract(p,InteractionHand.MAIN_HAND);
                    side=mob(w,-.25,y+1,9);
                    side.mobInteract(p,InteractionHand.MAIN_HAND);
                    side.farm.eat(w,Items.CARROT,false);
                    side.farm.eat(w,Items.CARROT,false);
                    w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(-3,y,6,3,y+4,11))
                        .forEach(e->e.discard());
                } else {
                    var baby=mob(w,1.52,y+1,9); baby.hatch();
                    var normal=mob(w,.85,y+1,9);
                    commander=Tiansuluo.BIG.get().create(w);
                    commander.moveTo(-.24,y+1,9,180,0);
                    w.addFreshEntity(commander);
                    for (var m:List.<net.minecraft.world.entity.LivingEntity>of(baby,normal,commander)) {
                        Remains.scatter(w,m,Remains.Kind.BLAST,net.minecraft.world.phys.Vec3.ZERO);
                        m.discard();
                    }
                    w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(-3,y,6,3,y+4,11))
                        .forEach(e->e.discard());
                }
            }
            if (stage(scene)) {
                p.teleportTo(w,.5,y,.5,0,7.3f);
                if (scene.startsWith("wear")) {
                    for (int i=0;i<4;i++) mob(w,1.91-i*.94,y+1,3.95).setHealth(new float[]{12,8,5,3}[i]);
                } else if(scene.startsWith("show")) {
                    p.teleportTo(w,.5,y+1,.5,0,22);
                    int i=1;
                    for (var block:List.of(Tiansuluo.HEAD.get(),Tiansuluo.SHELL.get(),Tiansuluo.MAT.get())) {
                        w.setBlockAndUpdate(new BlockPos(i,y,4),Blocks.SPRUCE_PLANKS.defaultBlockState());
                        w.setBlockAndUpdate(new BlockPos(i--,y+1,4),block.defaultBlockState());
                    }
                } else if(scene.startsWith("water")) {
                    for (int i=-2;i<=2;i++) for(int j=2;j<=6;j++) for(int d=0;d<2;d++)
                        w.setBlockAndUpdate(new BlockPos(i,y-d,j),Blocks.WATER.defaultBlockState());
                    front=mob(w,.5,y+.28,3.35);
                    p.teleportTo(w,.5,y+1,.5,0,29);
                } else {
                    boolean flight=scene.startsWith("roll")||scene.startsWith("blast");
                    front=mob(w,flight?2.40:scene.startsWith("crawl")?1.06:.5,y+1,flight?4.55:3.6);
                    if (flight) p.teleportTo(w,.5,y+1,.5,0,16);
                    if (scene.startsWith("crawl")) p.teleportTo(w,.5,y,.5,0,10);
                    if (scene.startsWith("char")) front.setRemainingFireTicks(28);
                }
            }
            if (scene.startsWith("pieces") || scene.startsWith("doll") || scene.startsWith("punch")) {
                boolean pieces=scene.startsWith("pieces");
                for (int x=-3;x<=3;x++) for (int z=3;z<=9;z++) {
                    w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
                    if (pieces && z>=6)
                        w.setBlockAndUpdate(new BlockPos(x,y+1,z),Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,net.minecraft.core.Direction.Axis.X));
                }
                if (pieces) {
                    p.teleportTo(w,.5,y+1,2.5,0,16);
                    for(int i=0;i<6;i++) setCut(w,1-i%3,y+(i<3?2:1),i<3?6:5,i);
                } else {
                    p.teleportTo(w,.5,y+1,2.56,0,31);
                    w.setBlockAndUpdate(new BlockPos(0,y+1,4),Tiansuluo.STATUE.get().defaultBlockState()
                        .setValue(Trophy.FACING,net.minecraft.core.Direction.NORTH));
                    setCut(w,1,y+1,4,1);
                    setCut(w,-1,y+1,4,0);
                    if (scene.startsWith("punch")) {
                        p.getInventory().setItem(1,new ItemStack(Tiansuluo.FRAGMENT.get(),9));
                        p.getInventory().setItem(2,new ItemStack(Tiansuluo.STATUE.get()));
                    }
                }
            }
            if (scene.startsWith("ball")) {
                int i=take(scene);
                p.getAbilities().flying=false;
                p.onUpdateAbilities();
                p.teleportTo(w,3.62,y+1,9.5,90,10);
                for(int z=6;z<=13;z++) {
                    for(int x=-5;x<=5;x++) {
                        if(z==7 || z==12) w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.WHITE_WOOL.defaultBlockState());
                    }
                    if (i>1 && z>=8 && z<=10) {
                        w.setBlockAndUpdate(new BlockPos(-3,y+1,z),Blocks.RED_TERRACOTTA.defaultBlockState());
                        w.setBlockAndUpdate(new BlockPos(-3,y+2,z),Blocks.WHITE_TERRACOTTA.defaultBlockState());
                    }
                }
                striker=ball(w,2.1,y+1,9.5,i==4);
                receiver=i==3?ball(w,.75,y+1,9.5,false):null;
            }
            if (scene.startsWith("step")) {
                p.teleportTo(w,1.77,y+1,6,90,25);
                front=mob(w,.5,y+1,6.63);
            }
            if (scene.startsWith("rug")) {
                for(int x=-6;x<=6;x++) for(int z=2;z<=14;z++)
                    w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
                w.setBlockAndUpdate(new BlockPos(0,y+1,7),Tiansuluo.RUG.get().defaultBlockState()
                    .setValue(Trophy.FACING,net.minecraft.core.Direction.NORTH));
            }
            if (scene.startsWith("inspect")) {
                p.teleportTo(w,.5,y+1,7.3,0,4);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(scene.endsWith("2")?
                    Tiansuluo.PROD.get():scene.endsWith("3")?Tiansuluo.GUN.get():Tiansuluo.SWORD.get()));
            }
            if (scene.matches("(nursery|loss|spark|blade|display|feed|mutiny)[0-9]+")) {
                p.teleportTo(w,.5,y+1,2.41,0,3);
                w.getEntitiesOfClass(EggBall.class,new AABB(-45,y-3,-45,45,y+30,45)).forEach(EggBall::discard);
                w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new AABB(-45,y-3,-45,45,y+30,45)).forEach(e->e.discard());
                if (scene.startsWith("nursery")) {
                    front=mob(w,1.12,y+1,8.6);
                    side=mob(w,-.11,y+1,8.53);
                    side.hatch();
                    var egg=new EggBall(Tiansuluo.BALL.get(),w);
                    egg.moveTo(.50,y+1,8.33,180,0);
                    egg.place(w.getGameTime()+100);
                    w.addFreshEntity(egg);
                } else if (scene.startsWith("feed")) {
                    p.teleportTo(w,.5,y+1,6.21,0,2);
                    front=mob(w,.5,y+1,8.41);
                    front.moveTo(.5,y+1,8.41,96,0);
                    front.setYHeadRot(96); front.setYBodyRot(96);
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BAKED_POTATO));
                } else if (scene.startsWith("display")) {
                    for (int x=-4;x<=4;x++) for (int yy=1;yy<=4;yy++)
                        w.setBlockAndUpdate(new BlockPos(x,y+yy,9),Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    for(int i=-1;i<=1;i++) {
                        var s=new ItemStack(i==0?Tiansuluo.PROD.get():Tiansuluo.SWORD.get());
                        if (i==-1) {
                            s.getOrCreateTag().putInt("Kin",5);
                            s.getOrCreateTag().putLong("KinAt",w.getGameTime());
                        }
                        var frame=new net.minecraft.world.entity.decoration.GlowItemFrame(w,new BlockPos(i,y+2,8),net.minecraft.core.Direction.NORTH);
                        frame.setItem(s,false); frame.setInvisible(true);
                        w.addFreshEntity(frame);
                    }
                } else if (scene.startsWith("mutiny")) {
                    p.teleportTo(w,.5,y+1,5.0,0,4);
                    front=mob(w,.5,y+1,11.5);
                    front.setNoAi(false);
                    front.hatch(); front.setAge(-48);
                    for (int i=-3;i<=3;i++) if(i!=0) mob(w,.5+i*1.05,y+1,11+Math.abs(i)*.43);
                } else {
                    commander=Tiansuluo.BIG.get().create(w);
                    commander.moveTo(.5,y+1,8.5,180,0);
                    commander.setYBodyRot(180);commander.setYHeadRot(180);
                    commander.setNoAi(true);commander.setPersistenceRequired();
                    w.addFreshEntity(commander);
                    if (!scene.startsWith("loss")) {
                        p.teleportTo(w,.5,y+1,5.92,0,13);
                        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(scene.startsWith("spark")?Tiansuluo.PROD.get():Tiansuluo.SWORD.get()));
                    }
                }
            }
            if (scene.startsWith("cotton")) {
                p.teleportTo(w,.5,y+1,29,180,0);
                commander=Tiansuluo.BIG.get().create(w);
                commander.moveTo(.5,y+1,8.5,180,0);
                commander.setYBodyRot(180);commander.setYHeadRot(180);
                commander.setNoAi(true);
                commander.setPersistenceRequired();
                w.addFreshEntity(commander);
            }
            if (scene.startsWith("legion") || scene.startsWith("hammer") || scene.startsWith("portrait")) {
                boolean portrait=scene.startsWith("portrait");
                boolean group=scene.startsWith("legion");
                p.teleportTo(w,.5,y+1,portrait?3:11.5,180,0);
                commander=Tiansuluo.BIG.get().create(w);
                float yaw=portrait?180:0;
                commander.moveTo(.5,y+1,portrait?8.5:group?4:7.35,yaw,0);
                commander.setYBodyRot(yaw);
                commander.setYHeadRot(yaw);
                commander.setNoAi(true);
                w.addFreshEntity(commander);
                if (portrait) {
                    mob(w,-.72,y+1,8.29);
                    mob(w,1.72,y+1,8.29);
                }
                if (group) for(int i=1;i<=3;i++)for(int s:new int[]{-1,1})
                    mob(w,.5+s*(1.3*i+.5),y+1,4+i*.99);
            }
            if(scene.startsWith("free")) {
                for(int x=-3;x<=3;x++)for(int z=3;z<=9;z++)
                    w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.GRASS_BLOCK.defaultBlockState());
                w.setBlockAndUpdate(new BlockPos(0,y+1,6),Tiansuluo.STATUE.get().defaultBlockState()
                    .setValue(Trophy.FACING,net.minecraft.core.Direction.NORTH));
                for(int i=0;i<6;i++) setCut(w,i<3?i-3:i-2,y+1,6,i);
                w.setBlockAndUpdate(new BlockPos(3,y+1,4),Blocks.CRAFTING_TABLE.defaultBlockState());
                p.getAbilities().flying=false;p.onUpdateAbilities();
                p.teleportTo(w,.5,y+1,3.5,0,26);
                ball(w,.5,y+1,5,false);
                ball(w,2.5,y+1,5,false);
                ball(w,-1.5,y+1,5,true);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Tiansuluo.GUN.get()));
                p.getInventory().setItem(1,new ItemStack(Tiansuluo.AMMO.get(),64));
                p.getInventory().setItem(2,new ItemStack(Tiansuluo.SPAWN_EGG.get(),16));
                for(int x=-3;x<=3;x++)for(int j=1;j<=3;j++)
                    w.setBlockAndUpdate(new BlockPos(x,y+j,13),Blocks.WHITE_WOOL.defaultBlockState());
                p.getInventory().setItem(4,new ItemStack(Tiansuluo.FRAGMENT.get(),64));
                p.getInventory().setItem(5,new ItemStack(Tiansuluo.STATUE.get(),1));
                p.getInventory().setItem(6,new ItemStack(Tiansuluo.BIG_EGG.get(),16));
                p.getInventory().setItem(7,new ItemStack(Tiansuluo.RUG.get(),8));
                p.getInventory().setItem(8,new ItemStack(Items.SHIELD));
                p.getInventory().selected=3;
                w.setBlockAndUpdate(new BlockPos(0,y+1,9),Tiansuluo.RUG.get().defaultBlockState()
                    .setValue(Trophy.FACING,net.minecraft.core.Direction.NORTH));
                commander=Tiansuluo.BIG.get().create(w);
                commander.moveTo(.5,y+1,20,180,0);
                w.addFreshEntity(commander);
                var patient=mob(w,.5,y+1,10);
                patient.setNoAi(false);
                patient.setHealth(3);
                for(int k=-2;k<=2;k++){
                    var m=mob(w,k*1.4+.5,y+1,21+Math.abs(k)*.55);
                    m.setNoAi(false);
                }
            }
            if(scene.startsWith("gun")) {
                for(int x=-4;x<=4;x++)for(int j=1;j<=4;j++)
                    w.setBlockAndUpdate(new BlockPos(x,y+j,10),Blocks.WHITE_WOOL.defaultBlockState());
                p.teleportTo(w,.5,y+1,3.5,0,1.0f);
                p.setGameMode(GameType.SURVIVAL);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Tiansuluo.GUN.get()));
                p.getInventory().setItem(1,new ItemStack(Tiansuluo.AMMO.get(),24));
            }
            if(scene.startsWith("items")) {
                var items=List.of(Tiansuluo.SPAWN_EGG,Tiansuluo.FLUFF,Tiansuluo.EGG,Tiansuluo.ALKALI,
                        Tiansuluo.SOAKED,Tiansuluo.HARDENED,Tiansuluo.AMMO,Tiansuluo.GUN);
                for (int i=0;i<items.size();i++)p.getInventory().setItem(i,new ItemStack(items.get(i).get(),i==6?64:1));
            }
            if(scene.startsWith("bow")) {
                p.teleportTo(w,.5,y,.5,0,6.6f);
                front=mob(w,1.03,y+1,2.94);
                side=mob(w,-.22,y+1,2.94);
                side.moveTo(-.22,y+1,2.94,93,0);
                side.setYBodyRot(93); side.setYHeadRot(93);
                // Hold both marks while the companion crosses the 12-block boundary.
            }
            if(scene.startsWith("fire")) {
                p.teleportTo(w,.5,y,.5,0,6.2f);
                mob(w,-.52,y+1,3.15);burn=mob(w,.5,y+1,3.03);mob(w,1.52,y+1,3.15);
            }
            if(scene.startsWith("trail")) {
                p.getAbilities().flying=true;p.onUpdateAbilities();
                p.teleportTo(w,.5,y+7,-3,0,33);
                for(int x=-3;x<=3;x++) for(int z=5;z<=10;z+=2) mob(w,x*1.24+.5,y+1,z);
            }
        }
        int t=clock-start;
        if (scene.startsWith("inspect") && t==128) {
            var item=p.getMainHandItem().copy();
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.OFF_HAND,item);
        }
        if (scene.startsWith("feed") && t==32) front.mobInteract(p,InteractionHand.MAIN_HAND);
        if (scene.startsWith("loss")) {
            if (t==49) commander.setHealth(39);
            if (t==102) commander.setHealth(11);
        }
        if (scene.startsWith("mutiny") && t==32) {
            p.setGameMode(GameType.SURVIVAL);
            for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(-12,y-1,2,12,y+8,20))) m.setNoAi(false);
            // Force only the one-in-fifty roll for the recording. Use the normal growth path.
            if (front.isBaby()) {
                front.reportAttack(w,p);
                long seed=0;
                var rng=net.minecraft.util.RandomSource.create();
                do { rng.setSeed(++seed); } while (rng.nextInt(50)!=0);
                front.getRandom().setSeed(seed);
                front.setAge(0);
            }
        }
        if (scene.startsWith("mutiny") && t==146) p.setGameMode(GameType.CREATIVE);
        if (scene.startsWith("spark")) {
            if (t==37) { p.setGameMode(GameType.SURVIVAL); commander.setNoAi(false); commander.alarm(p); }
            if (t==54) { p.swing(InteractionHand.MAIN_HAND); Prod.apply(p.getMainHandItem(),p,commander,InteractionHand.MAIN_HAND,1); }
            if (t==117) p.setGameMode(GameType.CREATIVE);
        }
        if (scene.startsWith("blade") && t>=38 && t<=118 && (t-38)%20==0) {
            p.swing(InteractionHand.MAIN_HAND);
            var stack=p.getMainHandItem();
            if (t<118) {
                commander.hurt(commander.damageSources().playerAttack(p),.5f);
                stack.getItem().hurtEnemy(stack,commander,p);
                commander.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            }
            else {
                commander.hurt(commander.damageSources().playerAttack(p),18);
                stack.getItem().hurtEnemy(stack,commander,p);
            }
        }
        if (scene.startsWith("legion") || scene.startsWith("hammer")) {
            if (t==30) {
                p.setGameMode(GameType.SURVIVAL);
                for(var m:w.getEntitiesOfClass(Mob.class,new AABB(-12,y-1,2,12,y+8,20))) m.setNoAi(false);
            }
            if (t==31) commander.hurt(commander.damageSources().playerAttack(p),1);
            if (t>=30 && t<=132 && t%4==0) {
                var group=w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(-12,y-1,2,12,y+8,20));
                System.out.println("TSL fight "+scene+" t="+t+" player="+p.getHealth()+" z="+p.getZ()+
                    " boss="+commander.getZ()+" charge="+commander.hammerAge()+" target="+(commander.getTarget()==p)+
                    " troop="+group.stream().map(m->m.combatPhase().toString()).toList());
            }
            if ((scene.startsWith("legion") && p.getHealth()<=10) || t==133) p.setGameMode(GameType.CREATIVE);
        }
        if (scene.startsWith("cotton")) {
            if (t==260) p.teleportTo(w,.5,y+1,2.4,0,2);
            int hit=switch(t) {
                case 300 -> 11;
                case 334 -> 17;
                case 366 -> 18;
                case 406 -> 19;
                case 438,470 -> 9;
                default -> 0;
            };
            if (hit>0) commander.hurt(commander.damageSources().playerAttack(p),hit);
            if ((t%10==0 || t==487) && t<511)
                System.out.println("TSL cotton "+scene+" "+t+" "+commander.mood()+" hp="+commander.getHealth()+
                    " death="+commander.deathTime+" remains="+w.getEntitiesOfClass(Remains.class,commander.getBoundingBox().inflate(10)).size());
        }
        if (stage(scene) && t==32 && !scene.startsWith("show") && !scene.startsWith("wear")) {
            var ds=front.damageSources();
            if(scene.startsWith("crawl")) {
                Remains.scatter(w,front,Remains.Kind.CRAWL,new net.minecraft.world.phys.Vec3(-.56,0,-.83));
                front.discard();
            } else {
                if (scene.startsWith("blast")||scene.startsWith("roll")) front.setYBodyRot(90);
                if (scene.startsWith("shell")) front.setHealth(4);
                front.hurt(scene.startsWith("water")?ds.drown():scene.startsWith("char")?ds.onFire():
                    scene.startsWith("flat")?ds.fall():scene.startsWith("blast")?ds.explosion(null,null):ds.generic(),
                    scene.startsWith("shell")?4:20);
            }
        }
        if (scene.startsWith("ball")) {
            int i=take(scene);
            if(t>=30 && t<=40) {
                p.setSprinting(i==2 || i==4);
                double f=Math.min(1,(t-30)/(i==2||i==4?5.:9.));
                p.teleportTo(w,3.62-1.15*f,y+1,9.5,90,10);
            }
            if (t==41) p.setSprinting(false);
            if (t>=31 && t<=90 && t%3==0)
                System.out.println("TSL match "+scene+" t="+t+" x="+striker.getX()+" y="+(striker.getY()-y-1)+
                    " speed="+striker.getDeltaMovement()+" second="+(receiver==null?"-":receiver.getX()));
        }
        if (scene.startsWith("step")) {
            if (t==30) {
                Remains.scatter(w,front,Remains.Kind.CRAWL,new net.minecraft.world.phys.Vec3(0,0,-1));
                front.discard();
            }
            if (t>=75 && t<=86 || t>=99 && t<=110) {
                double f=t<=86?(86-t)/11.:(t-99)/11.;
                var heads=w.getEntitiesOfClass(Remains.class,p.getBoundingBox().inflate(5),Remains::crawling);
                if(!heads.isEmpty()) p.teleportTo(w,.5+.32+.95*f,y+1,heads.get(0).getZ()+.1,90,25);
            }
        }
        if (scene.startsWith("char") && t==92) {
            for (var part:w.getEntitiesOfClass(Remains.class,p.getBoundingBox().inflate(12)))
                part.hurt(part.damageSources().generic(),1);
        }
        if(scene.startsWith("gun")) {
            if(t==187) p.teleportTo(w,.5,y+1,4.5,18,0);
            if(t>=58 && t<=180 && t%3==0) {
                var gun=p.getMainHandItem();
                System.out.println("TSL burst "+t+" ammo="+p.getInventory().countItem(Tiansuluo.AMMO.get())+
                    " heat="+TiansuluoGun.heat(gun,w.getGameTime())+" cooling="+TiansuluoGun.cooldown(gun,w.getGameTime()));
            }
            if(t==180)System.out.println("TSL wall "+w.getBlockState(new BlockPos(0,y+1,10)));
        }
        if (scene.startsWith("bow")) {
            if (t==30) front.setHealth(3);
            if (t==54) side.moveTo(-.22,y+1,17.0,93,0);
            if (t==130) side.moveTo(-.22,y+1,2.94,93,0);
            if (t==149) front.heal(9);
        }
        if(scene.startsWith("fire") && t==32) burn.setSecondsOnFire(4);
        if(scene.startsWith("trail") && t==32)
            for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,p.getBoundingBox().inflate(30))) {
                m.setNoAi(false);
                if(m.getZ()<6.0)m.setSecondsOnFire(4);
            }
        if(scene.startsWith("trail") && t%20==0 && t<=140){
            int n=0;
            for(int x=-9;x<=9;x++) for(int z=2;z<=18;z++)
                if(w.getBlockState(new BlockPos(x,y+1,z)).is(Blocks.FIRE))n++;
            System.out.println("TSL trail "+t+" groundFire="+n);
        }
    }
}
