package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.tiansuluo.TiansuluoEntity;
import net.minecraft.util.Mth;
import static dev.tiansuluo.TiansuluoEntity.Variant;

/** Static low-poly attachments. All coordinates are in the corresponding C mesh bone's space. */
final class VariantParts {
    // Horizontal rings: height, half width, half depth, centre Z, centre X.
    private static float[] loft(int sides,float[]... rings){
        float[] mesh=new float[(rings.length-1)*sides*32];int i=0;
        for(int j=0;j<rings.length-1;j++)for(int k=0;k<sides;k++)for(int corner=0;corner<4;corner++){
            int row=j+(corner>=2?1:0);
            float[] r=rings[row],low=rings[Math.max(0,row-1)],high=rings[Math.min(row+1,rings.length-1)];
            double a=(k+(corner==1||corner==2?1:0))*Math.PI*2/sides;
            float c=(float)Math.cos(a),s=(float)Math.sin(a);
            float nx=c*r[2],nz=-s*r[1];
            float ny=-(nx*(high[4]-low[4]+c*(high[1]-low[1]))+nz*(high[3]-low[3]-s*(high[2]-low[2])))/(high[0]-low[0]);
            float len=Math.max(.00001f,Mth.sqrt(nx*nx+ny*ny+nz*nz));
            mesh[i++]=r[4]+r[1]*c;mesh[i++]=r[0];mesh[i++]=r[3]-r[2]*s;
            mesh[i++]=430.5f/512;mesh[i++]=280.5f/512;
            mesh[i++]=nx/len;mesh[i++]=ny/len;mesh[i++]=nz/len;
        }
        return mesh;
    }
    private static float[] ring(float y,float x,float z,float depth){return new float[]{y,x,z,depth,0};}
    private static float[] sphere(){
        float[][] rings=new float[7][];
        for(int i=0;i<7;i++){
            float a=(i-3)*Mth.PI/6,r=Math.max(.001f,Mth.cos(a));
            rings[i]=ring(Mth.sin(a),r,r,0);
        }
        return loft(12,rings);
    }
    private static final float[] OVAL=sphere();
    private static final float[] TUFT=loft(8,ring(-.121f,.001f,.001f,-.025f),
        ring(-.081f,.048f,.032f,-.02f),ring(-.018f,.067f,.045f,-.009f),
        ring(.048f,.062f,.04f,.012f),ring(.103f,.018f,.011f,.04f));
    private static final float[] TONGUE=loft(12,ring(-.166f,.001f,.001f,-.056f),
        ring(-.16f,.021f,.009f,-.056f),ring(-.141f,.032f,.014f,-.055f),ring(-.105f,.031f,.016f,-.051f),
        ring(-.052f,.028f,.013f,-.041f),ring(-.022f,.026f,.014f,-.031f),ring(-.006f,.024f,.016f,-.015f),
        ring(.005f,.022f,.012f,-.004f),ring(.01f,.001f,.001f,0));
    private static final float[] GROOVE=loft(6,ring(-.112f,.0003f,.0004f,-.067f),ring(-.09f,.0016f,.0014f,-.064f),
        ring(-.052f,.002f,.0014f,-.054f),ring(-.022f,.0017f,.0014f,-.045f),ring(-.006f,.0003f,.0004f,-.031f));
    private static final float[] SCARF=loft(24,ring(-.027f,.16f,.125f,0),ring(-.022f,.201f,.177f,0),
        ring(-.014f,.205f,.179f,0),ring(.015f,.204f,.177f,0),ring(.022f,.20f,.174f,0),ring(.027f,.16f,.125f,0));
    private static final float[] FLAP=loft(12,ring(-.106f,.003f,.002f,0),ring(-.101f,.026f,.007f,0),
        ring(-.091f,.031f,.01f,0),ring(-.012f,.023f,.01f,0),ring(0,.019f,.009f,0));
    // Build a curved tail in a vertical plane, then turn that plane sideways.
    private static final float[] TAIL=loft(8,new float[]{0,.013f,.013f,0,0},new float[]{.056f,.012f,.012f,.03f,-.004f},
        new float[]{.105f,.011f,.011f,.055f,-.026f},new float[]{.146f,.010f,.010f,.050f,-.059f},
        new float[]{.18f,.009f,.009f,.018f,-.081f},new float[]{.216f,.008f,.008f,-.010f,-.10f},
        new float[]{.246f,.006f,.006f,-.012f,-.11f},new float[]{.268f,.003f,.003f,.005f,-.119f},
        new float[]{.272f,.001f,.001f,.011f,-.120f});
    private final int[] signs={-1,1};
    private PoseStack p;
    private VertexConsumer out;
    private int light,overlay;
    private float alpha,tone;
    private void paint(float[] mesh,int c){
        TiansuluoRenderer.draw(p,out,light,overlay,tone*((c>>16)&255)/255f,tone*((c>>8)&255)/255f,tone*(c&255)/255f,alpha,mesh);
    }
    private void oval(int c,double x,double y,double z,float w,float h,float d){
        p.pushPose();p.translate(x,y,z);p.scale(w,h,d);paint(OVAL,c);p.popPose();
    }
    private void ears(boolean tiny,float t,boolean fold,boolean white){
                    for(int sign:signs){
                        p.pushPose();
                        p.translate(sign*(tiny?.169:.134),tiny?.44:.464,-.008);
                        if(fold){p.translate(-sign*.014,-.043,.113);p.mulPose(Axis.XP.rotationDegrees(62));}
                        p.mulPose(Axis.YP.rotationDegrees(-sign*17));
                        p.mulPose(Axis.ZP.rotationDegrees(sign*10*(float)Math.pow(Math.max(0,Mth.cos(.24f*t+sign)),14)));
                        oval(white?0xe2c9b8:0xe8a552,0,0,0,.075f,.076f,.037f);
                        oval(white?0xfff7e9:0xffdb90,0,.002,-.009,.072f,.072f,.035f);
                        oval(0xf39196,0,.004,-.024,.054f,.055f,.025f);
                        oval(0xffbcc0,0,.002,-.032,.043f,.044f,.019f);
                        p.popPose();
                    }
    }
    void top(PoseStack pose,VertexConsumer v,int light,float age,boolean fast){
        p=pose;out=v;this.light=light;overlay=net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        alpha=tone=1;ears(false,age,fast,false);p=null;out=null;
    }
    private static final float[] REACH=loft(10,ring(0,.018f,.018f,0),ring(.85f,.021f,.021f,0),
        ring(.975f,.028f,.028f,0),ring(1,.001f,.001f,0));
    void strike(PoseStack pose,VertexConsumer v,int light,org.joml.Vector3f start,org.joml.Vector3f end,float age){
        var delta=end.sub(start);
        float length=delta.length();
        if(length<.04f||age>=11)return;
        float progress=Math.min(1f,Math.min((age+.5f)/3.3f,(11-age)/6));
        pose.pushPose();
        pose.translate(start.x,start.y,start.z);
        pose.mulPose(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0,1,0),delta.normalize()));
        pose.scale(1,Math.max(.02f,length*progress),1);
        int overlay=net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        TiansuluoRenderer.draw(pose,v,light,overlay,1,.45f,.56f,1,REACH);
        pose.popPose();
    }
    private static final Variant[] PARTS={Variant.ROUND,Variant.MOUSE,Variant.TONGUE,Variant.MANYFOOT,Variant.FLEECE,Variant.OILY};
    void draw(TiansuluoEntity m,String bone,PoseStack pose,VertexConsumer vertices,int light,int overlay,float alpha,float time){
        if(m.traits()==0)return;
        boolean tiny=m.isBaby(),head=bone.equals("face"),body=bone.equals("belly");
        if(!head&&!body)return;
        this.p=pose;this.out=vertices;this.light=light;this.overlay=overlay;this.alpha=alpha;
        tone=1-m.scorchAmount()*.62f;
        float t=time+m.getId()*37;
        for(var part:PARTS){
            if(!m.has(part))continue;
            p.pushPose();
            switch(part){
                case MANYFOOT -> {
                    if(!body || m.plush().lost()==2)break;
                    float width=tiny?1.18f:m.bellyWidth();
                    // Three feet per side, removed as a pair of banks by the existing two-step axe action.
                    for(int side:signs){
                        if(m.plush().lost()==1 && side>0)continue;
                        for(int row=0;row<2;row++){
                            float stride=m.walkAnimation.speed()*Mth.sin(t*.82f+side*1.6f+row*3.14f);
                            p.pushPose();
                            p.translate(side*(row==0?.172:.205)*width,.046+Math.max(0,stride)*.04,
                                (row==0?-.073:.045)+stride*.024);
                            p.mulPose(Axis.YP.rotationDegrees(-side*(row==0?30:63)));
                            oval(m.albino()?0xff9d9e:0xf48323,0,0,0,.055f,.046f,.084f);
                            oval(m.albino()?0xffcacc:0xffba4c,0,.015,-.018,.047f,.035f,.061f);
                            p.popPose();
                        }
                    }
                }
                case FLEECE -> {
                    if(!body||m.shorn())break;
                    float width=tiny?1.24f:m.bellyWidth();
                    p.scale(width,tiny?.92f:1,width);
                    // Parted locks leave the mouth, badge and implanted back seam clear.
                    for(int i=0;i<14;i++){
                        if(m.badge()>=2 && Math.abs(i-7)<=2)continue;
                        float a=i*Mth.PI/7;
                        p.pushPose();p.translate(.174*Mth.sin(a),.173,-.15*Mth.cos(a));
                        p.mulPose(Axis.YP.rotation(-a));
                        p.mulPose(Axis.ZP.rotationDegrees(9+3*Mth.sin(.18f*t+i)));
                        p.scale(1,i%2==0?.87f:1.03f,1);
                        paint(TUFT,m.albino()?0xfff7f1:i%2==0?0xffda74:0xffcf5d);
                        p.translate(.024,.033,-.014);
                        p.scale(.76f,.68f,.86f);
                        paint(TUFT,m.albino()?0xfffeff:0xffe79a);
                        p.popPose();
                    }
                }
                case OILY -> {
                    if(body){
                        if(m.shorn()||m.has(Variant.FLEECE))break;
                        float scale=tiny?1.25f:m.bellyWidth();
                        p.scale(scale,tiny?.9f:1,scale);
                        for(int side:signs){
                            p.pushPose();
                            p.translate(side*.105,.159+side*.019,-.143);
                            p.mulPose(Axis.YP.rotationDegrees(-side*32));
                            float drip=.036f+.01f*Mth.sin(t*.14f+side);
                            oval(0xe48413,0,-.006,0,.021f,drip,.022f);
                            oval(0xffb928,0,-drip+.003,-.005,.026f,.027f,.024f);
                            oval(0xfff6c8,-.006,-drip+.009,-.028,.007f,.011f,.004f);
                            p.popPose();
                        }
                        break;
                    }
                    for(int side:signs){
                        double x=side*(tiny?.19:.145), y=(tiny?.345:.382)+.02*side;
                        p.pushPose();p.translate(x,y,tiny?-.131:-.083);
                        p.mulPose(Axis.YP.rotationDegrees(-side*36));
                        oval(0xc5650c,0,.008,0,.028f,.04f,.02f);
                        oval(0xffac19,0,-.014,-.005,.032f,.036f,.026f);
                        oval(0xfff5be,-.009,-.01,-.03,.009f,.013f,.004f);
                        float h=.025f+.006f*Mth.sin(t*.15f+side);
                        oval(0xffbe31,.008,-.042-h,-.002,.014f,h,.014f);
                        p.popPose();
                    }
                }
                case TONGUE -> {
                    if(!head || !m.mouth().isEmpty() || m.lickOffset().lengthSquared()>.001f && m.lickAge(time-m.tickCount)<11)break;
                    if(m.face()==TiansuluoEntity.Face.CHEW || m.face()==TiansuluoEntity.Face.CRYING ||
                        m.face()==TiansuluoEntity.Face.SOBBING)break;
                    boolean tucked=switch(m.face()){
                        case CALM,SLEEPY,SAD,ANGRY,FOCUS -> true;
                        default -> false;
                    };
                    p.translate(0,tiny?.251:.306,tiny?-.237:-.154);
                    oval(0x692631,0,0,0,.03f,.014f,.009f);
                    float length=tucked?.26f:m.face()==TiansuluoEntity.Face.HUNGRY?1.13f:.94f;
                    float reach=m.fatness()*.32f;
                    p.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t*.16f)*5));
                    p.scale(tiny?1.15f:1f,length*(1+.041f*Mth.sin(t*.24f)),1+reach);
                    paint(TONGUE,0xff8497);paint(GROOVE,0xd55b79);
                }
                case MOUSE -> {
                    if(head){
                        ears(tiny,t,m.isPanicking()||m.face()==TiansuluoEntity.Face.STARTLED||
                            m.face()==TiansuluoEntity.Face.SCARED||m.face()==TiansuluoEntity.Face.SOBBING,m.albino());
                    }else{
                        if(tiny)p.scale(1.22f,.88f,1.25f);
                        else p.scale(m.bellyWidth(),1,m.bellyWidth());
                        for(int sign:signs){
                            p.pushPose();p.translate(.156*sign,.206,-.071);
                            p.mulPose(Axis.XP.rotationDegrees(-18+Mth.sin(t*.19f+sign)*7));
                            oval(m.shorn()?0xffdfc3:m.albino()?0xfff7e9:0xffcb57,0,0,0,.044f,.043f,.073f);
                            oval(0xf09a4d,0,0,-.057,.031f,.031f,.027f);
                            p.popPose();
                        }
                        p.translate(.066,.112,.095);
                        p.mulPose(Axis.YP.rotationDegrees(-36+Mth.sin(t*.12f)*12));
                        p.mulPose(Axis.ZP.rotationDegrees(-90));
                        p.mulPose(Axis.YP.rotationDegrees(Mth.cos(t*.12f)*14));
                        paint(TAIL,0xff9f9c);
                    }
                }
                case ROUND -> {
                    if(!body)break;
                    if(tiny){p.translate(0,.199,0);p.scale(1.125f,.86f,1.30f);}
                    else {p.translate(0,.259,0);p.scale(1+m.fatness()*.065f,1,1+m.fatness()*.065f);}
                    paint(SCARF,0xff9cbb);
                    p.pushPose();
                    p.translate(-.071,-.012,-.176-m.fatness()*.009);
                    p.mulPose(Axis.ZP.rotationDegrees(-8+Mth.sin(t*.12f)*4));
                    p.mulPose(Axis.XP.rotationDegrees(-6));
                    paint(FLAP,0xff86ab);
                    oval(0xffb9cf,0,-.077,-.009,.028f,.004f,.002f);
                    oval(0xffb9cf,0,-.086,-.009,.029f,.003f,.002f);
                    oval(0xffb1c8,0,.006,-.003,.03f,.027f,.019f);
                    p.popPose();
                    if(!tiny && !m.shorn() && m.fatness()==0){
                        oval(0x7e4225,0,-.139,-.135,.018f,.018f,.013f);
                        oval(0x402630,0,-.139,-.139,.014f,.014f,.013f);
                    }
                }
                default -> {}
            }
            p.popPose();
        }
        p=null;out=null;
    }
}
