package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tiansuluo.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.*;
import static dev.tiansuluo.Kitchen.Dish.*;

final class KitchenRenderer implements BlockEntityRenderer<Kitchen.Tray> {
    private final ServingModel model=new ServingModel();
    KitchenRenderer(BlockEntityRendererProvider.Context ctx){}
    static void flat(PoseStack p,MultiBufferSource b,int light,ItemStack stack,float size){
        p.pushPose();
        p.translate(0,.034*size,0);
        p.mulPose(Axis.XP.rotationDegrees(-90));
        p.scale(size,size,size);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,light,
            OverlayTexture.NO_OVERLAY,p,b,Minecraft.getInstance().level,0);
        p.popPose();
    }
    @Override public void render(Kitchen.Tray tray,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
        if(tray.isEmpty())return;
        boolean detail=Tiansuluo.detailed();
        boolean lit=tray.hot&&tray.heated();
        for(int i=0;i<(tray.hot&&!tray.rack?4:1);i++){
            var stack=tray.getItem(i);
            if(stack.isEmpty())continue;
            var target=tray.result(stack);
            boolean cooking=target!=null&&lit;
            float age=tray.age(i)+(cooking?partial:0);
            float heat=Math.min(1,age/tray.duration());
            float size=tray.hot?.40f:.70f;
            p.pushPose();
            if(tray.rack)p.translate(.5,0,.5);
            else if(tray.hot)p.translate(.29+.42*(i%2),.19,.29+.42*(i/2));
            else p.translate(.5,.069,.5);
            var facing=tray.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            p.mulPose(Axis.YP.rotationDegrees(180-facing.toYRot()));
            float move=cooking?ServingModel.struggle(age+i*5,heat):0;
            if(detail&&tray.splash>0)move=(float)Math.sin(tray.splash*.8)*tray.splash/16;
            if(detail&&(target==EGG||EGG.is(stack))){
                model.egg(p,b,light,size,target==EGG?heat:1,move);
            }else if(detail&&SASHIMI.is(stack)){
                model.sashimi(p,b,light);
            }else if(detail&&(RAW.is(stack)||ROAST.is(stack)||ONE.is(stack)||TWO.is(stack)||THREE.is(stack)||SPIT.is(stack))){
                int layer=THREE.is(stack)||SPIT.is(stack)?3:TWO.is(stack)?2:ONE.is(stack)?1:0;
                float toast=RAW.is(stack)?heat*(tray.rack?1:.60f):.60f+layer*.13f;
                float angle=35+(RAW.is(stack)?heat*1080:0);
                model.roll(p,b,light,size,toast,RAW.is(stack)?(int)(heat*3.99f):layer,move,tray.rack,angle);
            }else{
                if(tray.rack){
                    p.translate(0,.625,0);
                    p.mulPose(Axis.XP.rotationDegrees(-45));
                    size=.71f;
                }
                var display=target!=null&&heat>=.55f?target.stack():stack;
                if(target==EGG&&heat<.55f)display=new ItemStack(Items.EGG);
                p.mulPose(Axis.YP.rotationDegrees(180));
                flat(p,b,light,display,size);
            }
            if(detail&&tray.splash>0){
                double f=(tray.splash-partial)/14;
                var out=b.getBuffer(RenderType.entityCutoutNoCull(RemainsRenderer.WHITE));
                for(int j=0;j<5;j++){
                    float drop=(float)((f+j*.16+1)%1);
                    RemainsRenderer.puff(p,out,light,(float)Math.sin(j*4)*.082f,.38f+drop*.27f,
                        (float)Math.cos(j*4)*.074f,.36f,.72f,.36f,0xffae16);
                }
            }
            p.popPose();
        }
    }
}
