package dev.tiansuluo;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraftforge.registries.*;

public final class Burrow extends Structure {
    static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,Tiansuluo.ID);
    static final Codec<Burrow> CODEC=simpleCodec(Burrow::new);
    static final RegistryObject<StructureType<Burrow>> TYPE=TYPES.register("burrow",()->()->CODEC);
    static final RegistryObject<StructureType<WaterGate>> GATE=TYPES.register("water_gate",()->()->WaterGate.CODEC);
    static final RegistryObject<StructureType<RiverSite>> REEDS=site(RiverSite.Kind.REEDS);
    static final RegistryObject<StructureType<RiverSite>> FISH=site(RiverSite.Kind.FISH);
    static final RegistryObject<StructureType<RiverSite>> MANOR=site(RiverSite.Kind.MANOR);
    private static RegistryObject<StructureType<RiverSite>> site(RiverSite.Kind kind){
        return TYPES.register(kind.id(),()->()->simpleCodec(s->new RiverSite(s,kind)));
    }
    public Burrow(StructureSettings settings){super(settings);}
    @Override public StructureType<?> type(){return TYPE.get();}

    private static int floor(GenerationContext c,int x,int z) {
        return c.chunkGenerator().getFirstFreeHeight(x,z,Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if(!Tiansuluo.GENERATE_BURROWS.get())return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=floor(c,x,z),sea=c.chunkGenerator().getSeaLevel();
        if(y<sea || y<c.heightAccessor().getMinBuildHeight()+13 || y>c.heightAccessor().getMaxBuildHeight()-10)
            return Optional.empty();
        // Sample base terrain only. No adjacent chunk loads or village searches during generation.
        boolean shore=false;
        for(int dx=-10;dx<=10;dx+=10)for(int dz=-10;dz<=10;dz+=10) {
            if(dx==0 && dz==0)continue;
            int ground=floor(c,x+dx,z+dz);
            if(Math.abs(ground-y)>2 || ground<sea-1)return Optional.empty();
            shore|=ground<sea;
        }
        if(!shore && y>sea+4 && c.random().nextInt(3)!=0)return Optional.empty();
        var pool=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL)
            .getHolderOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL,Tiansuluo.id("burrow/grove")));
        return JigsawPlacement.addPieces(c,pool,Optional.of(Tiansuluo.id("anchor")),1,
            new BlockPos(x,y,z),false,Optional.empty(),48);
    }

    static BlockPos local(PoolElementStructurePiece root,int x,int y,int z) {
        return root.getPosition().offset(new BlockPos(x,y,z).rotate(root.getRotation()));
    }

    @Override public void afterPlace(WorldGenLevel w,StructureManager sm,ChunkGenerator gen,RandomSource random,
            BoundingBox clip,ChunkPos chunk,PiecesContainer parts) {
        if(parts.isEmpty() || !(parts.pieces().get(0) instanceof PoolElementStructurePiece root))return;
        ResidentPost.plan(w,local(root,12,1,15),root.getRotation(),clip,false);
    }
}
