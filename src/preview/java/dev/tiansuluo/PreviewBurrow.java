package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.phys.*;

final class PreviewBurrow {
    static final int END=630;
    static volatile PoolElementStructurePiece root;
    static BlockPos at(int x,int y,int z){return Burrow.local(root,x,y,z);}
    static void server(ServerLevel w,ServerPlayer p,int t){
        if(t==1){
            w.setDayTime(2000);
            p.setGameMode(GameType.SPECTATOR);
            var reg=w.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var def=reg.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,Tiansuluo.id("burrow")));
            var found=w.getChunkSource().getGenerator().findNearestMapStructure(w,HolderSet.direct(def),p.blockPosition(),32,false);
            if(found==null)throw new IllegalStateException("No locations");
            var pos=found.getFirst();
            System.out.println("TSL found "+pos);
            var cp=new net.minecraft.world.level.ChunkPos(pos);
            var start=w.getChunk(cp.x,cp.z).getStartForStructure(def.value());
            if(start==null)throw new IllegalStateException("Missing start");
            var sets=w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
            var villages=sets.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE_SET,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("villages")));
            boolean close=w.getChunkSource().getGeneratorState().hasStructureChunkInRange(villages,cp.x,cp.z,12);
            System.out.println("TSL village candidate within 12 chunks="+close);
            if(close)throw new IllegalStateException("village overlap");
            var turns=java.util.EnumSet.noneOf(Rotation.class);
            var g=w.getChunkSource().getGenerator();
            for(int i=0;i<128 && turns.size()<4;i++){
                var sample=def.value().generate(w.registryAccess(),g,g.getBiomeSource(),w.getChunkSource().randomState(),
                    w.getStructureManager(),w.getSeed()+i,cp,0,w,biome->true);
                if(!sample.isValid()) continue;
                if(sample.getPieces().size()!=3)throw new IllegalStateException("Splice failed");
                var body=(PoolElementStructurePiece)sample.getPieces().get(0);
                for(int x:new int[]{-1,20})for(int z:new int[]{18,19}){
                    var door=Burrow.local(body,x,1,z);
                    if(sample.getPieces().stream().noneMatch(piece->piece.getBoundingBox().isInside(door)))
                        throw new IllegalStateException("Detached room");
                }
                turns.add(body.getRotation());
            }
            System.out.println("TSL sampled jigsaw rotations="+turns);
            root=(PoolElementStructurePiece)start.getPieces().get(0);
            System.out.println("TSL pieces="+start.getPieces().size()+" rotation="+root.getRotation()+" origin="+root.getPosition());
            for(var piece:start.getPieces())System.out.println("TSL part "+piece.getBoundingBox());
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)w.getChunk(cp.x+i,cp.z+j);
            var home=at(10,1,17);
            p.teleportTo(w,home.getX()+.5,home.getY()+1.0,home.getZ()+.5,0,0);
            System.out.println("TSL entrance "+at(9,10,3));
            for(int y=1;y<=9;y++)for(int x=9;x<=10;x++) {
                if(!w.getBlockState(at(x,y,13-y)).is(Den.STAIRS.get()))System.out.println("TSL broken stair "+y);
                for(int h=1;h<=3;h++)if(!w.getBlockState(at(x,y+h,13-y)).isAir())System.out.println("TSL blocked stair "+y);
            }
            for(int x=-1;x<=20;x++)for(int z=18;z<=19;z++)for(int y=1;y<=3;y++){
                var b=w.getBlockState(at(x,y,z));
                if(!b.isAir()&&!b.is(Den.MAT.get()))System.out.println("TSL obstruction "+x+" "+y+" "+z+" "+b);
            }
        }
        if(t%20==0){
            var box=new AABB(at(10,1,14)).inflate(36);
            var workers=w.getEntitiesOfClass(TiansuluoEntity.class,box);
            var store=(BarrelBlockEntity)w.getBlockEntity(at(12,1,15));
            int n=0;
            for(int i=0;i<store.getContainerSize();i++)n+=store.getItem(i).getCount();
            System.out.println("TSL time="+t+" harvest="+n+" boss="+w.getEntitiesOfClass(BigTiansuluoEntity.class,box).size()+
                " residents="+workers.stream().map(m->m.blockPosition().subtract(root.getPosition()).rotate(Rotation.values()[(4-root.getRotation().ordinal())%4]).toShortString()+(m.hasHarvest()?"*":"")).toList());
        }
    }
    static void camera(Minecraft mc,double x,double y,double z,float yaw,float pitch,float fov){
        var cam=new ArmorStand(mc.level,0,0,0);
        var v=new Vec3(x-.5,y,z-.5).yRot((float)(-Math.PI*.5*root.getRotation().ordinal())).add(Vec3.atBottomCenterOf(root.getPosition()));
        mc.options.fov().set((int)fov);
        cam.moveTo(v.x,v.y-cam.getEyeHeight(),v.z,yaw+root.getRotation().ordinal()*90,pitch);
        cam.setOldPosAndRot();cam.yHeadRotO=cam.yHeadRot=cam.getYRot();
        PreviewStudio.tripod=cam;
    }
    static String client(Minecraft mc,int t,int last){
        if(root==null||Boolean.getBoolean("tiansuluo.noCapture"))return null;
        double[][] views={
            {18,10,3.2,18,180,10,67},
            {70,10,11.5,3.1,0,42,64},
            {144,10,11.3,0.5,0,17,68},
            {198,13.65,11.65,.8,12,21,62},
            {275,10,11.5,.55,-22,21,72},
            {330,10,2.8,13.2,180,-43,59},
            {399,10,2.55,17.7,180,7,62},
            {458,11.6,2.5,17.9,176,15,57},
            {520,10,3.1,13.45,0,8,68}};
        for(var a:views)if(last<a[0] && t>=a[0])camera(mc,a[1],a[2],a[3],(float)a[4],(float)a[5],(float)a[6]);
        return t>=36 && t<=584 && t/2>last/2 ? String.format("frame%04d",t) : null;
    }
}
