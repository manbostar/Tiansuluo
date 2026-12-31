package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** One scheduled block per resident. Both state and pending tick belong to the same chunk. */
final class ResidentPost extends Block {
    private static final int[][] DEN={{-3,0},{-5,2},{0,4},{-5,6},{-1,6}};
    private static final int[][] GATE={{0,-3,0},{-3,1,15},{3,1,6},{-6,0,16},{6,0,7},
        {-3,-4,3},{3,-4,5},{0,6,4},{0,5,2}};
    // Append slots only. Previously saved marker numbers must never change.
    static final int[][] RIVER={
        {1,-2,0,8},{1,2,0,6},
        {2,-3,0,9},{2,2,0,9},{2,0,1,7},
        {3,8,-7,0},{3,-3,13,6},{3,3,13,1},{3,-9,-2,12},{3,6,-3,5},
        {3,-12,1,9},{3,12,1,3},{3,0,-12,7},{3,-3,-4,10},
        {3,-16,2,13},{3,-8,2,13},{3,3,2,13},{3,-5,-4,13},
        {3,-13,2,14},{3,6,2,14},{3,-5,-9,17},{3,7,-5,15}};
    private static final int FIRST=DEN.length+GATE.length;
    private static final IntegerProperty SLOT=IntegerProperty.create("slot",0,FIRST+RIVER.length-1);
    static void river(WorldGenLevel w,BlockPos anchor,Rotation rot,BoundingBox clip,RiverSite.Kind kind){
        var marker=Tiansuluo.RESIDENT_POST.get();
        for(int i=0;i<RIVER.length;i++){
            int[] a=RIVER[i];
            if(a[0]!=kind.ordinal()+1)continue;
            var pos=anchor.offset(new BlockPos(a[1],0,a[2]).rotate(rot));
            if(!clip.isInside(pos)||!w.getBlockState(pos).isAir())continue;
            var state=marker.defaultBlockState().setValue(SLOT,FIRST+i).setValue(TURN,rot.ordinal());
            if(w.setBlock(pos,state,Block.UPDATE_CLIENTS))w.scheduleTick(pos,marker,2+i);
        }
    }
    private static final IntegerProperty TURN=IntegerProperty.create("turn",0,3);

    ResidentPost(){super(Properties.of().noCollission().noOcclusion().noLootTable().replaceable());}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(SLOT,TURN);}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}

    static void plan(WorldGenLevel w,BlockPos anchor,Rotation rot,BoundingBox clip,boolean gate){
        int[][] slots=gate?GATE:DEN;
        var marker=Tiansuluo.RESIDENT_POST.get();
        for(int i=0;i<slots.length;i++){
            int[] a=slots[i];
            var pos=anchor.offset(new BlockPos(a[0],0,a[1]).rotate(rot));
            if(!clip.isInside(pos)||!w.getBlockState(pos).isAir())continue;
            var state=marker.defaultBlockState().setValue(SLOT,(gate?DEN.length:0)+i).setValue(TURN,rot.ordinal());
            if(w.setBlock(pos,state,Block.UPDATE_CLIENTS))w.scheduleTick(pos,marker,2+i);
        }
    }

    @Override public void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource random){
        // Consume once before firing any entity events. Other chunks need not be loaded.
        if(!w.getBlockState(pos).is(this)||!w.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS))return;
        int slot=state.getValue(SLOT);
        var rot=Rotation.values()[state.getValue(TURN)];
        if(slot>=FIRST){
            int[] a=RIVER[slot-FIRST];
            var center=pos.subtract(new BlockPos(a[1],0,a[2]).rotate(rot));
            Abbey.spawn(w,center,rot,a);
            return;
        }
        boolean gate=slot>=DEN.length;
        int[] a=gate?GATE[slot-DEN.length]:DEN[slot];
        var anchor=pos.subtract(new BlockPos(a[0],0,a[1]).rotate(rot));
        if(gate){
            WaterGate.spawnGuard(w,anchor,pos,a[2],rot);
            return;
        }
        Mob resident=slot==4?Tiansuluo.BIG.get().create(w):Tiansuluo.MOB.get().create(w);
        if(resident==null)return;
        resident.moveTo(pos.getX()+.5,pos.getY()+.08,pos.getZ()+.5,random.nextFloat()*360,0);
        resident.setPersistenceRequired();
        if(resident instanceof TiansuluoEntity t){
            t.rollVariant(Tiansuluo.WILD_VARIANTS.get());
            t.errand.bind(anchor,rot);
        }else ((BigTiansuluoEntity)resident).guard(pos);
        w.addFreshEntity(resident);
    }
}
