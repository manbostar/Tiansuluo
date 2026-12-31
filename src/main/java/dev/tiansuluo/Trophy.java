package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;

public class Trophy extends HorizontalDirectionalBlock implements EntityBlock {
    public enum Form { HEAD, SHELL, MAT, FRAGMENT, STATUE, RUG }
    public final Form form;
    Trophy(Form form) {
        super(form==Form.STATUE
            ? BlockBehaviour.Properties.of().strength(-1,3600000).noOcclusion().sound(SoundType.WOOL)
            : BlockBehaviour.Properties.copy(Blocks.YELLOW_WOOL).strength(.22f).noOcclusion().noCollission());
        this.form=form;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return switch(form) {
            case RUG -> box(0,0,0,16,2,16);
            case MAT -> box(1,0,1,15,2,15);
            case SHELL -> box(3,0,3,13,4,13);
            case HEAD -> box(3,0,3,13,8,13);
            case STATUE -> box(3,0,3,13,14,13);
            case FRAGMENT -> box(4,0,4,12,5,12);
        };
    }

    public static final class HeadItem extends net.minecraft.world.item.BlockItem {
        HeadItem(Block block) { super(block,new Properties()); }
        @Override public String getDescriptionId(ItemStack stack) {
            return Head.isLeader(stack) ? "block.tiansuluo.doll_head.leader" : super.getDescriptionId(stack);
        }
    }

    public static final class Head extends Trophy {
        // Read the same block state tag used by 0.3.0, without changing the stack while rendering.
        public static boolean isLeader(ItemStack stack) {
            var state=stack.getTagElement("BlockStateTag");
            return state!=null && "true".equals(state.getString("leader"));
        }
        public static ItemStack stack(boolean leader) {
            ItemStack result=new ItemStack(Tiansuluo.HEAD.get());
            if (leader) result.getOrCreateTagElement("BlockStateTag").putString("leader","true");
            return result;
        }
        @Override public ItemStack getCloneItemStack(BlockState state,net.minecraft.world.phys.HitResult hit,
                BlockGetter level,BlockPos pos,Player player) {
            return stack(state.getValue(LEADER));
        }
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty LEADER=
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("leader");
        Head() { super(Form.HEAD); registerDefaultState(defaultBlockState().setValue(LEADER,false)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b); b.add(LEADER);
        }
        @Override public VoxelShape getShape(BlockState state,BlockGetter w,BlockPos p,CollisionContext c) {
            return state.getValue(LEADER)?box(0,0,0,16,15,16):super.getShape(state,w,p,c);
        }
    }

    public static final class Rug extends Trophy {
        Rug() { super(Form.RUG); }
        @Override public boolean canSurvive(BlockState state,net.minecraft.world.level.LevelReader world,BlockPos pos) {
            return canSupportCenter(world,pos.below(),net.minecraft.core.Direction.UP);
        }
        @Override public BlockState updateShape(BlockState state,net.minecraft.core.Direction side,BlockState neighbor,
                net.minecraft.world.level.LevelAccessor level,BlockPos pos,BlockPos other) {
            if (side==net.minecraft.core.Direction.DOWN && !canSurvive(state,level,pos))
                return Blocks.AIR.defaultBlockState();
            return super.updateShape(state,side,neighbor,level,pos,other);
        }
        @Override public BlockState rotate(BlockState state,Rotation r) {
            return state.setValue(FACING,r.rotate(state.getValue(FACING)));
        }
        @Override public BlockState mirror(BlockState state,Mirror m) {
            return rotate(state,m.getRotation(state.getValue(FACING)));
        }
    }

    // The random cut lives in the block state, never on the dropped stack.
    public static final class Fragment extends Trophy {
        public static final int COUNT=6;
        public static final IntegerProperty CUT=IntegerProperty.create("cut",0,COUNT-1);
        Fragment() { super(Form.FRAGMENT); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(CUT);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            BlockState s=super.getStateForPlacement(c);
            return c.getLevel().isClientSide ? s : s.setValue(CUT,c.getLevel().random.nextInt(COUNT));
        }
    }

    // Forge fires START on both sides before creative's instant break. Only the server emits sound.
    static void onPunch(LeftClickBlock event) {
        if (event.getAction()!=LeftClickBlock.Action.START) return;
        var world=event.getLevel();
        var player=event.getEntity();
        var pos=event.getPos();
        if (!player.canReach(pos,1.5) || !world.hasChunkAt(pos)
                || !world.getBlockState(pos).is(Tiansuluo.STATUE.get())) return;
        event.setCanceled(true);
        if (world instanceof ServerLevel server && !player.isSpectator() && world.mayInteract(player,pos))
            tap(server,pos);
    }

    @Override public void onProjectileHit(Level level,BlockState s,BlockHitResult hit,Projectile shot) {
        if (form==Form.STATUE && level instanceof ServerLevel server) tap(server,hit.getBlockPos());
    }
    private static void tap(ServerLevel world,BlockPos pos) {
        if (!(world.getBlockEntity(pos) instanceof Display display)) return;
        long now=world.getGameTime();
        if (now<display.nextTap) return;
        display.nextTap=now+3;
        world.playSound(null,pos,Voice.TAP.get(),SoundSource.BLOCKS,.61f,.78f+world.random.nextFloat()*.25f);
        Voice.DOLL.react(world,Vec3.atCenterOf(pos),.96f+world.random.nextFloat()*.1f);
    }

    static boolean axe(ItemStack item) { return item.getItem() instanceof net.minecraft.world.item.AxeItem; }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,
            InteractionHand hand,BlockHitResult hit) {
        if (form==Form.SHELL && player.isShiftKeyDown() && axe(player.getItemInHand(hand))) {
            if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player,pos)) return InteractionResult.FAIL;
            if (level instanceof ServerLevel world) {
                if (!world.getBlockState(pos).is(this) || !world.removeBlock(pos,false)) return InteractionResult.FAIL;
                var hide=new ItemStack(Tiansuluo.HIDE.get());
                if (!player.getInventory().add(hide)) player.drop(hide,false);
                player.getItemInHand(hand).hurtAndBreak(1,player,p->p.broadcastBreakEvent(hand));
                world.playSound(null,pos,net.minecraft.sounds.SoundEvents.AXE_STRIP,SoundSource.BLOCKS,.85f,1.2f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (form!=Form.STATUE || !player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()
                || player.isSpectator() || !player.mayBuild() || !level.mayInteract(player,pos))
            return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockState(pos).is(this) && level.removeBlock(pos,false)) {
            var stack=new ItemStack(this);
            if (!player.isCreative() || !player.getInventory().contains(stack)) {
                if (!player.getInventory().add(stack)) player.drop(stack,false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s) { return new Display(p,s); }
    public static final class Display extends BlockEntity {
        @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() {
            if (getBlockState().is(Tiansuluo.RUG.get()))
                return new net.minecraft.world.phys.AABB(getBlockPos()).inflate(1,0,1);
            return super.getRenderBoundingBox();
        }
        private long nextTap;
        public Display(BlockPos pos,BlockState state) { super(Tiansuluo.DISPLAY.get(),pos,state); }
    }
}
