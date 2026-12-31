package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tiansuluo.Tiansuluo;
import dev.tiansuluo.TiansuluoEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import java.util.*;

final class Wear extends GeoRenderLayer<TiansuluoEntity> {
    static final ResourceLocation[] TEXTURES={null,Tiansuluo.id("textures/entity/wear_1.png"),
        Tiansuluo.id("textures/entity/wear_2.png"),Tiansuluo.id("textures/entity/wear_3.png")};
    final Map<String,float[]> damage;
    boolean drawing;

    Wear(TiansuluoRenderer renderer,Map<String,float[]> parts) {
        super(renderer);
        damage=project(parts);
    }

    // Project independently of the reused fleece UVs, then let the rig deform both meshes together.
    static Map<String,float[]> project(Map<String,float[]> mesh) {
        var result=new HashMap<String,float[]>();
        for(String name:List.of("belly","hood","foot_left","foot_right")) {
            float[] data=mesh.get(name).clone();
            for(int i=0;i<data.length;i+=32) {
                for(int j=i;j<i+32;j+=8) {
                    float x=data[j],y=data[j+1],z=data[j+2];
                    double u=.5+Math.atan2(x,-z)/(Math.PI*2);
                    if(j!=i) u-=Math.rint(u-data[i+3]);
                    data[j+3]=(float)u;
                    data[j+4]=(8.25f-y*16)*60/512;
                    // Expand radially so adjacent faces stay welded.
                    data[j]*=1.007f;
                    data[j+2]*=1.007f;
                    data[j+1]+=.0012f*data[j+6];
                }
            }
            result.put(name,data);
        }
        return result;
    }

    @Override public void render(PoseStack poses,TiansuluoEntity mob,BakedGeoModel model,
            RenderType type,MultiBufferSource buffers,VertexConsumer vertices,float partial,int light,int overlay) {
        if(!dev.tiansuluo.Tiansuluo.detailed())return;
        int stage=mob.wearStage();
        if (mob.isBaby() || stage==0 || mob.isInvisible() || !mob.isAlive()) return;
        var skin=RenderType.entityCutoutNoCull(TEXTURES[stage]);
        drawing=true;
        try {
            getRenderer().reRender(model,poses,buffers,mob,skin,buffers.getBuffer(skin),partial,
                light,overlay,1,1,1,1);
        } finally { drawing=false; }
    }
}
