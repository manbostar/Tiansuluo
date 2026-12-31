package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.tiansuluo.Tiansuluo;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** The head, feet and cloth share the original plush UVs and expression atlas. */
final class ServingModel {
    private final Map<String,float[]> mesh=TiansuluoRenderer.readMesh(Minecraft.getInstance().getResourceManager(),"tiansuluo");
    private final float[] yolkFace=roundChin(mesh.get("face"));
    private static float[] roundChin(float[] original){
        var data=original.clone();
        for(int i=0;i<data.length;i+=8){
            float chin=Mth.clamp((.33f-data[i+1])*20,0,1);
            data[i+1]-=chin*(.021f-2.2f*data[i]*data[i]);
            data[i+2]+=chin*.015f;
        }
        return data;
    }
    private static final RenderType WHITE=RenderType.entityCutoutNoCull(RemainsRenderer.WHITE);
    private static final RenderType SKIN=RenderType.entityCutoutNoCull(RemainsRenderer.SKIN);
    private static final RenderType[] FACE=java.util.stream.Stream.of("sad","scared","crying","sobbing")
        .map(f->RenderType.entityCutoutNoCull(Tiansuluo.id("textures/entity/tiansuluo_"+f+".png"))).toArray(RenderType[]::new);

    // A travelling edge keeps the face pale while the feet and lower cloth caramelise.
    private static void brown(PoseStack p,VertexConsumer v,int light,float[] a,float heat,boolean skin){
        var m=p.last();
        for(int i=0;i<a.length;i+=8){
            float edge=Mth.clamp(heat*2.75f-a[i+1]*3.4f+a[i+2]*.43f,0,1);
            float t=edge*(.54f+.46f*heat)*(skin?.26f:1);
            if(!skin&&heat>.6f)t*=.94f+.09f*Mth.sin(a[i+1]*95+a[i]*16);
            v.vertex(m.pose(),a[i],a[i+1],a[i+2]).color(1-.23f*t,1-.67f*t,1-.86f*t,1)
                .uv(a[i+3],a[i+4]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(m.normal(),a[i+5],a[i+6],a[i+7]).endVertex();
        }
    }

    private void plush(PoseStack p,MultiBufferSource b,int light,float heat,int expression,float beat,boolean headOnly,boolean sliced){
        var cloth=b.getBuffer(SKIN);
        for(var part:mesh.entrySet()){
            String name=part.getKey();
            boolean foot=name.startsWith("foot");
            if(name.equals("face"))continue;
            if(headOnly&&(name.equals("belly")||name.equals("neck")))continue;
            if(headOnly&&!sliced&&(foot||name.equals("hood")))continue;
            p.pushPose();
            if(foot){
                int side=name.endsWith("left")?1:-1;
                p.translate(side*.072,.085,0);
                p.mulPose(Axis.XP.rotationDegrees(9*Math.abs(beat)+beat*side*26));
                p.mulPose(Axis.ZP.rotationDegrees(beat*18));
                p.translate(-side*.072,-.085,0);
            }
            brown(p,cloth,light,part.getValue(),heat,false);
            p.popPose();
        }
        brown(p,b.getBuffer(FACE[expression]),light,headOnly&&!sliced?yolkFace:mesh.get("face"),heat,true);
    }

    static float struggle(float t,float heat){
        float burst=Math.max(0,Mth.sin(t*.185f));
        return burst*Mth.sin(t*.91f)*Mth.clamp(heat*6,0,1)*Mth.clamp((1-heat)*5,0,1);
    }
    private static int face(float h){return h<.15f?0:h<.39f?1:h<.77f?2:3;}

    void roll(PoseStack p,MultiBufferSource b,int light,float size,float heat,int layer,float move,boolean rack,float angle){
        p.pushPose();
        float k=rack?1.25f:size*1.72f;
        if(rack){
            p.translate(0,.625,0);
            p.mulPose(Axis.XP.rotationDegrees(angle));
            p.mulPose(Axis.ZP.rotationDegrees(-90));
        }else{
            p.translate(0,k*(.12+.024*Math.abs(move)),0);
            p.mulPose(Axis.XP.rotationDegrees(90));
        }
        p.mulPose(Axis.YP.rotationDegrees(13*move));
        p.mulPose(Axis.XP.rotationDegrees(7*Math.abs(move)));
        p.scale(k,k,k*(rack?1:.73f));
        p.translate(0,-.254,0);
        plush(p,b,light,heat,layer,move,false,false);
        p.popPose();
    }

    // Eight-sided bands with rounded shoulders. The egg white has a slightly uneven edge.
    private static void oval(PoseStack p,VertexConsumer v,int light,float w,float h,float d,int bottom,int top,boolean ripple){
        int count=ripple?24:12;
        for(int i=0;i<count;i++){
            float a=Mth.TWO_PI*i/count,b=Mth.TWO_PI*(i+1)/count;
            for(int j=0;j<3;j++){
                point(p,v,light,a,j,w,h,d,bottom,top,ripple);
                point(p,v,light,a,j+1,w,h,d,bottom,top,ripple);
                point(p,v,light,b,j+1,w,h,d,bottom,top,ripple);
                point(p,v,light,b,j,w,h,d,bottom,top,ripple);
            }
        }
    }
    private static void point(PoseStack p,VertexConsumer v,int light,float a,int rung,float w,float h,float d,int base,int top,boolean ripple){
        float r=switch(rung){case 0->.94f;case 1->1f;case 2->.84f;default->0f;};
        if(ripple)r*=1+.06f*Mth.sin(a*5)+.04f*Mth.sin(a*3);
        float y=switch(rung){case 0->0;case 1->.42f;case 2->.84f;default->1;};
        int c=rung<2?base:top;
        v.vertex(p.last().pose(),r*w*Mth.cos(a),y*h,r*d*Mth.sin(a))
            .color(c>>16,(c>>8)&255,c&255,255).uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
            .normal(p.last().normal(),0,1,0).endVertex();
    }

    void egg(PoseStack p,MultiBufferSource b,int light,float size,float heat,float move){
        p.pushPose();
        float k=size*(.82f+.18f*heat);
        p.scale(k,k,k);
        var out=b.getBuffer(WHITE);
        int rim=Mth.color(.99f,.91f-.27f*heat,.72f-.49f*heat);
        oval(p,out,light,.475f,.082f,.44f,rim,0xfffae3,true);
        p.translate(0,.059,0);
        oval(p,out,light,.32f,.216f,.31f,0xf19a12,0xffcf33,false);
        p.translate(0,.148+.025*Math.abs(move),0);
        p.mulPose(Axis.XP.rotationDegrees(90+6*move));
        p.mulPose(Axis.YP.rotationDegrees(10*move));
        p.scale(2.05f,2.05f,1.0f);
        p.translate(0,-.38,0);
        plush(p,b,light,heat*.46f,face(heat),0,true,false);
        p.popPose();
    }

    void sashimi(PoseStack p,MultiBufferSource b,int light){
        p.pushPose();
        var v=b.getBuffer(WHITE);
        oval(p,v,light,.37f,.055f,.285f,0x89c2da,0xdff8ff,true);
        for(int i=0;i<6;i++){
            p.pushPose();
            p.mulPose(Axis.YP.rotationDegrees(i*60+25));
            p.translate(0,.033+i*.001,.178);
            oval(p,v,light,.078f,.024f,.141f,0x376139,0x79aa41,false);
            p.popPose();
        }
        for(int i=0;i<4;i++){
            p.pushPose();
            p.translate(-.224+i*.065,.051+i*.005,0);
            p.mulPose(Axis.ZP.rotationDegrees(-31));
            float r=.18f+.022f*Mth.sin(i);
            oval(p,v,light,.078f,.091f,r,0xda8327,0xffcb56,false);
            p.translate(0,.083,0);
            oval(p,v,light,.055f,.013f,r*.79f,0xffebbd,0xfff5de,false);
            p.popPose();
        }
        p.translate(0,.154,0);
        p.mulPose(Axis.XP.rotationDegrees(90));
        p.mulPose(Axis.ZP.rotationDegrees(-90));
        p.scale(1.35f,1.35f,.81f);
        p.translate(0,-.254,0);
        plush(p,b,light,0,0,0,true,true);
        p.popPose();
    }
}
