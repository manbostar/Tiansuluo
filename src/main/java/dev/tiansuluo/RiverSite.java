package dev.tiansuluo;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class RiverSite extends Structure {
    enum Kind {
        REEDS(3,3), FISH(4,3), MANOR(20,16);
        final int x,z;
        Kind(int x,int z){this.x=x;this.z=z;}
        String id(){return "river_"+name().toLowerCase(Locale.ROOT);}
    }
    private final Kind kind;
    RiverSite(StructureSettings settings,Kind kind){super(settings);this.kind=kind;}
    public StructureType<?> type(){return switch(kind){
        case REEDS->Burrow.REEDS.get();case FISH->Burrow.FISH.get();case MANOR->Burrow.MANOR.get();
    };}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        boolean manor=kind==Kind.MANOR;
        if(!(manor?Tiansuluo.MANORS:Tiansuluo.OUTPOSTS).get())return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int sea=c.chunkGenerator().getSeaLevel(),lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
        int step=manor?10:4;
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++){
            int y=c.chunkGenerator().getFirstFreeHeight(x+a*step,z+b*step,Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
            lo=Math.min(lo,y);hi=Math.max(hi,y);
        }
        if(manor?(lo<sea-1||hi-lo>4||hi>sea+28):(lo>=sea||hi<sea||hi>sea+2))return Optional.empty();
        var pool=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL)
            .getHolderOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL,Tiansuluo.id(kind.id())));
        return JigsawPlacement.addPieces(c,pool,Optional.of(Tiansuluo.id("river")),1,
            new BlockPos(x,manor?hi-2:sea,z),false,Optional.empty(),48);
    }
    @Override public void afterPlace(WorldGenLevel w,StructureManager sm,ChunkGenerator gen,RandomSource random,
            BoundingBox clip,ChunkPos chunk,PiecesContainer parts){
        if(!parts.isEmpty() && parts.pieces().get(0) instanceof PoolElementStructurePiece root)
            ResidentPost.river(w,Burrow.local(root,kind.x,3,kind.z),root.getRotation(),clip,kind);
    }
    static int place(ServerLevel w,BlockPos center,Kind k){
        var start=center.offset(-k.x,-3,-k.z);
        var clip=BoundingBox.fromCorners(start.above(2),center.offset(k.x,k==Kind.MANOR?8:6,k.z));
        for(var at:BlockPos.betweenClosed(clip.minX(),clip.minY(),clip.minZ(),clip.maxX(),clip.maxY(),clip.maxZ())){
            if(w.isOutsideBuildHeight(at)||!w.getWorldBorder().isWithinBounds(at))return 0;
            var s=w.getBlockState(at);
            if(s.isAir()||s.is(Blocks.WATER)||s.is(Blocks.GRASS)||s.is(Blocks.TALL_GRASS))continue;
            if(at.getY()!=center.getY()-1||!(s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)))return 0;
        }
        var settings=new StructurePlaceSettings().setBoundingBox(clip).addProcessor(JigsawReplacementProcessor.INSTANCE);
        if(!w.getStructureManager().get(Tiansuluo.id(k.id())).orElseThrow().placeInWorld(w,start,start,settings,w.random,2))return 0;
        ResidentPost.river(w,center,Rotation.NONE,clip,k);
        return 1;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var cmd=Commands.literal("tsl_river").requires(s->s.hasPermission(2));
        for(var k:Kind.values())cmd.then(Commands.literal(k.name().toLowerCase(Locale.ROOT)).executes(c->{
            var p=c.getSource().getPlayerOrException();
            var center=p.blockPosition().relative(p.getDirection(),k.x+5);
            int done=place(p.serverLevel(),center,k);
            p.sendSystemMessage(Component.translatable(done==1?"abbey.ready":"abbey.space",center.toShortString()));
            return done;
        }));
        cmd.then(Commands.literal("mission").executes(c->{
            var p=c.getSource().getPlayerOrException();
            return Mission.spawn(p.serverLevel(),p.blockPosition().relative(p.getDirection(),5))?1:0;
        }));
        e.getDispatcher().register(cmd);
    }
}
