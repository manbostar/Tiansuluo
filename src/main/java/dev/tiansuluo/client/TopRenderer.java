package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tiansuluo.SpinningTop;
import dev.tiansuluo.Tiansuluo;
import net.minecraft.world.item.*;
import net.minecraft.client.Minecraft;
import dev.tiansuluo.TiansuluoEntity.Face;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.Map;

/** Same C mesh and facial atlas. The old orange foot forms a single spindle below the belly. */
final class TopRenderer extends EntityRenderer<SpinningTop> {
    private static final ResourceLocation[] SPIRAL={Tiansuluo.id("textures/entity/top_dizzy1.png"),
        Tiansuluo.id("textures/entity/top_dizzy2.png")};
    private final VariantParts accents=new VariantParts();
    private final Map<String,float[]> parts;
    TopRenderer(EntityRendererProvider.Context context) {
        super(context);
        parts=TiansuluoRenderer.readMesh(context.getResourceManager(),"tiansuluo");
    }
    @Override public ResourceLocation getTextureLocation(SpinningTop toy) {
        return TiansuluoRenderer.texture(toy.spin()>=90?Face.SOBBING:toy.spin()>35?Face.CRYING:
            toy.spin()>0?Face.SCARED:Face.SAD);
    }
    @Override public void render(SpinningTop toy,float yaw,float partial,PoseStack p,MultiBufferSource buffers,int light) {
        float width=1+toy.weight()*.058f;
        shadowRadius=.31f*width*(toy.mouse()?.8f:1);
        float a=toy.tickCount+partial, turn=toy.rotation(partial);
        p.pushPose();
        if(toy.mouse())p.scale(.8f,.8f,.8f);
        float hop=toy.hop(partial);
        if (hop>0) {
            float lift=Mth.sin(hop*Mth.PI/6);
            p.translate(0,lift*.105f*toy.leap(),0);
            float stretch=hop>4?.85f:1+.09f*lift;
            p.scale(1/stretch,stretch,1/stretch);
        }
        p.mulPose(Axis.YP.rotationDegrees(180-yaw));
        float rest=toy.settling()>0?toy.settling()+partial:0;
        if(rest>0) {
            puff(p,buffers,light,toy,rest-12,-1);
            puff(p,buffers,light,toy,rest-21,1);
        }
        var v=buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(toy)));
        float wobble=rest>0?1.3f+17f*Math.max(0,1-rest/60):toy.spin()==0?1.3f*Mth.sin(a*.14f):Math.min(11,320f/toy.spin());
        p.mulPose(Axis.ZP.rotationDegrees(wobble*Mth.cos(a*.38f)));
        p.mulPose(Axis.XP.rotationDegrees(wobble*Mth.sin(a*.38f)));
        if(rest>0) {
            float nod=Math.max(0,1-Math.min(Math.abs(rest-12),Math.abs(rest-21))/3f);
            p.mulPose(Axis.XP.rotationDegrees(-19*nod));
        }
        p.mulPose(Axis.YP.rotationDegrees(turn));
        p.pushPose();
        float s=RemainsRenderer.SCALE;
        p.scale(s,s,s);
        for (var part:parts.entrySet()) {
            String name=part.getKey();
            if (name.equals("foot_right") || (toy.spring() && name.equals("foot_left"))
                || (toy.dizzy()>0 && name.equals("face"))) continue;
            p.pushPose();
            if (name.equals("foot_left")) {
                p.scale(.87f,1.18f,.89f);
                p.translate(-1.125/16,0,.125/16);
            } else {
                boolean belly=name.equals("belly");
                float radius=belly?1.53f*width:1.19f;
                p.translate(0,.42/16,0);
                p.scale(radius,.82f,radius);
            }
            if(toy.mouse() && name.equals("hood"))accents.top(p,v,light,a,toy.spin()>0);
            TiansuluoRenderer.draw(p,v,light,OverlayTexture.NO_OVERLAY,1,1,1,1,part.getValue());
            p.popPose();
        }
        if(toy.dizzy()>0) {
            p.pushPose();
            p.translate(0,.42/16,0);
            p.scale(1.19f,.82f,1.19f);
            var face=buffers.getBuffer(RenderType.entityCutoutNoCull(SPIRAL[toy.dizzy()-1]));
            TiansuluoRenderer.draw(p,face,light,OverlayTexture.NO_OVERLAY,1,1,1,1,parts.get("face"));
            p.popPose();
        }
        p.popPose();
        if (toy.blade()!=0 || toy.weighted() || toy.spring()) {
            float extended=Math.min(1,Math.max(0,(toy.spin()-3)/42f));
            if (toy.spin()>0) extended*=Math.min(1,toy.openTicks(partial)/5f);
            BladeMesh.draw(p,buffers,light,width,toy.blade(),toy.overheated(),toy.weighted(),toy.spring(),extended);
        }
        p.popPose();
        super.render(toy,yaw,partial,p,buffers,light);
    }
    // Render two short parabolic arcs. There is no item entity or pickup.
    private static void puff(PoseStack p,MultiBufferSource buffers,int light,SpinningTop toy,float t,int side) {
        if (t<0 || t>=17) return;
        p.pushPose();
        p.translate(side*t*.015,.40+t*.051-.00445*t*t,-.26-t*.04);
        p.mulPose(Axis.ZP.rotationDegrees(side*t*11));
        float r=.215f*Math.min(1,(17-t)/4);
        p.scale(r,r,r);
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Tiansuluo.FLUFF.get()),
            ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,p,buffers,toy.level(),0);
        p.popPose();
    }
}
