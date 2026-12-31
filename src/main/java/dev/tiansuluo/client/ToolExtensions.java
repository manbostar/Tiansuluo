package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.tiansuluo.*;
import dev.tiansuluo.TiansuluoEntity.Face;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class ToolExtensions implements IClientItemExtensions {
    private static ToolRenderer renderer;
    static void clearCache() { renderer=null; }
    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer==null) renderer=new ToolRenderer(Minecraft.getInstance());
        return renderer;
    }
    static final class ToolRenderer extends BlockEntityWithoutLevelRenderer {
        final Map<String,float[]> prod;
        private SwordSkin sword;
        ToolRenderer(Minecraft mc) {
            super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());
            prod=TiansuluoRenderer.readMesh(mc.getResourceManager(),"electric_prod");
        }
        @Override public void renderByItem(ItemStack s,ItemDisplayContext mode,PoseStack p,MultiBufferSource b,int light,int overlay) {
            var mc=Minecraft.getInstance();
            long now=mc.level==null?0:mc.level.getGameTime();
            float partial=mc.getFrameTime(), t=now%24000+partial;
            p.pushPose();
            boolean held=mode.firstPerson() || mode==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || mode==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            p.translate(.5,held?.34:-.29,.5);
            p.mulPose(Axis.YP.rotationDegrees(180));
            if (s.is(Tiansuluo.PROD.get())) {
                var v=b.getBuffer(RenderType.entityCutoutNoCull(TiansuluoRenderer.texture(Face.NORMAL)));
                prod.forEach((name,data)->{
                    float tint=name.equals("black")?.095f:1;
                    TiansuluoRenderer.draw(p,v,light,overlay,tint,tint,tint,1,data);
                });
            } else {
                if (sword==null) sword=new SwordSkin(TiansuluoRenderer.readMesh(mc.getResourceManager(),"tiny"),
                    TiansuluoRenderer.readMesh(mc.getResourceManager(),"living_sword"));
                var v=b.getBuffer(sword.layer);
                int grief=LivingSword.grief(s,now);
                float swing=held && mc.player!=null && mc.player.getMainHandItem()==s ? mc.player.getAttackAnim(partial) : 0;
                TiansuluoRenderer.draw(p,v,light,overlay,1,1,1,1,sword.base);
                p.pushPose();
                p.translate(0,.64/16,0);
                segment(p,v,light,overlay,Face.SAD,.348f,.62f,.64f);
                p.popPose();
                p.translate(0,5.25/16,0);
                for (int i=0;i<5;i++) {
                    float size=.694f-i*.101f;
                    float breath=held?Mth.sin(t*.089f-i*.49f):0;
                    float bend=swing>0?Mth.sin(swing*9-i*.53f)*Mth.sin(swing*Mth.PI)*8:0;
                    p.mulPose(Axis.ZP.rotationDegrees(bend+breath*.38f));
                    p.mulPose(Axis.XP.rotationDegrees(-bend*.6f));
                    Face f=grief==5?Face.SOBBING:grief>=5-i?(grief==1?Face.SCARED:grief>=4?Face.CRYING:Face.SAD)
                        :Face.NORMAL;
                    segment(p,v,light,overlay,f,size,size*(1+.014f*breath),size);
                    p.translate(0,size*7.23/16,0);
                }
                TiansuluoRenderer.draw(p,v,light,overlay,1,1,1,1,sword.orb);
            }
            p.popPose();
        }
        private void segment(PoseStack p,VertexConsumer v,int light,int overlay,Face f,float x,float y,float z) {
            p.pushPose();
            p.scale(x,y,z);
            for (var data:sword.body.values()) TiansuluoRenderer.draw(p,v,light,overlay,1,1,1,1,data);
            TiansuluoRenderer.draw(p,v,light,overlay,1,1,1,1,sword.face(f));
            p.popPose();
        }
    }
}
