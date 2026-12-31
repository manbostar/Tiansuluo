package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Development-only fixture. Only the world created by this invocation may be changed.
@Mod.EventBusSubscriber(modid=Tiansuluo.ID,value=Dist.CLIENT)
public final class Preview {
    private static final String MODE=System.getProperty("tiansuluo.preview","");
    private static final String NAME="TSL-"+MODE+"-"+System.currentTimeMillis();
    private static boolean started=false;
    private static volatile int ticks=0;
    private static int last=-1;
    private static TiansuluoEntity a,b,c;

    @SubscribeEvent
    public static void onSound(net.minecraftforge.client.event.sound.PlaySoundSourceEvent e) {
        if (MODE.equals("audio")) { PreviewAudio.record(e.getSound()); return; }
        if ((!MODE.equals("studio") && !MODE.startsWith("top")) || e.getSound()==null || PreviewStudio.released) return;
        var sound=e.getSound();
        if (Tiansuluo.ID.equals(sound.getLocation().getNamespace())) {
            System.out.println("TSL voice "+ticks+" "+sound.getLocation()+" "+sound.getSound().getLocation());
        }
    }

    @SubscribeEvent
    public static void tripod(TickEvent.RenderTickEvent event) {
        if (!(MODE.equals("distance") || MODE.equals("works") || MODE.equals("studio") || MODE.equals("blade") || MODE.equals("spin") || MODE.equals("den") || MODE.equals("burrow") || MODE.equals("bonds") || MODE.equals("implant") || MODE.equals("kitchen") || MODE.equals("wild") || MODE.equals("line") || MODE.equals("kin") || MODE.equals("faces") || MODE.equals("neck") || MODE.equals("crew") || MODE.equals("yard")) || PreviewStudio.tripod==null) return;
        Minecraft mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null) return;
        mc.cameraEntity=event.phase==TickEvent.Phase.START ? PreviewStudio.tripod : mc.player;
    }

    @SubscribeEvent
    public static void client(TickEvent.ClientTickEvent event) {
        if (MODE.isEmpty() || event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getInstance();
        if (!started && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            started=true;
            mc.options.pauseOnLostFocus=false;
            mc.options.fov().set(38);
            GameRules rules=new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            var settings=new LevelSettings(NAME,GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(NAME,settings,new WorldOptions(9201L,MODE.equals("burrow")||MODE.equals("works")||MODE.equals("shore"),false),
                access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(MODE.equals("burrow")||MODE.equals("works")||MODE.equals("shore")?WorldPresets.NORMAL:WorldPresets.FLAT)
                    .value().createWorldDimensions());
            return;
        }
        if (MODE.equals("guide")) return;
        if (!started || mc.player==null || mc.level==null || ticks<1 || last==ticks) return;
        if (MODE.equals("studio") && PreviewStudio.released) return;
        mc.options.hideGui=!MODE.startsWith("gun");
        int t=ticks;
        if(MODE.equals("shore")){
            if(last<140&&t>=140)save(mc,"gate");
            last=t;if(t>175)mc.stop();return;
        }
        if(MODE.equals("gate")){
            if(last<80&&t>=80)save(mc,"hall");
            if(last<135&&t>=135)save(mc,"crew");
            if(last<225&&t>=225)save(mc,"fight");
            last=t;if(t>255)mc.stop();return;
        }
        if(MODE.equals("works")||MODE.equals("distance")){PreviewWorks.client(mc,t,last);last=t;return;}
        if(MODE.equals("kitchen")){PreviewKitchen.client(mc,t,last);last=t;return;}
        if(MODE.equals("wild")){PreviewWild.client(mc,t,last);last=t;return;}
        if(MODE.equals("line")){PreviewLine.client(mc,t,last);last=t;return;}
        if(MODE.equals("kin")){PreviewKin.client(mc,t,last);last=t;return;}
        if(MODE.equals("faces")){PreviewFaces.client(mc,t,last);last=t;return;}
        if(MODE.equals("neck")){
            PreviewNeck.client(mc,t);
            if(t>=30&&t<224)save(mc,"frame"+(1000+t));
            last=t;if(t>=232)mc.stop();return;
        }
        if(MODE.equals("crew")){
            String shot=PreviewCrew.client(mc,t,last);
            if(shot!=null)save(mc,shot);
            last=t;if(t>=PreviewCrew.END)mc.stop();return;
        }
        if(MODE.equals("yard")){
            String shot=PreviewYard.client(mc,t,last);
            if(shot!=null)save(mc,shot);
            last=t;if(t>=PreviewYard.END)mc.stop();return;
        }
        if(MODE.equals("implant")){
            String shot=PreviewImplant.client(mc,t,last);
            if(shot!=null)save(mc,shot);
            last=t;if(t>=334)mc.stop();return;
        }
        if(MODE.equals("bonds")){
            String shot=PreviewBonds.client(mc,t,last);
            if(shot!=null)save(mc,shot);
            last=t;
            if(t>=410)mc.stop();
            return;
        }
        if(MODE.equals("burrow")){
            String shot=PreviewBurrow.client(mc,t,last);
            if(shot!=null)save(mc,shot);
            last=t;
            if(t>=PreviewBurrow.END)mc.stop();
            return;
        }
        if(MODE.equals("export")||MODE.equals("gate_export")) {if(t>25) mc.stop(); return;}
        if (MODE.equals("studio")) {
            PreviewStudio.client(mc,t);
            last=t;
            return;
        }
        if (MODE.equals("den")) {
            String shot=PreviewDen.client(mc,t,last);
            if(shot!=null) save(mc,shot);
            last=t;
            if(t>=155) mc.stop();
            return;
        }
        if (MODE.equals("spin")) {
            mc.options.hideGui=mc.screen==null;
            if(mc.player.containerMenu instanceof TopMenu menu)
                for(int n=3;n<=5;n++) if(last<7*n && t>=7*n) mc.gameMode.handleInventoryButtonClick(menu.containerId,n);
            if(last<48 && t>=48) save(mc,"menu");
            if(last<64 && t>=64) save(mc,"ready");
            if(last<70 && t>=70) {
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
                cam.moveTo(12,mc.level.getMinBuildHeight()+9.2-cam.getEyeHeight(),6.65,90,14);
                cam.setOldPosAndRot();
                cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                PreviewStudio.tripod=cam;
            }
            if((last<60 && t>=60) || (last<103 && t>=103)) {
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
                cam.moveTo(.5,mc.level.getMinBuildHeight()+5.91-cam.getEyeHeight(),.95,0,17);
                cam.setOldPosAndRot();
                cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                PreviewStudio.tripod=cam;
            }
            if((t>=73 && t<=99) || (t>=110 && t<=180) || (t>=372 && t<=452)) save(mc,"shot"+t);
            last=t;
            if(t>=461) mc.stop();
            return;
        }
        if (MODE.equals("blade")) {
            mc.options.hideGui=mc.screen==null;
            if (last<28 && t>=28) save(mc,"menu");
            if (last<41 && t>=41 && mc.player.containerMenu instanceof TopMenu menu)
                mc.gameMode.handleInventoryButtonClick(menu.containerId,2);
            if (last<54 && t>=54) save(mc,"installed");
            if (last<70 && t>=70) save(mc,"ring");
            if (last<74 && t>=74) {
                var cam=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
                cam.moveTo(11.7,mc.level.getMinBuildHeight()+8.35-cam.getEyeHeight(),6.65,90,16);
                cam.setOldPosAndRot();
                cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
                PreviewStudio.tripod=cam;
            }
            if (t>=93 && t<=108) mc.options.keyUse.setDown(true);
            if (last<93 && t>=93) mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND);
            if (t>=109) mc.options.keyUse.setDown(false);
            if (t>=77 && t<=143) save(mc,"lane"+t);
            last=t;
            if(t>=162) mc.stop();
            return;
        }
        if (MODE.equals("audio")) { PreviewAudio.client(mc,t); last=t; return; }
        if (MODE.startsWith("top")) {
            mc.options.hideGui=(t>=121 && t<180) || t>=200;
            if(t>=15 && t<=229 && (t%2==0 || (t>=123 && t<179))) save(mc,"tick"+t);
            last=t;
            if(t>=244) mc.stop();
            return;
        }
        if (MODE.startsWith("field")) {
            mc.options.hideGui=t>75;
            int[] moments={32,46,69,110,127,146};
            String[] names={"egg","hello","awake","plains","spawn","group"};
            for(int i=0;i<names.length;i++) if(last<moments[i] && t>=moments[i]) save(mc,names[i]);
            last=t;
            if(t>=165) mc.stop();
            return;
        }
        if (MODE.startsWith("flock")) {
            if((t>=16 && t<=87) || (t>=133 && t<=207)) save(mc,"tick"+t);
            last=t;
            if(t>=218) mc.stop();
            return;
        }
        if (MODE.startsWith("reaction")) {
            int[] moments={24,54,87,126,149,158,168,185,239,263};
            String[] names={"before","wail","cry","sad","fire","flame","smoke","ash","cool","after"};
            for(int i=0;i<names.length;i++) if(last<moments[i] && t>=moments[i]) save(mc,names[i]);
            if(t>=24 && t<=268 && t%2==0) save(mc,"tick"+t);
            last=t;
            if(t>=281) mc.stop();
            return;
        }
        if (MODE.startsWith("gun")) {
            mc.options.keyUse.setDown(t>=75 && t<111);
            if (t>=68 && t<=128) save(mc,"tick"+t);
            String[] names={"recipe","aim","trail","blast","burst","after"};
            int[] at={36,69,78,81,91,148};
            for(int i=0;i<names.length;i++) if(last<at[i] && t>=at[i]) save(mc,names[i]);
            last=t;
            if(t>=175) mc.stop();
            return;
        }
        if (MODE.equals("heating")) {
            if(last<135 && t>=135) save(mc,"smoker");
            if(last<235 && t>=235) save(mc,"furnace");
            last=t;
            if(t>=258) mc.stop();
            return;
        }
        if (MODE.equals("craft")) {
            String[] captions={"alkali","soak","buckets","press","ammo"};
            for(int i=0;i<captions.length;i++) {
                int trigger=36+i*20;
                if(last<trigger && t>=trigger) save(mc,captions[i]);
            }
            last=t;
            if(t>=145) mc.stop();
            return;
        }
        if(last<41 && t>=41) save(mc,"idle");
        if(last<69 && t>=69) save(mc,"cotton");
        if(last<103 && t>=103) save(mc,"fire");
        if(last<155 && t>=155) save(mc,"drops");
        last=t;
        if(t>=200) mc.stop();
    }

    static void save(Minecraft mc,String suffix) {
        Screenshot.grab(mc.gameDirectory,MODE+"-"+suffix+".png",mc.getMainRenderTarget(),
                result->System.out.println("TSL screenshot "+result.getString()));
    }

    @SubscribeEvent
    public static void server(TickEvent.ServerTickEvent event) {
        if (MODE.isEmpty() || event.phase!=TickEvent.Phase.END) return;
        var server=event.getServer();
        if (!NAME.equals(server.getWorldData().getLevelName()) || server.getPlayerList().getPlayerCount()!=1) return;
        ServerLevel world=server.overworld();
        ServerPlayer p=server.getPlayerList().getPlayers().get(0);
        if(p.tickCount<45) return;
        if (MODE.equals("studio") && PreviewStudio.released) return;
        int t=++ticks;
        if(MODE.equals("shore")){
            if(t==1){
                p.setGameMode(GameType.SPECTATOR);
                world.setDayTime(2200);
                var def=world.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                    net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,Tiansuluo.id("water_gate")));
                var found=world.getChunkSource().getGenerator().findNearestMapStructure(world,net.minecraft.core.HolderSet.direct(def),p.blockPosition(),24,false);
                if(found==null)throw new IllegalStateException("No gate");
                var cp=new net.minecraft.world.level.ChunkPos(found.getFirst());
                var start=world.getChunk(cp.x,cp.z).getStartForStructure(def.value());
                var root=(net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece)start.getPieces().get(0);
                var bell=Burrow.local(root,10,6,8);
                System.out.println("SHORE "+bell+" "+world.getBlockState(bell));
                p.teleportTo(world,bell.getX()+13,bell.getY()+13,bell.getZ()-27,25,20);
            }
            if(t==120){
                var area=p.getBoundingBox().inflate(60);
                System.out.println("SHORE captains="+world.getEntitiesOfClass(BigTiansuluoEntity.class,area,g->g.captain()).size()+" guards="+world.getEntitiesOfClass(TiansuluoEntity.class,area,m->m.marine()!=0).size());
            }
            return;
        }
        if(MODE.equals("gate")){
            if(t==2){
                world.setDayTime(3000);
                p.teleportTo(world,.5,-60,.5,0,0);
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"tsl_gate");
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(world,12,-47,-13,24,19);
            }
            if(t==95)p.teleportTo(world,.5,-57,3.5,0,18);
            if(t==146){
                p.teleportTo(world,.5,-60,8.5,0,0);
                p.setGameMode(GameType.SURVIVAL);
            }
            if(t==165||t==215){
                for(var g:world.getEntitiesOfClass(BigTiansuluoEntity.class,p.getBoundingBox().inflate(30))){
                    if(t==165)g.alarm(p);
                    System.out.println("GATE "+g.blockPosition()+" captain="+g.captain()+" guards="+world.getEntitiesOfClass(TiansuluoEntity.class,p.getBoundingBox().inflate(32),m->m.marine()!=0).size()+" target="+(g.getTarget()!=null));
                }
            }
            return;
        }
        if(MODE.equals("gate_export")){if(t==2)new PreviewWorkshop(world).waterGate();return;}
        if(MODE.equals("works")||MODE.equals("distance")) {PreviewWorks.server(world,p,t);return;}
        if(MODE.equals("kitchen")) {PreviewKitchen.server(world,p,t);return;}
        if(MODE.equals("wild")) {PreviewWild.server(world,p,t);return;}
        if(MODE.equals("line")) {PreviewLine.server(world,p,t);return;}
        if(MODE.equals("kin")) {PreviewKin.server(world,p,t);return;}
        if(MODE.equals("faces")) {PreviewFaces.server(world,p,t);return;}
        if(MODE.equals("neck")) {PreviewNeck.server(world,p,t);return;}
        if(MODE.equals("crew")) {PreviewCrew.server(world,p,t);return;}
        if(MODE.equals("yard")) {PreviewYard.server(world,p,t);return;}
        if(MODE.equals("implant")) {PreviewImplant.server(world,p,t);return;}
        if(MODE.equals("bonds")) {PreviewBonds.server(world,p,t);return;}
        if(MODE.equals("burrow")) {PreviewBurrow.server(world,p,t);return;}
        if(MODE.equals("export")) {
            if(t==2) new PreviewWorkshop(world).build();
            return;
        }
        if(t==1) {
            world.setDayTime(2400);
            var y=world.getMinBuildHeight()+4;
            p.teleportTo(world, .5,y,.5,0,6.2f);
            for(int x=-9;x<=9;x++)for(int z=2;z<15;z++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.GRASS_BLOCK.defaultBlockState());
            a=place(world,-.52,y+1,3.16,202);
            b=place(world,.5,y+1,3.03,180);
            c=place(world,1.52,y+1,3.16,159);
        }
        if (MODE.equals("guide")) return;
        if (MODE.equals("den")) { if(t==2) PreviewDen.setUp(world,p,a,b,c); return; }
        if (MODE.equals("spin")) { PreviewSpin.server(t,world,p,a,b,c); return; }
        if (MODE.equals("blade")) { PreviewBlade.server(t,world,p,a,b,c); return; }
        if (MODE.equals("audio")) { PreviewAudio.server(t,a,b,c); return; }
        if (MODE.startsWith("top")) {
            PreviewTop.tick(t,world,p,a,b,c);
            return;
        }
        if (MODE.equals("studio")) {
            PreviewStudio.server(world,p,t);
            return;
        }
        if (MODE.startsWith("field")) {
            PreviewField.tick(t,world,p,a,b,c);
            return;
        }
        if (MODE.startsWith("flock")) {
            if(t==3) {
                int y=world.getMinBuildHeight()+4;
                a.discard();b.discard();c.discard();
                for(int x=-16;x<=16;x++) for(int z=2;z<=31;z++)
                    world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.GRASS_BLOCK.defaultBlockState());
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(world,.5,y+5.4,-3.5,0,28);
                a=place(world,-1.75,y+1,4.9,192);
                b=place(world,.5,y+1,4.55,180);
                c=place(world,2.75,y+1,4.9,168);
                place(world,1.65,y+1,6.35,155);
                place(world,-.65,y+1,6.35,205);
            }
            if(t==31) {
                for(var mob:world.getEntitiesOfClass(TiansuluoEntity.class,b.getBoundingBox().inflate(6))) mob.setNoAi(false);
                b.hurt(b.damageSources().playerAttack(p),2);
            }
            if(t==108) {
                int y=world.getMinBuildHeight()+4;
                for (var mob:world.getEntitiesOfClass(TiansuluoEntity.class,p.getBoundingBox().inflate(60))) mob.discard();
                p.teleportTo(world,.5,y+2.8,-2.5,0,20);
                b=place(world,2.2,y+1,5.2,175);
                for(int x=-4;x<0;x++)for(int z=4;z<=6;z++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.WATER.defaultBlockState());
            }
            if(t==147) {
                b.setNoAi(false);
                b.setSecondsOnFire(4);
            }
            if(t>=148 && t%4==0) System.out.println("TSL fire demo "+t+" pos="+b.position()
                +" hp="+b.getHealth()+" burning="+b.isOnFire()+" water="+b.isInWater()+" soot="+b.isCharred());
            if(t==38 || t==61 || t==98) {
                for(var mob:world.getEntitiesOfClass(TiansuluoEntity.class,p.getBoundingBox().inflate(40)))
                    System.out.println("TSL runner "+t+" "+mob.face()+" "+mob.position()+" path="+!mob.getNavigation().isDone());
            }
            return;
        }
        if (MODE.startsWith("reaction")) {
            if(t==32) b.hurt(b.damageSources().generic(),8);
            if(t==130) c.setSecondsOnFire(2);
            if(t%10==0) System.out.println("TSL faces "+t+" "+a.face()+" "+b.face()+" "+c.face()
                +" low="+b.isLeaking()+" char="+c.isCharred()+" hp="+c.getHealth());
            return;
        }
        if (MODE.startsWith("gun")) {
            if(t==4) {
                int y=world.getMinBuildHeight()+4;
                a.discard();b.discard();c.discard();
                p.teleportTo(world,.5,y,.5,0,1.8f);
                for(int x=-1;x<=1;x++) for(int j=1;j<=2;j++)
                    world.setBlockAndUpdate(new BlockPos(x,y+j,9),Blocks.WHITE_WOOL.defaultBlockState());
                b=place(world,.5,y+1,6.45,180);
                a=place(world,2.05,y+1,6.45,168);
                c=place(world,-1.05,y+1,6.45,196);
            }
            if(t==20) {
                var pos=p.blockPosition().east();
                world.setBlockAndUpdate(pos,Blocks.CRAFTING_TABLE.defaultBlockState());
                p.openMenu(new SimpleMenuProvider((id,inv,pl)->new CraftingMenu(id,inv,
                        ContainerLevelAccess.create(world,pos)),Component.translatable("container.crafting")));
                grid(p,Tiansuluo.HARDENED.get(),Items.IRON_INGOT,Items.REDSTONE);
            }
            if(t==44) {
                var slot=p.containerMenu.getSlot(0);
                var gun=slot.remove(1);
                slot.onTake(p,gun);
                p.closeContainer();
                p.setGameMode(GameType.SURVIVAL);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,gun);
                p.getInventory().setItem(1,new ItemStack(Tiansuluo.AMMO.get(),8));
            }
            if(t>=75 && t<118 && t%2==0) System.out.println("TSL tick "+t+" ammo "+p.getInventory().countItem(Tiansuluo.AMMO.get()));
            if(t==141) System.out.println("TSL demo: ammo left="+p.getInventory().countItem(Tiansuluo.AMMO.get())+
                " target health="+b.getHealth()+" wall="+world.getBlockState(new BlockPos(0,p.getBlockY()+1,9)));
            return;
        }
        if (MODE.equals("heating")) {
            BlockPos furnace=p.blockPosition().east(),smoker=p.blockPosition().west();
            if(t==4) {
                p.setGameMode(GameType.SURVIVAL);
                world.setBlockAndUpdate(furnace,Blocks.FURNACE.defaultBlockState());
                world.setBlockAndUpdate(smoker,Blocks.SMOKER.defaultBlockState());
                for(var pos:new BlockPos[]{furnace,smoker}) {
                    var machine=(net.minecraft.world.Container)world.getBlockEntity(pos);
                    machine.setItem(0,new ItemStack(Tiansuluo.SOAKED.get(),2));
                    machine.setItem(1,new ItemStack(Items.COAL));
                }
            }
            if(t==8) p.getInventory().add(new ItemStack(Tiansuluo.FLUFF.get(),2));
            if(t==14) p.getInventory().add(new ItemStack(Tiansuluo.SOAKED.get()));
            if(t==20) p.getInventory().add(new ItemStack(Tiansuluo.HARDENED.get()));
            if(t==26) p.getInventory().add(new ItemStack(Tiansuluo.EGG.get()));
            if(t==40) {
                int known=0;
                for(var recipe:world.getRecipeManager().getRecipes()) {
                    if(recipe.getId().getNamespace().equals(Tiansuluo.ID) && p.getRecipeBook().contains(recipe)) {
                        System.out.println("TSL unlocked "+recipe.getId());
                        known++;
                    }
                }
                System.out.println("TSL known recipes="+known);
            }
            if(t==116 || t==216) {
                var pos=t==116 ? smoker : furnace;
                if(t==216) p.closeContainer();
                p.openMenu(world.getBlockState(pos).getMenuProvider(world,pos));
                var output=p.containerMenu.getSlot(2).getItem();
                System.out.println("TSL cooked "+pos+" "+output+" valid="+output.is(Tiansuluo.HARDENED.get()));
            }
            return;
        }
        if (MODE.equals("craft")) {
            if(t==24){
                var pos=p.blockPosition().east();
                world.setBlockAndUpdate(pos,Blocks.CRAFTING_TABLE.defaultBlockState());
                p.openMenu(new SimpleMenuProvider((id,inv,pl)->new CraftingMenu(id,inv,
                        ContainerLevelAccess.create(world,pos)),Component.translatable("container.crafting")));
                grid(p,Items.WATER_BUCKET,Items.CHARCOAL,Items.BONE_MEAL);
            }
            if(t==44) grid(p,Tiansuluo.FLUFF.get(),Tiansuluo.FLUFF.get(),Tiansuluo.ALKALI.get(),Items.MILK_BUCKET);
            if(t==64) {
                var output=p.containerMenu.getSlot(0);
                var stack=output.remove(1);
                output.onTake(p,stack);
                p.getInventory().add(stack);
                p.containerMenu.broadcastChanges();
            }
            if(t==84) grid(p,Tiansuluo.SOAKED.get(),Items.IRON_INGOT);
            if(t==104) grid(p,Tiansuluo.EGG.get(),Items.GUNPOWDER);
            return;
        }
        if(t==65) b.hurt(b.damageSources().playerAttack(p),2);
        if(t==95) c.setSecondsOnFire(12);
        if(t==105) c.hurt(c.damageSources().inFire(),8);
        if(t==119) b.hurt(b.damageSources().playerAttack(p),30);
        if(t==165) a.setNoAi(false);
    }

    private static void grid(ServerPlayer player, Item... items) {
        var menu=player.containerMenu;
        if(!(menu instanceof CraftingMenu)) throw new IllegalStateException("No crafting menu");
        for(int i=1;i<=9;i++)menu.getSlot(i).set(i<=items.length?new ItemStack(items[i-1]):ItemStack.EMPTY);
        menu.broadcastChanges();
    }

    private static TiansuluoEntity place(ServerLevel level,double x,double y,double z,float yaw) {
        var mob=Tiansuluo.MOB.get().create(level);
        mob.moveTo(x,y,z,yaw,0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
    }
}
