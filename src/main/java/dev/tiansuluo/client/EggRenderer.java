package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tiansuluo.*;
import dev.tiansuluo.TiansuluoEntity.Face;
import java.util.Map;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class EggRenderer extends EntityRenderer<EggBall> {
    private final Map<String,float[]> shell,baby;
    EggRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius=.18f;
        shell=TiansuluoRenderer.readMesh(ctx.getResourceManager(),"egg_ball");
        baby=TiansuluoRenderer.readMesh(ctx.getResourceManager(),"tiny");
    }
    @Override public ResourceLocation getTextureLocation(EggBall e) { return TiansuluoRenderer.texture(Face.NORMAL); }
    @Override public void render(EggBall e,float yaw,float partial,PoseStack p,MultiBufferSource b,int light) {
        float t=e.tickCount+partial;
        boolean crack=e.resting() && e.remaining()<50;
        p.pushPose();
        p.translate(0,.21,0);
        p.mulPose(Axis.YP.rotationDegrees(180-(e.resting()?e.facing():yaw)));
        if (e.resting()) p.mulPose(Axis.ZP.rotationDegrees((crack?9:2)*Mth.sin(t*(crack?1.13f:.16f))));
        else p.mulPose(Axis.XP.rotationDegrees(t*28));
        p.scale(.68f,.68f,.68f);
        p.translate(0,-.25,0);
        Face face=crack?Face.SCARED:t%100<8?Face.CALM:Face.NORMAL;
        var v=b.getBuffer(RenderType.entityCutoutNoCull(TiansuluoRenderer.texture(face)));
        for (var data:baby.values()) TiansuluoRenderer.draw(p,v,light,OverlayTexture.NO_OVERLAY,1,1,1,1,data);
        if (crack) TiansuluoRenderer.draw(p,v,light,OverlayTexture.NO_OVERLAY,.5f,.4f,.3f,1,shell.get("crack"));
        int glow=LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light));
        TiansuluoRenderer.draw(p,v,glow,OverlayTexture.NO_OVERLAY,1,1,1,1,shell.get("shine"));
        var glass=b.getBuffer(RenderType.entityTranslucent(getTextureLocation(e)));
        TiansuluoRenderer.draw(p,glass,glow,OverlayTexture.NO_OVERLAY,1,1,.74f,.19f,shell.get("amber"));
        TiansuluoRenderer.draw(p,glass,glow,OverlayTexture.NO_OVERLAY,1,.95f,.76f,.73f,shell.get("rim"));
        p.popPose();
        super.render(e,yaw,partial,p,b,light);
    }
}
