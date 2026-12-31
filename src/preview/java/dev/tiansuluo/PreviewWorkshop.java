package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Creative-only workbench. Save the finished modules via vanilla structure blocks. */
final class PreviewWorkshop {
    final ServerLevel w;
    BlockPos origin;
    int width,height,depth;
    final Block wood=Den.POST.get(), joint=Den.JOINT.get(), mud=Den.DAUB.get(), brick=Den.BRICKS.get(),
        mat=Den.MAT.get(), lamp=Den.LAMP.get(), straw=Den.WEAVE.get(), mash=Den.STORE.get(), nest=Den.NEST.get();
    PreviewWorkshop(ServerLevel w){this.w=w;}
    void put(int x,int y,int z,BlockState s) {
        if(x<0||x>=width||y<0||y>=height||z<0||z>=depth)throw new IllegalArgumentException(x+" "+y+" "+z);
        w.setBlock(origin.offset(x,y,z),s,18);
    }
    void put(int x,int y,int z,Block b){ put(x,y,z,b.defaultBlockState()); }
    void box(int a,int b,int c,int d,int e,int f,Block t) {
        for(int x=a;x<=d;x++)for(int y=b;y<=e;y++)for(int z=c;z<=f;z++) put(x,y,z,t);
    }
    void begin(int offset,int x,int y,int z){
        origin=new BlockPos(offset,80,0); width=x;height=y;depth=z;
        box(0,0,0,x-1,y-1,z-1,STRUCTURE_VOID);
    }
    void save(String name) {
        BlockPos pos=origin.west();
        w.setBlock(pos,STRUCTURE_BLOCK.defaultBlockState().setValue(StructureBlock.MODE,StructureMode.SAVE),2);
        var editor=(StructureBlockEntity)w.getBlockEntity(pos);
        editor.setMode(StructureMode.SAVE);editor.setStructureName(Tiansuluo.id((name.equals("water_gate")||name.startsWith("river_"))?name:"burrow/"+name));
        editor.setStructurePos(new BlockPos(1,0,0));editor.setStructureSize(new Vec3i(width,height,depth));
        editor.setIgnoreEntities(true);
        if(!editor.saveStructure())throw new IllegalStateException("Failed to export "+name);
        System.out.println("TSL exported "+name);
    }
    void port(int x,int y,int z,FrontAndTop facing,String name,String pool,String target,String after) {
        put(x,y,z,JIGSAW.defaultBlockState().setValue(JigsawBlock.ORIENTATION,facing));
        var j=(JigsawBlockEntity)w.getBlockEntity(origin.offset(x,y,z));
        j.setName(Tiansuluo.id(name));j.setJoint(JigsawBlockEntity.JointType.ALIGNED);
        j.setTarget(Tiansuluo.id(target));j.setFinalState(after);
        j.setPool(ResourceKey.create(Registries.TEMPLATE_POOL,pool.isEmpty()?ResourceLocation.withDefaultNamespace("empty"):Tiansuluo.id("burrow/"+pool)));
    }
    void barrel(int x,int z,Direction d,String loot) {
        put(x,1,z,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,d));
        if(!loot.isEmpty())((BarrelBlockEntity)w.getBlockEntity(origin.offset(x,1,z))).setLootTable(Tiansuluo.id("chests/"+loot),0);
    }
    void room(int x0,int z0,int size,boolean woven) {
        for(int x=0;x<size;x++)for(int z=0;z<size;z++){
            int i=x0+x,j=z0+z;
            boolean edge=x==0||z==0||x==size-1||z==size-1;
            boolean beam=x==1||x==size-2||z==1||z==size-2;
            put(i,0,j,woven?straw:brick);
            for(int y=1;y<=3;y++)put(i,y,j,edge?(beam?wood:y==1?brick:mud):AIR);
            put(i,4,j,edge?mud:beam?wood:straw);
            if((x==1||x==size-2)&&(z==1||z==size-2))put(i,4,j,lamp);
        }
    }
    void wing(boolean garden,boolean mirror){
        begin(garden?28:42,8,5,8);
        room(0,0,8,garden);
        box(3,1,0,4,3,0,AIR);
        port(3,1,0,FrontAndTop.NORTH_UP,"wing","","void","minecraft:air");
        for(int x:new int[]{1,6})for(int z:new int[]{2,3,5,6}) {
            if(garden) put(x,1,z,nest);
            else {put(x,1,z,mash);if((x+z)%3==0) put(x,2,z,mash);}
        }
        for(int x=3;x<=4;x++) for(int z=2;z<=5;z++) put(x,1,z,mat);
        put(3,2,7,lamp);put(4,2,7,lamp);
        int side=mirror?5:2;
        barrel(side,6,NORTH,garden?"nursery":"pantry");
        put(7-side,1,6,garden?straw:HAY_BLOCK);
        put(7-side,2,6,garden?POTTED_DANDELION:LANTERN);
        if(mirror){box(1,1,1,1,3,1,wood);box(6,1,1,6,3,1,wood);}
        save((garden?"nursery":"pantry")+(mirror?"_b":"_a"));
    }
    void tree(int x,int z,int h,boolean birch) {
        var leaves=(birch?BIRCH_LEAVES:OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int y=h-2;y<=h+1;y++){
            int r=y>=h?1:2;
            for(int i=-r;i<=r;i++)for(int k=-r;k<=r;k++){
                if(Math.abs(i)+Math.abs(k)==2*r && (y==h+1||Math.floorMod(x+i+z+k+y,3)!=0))continue;
                put(x+i,9+y,z+k,leaves);
            }
        }
        box(x,10,z,x,9+h,z,birch?BIRCH_LOG:OAK_LOG);
        put(x,9,z,DIRT);
    }
    void build(){
        begin(0,20,19,25);
        room(4,13,12,false);
        // The two wing connectors have opposite handedness after rotation.
        for(int x=0;x<20;x++)if(x<=4||x>=15){
            box(x,0,17,x,4,20,brick);box(x,1,18,x,3,19,AIR);
            put(x,4,18,x%3==0?lamp:straw);put(x,4,19,straw);
        }
        port(0,1,18,FrontAndTop.WEST_UP,"door","nursery","wing","minecraft:air");
        port(19,1,19,FrontAndTop.EAST_UP,"door","pantry","wing","minecraft:air");
        for(int x:new int[]{6,13})for(int z:new int[]{15,22}){
            box(x,1,z,x,3,z,wood);put(x,4,z,joint);
            put(x,3,z==15?16:21,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        }
        for(int x=7;x<=12;x++){
            put(x,4,15,wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X));
            put(x,4,22,wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X));
        }
        box(8,1,17,11,1,20,mat);
        for(int x:new int[]{5,14}){
            box(x,1,21,x,1,23,straw);
            put(x,1,16,mash);put(x,1,17,mash);
            put(x,2,22,nest);
        }
        put(9,2,24,lamp);put(10,2,24,lamp);
        put(9,1,23,straw);put(10,1,23,straw);
        put(9,2,23,BELL);put(10,2,23,POTTED_POPPY);
        barrel(12,15,NORTH,"");put(12,2,15,lamp);
        put(7,1,15,COMPOSTER);
        // Grade the garden, then cut the stairwell into it.
        for(int x=0;x<20;x++)for(int z=0;z<=15;z++){
            if((x<2||x>17)&&(z<2||z>13))continue;
            if(z>12 && (x<2||x>15))continue;
            box(x,7,z,x,8,z,DIRT);put(x,9,z,GRASS_BLOCK);
            box(x,10,z,x,17,z,AIR);
        }
        String[] bank={
          "....ww..","..ppww..","..ppwww.",".....ww.",
          "..ccww..","..ccw...","...ww...","..www...",
          "..wwtt..","...wtt..","...ww...","....ww.."};
        for(int z=0;z<bank.length;z++)for(int i=0;i<8;i++){
            char c=bank[z].charAt(i);int x=i+12;
            if(c=='w'){put(x,8,z,CLAY);put(x,9,z,z==0||z==11?GRAVEL:WATER);}
            if("pct".indexOf(c)>=0){
                put(x,9,z,FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
                CropBlock plant=(CropBlock)(c=='p'?WHEAT:c=='c'?CARROTS:POTATOES);
                put(x,10,z,plant.getStateForAge(i%2==0?7:4));
            }
        }
        put(17,10,3,LILY_PAD);put(16,10,6,LILY_PAD);
        for(int z:new int[]{2,5,7,10}) {put(18,10,z,GRASS);put(13,10,z,z==5?POPPY:GRASS);}
        for(int z=1;z<=4;z++)for(int x=9;x<=10;x++)put(x,9,z,DIRT_PATH);
        for(int x=11;x<14;x++)put(x,9,3,DIRT_PATH);
        tree(3,3,6,false);tree(7,2,5,true);tree(12,2,6,false);tree(3,8,5,true);
        tree(6,10,6,false);tree(12,11,5,true);tree(9,13,7,false);tree(4,13,5,false);
        for(int[] b:new int[][]{{5,5},{6,6},{7,5},{7,8},{11,9},{3,10},{8,11},{2,6},{12,8},{6,3},{11,1}}){
            put(b[0],10,b[1],OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));
        }
        box(9,1,13,10,3,13,AIR);
        for(int y=1;y<=9;y++){
            int z=13-y;
            for(int x=8;x<=11;x++){
                boolean side=x==8||x==11;
                put(x,y-1,z,brick);
                if(side) {
                    box(x,y,z,x,Math.max(9,y+3),z,mud);
                    if(y%3==1) {box(x,y,z,x,y+3,z,wood);put(x,y+2,z,lamp);}
                    if(y>=7)put(x,Math.max(9,y+3),z,joint);
                } else {
                    put(x,y,z,Den.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING,NORTH));
                    box(x,y+1,z,x,y+3,z,AIR);
                    put(x,y+4,z,y==9?wood:brick);
                }
            }
        }
        // Align the root on the surface without cutting the stair tunnel.
        port(9,9,10,FrontAndTop.UP_NORTH,"anchor","","void","minecraft:grass_block");
        save("grove");
        for(boolean garden:new boolean[]{true,false})for(boolean mirror:new boolean[]{false,true})wing(garden,mirror);
    }

    // Raised checkpoint. Deck centre is also the alarm bell and placement anchor.
    void waterGate(){
        begin(0,21,17,17);
        for(int x=0;x<=20;x++)for(int z=0;z<=16;z++){
            if((x<2||x>18)&& (z<6||z>10) || (z<2||z>14)&&(x<8||x>12))continue;
            box(x,6,z,x,14,z,AIR);
            put(x,5,z,x%5==0||z==8?DARK_OAK_PLANKS:SPRUCE_PLANKS);
            if((x==2||x==18)&&(z<6||z>10)||(z==2||z==14)&&(x<8||x>12))
                put(x,6,z,SPRUCE_FENCE);
        }
        for(int x:new int[]{2,7,13,18})for(int z:new int[]{2,6,10,14}){
            box(x,0,z,x,6,z,STRIPPED_SPRUCE_LOG);
            put(x,7,z,LANTERN);
        }
        for(int x:new int[]{6,14})for(int z:new int[]{5,11}){
            box(x,0,z,x,10,z,DARK_OAK_LOG);
            box(x,7,z,x,9,z,STRIPPED_SPRUCE_LOG);
            put(x,10,z,Den.LAMP.get());
        }
        box(5,11,4,15,11,12,HAY_BLOCK);
        box(6,12,4,14,12,12,STRIPPED_SPRUCE_LOG);
        for(int x:new int[]{5,15}){
            box(x,6,3,x,12,3,SPRUCE_FENCE);
            box(x,8,2,x,11,2,YELLOW_WOOL);put(x,9,2,ORANGE_WOOL);
            box(x,6,13,x,7,13,BARREL);put(x,8,13,HAY_BLOCK);
            for(int y=6;y<=7;y++)((BarrelBlockEntity)w.getBlockEntity(origin.offset(x,y,13)))
                .setLootTable(Tiansuluo.id(y==6?"chests/gate_rations":"chests/gate_arms"),0);
            put(x,6,12,Den.STORE.get());
        }
        for(int x:new int[]{8,12})for(int z:new int[]{5,11}){
            put(x,10,z,CHAIN);put(x,9,z,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        }
        port(10,5,8,FrontAndTop.UP_NORTH,"gate","","void","minecraft:dark_oak_planks");
        put(10,6,8,BELL);
        save("water_gate");
    }

    void river(){
        for(int i=0;i<2;i++){
            int edge=6+2*i,c=edge/2;
            begin(56+i*16,edge+1,10,7);
            box(0,2,0,edge,2,6,SPRUCE_PLANKS);
            box(0,3,0,edge,9,6,AIR);
            for(int x:new int[]{0,edge})for(int z:new int[]{0,6}){
                box(x,0,z,x,3,z,SPRUCE_LOG);put(x,4,z,LANTERN);
            }
            for(int x:new int[]{1,edge-1})box(x,3,1,x,6,1,SPRUCE_FENCE);
            box(0,6,0,edge,6,2,straw);
            box(1,7,1,edge-1,7,1,SPRUCE_SLAB);
            box(1,3,5,1,8,5,DARK_OAK_FENCE);
            box(2,7,5,3,8,5,YELLOW_WOOL);
            put(2,7,5,ORANGE_WOOL);
            if(i==1){
                for(int x=2;x<7;x+=2){put(x,5,1,CHAIN);put(x,4,1,COBWEB);}
                put(7,3,3,COMPOSTER);put(4,3,2,CAMPFIRE);
            }else for(int x=1;x<6;x+=2)box(x,3,0,x,4,0,BAMBOO_BLOCK);
            put(c,3,3,i==0?NOTE_BLOCK:BARREL);
            put(edge-1,3,5,BARREL);
            ((BarrelBlockEntity)w.getBlockEntity(origin.offset(edge-1,3,5))).setLootTable(Tiansuluo.id("chests/river_fish"),0);
            port(c,2,3,FrontAndTop.UP_NORTH,"river","","void","minecraft:spruce_planks");
            save(i==0?"river_reeds":"river_fish");
        }
        begin(0,41,12,33);
        box(0,0,0,40,1,32,DIRT);
        box(0,2,0,40,2,32,GRASS_BLOCK);
        box(0,3,0,40,11,32,AIR);
        for(int x=0;x<=40;x++)for(int z=0;z<=32;z++){
            if(x==0||x==40||z==0||z==32){
                put(x,3,z,SPRUCE_FENCE);
                if((x+z)%8==0){box(x,3,z,x,4,z,wood);put(x,5,z,lamp);}
            }
            if(x==20||x==19||z==15||z==16||z==12||z==28)put(x,2,z,COARSE_DIRT);
        }
        for(int z:new int[]{0,32}){
            box(19,3,z,21,4,z,AIR);
            for(int x:new int[]{18,22})box(x,3,z,x,7,z,DARK_OAK_LOG);
            box(17,7,Math.max(0,z-1),23,7,Math.min(32,z+1),straw);
            for(int x=19;x<=21;x++)put(x,3,z,SPRUCE_FENCE_GATE);
            for(int x:new int[]{17,23})box(x,5,z,x,6,z,YELLOW_WOOL);
        }
        for(int x:new int[]{4,12,23}){
            box(x-1,2,19,x-1,2,25,WATER);
            for(int a=x;a<x+6;a++)for(int z=19;z<=25;z++){
                put(a,2,z,FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
                put(a,3,z,WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));
            }
            box(x+6,2,19,x+6,2,25,WATER);
            put(x,3,26,COMPOSTER);
        }
        for(int x:new int[]{3,12,24}){
            int end=x==24?36:x+6;
            box(x,2,3,end,2,10,SPRUCE_PLANKS);
            box(x,3,3,end,5,3,mud);
            for(int a:new int[]{x,end}){
                box(a,3,4,a,4,9,mud);
                for(int z:new int[]{3,10})box(a,3,z,a,6,z,wood);
            }
            box(x-1,6,2,end+1,6,11,straw);
            box(x,7,3,end,7,10,SPRUCE_PLANKS);
            box(x+1,8,5,end-1,8,8,straw);
            for(int a:new int[]{x+1,end-1})put(a,5,10,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        }
        for(int x=4;x<=8;x++)box(x,3,4,x,3,6,GRAY_CARPET);
        box(3,3,10,9,4,10,OAK_FENCE);
        box(6,3,10,6,4,10,AIR);put(6,3,10,OAK_FENCE_GATE);
        box(13,3,4,16,4,5,HAY_BLOCK);put(14,3,10,BARREL);
        put(16,3,7,BARREL);
        ((BarrelBlockEntity)w.getBlockEntity(origin.offset(16,3,7))).setLootTable(Tiansuluo.id("chests/river_deed"),0);
        box(26,3,4,34,3,5,RED_CARPET);
        for(int x:new int[]{26,32,34})put(x,3,8,mash);
        box(32,3,20,37,3,25,HAY_BLOCK);
        for(int x:new int[]{17,23}){
            box(x,3,16,x,7,16,wood);box(x,6,17,x,7,18,YELLOW_WOOL);put(x,6,18,ORANGE_WOOL);
        }
        put(20,3,16,BELL);
        port(20,2,16,FrontAndTop.UP_NORTH,"river","","void","minecraft:coarse_dirt");
        // The workshop uses suppressed shape updates. Bake rail connections before export.
        for(int x=0;x<=40;x++)for(int z=0;z<=32;z++)for(int y=3;y<=4;y++){
            var pos=origin.offset(x,y,z);
            var state=w.getBlockState(pos);
            if(state.getBlock() instanceof FenceBlock)put(x,y,z,Block.updateFromNeighbourShapes(state,w,pos));
        }
        save("river_manor");
    }
}
