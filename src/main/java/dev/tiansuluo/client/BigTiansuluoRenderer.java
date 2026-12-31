package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.tiansuluo.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import dev.tiansuluo.BigTiansuluoEntity.Mood;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.Map;

final class BigTiansuluoRenderer extends MobRenderer<BigTiansuluoEntity,BigTiansuluoRenderer.Model> {
    BigTiansuluoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new Model(ctx),.58f);
        addLayer(new RenderLayer<BigTiansuluoEntity,Model>(this) {
            @Override public void render(PoseStack p,MultiBufferSource b,int light,BigTiansuluoEntity e,
                    float walk,float speed,float partial,float age,float yaw,float pitch) {
                if(e.captain()&&!e.isInvisible()&&!e.isDeadOrDying())getParentModel().helmet(p,b,light,e.steward(),e.hammerAge()<0?0:e.hammerAge()+partial);
                if(!dev.tiansuluo.Tiansuluo.detailed())return;
                int stage=e.wearStage();
                if (stage==0 || e.isInvisible()) return;
                var v=b.getBuffer(RenderType.entityCutoutNoCull(Wear.TEXTURES[stage]));
                Model model=getParentModel();
                model.drawParts(model.wear,p,v,light,OverlayTexture.NO_OVERLAY,1,1,1,1);
            }
        });
    }
    @Override public ResourceLocation getTextureLocation(BigTiansuluoEntity mob) {
        return TiansuluoRenderer.texture(mob.isDeadOrDying()?TiansuluoEntity.Face.SOBBING:mob.mood().texture);
    }
    @Override protected float getFlipDegrees(BigTiansuluoEntity mob) { return 0; }
    @Override public void render(BigTiansuluoEntity mob,float yaw,float partial,PoseStack p,MultiBufferSource b,int light) {

        if (!mob.popped()) super.render(mob,yaw,partial,p,b,light);
    }

    static final class Model extends EntityModel<BigTiansuluoEntity> {
        private final Map<String,float[]> parts,wear;
        private final float[] stern;
        private Mood mood;
        private float bulge,height,twitch,flush;
        private boolean dying;
        private int lost;
        private float roll;
        private float stride,lift,lean,tilt,turn,compression;
        Model(EntityRendererProvider.Context ctx) {
            parts=TiansuluoRenderer.readMesh(ctx.getResourceManager(),"tiansuluo");
            wear=Wear.project(parts);
            // Relax the inner brows on the existing angry face. Keep the eyes and mouth anchored.
            stern=parts.get("face").clone();
            for (int i=0;i<stern.length;i+=8) {
                float x=Math.abs(stern[i+3]*512-144);
                float brow=Math.max(0,1-Math.abs(stern[i+4]*512-345.8f)/40);
                stern[i+4]+=Mth.clamp((67-x)*.28f,-7,11)*brow/512;
            }
        }
        @Override public void setupAnim(BigTiansuluoEntity e,float walk,float speed,float age,float yaw,float pitch) {
            float partial=Mth.clamp(age-e.tickCount,0,1);
            dying=dev.tiansuluo.Tiansuluo.detailed()&&e.isDeadOrDying();
            mood=dying?Mood.SOB:e.mood();
            float finish=dying?Mth.clamp((e.deathTime+partial)/BigTiansuluoEntity.POP_TICK,0,1):0;
            float low=!dev.tiansuluo.Tiansuluo.detailed()?0:Mth.clamp(1-5*e.getHealth()/e.getMaxHealth(),0,1);
            float recoil=Mth.clamp((e.hurtTime-partial)/10,0,1);
            float bounce=Mth.sin((1-recoil)*Mth.PI*2)*recoil;
            float pulse=Mth.sin(age*1.56f+finish*finish*13);
            // One oscillation on impact, then escalating contractions and a final ballooning snap.
            float swell=.19f*low+finish*finish*.64f;
            bulge=1+swell+.088f*low*pulse-.18f*bounce;
            height=1+.22f*swell+.085f*bounce-.042f*low*pulse;
            twitch=low*.015f*Mth.sin(age*2.05f);
            flush=mood==Mood.ANGRY?.27f+.05f*Mth.sin(age*.4f):0;
            int start=dying?-1:e.hammerAge();
            float t=start<0 ? 0 : start+age-e.tickCount;
            float wind=Mth.clamp(t/BigTiansuluoEntity.WINDUP,0,1);
            float snap=Mth.clamp((t-BigTiansuluoEntity.WINDUP+2)/2f,0,1);
            float recover=Mth.clamp((t-BigTiansuluoEntity.WINDUP-1)/(BigTiansuluoEntity.RECOVERY-1),0,1);
            float brace=wind*(1-snap), slam=snap*(1-recover);
            stride=start<0 ? Mth.sin(walk*.92f)*Math.min(1,speed*2) : 0;
            lift=Math.abs(stride);
            lean=brace*17-slam*36;
            tilt=start<0 ? -Mth.clamp(pitch,-18,18) : 11*brace-19*slam;
            turn=start<0 ? -Mth.clamp(yaw,-38,38) : 0;
            compression=1-.12f*brace-.05f*slam+.018f*lift;
            lean+=bounce*10+low*pulse*3;
            if (mood==Mood.ANGRY) tilt-=6;
            if (mood==Mood.LAUGH) tilt+=6+3*Mth.sin(age*.34f);
            lost=e.plush().lost();
            roll=lost==1 ? -5+stride*5 : lost==2 ? 3*Mth.sin(age*.5f) : 0;
            if (lost==2) stride=0;
            if (e.plush().shocked()) roll+=5*Mth.sin(age*2.5f);
            if (e.plush().folded()) { compression=.62f; tilt=-25; lean=-14; }
            if (dying) { stride=0; tilt=10+finish*13; turn=0; }
        }
        @Override public void renderToBuffer(PoseStack p,VertexConsumer v,int light,int overlay,float r,float g,float b,float alpha) {
            drawParts(parts,p,v,light,dying?OverlayTexture.NO_OVERLAY:overlay,r,g,b,alpha);
        }
        private void helmet(PoseStack p,MultiBufferSource b,int light,int phase,float age){
            p.pushPose();
            p.translate(0,1.501,0);
            float scale=1.8f*16/8.125f;
            p.scale(-scale,-scale,scale);
            posePart("hood",p);
            p.translate(0,.50,0);
            p.scale(.69f,.69f,.69f);
            if(phase==0){
                NavalGear.hat(0,p,b,light);
                NavalGear.keel(p,b,light,age);
            }
            else NavalGear.measure(phase,p,b,light);
            p.popPose();
        }
        private void posePart(String part,PoseStack p){
            p.translate(0,lost==2?.033:.09,0);
            p.mulPose(Axis.ZP.rotationDegrees(roll));
            p.mulPose(Axis.XP.rotationDegrees(lean));
            p.scale(1,compression,1);
            p.translate(0,-.09,0);
            if (part.equals("belly")) {
                p.translate(twitch,.17,0);
                p.scale(bulge,height,bulge);
                p.translate(0,-.17,0);
            } else if (!part.equals("neck")) {
                p.translate(0,.276,0);
                p.mulPose(Axis.YP.rotationDegrees(turn));
                p.mulPose(Axis.XP.rotationDegrees(tilt));
                p.translate(0,-.276,0);
            }
        }
        private void drawParts(Map<String,float[]> layer,PoseStack p,VertexConsumer v,int light,int overlay,
                               float r,float g,float b,float alpha) {
            p.pushPose();
            p.translate(0,1.501,0);
            float scale=1.8f*16/8.125f;
            p.scale(-scale,-scale,scale);
            for (var entry:layer.entrySet()) {
                String part=entry.getKey();
                if (lost>0 && part.equals("foot_left") || lost>1 && part.equals("foot_right")) continue;
                p.pushPose();
                if (part.startsWith("foot")) {
                    float phase=part.endsWith("left") ? stride : -stride;
                    p.translate(0,.042*Math.max(0,phase),-.068*phase);
                } else {
                    posePart(part,p);
                }
                boolean face=part.equals("face");
                float red=face ? flush : 0;
                TiansuluoRenderer.draw(p,v,light,overlay,r,g*(1-red),b*(1-red),alpha,
                    face && mood==Mood.STERN ? stern : entry.getValue());
                p.popPose();
            }
            p.popPose();
        }
    }
}
