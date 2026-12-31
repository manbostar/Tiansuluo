package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.tiansuluo.*;
import dev.tiansuluo.Remains.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.*;

final class RemainsRenderer extends EntityRenderer<Remains> {
    static final ResourceLocation SKIN=Tiansuluo.id("textures/entity/tiansuluo.png");
    private static final ResourceLocation DEAD=Tiansuluo.id("textures/entity/still.png");
    private static final ResourceLocation SCARED=Tiansuluo.id("textures/entity/tiansuluo_scared.png");
    private static final ResourceLocation TEARS=Tiansuluo.id("textures/entity/tiansuluo_crying.png");
    private static final ResourceLocation SOB=Tiansuluo.id("textures/entity/tiansuluo_sobbing.png");
    private static final ResourceLocation CALM=Tiansuluo.id("textures/entity/tiansuluo_calm.png");
    static final ResourceLocation WHITE=Tiansuluo.id("textures/entity/fibre.png");
    static final float SCALE=.7f*16*8/65;
    private final Pieces pieces;

    RemainsRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        pieces=new Pieces(ctx.getResourceManager());
        shadowRadius=.18f;
    }
    @Override public ResourceLocation getTextureLocation(Remains r) { return SKIN; }
    @Override public void render(Remains r,float yaw,float partial,PoseStack p,MultiBufferSource b,int light) {
        p.pushPose();
        if(!Tiansuluo.detailed()){
            KitchenRenderer.flat(p,b,light,new net.minecraft.world.item.ItemStack(Tiansuluo.FLUFF.get()),.4f*r.pieceScale());
            p.popPose();return;
        }
        float age=r.age()+partial;
        float vanish=Mth.clamp((r.lifetime()-age)/9f,.01f,1);

        shadowRadius=.18f*r.pieceScale();
        float scale=vanish*r.pieceScale();
        p.scale(scale,scale,scale);
        float squeeze=r.compression(partial);
        p.scale(1+.22f*squeeze,1-.54f*squeeze,1+.16f*squeeze);
        if (r.kind().head()) {
            p.translate(0,.178,0);
            p.mulPose(r.rotation(partial));
            p.translate(0,-.178,0);
        }
        p.mulPose(Axis.YP.rotationDegrees(180-r.getYRot()));
        pieces.render(r.kind(),age,r.soot(),p,b,light,r.leader());
        p.popPose();
    }

    static final class Display implements BlockEntityRenderer<Trophy.Display> {
        final Pieces pieces;
        final Map<String,float[]> rug;
        Display(BlockEntityRendererProvider.Context ctx) {
            pieces=new Pieces(Minecraft.getInstance().getResourceManager());
            rug=TiansuluoRenderer.readMesh(Minecraft.getInstance().getResourceManager(),"big_tiansuluo_rug");
        }
        @Override public void render(Trophy.Display be,float t,PoseStack p,MultiBufferSource b,int light,int overlay) {
            var state=be.getBlockState();
            if (!(state.getBlock() instanceof Trophy trophy)) return;
            p.pushPose();
            p.translate(.5,0,.5);
            p.mulPose(Axis.YP.rotationDegrees(180-state.getValue(Trophy.FACING).toYRot()));
            if(!Tiansuluo.detailed() && trophy.form!=Trophy.Form.STATUE && trophy.form!=Trophy.Form.RUG){
                KitchenRenderer.flat(p,b,light,new net.minecraft.world.item.ItemStack(Tiansuluo.FLUFF.get()),.52f);
                p.popPose();return;
            }
            switch (trophy.form) {
                case RUG -> {
                    TiansuluoRenderer.draw(p,b.getBuffer(RenderType.entityCutoutNoCull(SKIN)),light,overlay,1,1,1,1,rug.get("fleece"));
                    TiansuluoRenderer.draw(p,b.getBuffer(RenderType.entityCutoutNoCull(DEAD)),light,overlay,1,1,1,1,rug.get("eyes"));
                }
                case HEAD -> {
                    float scale=state.getValue(Trophy.Head.LEADER)?Remains.LEADER_SCALE:1.25f;
                    p.scale(scale,scale,scale);
                    pieces.render(Kind.ROLL,500,0,p,b,light);
                }
                case MAT -> pieces.render(Kind.FLAT,500,0,p,b,light);
                case SHELL -> pieces.render(Kind.HUSK,500,0,p,b,light);
                case FRAGMENT -> pieces.scraps.draw(state.getValue(Trophy.Fragment.CUT),p,b,light);
                case STATUE -> pieces.scraps.statue(p,b,light);
            }
            p.popPose();
        }
    }

    private static final class Pieces {
        final Map<String,float[]> parts,wear;
        final Scraps scraps;
        Pieces(net.minecraft.server.packs.resources.ResourceManager resources) {
            parts=TiansuluoRenderer.readMesh(resources,"tiansuluo");
            wear=Wear.project(parts);
            scraps=new Scraps(parts,wear);
        }
        private boolean uses(Kind k,String name) {
            if(k.head()) return !name.startsWith("foot") && !name.equals("belly") && !name.equals("neck");
            if(k==Kind.HUSK) return name.equals("belly") || name.startsWith("foot");
            return k!=Kind.FLAT || !name.startsWith("foot");
        }
        void render(Kind k,float age,float soot,PoseStack p,MultiBufferSource b,int light) {
            render(k,age,soot,p,b,light,false);
        }
        void render(Kind k,float age,float soot,PoseStack p,MultiBufferSource b,int light,boolean leader) {
            // Use the commander’s last expression in flight, then the unlit eyes.
            ResourceLocation face=leader && age<18?SOB:DEAD;
            float charred=k==Kind.CHAR ? .80f+.2f*soot : 0;
            float wet=k==Kind.FLOAT?.76f:1;
            float red=wet*(1-.86f*charred),green=wet*(1-.84f*charred),blue=1-.69f*charred;
            if (k.head()) {
                boolean active=k==Kind.CRAWL && age<240;
                float pulse=active && age>=60 ? Math.max(0,Mth.sin((age-60)*Mth.PI/12))
                    *Mth.clamp((240-age)/80,0,1) : 0;
                if(active) face=age<30?SCARED:age<60?SOB:TEARS;
                float h=1-.19f*pulse;
                p.translate(0,.178*h,0);
                p.scale(SCALE*(1+.07f*pulse),SCALE*h,SCALE*(1+.12f*pulse));
                p.mulPose(Axis.XP.rotation(-.22f*pulse));
                if (active) p.mulPose(Axis.ZP.rotation(.09f*Mth.sin(age*.28f)));
                p.translate(0,-6.05/16,0);
            } else if (k==Kind.HUSK) {
                p.scale(SCALE*1.06f,SCALE*(.44f+.56f*Mth.clamp(1-age/9,0,1)),SCALE*1.06f);
            } else {
                boolean flat=k==Kind.FLAT, fire=k==Kind.CHAR, water=k==Kind.FLOAT;
                float f=Mth.clamp(age/(flat?3:water?24:11),0,1);
                float ease=f*f*(3-2*f);
                float twitch=fire?Mth.sin(age*1.46f)*Math.max(0,Mth.cos(age*.158f))*(1-age/300f):0;
                float h=flat?.19f:fire?.68f:water?1.04f:.42f;
                if (flat) h+=.09f*(float)Math.exp(-age*.16)*Mth.sin(age*1.3f);
                float height=Mth.lerp(ease,1,h);
                float widen=Mth.lerp(ease,1,flat?1.48f:water?1.16f:1.09f);
                float angle=ease*90+6*twitch;
                if (water) {
                    face=CALM;
                    angle+=5*Mth.sin(age*.10f);
                    p.mulPose(Axis.ZP.rotationDegrees(5*Mth.sin(age*.08f)));
                }
                double a=Math.toRadians(angle);
                double radius=Math.sqrt(Math.pow(.35*Math.cos(a),2)+Math.pow(.222*Math.sin(a),2));
                p.translate(0,radius*height+.003+.014*Math.abs(twitch)-(water?.115:0),0);
                p.scale(SCALE*widen,SCALE*height,SCALE*(flat?1.24f:water?1.12f:1));
                p.mulPose(Axis.XP.rotationDegrees(angle));
                p.mulPose(Axis.ZP.rotationDegrees(twitch*9));
                p.translate(0,-4.06/16,0);
            }
            int ov=OverlayTexture.NO_OVERLAY;
            var cloth=b.getBuffer(RenderType.entityCutoutNoCull(SKIN));
            parts.forEach((name,data)->{
                if (uses(k,name) && !name.equals("face"))
                    TiansuluoRenderer.draw(p,cloth,light,ov,red,green,blue,1,data);
            });
            if (k!=Kind.HUSK) {
                float f=1-charred*.48f;
                TiansuluoRenderer.draw(p,b.getBuffer(RenderType.entityCutoutNoCull(face)),light,ov,
                    f*wet,f*wet,f,1,parts.get("face"));
            }
            var holes=b.getBuffer(RenderType.entityCutoutNoCull(Wear.TEXTURES[k==Kind.FLOAT?1:3]));
            wear.forEach((name,data)->{
                if (uses(k,name)) TiansuluoRenderer.draw(p,holes,light,ov,red,green,blue,1,data);
            });
            if (k.head() || k==Kind.HUSK) {
                var v=b.getBuffer(RenderType.entityCutoutNoCull(WHITE));
                // Tufts and loose golden stitches close the exposed joint on separated pieces.
                for(int i=0;i<11;i++){
                    float x=Mth.cos(2.4f*i)*1.39f,z=Mth.sin(2.4f*i)*1.17f;
                    float y=k.head()?4.44f:4.14f;
                    puff(p,v,light,x,y+.15f*Mth.sin(i*2),z,.68f,.43f,.59f,0xfff2cf);
                }
                puff(p,v,light,0,k.head()?4.5f:4.25f,0,1.46f,.55f,1.19f,0xfffaea);
                puff(p,v,light,.65f,k.head()?4.32f:4.36f,-1.5f,.20f,.36f,.21f,0xffb013);
            }
        }
    }

    static void puff(PoseStack p,VertexConsumer v,int light,float x,float y,float z,float w,float h,float d,int rgb) {
        for(int i=0;i<8;i++){
            float a=Mth.TWO_PI*i/8,b=Mth.TWO_PI*(i+1)/8;
            for(int s=1;s>=-1;s-=2) {
                vertex(p,v,light,x,y+h*s,z,rgb,0,s,0);
                vertex(p,v,light,x+w*Mth.cos(a),y,z+d*Mth.sin(a),rgb,Mth.cos(a),0,Mth.sin(a));
                vertex(p,v,light,x+w*Mth.cos(b),y,z+d*Mth.sin(b),rgb,Mth.cos(b),0,Mth.sin(b));
                vertex(p,v,light,x,y+h*s,z,rgb,0,s,0);
            }
        }
    }
    private static void vertex(PoseStack p,VertexConsumer v,int light,float x,float y,float z,int rgb,float nx,float ny,float nz) {
        v.vertex(p.last().pose(),x/16,y/16,z/16).color(rgb>>16,(rgb>>8)&255,rgb&255,255)
            .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
            .normal(p.last().normal(),nx,ny,nz).endVertex();
    }
}
