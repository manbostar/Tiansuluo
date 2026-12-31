package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tiansuluo.Tiansuluo;
import dev.tiansuluo.Remains;
import dev.tiansuluo.TiansuluoEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

final class TiansuluoRenderer extends GeoEntityRenderer<TiansuluoEntity> {
    private final Map<String, float[]> parts, baby;
    private final Wear wear;
    private final VariantParts accents=new VariantParts();
    private final Map<float[],float[]> snowy=new java.util.IdentityHashMap<>(), spheres=new java.util.IdentityHashMap<>();
    private float variantTime;
    private org.joml.Vector3f lip;
    private static float[] snow(float[] original){
        float[] a=original.clone();
        for(int i=0;i<a.length;i+=8){
            a[i+3]=430.5f/512;
            a[i+4]=280.5f/512;
        }
        return a;
    }
    // Round out the pinch between the hood and belly. Leave room for the face inset.
    private static float[] curve(float[] original,boolean top){
        float[] a=original.clone();
        for(int i=0;i<a.length;i+=8){
            float y=a[i+1];
            float f=top?Mth.clamp((.506f-y)/.21f,0,1):Mth.clamp((y-.165f)/.10f,-.16f,1);
            float x=1+f*(top?.315f:.35f),z=1+f*(top?.06f:.21f);
            a[i]*=x;a[i+2]*=z;
            float dx=a[i+5]/x,dz=a[i+7]/z,dy=a[i+6];
            if(f>-.16f&&f<1)dy-=(top?-1:1)*(dx*original[i]*(top?1.50f:3.50f)+dz*original[i+2]*(top?.286f:2.1f));
            float n=Math.max(.0001f,Mth.sqrt(dx*dx+dy*dy+dz*dz));
            a[i+5]=dx/n;a[i+6]=dy/n;a[i+7]=dz/n;
        }
        return a;
    }
    private final Implant[][] backs=new Implant[3][5];
    private float procedure;
    private final float[][][] waists=new float[3][5][];
    private final float[] peach;
    private final Map<String,float[]> paleLocks=new HashMap<>(),tinyLocks=new HashMap<>();
    private static float[] lightHair(float[] src){
        var mesh=src.clone();
        for(int i=0;i<mesh.length;i+=8){
            mesh[i+3]=470.5f/512;mesh[i+4]=280.5f/512;
        }
        return mesh;
    }
    private final Map<String,float[]> clipped=new HashMap<>();

    TiansuluoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .26f;
        withScale(MODEL_SCALE);
        parts = readMesh(context.getResourceManager(), "tiansuluo");
        baby=readMesh(context.getResourceManager(),"tiny");
        // Use the unpainted margin of the face for the hatchling, hair for the crown,
        // and a pale swatch tinted to unbleached linen for the adult body.
        for(String key:java.util.List.of("curl_left","curl_right","fringe")){
            paleLocks.put(key,lightHair(parts.get(key)));
            tinyLocks.put(key,lightHair(baby.get(key)));
        }
        peach=baby.get("belly").clone();
        for(int i=0;i<peach.length;i+=8){
            peach[i+3]=.28f+peach[i]*.86f;
            peach[i+4]=.62f-peach[i+1]*.17f;
        }
        for (String name:java.util.List.of("hood","belly","neck")) {
            float[] layer=parts.get(name).clone();
            for (int i=0;i<layer.length;i+=8) {
                if(name.equals("hood")){
                    layer[i+3]=470.5f/512;layer[i+4]=280.5f/512;
                }else{
                    layer[i+3]=430.5f/512;layer[i+4]=280.5f/512;
                }
            }
            clipped.put(name,layer);
        }
        wear=new Wear(this,parts);
        addRenderLayer(wear);
        // Deform only the lower rings. Cache per mesh and stage, never per entity or frame.
        for (int layer=0;layer<waists.length;layer++) {
            float[] src=(layer==0?parts:layer==1?clipped:wear.damage).get("belly");
            for (int n=0;n<=4;n++) {
                float[] shape=waists[layer][n]=src.clone();
                for (int i=0;i<shape.length;i+=8) {
                    float y=parts.get("belly")[i+1]*16;
                    float dy=y-2.45f;
                    float factor=1+n*.145f*(1-.26f*dy*dy);
                    shape[i]*=factor;
                    shape[i+2]*=factor;
                    shape[i+1]=(shape[i+1]-4.22f/16)*(1+.065f*n)+4.22f/16;
                    // Correct lighting as the surface curves up towards the neck.
                    float r=Mth.sqrt(src[i]*src[i]+src[i+2]*src[i+2]);
                    float nx=src[i+5]/factor,nz=src[i+7]/factor;
                    float ny=(src[i+6]+.52f*dy*n*.145f*r*16*Mth.sqrt(nx*nx+nz*nz))/(1+.065f*n);
                    float len=Math.max(.0001f,Mth.sqrt(nx*nx+ny*ny+nz*nz));
                    shape[i+5]=nx/len; shape[i+6]=ny/len; shape[i+7]=nz/len;
                }
                backs[layer][n]=new Implant(shape);
            }
        }
    }

    static void trim(PoseStack p,net.minecraft.client.renderer.MultiBufferSource b,int light,
            net.minecraft.world.level.block.Block block,double x,double y,double z,float width,float height,float depth){
        p.pushPose();p.translate(x-width/2,y-height/2,z-depth/2);p.scale(width,height,depth);
        net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),p,b,light,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        p.popPose();
    }
    private static void harness(TiansuluoEntity m,PoseStack p,net.minecraft.client.renderer.MultiBufferSource b,int light){
        float r=.257f*m.bellyWidth();
        trim(p,b,light,net.minecraft.world.level.block.Blocks.CYAN_WOOL,0,.312,r,.19f,.042f,.033f);
        trim(p,b,light,net.minecraft.world.level.block.Blocks.GOLD_BLOCK,0,.29,r+.024,.05f,.05f,.03f);
    }
    // Capture the crown's final pose, including the parent bones and look direction.
    // Render the held item afterwards so its render type cannot interrupt the skin pass.
    private static final float MODEL_SCALE=.7f*16*8/65;
    private final org.joml.Matrix4f crownPose=new org.joml.Matrix4f();
    private final org.joml.Matrix3f crownNormal=new org.joml.Matrix3f();
    private boolean crownReady;

    private void headTool(TiansuluoEntity mob,PoseStack p,net.minecraft.client.renderer.MultiBufferSource out,int light){
        if(!crownReady)return;
        p.pushPose();
        p.last().pose().set(crownPose);
        p.last().normal().set(crownNormal);
        p.translate(0,.500,0);
        p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        p.scale(1/MODEL_SCALE,1/MODEL_SCALE,1/MODEL_SCALE);
        if(mob.marine()>0){
            NavalGear.hat(mob.marine(),p,out,light);
            p.popPose();
            return;
        }
        var leather=net.minecraft.world.level.block.Blocks.BROWN_TERRACOTTA;
        var brass=net.minecraft.world.level.block.Blocks.GOLD_BLOCK;
        trim(p,out,light,leather,0,.027,0,.164f,.042f,.14f);
        for(int sign:new int[]{-1,1}){
            p.pushPose();p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sign*36));
            trim(p,out,light,leather,sign*.113,-.005,0,.139f,.027f,.07f);
            p.popPose();
        }
        trim(p,out,light,brass,0,.032,.076,.066f,.048f,.018f);
        p.translate(0,.037,0);

        p.translate(0,.225,0);
        if(mob.headTool().getItem() instanceof net.minecraft.world.item.BlockItem&&!mob.headTool().is(net.minecraft.world.item.Items.TORCH)){
            p.translate(0,-.056,0);
            p.scale(.60f,.60f,.60f);
        }else{
            p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-45));
            p.scale(.52f,.52f,.52f);
        }
        net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(mob.headTool(),
            net.minecraft.world.item.ItemDisplayContext.FIXED,light,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,p,out,mob.level(),mob.getId());
        p.popPose();
    }
    @Override public void render(TiansuluoEntity mob,float yaw,float partial,PoseStack poses,
            net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        if (mob.isDeadOrDying()) return;
        poses.pushPose();
        if(mob.marine()>0){
            if(!mob.isInvisible())NavalGear.draw(mob,partial,poses,buffers,light);
            if(mob.marine()==4)poses.scale(1.8f,1,1.8f);
            if(mob.marine()==2)poses.scale(.84f,1.12f,.84f);
        }
        var state=mob.plush();
        float age=mob.tickCount+partial;
        shadowRadius=mob.isBaby()?.14f:.26f*mob.bellyWidth();
        // The shell and the hatchling share the same proportions.
        if (mob.isBaby()) poses.scale(Remains.TINY_SCALE,Remains.TINY_SCALE*(mob.shorn()?1.09f:1f),Remains.TINY_SCALE);
        else if (mob.stuffed() && !state.locked()) {
            poses.scale(1,.96f+.018f*Mth.sin(age*.19f),1);
        } else if (mob.fatness()>=2 && !state.locked() && !mob.isBegging()) {
            float speed=Math.min(1,(float)mob.getDeltaMovement().horizontalDistance()*15);
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(mob.fatness()*2*speed*Mth.sin(age*.42f)));
        }
        if (state.lost()==1) {
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-5+2*Mth.sin(age*.65f)));
        }
        if (state.lost()==2) {
            float f=mob.feltProgress();
            poses.scale(1+.28f*f,1-.10f*f,1+.28f*f);
            poses.translate(0,-.082,0);
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(3*Mth.sin(age*.45f)));
        }
        if (state.shocked()) poses.translate(.021*Mth.sin(age*2.62f),0,.013*Mth.cos(age*2.1f));
        if (state.folded()) poses.scale(1.16f,.63f+.045f*Mth.sin(age*.72f),1.16f);
        procedure=TiansuluoEntity.IMPLANT_TICKS-mob.implantLeft()+partial;
        if(mob.badge()>=2){
            float phase=age+mob.getId()*47;
            float twitch=mob.implanting()?.85f:mob.badge()==3?.62f:.23f;
            float pulse=mob.implanting()?1:Mth.clamp((Mth.sin(phase*.117f)-.59f)*3,0,1);
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(pulse*twitch*1.7f*Mth.sin(phase*1.8f)));
            poses.scale(1,1-twitch*.024f*(1+Mth.sin(phase*.46f)),1);
        }
        variantTime=age;
        float sx=(mob.longTongue()?.91f:1)*(mob.mouse()?.8f:1)*(mob.round()?1.13f:1);
        float sy=(mob.longTongue()?1.10f:1)*(mob.mouse()?.8f-.19f*mob.duck(partial):1)*(mob.round()?.92f:1);
        float sz=(mob.longTongue()?.96f:1)*(mob.mouse()?.8f:1)*(mob.round()?1.10f:1);
        float size=mob.sizeFactor();
        sx*=size;sy*=size;sz*=size;
        poses.scale(sx,sy,sz);
        shadowRadius*=size*(mob.mouse()?.8f:1);
        var root=mob.longTongue()?new org.joml.Matrix4f(poses.last().pose()):null;
        lip=null;
        crownReady=false;
        super.render(mob,yaw,partial,poses,buffers,light);
        org.joml.Vector3f cargoShift=null;
        if(lip!=null&&root!=null){
            var from=root.invert().transformPosition(lip);
            var to=new org.joml.Vector3f(mob.lickOffset()).div(sx,sy,sz);
            if(!mob.mouth().isEmpty()){
                float retract=Mth.clamp((11-mob.lickAge(partial))/6f,0,1);
                cargoShift=new org.joml.Vector3f(to).sub(from).mul(retract);
            }
            accents.strike(poses,buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture(mob.face()))),
                light,from,to,mob.lickAge(partial));
        }
        if(mob.marine()>0 || mob.badge()==1 || !mob.mouth().isEmpty() || !mob.headTool().isEmpty()){
            poses.pushPose();
            float body=Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot);
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-body));
            if(!mob.isInvisible()&&(mob.marine()>0||!mob.headTool().isEmpty()))headTool(mob,poses,buffers,light);
            if(mob.badge()==1)harness(mob,poses,buffers,light);
            if(!mob.mouth().isEmpty()){
                if(cargoShift!=null){
                    poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(body));
                    poses.translate(cargoShift.x,cargoShift.y,cargoShift.z);
                    poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-body));
                }
                float head=Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial,mob.yHeadRotO,mob.getYHeadRot())-body),-35,35);
                float bounce=Mth.sin(age*.63f);
                float grip=Mth.sin(age*.23f);
                float gait=Math.min(1,(float)mob.getDeltaMovement().horizontalDistance()*8);
                poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-head*.55f));
                poses.translate(0,.429+gait*.013*bounce+.008*grip,.284+.012*grip);
                poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-20+grip*6+gait*bounce*8));
                poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(16+gait*10*bounce));
                poses.translate(.018,-.053,.012);
                poses.scale(.31f,.31f,.31f);
                net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(mob.mouth(),
                    net.minecraft.world.item.ItemDisplayContext.FIXED,light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,poses,buffers,mob.level(),mob.getId());
            }
            poses.popPose();
        }
        poses.popPose();
    }

    // Bedrock cubes cannot represent the sloping faces. GeckoLib supplies the
    // per-bone pose. Each record stores x,y,z,u,v,nx,ny,nz in bind pose.
    static Map<String, float[]> readMesh(net.minecraft.server.packs.resources.ResourceManager resources, String nameBase) {
        Map<String, float[]> map = new HashMap<>();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                resources.open(Tiansuluo.id("mesh/"+nameBase+".bin"))))) {
            int parts = in.readInt();
            if (parts < 1 || parts > 64) throw new IOException("Invalid bone count");
            for (int n = 0; n < parts; n++) {
                String name = in.readUTF();
                int length = in.readInt();
                if (length <= 0 || length > 65536 || length % 32 != 0)
                    throw new IOException("Invalid vertex stream on " + name);
                float[] data = new float[length];
                for (int i = 0; i < data.length; i++) data[i] = in.readFloat();
                map.put(name, data);
            }
            return map;
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read Tiansuluo C mesh", ex);
        }
    }

    @Override
    public void renderCubesOfBone(PoseStack poses, GeoBone bone, VertexConsumer vertices, int light,
                                  int overlay, float r, float g, float b, float alpha) {
        int lost=getAnimatable().plush().lost();
        if (lost>0 && bone.getName().equals("foot_left") || lost>1 && bone.getName().equals("foot_right")) return;
        float[] data = (wear.drawing ? wear.damage : getAnimatable().isBaby()?baby:parts).get(bone.getName());
        if (data == null || bone.isHidden() || vertices == null) return;
        var mob=getAnimatable();
        String name=bone.getName();
        if(name.equals("hood")&&!wear.drawing&&(mob.marine()>0||!mob.headTool().isEmpty())){
            crownPose.set(poses.last().pose());
            crownNormal.set(poses.last().normal());
            crownReady=true;
        }
        boolean belly=name.equals("belly");
        boolean undercoat=mob.shorn() && clipped.containsKey(name);

        if (undercoat && !wear.drawing) {
            if(mob.isBaby()&&belly)data=peach;
            else {
                data=clipped.get(name);
                if(name.equals("hood")){r*=.775f;g*=.756f;b*=.71f;}
                else {g*=.903f;b*=.735f;}
            }
        }
        if(mob.shorn()&&!wear.drawing&&(name.startsWith("curl_")||name.equals("fringe"))){
            data=(mob.isBaby()?tinyLocks:paleLocks).get(name);
            if(!mob.isBaby()){r*=.82f;g*=.795f;b*=.75f;}
        }
        if(mob.shorn()&&mob.isBaby()&&belly&&!wear.drawing){
            // A small round seam between the feet, following the slope of the tiny mesh.
            var pose=poses.last();
            for(int i=0;i<8;i++)for(int k:new int[]{-1,i+1,i,-1}){
                double a=k*Math.PI/4;
                float x=k<0?0:.012f*(float)Math.cos(a),y=k<0?0:.011f*(float)Math.sin(a);
                vertices.vertex(pose.pose(),x,.109f+y,-.186f-.58f*y).color(.20f,.085f,.05f,alpha)
                    .uv(.84f,.548f).overlayCoords(overlay).uv2(light).normal(pose.normal(),0,-.5f,-.86f).endVertex();
            }
        }
        if(!wear.drawing&&mob.longTongue()&&name.equals("face")&&mob.lickOffset().lengthSquared()>.001f&&mob.lickAge(0)<11)
            lip=poses.last().pose().transformPosition(new org.joml.Vector3f(0,.306f,-.154f));
        if(!wear.drawing)accents.draw(mob,name,poses,vertices,light,overlay,alpha,variantTime);
        boolean white=mob.albino()&&!wear.drawing&&!mob.shorn();
        boolean round=mob.round()&&!mob.isBaby();
        if(white && !belly && !name.equals("face")){
            data=snowy.computeIfAbsent(data,TiansuluoRenderer::snow);
            if(name.startsWith("curl")||name.equals("fringe")){r*=.95f;g*=.77f;b*=.72f;}
            else if(name.startsWith("foot")){g*=.61f;b*=.65f;}
            else {g*=.973f;b*=.967f;}
        }
        if(round && name.equals("hood"))data=spheres.computeIfAbsent(data,src->curve(src,true));
        if(white&&belly&&mob.isBaby())data=snowy.computeIfAbsent(data,TiansuluoRenderer::snow);
        float charred=mob.scorchAmount();
        if (charred>0) {
            // The original atlas stays intact. Darken the fleece more than the face.
            switch (bone.getName()) {
                case "face" -> { r *= 1-.06f*charred; g *= 1-.12f*charred; b *= 1-.15f*charred; }
                case "fringe", "curl_left", "curl_right" -> { r *= 1-.42f*charred; g *= 1-.43f*charred; b *= 1-.45f*charred; }
                default -> {
                    r *= 1-.84f*charred*charred;
                    g *= 1-.83f*charred;
                    b *= 1-.68f*charred;
                }
            }
        }
        if (!mob.isBaby() && (belly || undercoat || mob.stuffed() && name.startsWith("foot"))) {
            poses.pushPose();
            if (belly) {
                data=waists[wear.drawing?2:undercoat?1:0][mob.fatness()];
                if(white)data=snowy.computeIfAbsent(data,TiansuluoRenderer::snow);
                if(round && mob.badge()<2)data=spheres.computeIfAbsent(data,src->curve(src,false));
                if (undercoat) poses.scale(.86f,1,.86f);
            } else if (name.startsWith("foot")) {
                poses.translate(name.endsWith("left")?.044:-.044,0,-.139);
            } else poses.scale(.94f,1,.94f);
            if(belly && mob.badge()>=2){
                backs[wear.drawing?2:undercoat?1:0][mob.fatness()].draw(poses,vertices,light,overlay,r,g,b,alpha,
                    data,wear.drawing,procedure,mob.badge()==3);
            }else draw(poses,vertices,light,overlay,r,g,b,alpha,data);
            poses.popPose();
        } else draw(poses,vertices,light,overlay,r,g,b,alpha,data);
    }

    static void draw(PoseStack poses,VertexConsumer vertices,int light,int overlay,float r,float g,float b,float alpha,float[] data) {
        PoseStack.Pose pose = poses.last();
        for (int i = 0; i < data.length; i += 8) {
            vertices.vertex(pose.pose(), data[i], data[i+1], data[i+2])
                .color(r, g, b, alpha).uv(data[i+3], data[i+4]).overlayCoords(overlay).uv2(light)
                .normal(pose.normal(), data[i+5], data[i+6], data[i+7]).endVertex();
        }
    }

    static ResourceLocation texture(TiansuluoEntity.Face face) { return Model.ATLAS.get(face); }

    private static final class Model extends GeoModel<TiansuluoEntity> {
        private static float ease(float t){
            t=Mth.clamp(t,0f,1f);
            return t*t*(3-2*t);
        }
        private static final ResourceLocation RIG = Tiansuluo.id("geo/tiansuluo.geo.json");
        private static final Map<TiansuluoEntity.Face, ResourceLocation> ATLAS =
            new java.util.EnumMap<>(TiansuluoEntity.Face.class);
        static {
            for (var face : TiansuluoEntity.Face.values()) {
                String suffix = face == TiansuluoEntity.Face.NORMAL ? "" :
                    "_" + face.name().toLowerCase(java.util.Locale.ROOT);
                ATLAS.put(face, Tiansuluo.id("textures/entity/tiansuluo" + suffix + ".png"));
            }
        }
        private static final ResourceLocation MOTION = Tiansuluo.id("animations/tiansuluo.animation.json");

        @Override public ResourceLocation getModelResource(TiansuluoEntity mob) { return RIG; }
        @Override public ResourceLocation getTextureResource(TiansuluoEntity mob) { return ATLAS.get(mob.face()); }
        @Override public ResourceLocation getAnimationResource(TiansuluoEntity mob) { return MOTION; }

        @Override
        public void setCustomAnimations(TiansuluoEntity mob, long id, AnimationState<TiansuluoEntity> state) {
            super.setCustomAnimations(mob, id, state);
            var neck = getAnimationProcessor().getBone("neck");
            if (neck != null) {
                if (mob.isBaby()) { neck.setRotX(0); neck.setRotY(0); return; }
                neck.setRotY(Mth.clamp(Mth.wrapDegrees(mob.yHeadRot - mob.yBodyRot), -26, 26) * Mth.DEG_TO_RAD);
                float droop=mob.badge()>=2?.12f+.036f*Mth.sin((mob.tickCount+state.getPartialTick())*.36f):0;
                float rest=-Mth.clamp(mob.getXRot(), -15, 15) * Mth.DEG_TO_RAD-droop;
                if(!mob.headTool().isEmpty()){
                    // Settle into the normal gaze on either side of the five-tick contact.
                    float t=mob.strikeAge(state.getPartialTick());
                    if(t>=0 && t<12){
                        float lift=ease(t/2.1f);
                        float drive=ease((t-2.1f)/2.9f);
                        float recover=ease((t-5)/4.6f);
                        float settle=ease((t-9.6f)/2.4f);
                        float pitch=mob.headTool().getItem() instanceof net.minecraft.world.item.SwordItem?57f:49f;
                        float angle=10*lift-(10+pitch)*drive+(pitch+3)*recover-3*settle;
                        rest=rest*(1-lift+recover)+angle*Mth.DEG_TO_RAD;
                    }
                }
                if(mob.headTool().isEmpty() && !mob.plush().locked() && !mob.isBegging()){
                    float t=mob.tickCount+state.getPartialTick();
                    rest+=switch(mob.face()){
                        case CHEW -> .054f*Mth.sin(t*.94f);
                        case SLEEPY -> -.11f+.06f*Mth.sin(t*.108f);
                        case SMUG -> .09f;
                        case HUNGRY,STAR -> .045f*(1+Mth.sin(t*.32f));
                        default -> 0;
                    };
                }
                if(mob.mouse()&&mob.headTool().isEmpty())rest-=mob.duck(state.getPartialTick())*.23f;
                neck.setRotX(rest);
            }
        }
    }
}
