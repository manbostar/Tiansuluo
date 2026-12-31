package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.tiansuluo.Tiansuluo;
import dev.tiansuluo.TiansuluoGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import java.util.Map;

final class GunRenderer extends GeoItemRenderer<TiansuluoGun> {
    private enum Face {
        NORMAL, WINK, ANGRY, SAD, SOBBING, JOY, SCARED, CALM;
        final ResourceLocation texture=Tiansuluo.id("textures/gun/"+name().toLowerCase(java.util.Locale.ROOT)+".png");
    }
    private static final class Model extends GeoModel<TiansuluoGun> {
        private static final ResourceLocation RIG=Tiansuluo.id("geo/tiansuluo_gun.geo.json");
        private static final ResourceLocation ANIM=Tiansuluo.id("animations/tiansuluo_gun.animation.json");
        Face face=Face.NORMAL;
        @Override public ResourceLocation getModelResource(TiansuluoGun gun) { return RIG; }
        @Override public ResourceLocation getTextureResource(TiansuluoGun gun) { return face.texture; }
        @Override public ResourceLocation getAnimationResource(TiansuluoGun gun) { return ANIM; }
    }

    private final Map<String,float[]> mesh;
    private float squeeze,turn,breathe,hand,shiver;
    GunRenderer() {
        super(new Model());
        mesh=TiansuluoRenderer.readMesh(Minecraft.getInstance().getResourceManager(),"gun");
    }

    // Sample the individual stack, including when two different guns are on screen.
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack poses,
                                      MultiBufferSource buffers,int light,int overlay) {
        var mc=Minecraft.getInstance();
        long now=mc.level==null?0:mc.level.getGameTime();
        float partial=mc.getFrameTime();
        float age=TiansuluoGun.sinceShot(stack,now)+partial;
        int heat=TiansuluoGun.heat(stack,now);
        boolean hot=TiansuluoGun.cooldown(stack,now)>0;
        boolean cooled=stack.hasTag() && stack.getTag().getInt("Heat")==16 && age<78;
        boolean still=context==ItemDisplayContext.GUI || context==ItemDisplayContext.FIXED;
        hand=context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND?-1:1;
        squeeze=still?0:Math.max(0,1-age/3.05f);
        turn=hot&&!still?smooth(age/10)*smooth((60-age)/9):0;
        shiver=turn*Mth.sin(age*1.55f);
        breathe=still?0:Mth.sin(((now%2400)+partial)*.145f);
        ((Model)model).face=hot?Face.SOBBING:TiansuluoGun.dry(stack,now)?Face.SCARED:
            cooled?Face.JOY:heat>=12?Face.SAD:heat>=4?Face.ANGRY:age<6?Face.WINK:
            !still && now%160>133?Face.CALM:Face.NORMAL;
        super.renderByItem(stack,context,poses,buffers,light,overlay);
    }
    private static float smooth(float v) {
        float t=Mth.clamp(v,0,1);
        return t*t*(3-2*t);
    }

    @Override public void renderCubesOfBone(PoseStack p, GeoBone bone, VertexConsumer vertices, int light,
            int overlay,float r,float g,float b,float alpha) {
        String name=bone.getName();
        float[] data=mesh.get(name);
        if(data==null || bone.isHidden() || vertices==null) return;
        p.pushPose();
        float k=squeeze;
        if (name.equals("trigger")) {
            p.translate(0,0,.016f*k);
        } else if (!name.equals("grip")) {
            // The hand anchor stays still; the whole plush recoils around the socket.
            p.translate(0,.325,.14);
            p.mulPose(Axis.XP.rotationDegrees(8*k));
            p.translate(0,-.325,-.14+.018*k);
            if (name.startsWith("foot_")) {
                float sign=name.endsWith("left")?1:-1;
                p.translate(sign*.081,.045,-.098);
                p.mulPose(Axis.XP.rotationDegrees(k*26+shiver*3));
                p.mulPose(Axis.YP.rotationDegrees(-sign*k*9));
                p.translate(-sign*.081,-.045,.098);
            } else if (name.equals("belly") || name.equals("outlet") || name.equals("body")) {
                p.translate(0,.16,0);
                p.scale(1+.05f*k,1-.105f*k+.009f*breathe,1+.04f*k);
                p.translate(0,-.16,0);
            } else {
                p.translate(-hand*turn*.079,.29-turn*.024+.003*breathe+.002*shiver,-.005);
                p.mulPose(Axis.YP.rotationDegrees(hand*(turn*128+shiver*2)));
                p.mulPose(Axis.ZP.rotationDegrees(hand*(turn*6+shiver*2)));
                p.mulPose(Axis.XP.rotationDegrees(-8*k+turn*9));
                p.scale(1-.14f*k,1+.048f*k,1+.05f*k);
                p.translate(0,-.29,.005);
            }
        }
        TiansuluoRenderer.draw(p,vertices,light,overlay,r,g,b,alpha,data);
        p.popPose();
    }
}
