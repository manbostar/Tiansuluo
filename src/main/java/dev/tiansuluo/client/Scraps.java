package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import static dev.tiansuluo.client.RemainsRenderer.*;

/** Reuse the C mesh. Cut only at existing horizontal rings so the cut has a clean rim. */
final class Scraps {
    private final Map<String,float[]> parts;
    private final float[] pouch, torn, cap, capTear, sole;
    Scraps(Map<String,float[]> parts,Map<String,float[]> wear) {
        this.parts=parts;
        pouch=slice(parts.get("belly"),0,2.73f);
        torn=slice(wear.get("belly"),0,2.73f);
        sole=slice(parts.get("belly"),0,1.65f);
        cap=slice(parts.get("hood"),6.57f,9);
        capTear=slice(wear.get("hood"),6.57f,9);
    }
    private static float[] slice(float[] src,float lo,float hi) {
        float[] out=new float[src.length];
        int n=0;
        for (int i=0;i<src.length;i+=32) {
            float y=0;
            for (int j=1;j<32;j+=8) y+=src[i+j]*4;
            if (y<lo || y>hi) continue;
            System.arraycopy(src,i,out,n,32);
            n+=32;
        }
        return Arrays.copyOf(out,n);
    }
    private static void mesh(PoseStack p,VertexConsumer v,int light,float[] data) {
        TiansuluoRenderer.draw(p,v,light,OverlayTexture.NO_OVERLAY,1,1,1,1,data);
    }
    private static VertexConsumer thread(MultiBufferSource b) {
        return b.getBuffer(RenderType.entityCutoutNoCull(WHITE));
    }
    void statue(PoseStack p,MultiBufferSource b,int light) {
        p.scale(1.68f,1.68f,1.68f);
        var skin=b.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        for (float[] part:parts.values()) mesh(p,skin,light,part);
        // Three little cross-stitches on the front seam distinguish a repaired doll at a glance.
        var v=thread(b);
        for (int i=-1;i<=1;i++) {
            p.pushPose();
            p.translate(i*.43/16,(2.78+i*.14)/16,(Math.abs(i)*.04-2.55)/16);
            p.mulPose(Axis.YP.rotationDegrees(-i*5));
            for (int side=-1;side<=1;side+=2) {
                p.pushPose();
                p.mulPose(Axis.ZP.rotationDegrees(side*47+16));
                puff(p,v,light,0,0,0,.212f,.056f,.055f,0x913e15);
                p.popPose();
            }
            p.popPose();
        }
    }
    private static void stuffing(PoseStack p,VertexConsumer v,int light,float y,float r) {
        puff(p,v,light,0,y,0,r,.73f,r*.94f,0xffe8b5);
        for (int i=0;i<10;i++) {
            float a=2.4f*i;
            float radius=i==0 ? 0 : r*.68f;
            puff(p,v,light,radius*Mth.cos(a),y+.16f+.13f*Mth.sin(i*2),radius*.91f*Mth.sin(a),
                r*.39f,i==0?.86f:.53f,r*.43f,(i%3==0?0xffedc8:0xfffaed));
        }
    }
    void draw(int cut,PoseStack p,MultiBufferSource b,int light) {
        var skin=b.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        switch (cut) {
            case 0 -> { // Detached orange paw with a torn ankle
                p.scale(2.3f,2.3f,2.3f);
                p.mulPose(Axis.YP.rotationDegrees(30));
                p.translate(-1.13/16,0,0);
                mesh(p,skin,light,parts.get("foot_left"));
                var v=thread(b);
                puff(p,v,light,1.2f,1.57f,.12f,.48f,.43f,.42f,0xffe8bf);
                puff(p,v,light,.84f,1.63f,.23f,.37f,.55f,.36f,0xfff6e6);
                puff(p,v,light,1.04f,1.75f,-.14f,.27f,.23f,.34f,0xfffcf2);
            }
            case 1 -> { // Open belly, filled to the torn edge
                p.scale(1.32f,1.53f,1.32f);
                p.translate(0,-1.125/16,0);
                mesh(p,skin,light,pouch);
                mesh(p,b.getBuffer(RenderType.entityCutoutNoCull(Wear.TEXTURES[3])),light,torn);
                stuffing(p,thread(b),light,2.7f,2.7f);
            }
            case 2 -> { // Hood crown, with fibres trailing off one side
                p.scale(1.54f,1.83f,1.54f);
                p.translate(0,-6.57/16,0);
                mesh(p,skin,light,cap);
                mesh(p,b.getBuffer(RenderType.entityCutoutNoCull(Wear.TEXTURES[3])),light,capTear);
                var v=thread(b);
                puff(p,v,light,1.66f,6.94f,-1.6f,.79f,.44f,.64f,0xffefc9);
                puff(p,v,light,1.34f,7.14f,-1.75f,.59f,.55f,.5f,0xfff8ea);
            }
            case 3 -> { // Chestnut lock still attached to a scrap of fleece
                p.scale(2.15f,2.15f,2.15f);
                p.mulPose(Axis.YP.rotationDegrees(27));
                p.mulPose(Axis.ZP.rotationDegrees(-82));
                p.translate(-2.04/16,-5.12/16,2.15/16);
                mesh(p,skin,light,parts.get("curl_left"));
                var v=thread(b);
                puff(p,v,light,1.77f,6.33f,-1.84f,.43f,.72f,.77f,0xffae1c);
                puff(p,v,light,1.51f,6.37f,-1.97f,.56f,.55f,.61f,0xffde53);
                puff(p,v,light,1.31f,6.72f,-1.8f,.52f,.35f,.43f,0xfff7dc);
            }
            case 4 -> { // Both feet and just the lower seam
                p.scale(1.59f,1.66f,1.59f);
                p.mulPose(Axis.YP.rotationDegrees(-14));
                mesh(p,skin,light,parts.get("foot_left"));
                mesh(p,skin,light,parts.get("foot_right"));
                mesh(p,skin,light,sole);
                stuffing(p,thread(b),light,1.61f,2.14f);
            }
            case 5 -> { // Oil-soaked cotton with a golden drop on the ground
                p.scale(1.55f,1.55f,1.55f);
                var v=thread(b);
                stuffing(p,v,light,.54f,1.73f);
                puff(p,v,light,.4f,1.35f,0,1.14f,.98f,1.21f,0xfff8ed);
                puff(p,v,light,-.64f,1.29f,-.45f,.82f,.65f,.88f,0xffeaba);
                puff(p,v,light,.21f,.87f,-1.48f,.51f,.74f,.42f,0xffb314);
                puff(p,v,light,.27f,1.1f,-1.79f,.12f,.22f,.13f,0xffef85);
                puff(p,v,light,.5f,.1f,-1.68f,.88f,.13f,.59f,0xfca314);
                puff(p,v,light,-.96f,.14f,-1.8f,.3f,.2f,.28f,0xffbc1d);
            }
        }
    }
}
