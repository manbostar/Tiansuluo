package dev.tiansuluo;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class WaterGate extends Structure {
    static final Codec<WaterGate> CODEC=simpleCodec(WaterGate::new);
    WaterGate(StructureSettings settings){super(settings);}
    public StructureType<?> type(){return Burrow.GATE.get();}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(!Tiansuluo.GENERATE_GATES.get())return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ(),sea=c.chunkGenerator().getSeaLevel();
        int wet=0,dry=0;
        for(int i=-10;i<=10;i+=5)for(int j=-10;j<=10;j+=5){
            int h=c.chunkGenerator().getFirstFreeHeight(x+i,z+j,Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
            if(h>sea+2)return Optional.empty();
            if(h<sea)wet++;else dry++;
        }
        if(wet<5||dry<2)return Optional.empty();
        var pool=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL)
            .getHolderOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL,Tiansuluo.id("water_gate")));
        return JigsawPlacement.addPieces(c,pool,Optional.of(Tiansuluo.id("gate")),1,
            new BlockPos(x,sea,z),false,Optional.empty(),40);
    }
    @Override public void afterPlace(WorldGenLevel w,StructureManager sm,ChunkGenerator gen,RandomSource random,
            BoundingBox clip,ChunkPos chunk,PiecesContainer parts){
        if(!parts.isEmpty() && parts.pieces().get(0) instanceof PoolElementStructurePiece root)
            ResidentPost.plan(w,Burrow.local(root,10,6,8),root.getRotation(),clip,true);
    }
    static void spawnGuard(ServerLevel w,BlockPos bell,BlockPos pos,int role,Rotation rotation){
        Mob m=role==0?Tiansuluo.BIG.get().create(w):Tiansuluo.MOB.get().create(w);
        if(m==null)return;
        m.moveTo(pos.getX()+.5,pos.getY()+.03,pos.getZ()+.5,0,0);
        m.setPersistenceRequired();
        m.setCustomName(Component.translatable("gate.tiansuluo.role"+role));
        int hp=switch(role){case 0->120;case 15->36;case 16->24;case 1->22;case 5,6,7->18;case 4->34;default->12;};
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        m.setHealth(hp);
        if(m instanceof BigTiansuluoEntity b){b.commandPost(bell);b.watch.rotation=rotation;}
        else ((TiansuluoEntity)m).enlist(bell,role);
        w.addFreshEntity(m);
    }
    @SubscribeEvent public static void ring(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(event.getItemStack().is(Tiansuluo.DEED.get())||event.getItemStack().is(Tiansuluo.SECRET.get()))return;
        if(event.getLevel() instanceof ServerLevel w && w.getBlockState(event.getPos()).is(Blocks.BELL)
                && event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND){
            for(var boss:w.getEntitiesOfClass(BigTiansuluoEntity.class,new net.minecraft.world.phys.AABB(event.getPos()).inflate(24),
                    b->b.watch!=null && b.watch.bell.equals(event.getPos()) && b.isAlive()))
                boss.alarm(event.getEntity());
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("tsl_gate").requires(s->s.hasPermission(2)).executes(c->{
            var src=c.getSource();
            var p=src.getPlayerOrException();
            ServerLevel w=src.getLevel();
            BlockPos deck=p.blockPosition().relative(p.getDirection(),14).below();
            if(p.isInWater())deck=deck.atY(w.getSeaLevel());
            BlockPos start=deck.offset(-10,-5,-8);
            var template=w.getStructureManager().get(Tiansuluo.id("water_gate")).orElseThrow();
            var clip=BoundingBox.fromCorners(deck.offset(-10,0,-8),deck.offset(10,11,8));
            for(BlockPos at:BlockPos.betweenClosed(deck.offset(-10,0,-8),deck.offset(10,11,8))){
                var s=w.getBlockState(at);
                if(w.isOutsideBuildHeight(at)||!w.getWorldBorder().isWithinBounds(at)||(!s.isAir()&&!s.is(Blocks.WATER)&&!(at.getY()==deck.getY()&&s.is(Blocks.GRASS_BLOCK)))){
                    src.sendFailure(Component.translatable("gate.tiansuluo.space",at.toShortString()));return 0;
                }
            }
            // Clip the submerged piles in a demo so structures below ground stay intact.
            var settings=new StructurePlaceSettings().setBoundingBox(clip).addProcessor(JigsawReplacementProcessor.INSTANCE);
            if(!template.placeInWorld(w,start,start,settings,w.random,2))return 0;
            ResidentPost.plan(w,deck.above(),Rotation.NONE,clip,true);
            src.sendSuccess(()->Component.translatable("gate.tiansuluo.ready",start.offset(10,5,8).toShortString()),false);
            return 1;
        }));
    }
}
