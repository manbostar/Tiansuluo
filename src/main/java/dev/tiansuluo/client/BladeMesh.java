package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.tiansuluo.Tiansuluo;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Faceted waist band with four sliding, swept-back cutting edges. */
final class BladeMesh {
    private static final RenderType METAL=RenderType.entityCutoutNoCull(Tiansuluo.id("textures/item/iron_ring.png"));
    private final PoseStack poses;
    private final VertexConsumer v;
    private final int light;
    private BladeMesh(PoseStack p,MultiBufferSource buffers,int l) {
        poses=p; v=buffers.getBuffer(METAL); light=l;
    }
    static void draw(PoseStack p,MultiBufferSource buffers,int light,float width,int blade,boolean hot,boolean weight,boolean spring,float extension) {
        var mesh=new BladeMesh(p,buffers,light);
        if(weight || spring) {
            p.pushPose();
            for(int i=0;i<16;i++) {
                p.mulPose(Axis.YP.rotationDegrees(22.5f));
                if(weight) {
                    float r=.38f*width, z=r*.2f;
                    mesh.strip(r-.10f,r,-z,z,-z,z,.117f,.181f,0x333448);
                    mesh.strip(r-.008f,r+.007f,-z,z,-z,z,.13f,.169f,i%2==0?0x697084:0x9caabd);
                    if(i%4==0) mesh.strip(r,r+.014f,-.018f,.018f,-.018f,.018f,.13f,.17f,0xffbb44);
                }
                if(spring) {
                    mesh.strip(0,.085f,0,0,-.017f,.017f,.001f,.029f,0x38475a);
                    mesh.strip(0,.071f,0,0,-.014f,.014f,.027f,.139f,0x385b56);
                    for(int k=0;k<3;k++) {
                        float y=.026f+.034f*(k+i/16f);
                        mesh.strip(.065f,.103f,-.021f,.021f,-.021f,.021f,y,y+.021f,i%3==1?0xbbff86:0x65d88f);
                    }
                }
            }
            p.popPose();
        }
        if(blade==0) return;
        boolean diamond=blade==2;
        int bright=diamond?0x8afffa:0xe7efff, mid=diamond?0x21c7cb:0x98a6bf, dark=diamond?0x145561:0x41435e;
        if(blade==3) {
            bright=hot?0xb1a4a1:0xfff37b;
            mid=hot?0x645760:0xff671b;
            dark=hot?0x302834:0x98243a;
        }
        p.pushPose();
        p.translate(0,.236,0);
        float radius=.404f*width;
        for (int i=0;i<16;i++) {
            p.mulPose(Axis.YP.rotationDegrees(22.5f));
            float z=radius*.2f;
            mesh.strip(radius-.115f,radius,-z,z,-z,z,-.034f,.034f,dark);
            mesh.strip(radius-.003f,radius+.005f,-z,z,-z,z,-.017f,.017f,i%2==0?mid:bright);
            if (i%4!=3) continue;
            mesh.strip(radius-.052f,radius+.016f,-.065f,.065f,-.065f,.065f,-.046f,.046f,0x704422);
            mesh.strip(radius+.016f,radius+.024f,-.031f,.031f,-.031f,.031f,-.027f,.027f,0xffb42b);
            float root=radius+.01f,tip=root+.038f+.30f*extension;
            float sweep=.025f+extension*.131f;
            mesh.strip(root,tip,-.089f,.085f,sweep-.028f,sweep+.023f,-.018f,.018f,mid);
            mesh.strip(root,tip,-.115f,-.089f,sweep-.047f,sweep-.028f,-.013f,.013f,bright);
            mesh.strip(root,tip,.085f,.104f,sweep+.023f,sweep+.036f,-.014f,.014f,dark);
        }
        p.popPose();
    }
    private void strip(float x,float end,float a,float b,float c,float d,float lo,float hi,int color) {
        vert(x,hi,a,color,0,1,0); vert(x,hi,b,color,0,1,0);
        vert(end,hi,d,color,0,1,0); vert(end,hi,c,color,0,1,0);
        vert(x,lo,b,color,0,-1,0); vert(x,lo,a,color,0,-1,0);
        vert(end,lo,c,color,0,-1,0); vert(end,lo,d,color,0,-1,0);
        side(x,b,end,d,lo,hi,color,0,1);
        side(end,c,x,a,lo,hi,color,0,-1);
        side(end,d,end,c,lo,hi,color,1,0);
        side(x,a,x,b,lo,hi,color,-1,0);
    }
    private void side(float x,float z,float u,float w,float lo,float hi,int color,int nx,int nz) {
        vert(x,lo,z,color,nx,0,nz); vert(u,lo,w,color,nx,0,nz);
        vert(u,hi,w,color,nx,0,nz); vert(x,hi,z,color,nx,0,nz);
    }
    private void vert(float x,float y,float z,int color,int nx,int ny,int nz) {
        var pose=poses.last();
        // White glint at texel (7,1) in the steel ring sprite.
        v.vertex(pose.pose(),x,y,z).color(color>>16,(color>>8)&255,color&255,255)
            .uv(7.5f/16,1.5f/16).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
            .normal(pose.normal(),nx,ny,nz).endVertex();
    }
}
