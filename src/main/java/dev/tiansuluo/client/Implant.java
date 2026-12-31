package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tiansuluo.TiansuluoEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Replaces a 4 by 4 patch on the rear of the C-mesh, in the animated belly's local coordinates. */
final class Implant {
    private static final int EDGE=0x975128, THREAD=0x572d22, LIGHT=0xefbb7e;
    private static final int STEEL=0x52606c, SILVER=0xd7e1eb, COPPER=0xce7241;
    private static final int[] FIBER={0xefe6d6,0xfff8ed,0xded5ca,0xfdf9ee,0xd7cbbf};
    private static final Vec3 FRONT=new Vec3(0,0,1);
    private final Vec3[][] skin=new Vec3[5][5];
    private final float[] outside;
    private record Stitch(Vec3 p,Vec3 normal,int color){}
    private final java.util.List<Stitch> sewn=new java.util.ArrayList<>();
    // Mesh layout: 16 quads per ring. The four central rear columns start at column 6.
    private static int cell(int i,int j){return ((j+2)*16+6+i)*32;}
    Implant(float[] src){
        outside=new float[src.length-16*32];
        int out=0;
        for(int i=0;i<src.length;i+=32){
            int x=i/32%16-6,y=i/512-2;
            if(x<0||x>=4||y<0||y>=4){
                System.arraycopy(src,i,outside,out,32);out+=32;
            }else for(int v=0;v<4;v++){
                int n=i+8*v;
                skin[x+(v<2?1:0)][y+(v==1||v==2?1:0)]=new Vec3(src[n],src[n+1],src[n+2]);
            }
        }
        // After closure only the thread is visible. Bake it once for each weight.
        sew(new Pen(null,null,0,0,1,1,1,1,sewn),120);
    }
    private Vec3 point(double x,double y,double lift){
        double u=x+2,v=y+2;
        int i=Mth.clamp((int)u,0,3),j=Mth.clamp((int)v,0,3);
        return skin[i][j].lerp(skin[i+1][j],u-i)
            .lerp(skin[i][j+1].lerp(skin[i+1][j+1],u-i),v-j).add(0,0,lift);
    }
    private static double ease(double a,double b,double t){
        double f=Mth.clamp((t-a)/(b-a),0,1);
        return f*f*(3-2*f);
    }
    void draw(PoseStack pose,VertexConsumer buffer,int light,int overlay,float r,float g,float b,float alpha,
              float[] mesh,boolean damage,float t,boolean alert){
        double opening=ease(6,32,t)*(1-ease(59,82,t));
        boolean split=opening>0;
        TiansuluoRenderer.draw(pose,buffer,light,overlay,r,g,b,alpha,split?outside:mesh);
        if(damage)return;
        Pen pen=new Pen(pose.last(),buffer,light,overlay,r,g,b,alpha,null);
        if(t>=116){
            for(int i=0;i<sewn.size();i++){
                Stitch stitch=sewn.get(i);
                pen.swatch(stitch.p,stitch.normal,alert && stitch.color==LIGHT?0xff4226:stitch.color);
            }
            return;
        }
        if(split) {
            lining(pen);
            for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2)flap(pen,mesh,x,y,opening);
            if(t>27)mechanism(pen,t);
        }
        if(t>=80)sew(pen,t);
    }
    private void lining(Pen pen){
        Vec3[][] pad=new Vec3[9][9];
        for(int y=0;y<=8;y++)for(int x=0;x<=8;x++){
            double depth=Math.min(1,Math.min(Math.min(x,8-x),Math.min(y,8-y))*.56);
            pad[y][x]=point(x*.5-2,y*.5-2,depth*(-.041+.004*Math.sin(13*x+27*y))-.005);
            if(x*y==0)continue;
            Vec3 a=pad[y-1][x-1],b=pad[y-1][x],c=pad[y][x],d=pad[y][x-1];
            Vec3 middle=a.lerp(c,.42+.12*Math.cos(9*x+y)).add(0,0,.006*depth);
            if(x==1||y==1||x==8||y==8)middle=middle.add(0,0,-.009);
            int k=(x+3*y)%5;
            pen.puff(a,b,middle,FIBER[k]);pen.puff(b,c,middle,FIBER[(k+1)%5]);
            pen.puff(c,d,middle,FIBER[(k+2)%5]);pen.puff(d,a,middle,FIBER[(k+3)%5]);
        }
    }
    private void flap(Pen pen,float[] mesh,int sx,int sy,double f){
        Vec3[][] q=new Vec3[3][3];
        for(int i=0;i<=2;i++)for(int j=0;j<=2;j++){
            double pull=f*(2-i)*(2-j)*.25;
            q[i][j]=point(sx*(i+(j==0&&i==0?1.08:.86)*pull),sy*(j+(i==0&&j==0?1.08:.86)*pull),.065*pull);
        }
        for(int x=0;x<2;x++)for(int y=0;y<2;y++){
            int ix=sx>0?2+x:1-x,iy=sy>0?2+y:1-y;
            int n=cell(ix,iy);
            for(int v=0;v<4;v++){
                int index=n+8*v;
                Vec3 a=q[Math.abs(ix+(v<2?1:0)-2)][Math.abs(iy+(v==1||v==2?1:0)-2)];
                pen.v(a,FRONT,0xffffff,mesh[index+3],mesh[index+4]);
            }
        }
        for(int k=0;k<2;k++){
            pen.hem(q[0][k],q[0][k+1],f);
            pen.hem(q[k][0],q[k+1][0],f);
        }
        if(f>.1){
            Vec3 tip=q[0][0];
            Vec3 end=tip.add(sx*.018*f,sy*.014*f,.012*f);
            pen.rod(tip,end,.005*f,STEEL);
            pen.rod(tip,tip.lerp(end,.52),.006*f,SILVER);
        }
    }
    private void mechanism(Pen pen,double t){
        // The yoke approaches from outside. All the metal has sunk below the closed shell by t=72.
        double s=ease(27,37,t);
        double z=.125*(1-ease(29,51,t))-.020-.043*ease(58,73,t);
        if(s<.01)return;
        Vec3 o=point(0,0,z);
        double w=.071*s*(1-.14*ease(45,51,t)+.14*ease(51,55,t));
        pen.rod(o.add(-w,0,0),o.add(w,0,0),.004*s,STEEL);
        pen.rod(o.add(-w,.0015,.002),o.add(w,.0015,.002),.0016*s,SILVER);
        for(int sign=-1;sign<=1;sign+=2){
            Vec3 a=o.add(sign*w*.75,0,0);
            Vec3 b=o.add(sign*w*.48,-.027*s,0);
            pen.rod(a,b,.003*s,STEEL);
            pen.rod(a.add(0,0,-.004*s),a.add(0,0,.006*s),.008*s,COPPER);
            pen.rod(a.add(0,0,.006*s),a.add(0,0,.008*s),.004*s,SILVER);
            pen.rod(b,b.add(0,0,.004*s),.005*s,COPPER);
        }
        Vec3 last=null;
        for(int i=0;i<=56;i++){
            double angle=i*Math.PI/4;
            Vec3 p=o.add(w*(i/56.-.5)*.92,.010*s*Math.cos(angle),.010*s*Math.sin(angle));
            if(last!=null)pen.rod(last,p,.0031*s,i%8<4?0xf2f6fc:0x8294a6);
            last=p;
        }
        for(int i=-1;i<=1;i+=2)
            pen.rod(o.add(.43*w*i,0,0),o.add(.56*w*i,0,0),.010*s,COPPER);
    }
    private void sew(Pen pen,double t){
        double seam=ease(80,83,t);
        for(int axis=0;axis<2;axis++){
            for(int j=-2;j<2;j++){
                Vec3 a=axis==0?point(j,0,.002):point(0,j,.002);
                Vec3 b=axis==0?point(j+1,0,.002):point(0,j+1,.002);
                pen.strip(a,b,.0017*seam,EDGE);
            }
            for(int j=0;j<6;j++){
                double start=82+(axis*6+j)*2.8;
                if(t<start)continue;
                double u=-1.55+.62*j;
                Vec3 a=axis==0?point(u-.074,-.19,.0038):point(-.135,u+.10,.0038);
                Vec3 b=axis==0?point(u+.074,.19,.0038):point(.135,u-.10,.0038);
                double f=ease(start,start+2.8,t);
                Vec3 end=a.lerp(b,f).add(0,0,.016*Math.sin(Math.PI*f));
                pen.strip(a,end,.0026,THREAD);
                if(f<1){
                    Vec3 tip=end.add(.021,.015,.013);
                    pen.rod(end,tip,.0016,SILVER);
                    pen.rod(end,end.add(-.004,.012,.042),.001,THREAD);
                }
            }
        }
        if(t>=116){
            Vec3 a=point(0,0,.004),b=point(0,0,.009);
            pen.rod(a,b,.009,THREAD);pen.rod(b,b.add(0,0,.001),.005,LIGHT);
        }
    }
    private record Pen(PoseStack.Pose pose,VertexConsumer data,int light,int overlay,float r,float g,float b,float alpha,java.util.List<Stitch> baked){
        private void swatch(Vec3 pos,Vec3 n,int color){
            if(baked!=null)baked.add(new Stitch(pos,n,color));
            else v(pos,n,color,430.5f/512,280.5f/512);
        }
        void puff(Vec3 a,Vec3 b,Vec3 mid,int color){
            Vec3 n=b.subtract(a).cross(mid.subtract(a)).normalize().lerp(FRONT,.83).normalize();
            swatch(a,n,color);swatch(b,n,color);swatch(mid,FRONT,0xfffcf4);swatch(mid,FRONT,0xfffcf4);
        }
        private void v(Vec3 p,Vec3 normal,int rgb,float u,float w){
            data.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z)
                .color(r*((rgb>>16)&255)/255f,g*((rgb>>8)&255)/255f,b*(rgb&255)/255f,alpha)
                .uv(u,w).overlayCoords(overlay).uv2(light)
                .normal(pose.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
            Vec3 n=b.subtract(a).cross(c.subtract(a)).normalize();
            if(n.z<0){Vec3 tmp=b;b=d;d=tmp;n=n.scale(-1);}
            // Ice-white swatch shared by all expression atlases.
            swatch(a,n,color);swatch(b,n,color);swatch(c,n,color);swatch(d,n,color);
        }
        void strip(Vec3 a,Vec3 b,double radius,int color){
            Vec3 normal=b.subtract(a).cross(FRONT).normalize().scale(radius);
            quad(a.add(normal),b.add(normal),b.subtract(normal),a.subtract(normal),color);
        }
        void hem(Vec3 a,Vec3 b,double f){
            double d=.012*f;
            quad(a,b,b.add(0,0,-d),a.add(0,0,-d),LIGHT);
            strip(a,b,.0028*f,EDGE);
        }
        void rod(Vec3 a,Vec3 b,double radius,int color){
            Vec3 axis=b.subtract(a).normalize();
            Vec3 x=axis.cross(Math.abs(axis.z)<.85?FRONT:new Vec3(0,1,0)).normalize().scale(radius);
            Vec3 y=axis.cross(x);
            Vec3 last=x;
            for(int i=1;i<=6;i++){
                Vec3 next=x.scale(Math.cos(i*Math.PI/3)).add(y.scale(Math.sin(i*Math.PI/3)));
                quad(a.add(last),b.add(last),b.add(next),a.add(next),color);
                if(Math.abs(axis.z)>.2){
                    Vec3 c=axis.z>0?b:a;
                    quad(c,c.add(last),c.add(next),c,color);
                }
                last=next;
            }
        }
    }
}
