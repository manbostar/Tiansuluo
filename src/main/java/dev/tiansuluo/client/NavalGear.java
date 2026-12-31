package dev.tiansuluo.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tiansuluo.TiansuluoEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import static net.minecraft.world.level.block.Blocks.*;
import static dev.tiansuluo.client.TiansuluoRenderer.trim;

final class NavalGear {
    private static final RenderType CLOTH=RenderType.entityCutoutNoCull(
        ResourceLocation.withDefaultNamespace("textures/block/white_wool.png"));
    // A ring between two radii. Adjacent rings share edges, including the brim underside.
    private static void ring(PoseStack p,MultiBufferSource b,int l,float y,float r,float top,float end,int color){
        var v=b.getBuffer(CLOTH);
        var pose=p.last();
        float slope=(r-end),dy=top-y,len=Mth.sqrt(slope*slope+dy*dy);
        for(int i=0;i<16;i++)for(int j=0;j<4;j++){
            int k=i+(j==1||j==2?1:0);
            float angle=k*Mth.PI/8,x=Mth.cos(angle),z=Mth.sin(angle),radius=j<2?r:end;
            v.vertex(pose.pose(),x*radius,j<2?y:top,z*radius)
                .color(color>>16,(color>>8)&255,color&255,255).uv(k/16f,j<2?0:1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l)
                .normal(pose.normal(),dy*x/len,slope/len,dy*z/len).endVertex();
        }
    }
    // Brass hinge and a curved, stepped silver prow. The helmet already follows the head.
    static void keel(PoseStack p,MultiBufferSource b,int l,float age){
        float wind=Mth.clamp(age/13f,0,1);
        float cut=Mth.clamp((age-17)/3f,0,1);
        float rest=Mth.clamp((age-21)/8f,0,1);
        p.pushPose();p.translate(0,.123,-.112);
        p.mulPose(Axis.XP.rotationDegrees(-22+(6*wind-20*cut)*(1-rest)));
        trim(p,b,l,BLACKSTONE,0,.018,0,.12f,.13f,.14f);
        trim(p,b,l,GOLD_BLOCK,0,.075,0,.16f,.04f,.18f);
        for(int i=0;i<5;i++){
            float width=.138f-.022f*i;
            trim(p,b,l,POLISHED_DEEPSLATE,0,.069,0,.046f,.139f,width);
            trim(p,b,l,IRON_BLOCK,0,.069,-width*.5,.05f,.139f,.024f);
            p.translate(0,.135,0);p.mulPose(Axis.XP.rotationDegrees(3));
        }
        p.popPose();
    }
    static void measure(int phase,PoseStack p,MultiBufferSource b,int l){
        if(phase==2)p.translate(0,-.058,0);
        ring(p,b,l,-.045f,0,-.044f,.25f,0x604626);
        ring(p,b,l,-.044f,.25f,.132f,.207f,0xc89151);
        ring(p,b,l,.132f,.207f,.14f,0,0x996035);
        for(float y:new float[]{-.03f,.09f})
            ring(p,b,l,y,y<0?.255f:.225f,y+.024f,y<0?.25f:.219f,phase==3?0xeedbb0:0x70241c);
        trim(p,b,l,GOLD_BLOCK,0,.04,.235,.071f,.073f,.015f);
    }
    static void hat(int role,PoseStack p,MultiBufferSource b,int l){
        if(role==4||role==13)return;
        if(role==2||role==16){
            ring(p,b,l,-.054f,.174f,.014f,.155f,0x26898e);
            ring(p,b,l,.014f,.155f,.04f,0,0x326970);
            for(int i:new int[]{-1,1})trim(p,b,l,CYAN_WOOL,.052*i,-.04,-.21,.056f,.04f,.19f);
            if(role==16)trim(p,b,l,BAMBOO_BLOCK,-.155,.073,-.11,.038f,.32f,.038f);
            return;
        }
        boolean captain=role==0,cone=role==11||role==12||role==3||role==5||captain;
        ring(p,b,l,-.051f,0,-.051f,.397f,captain?0x452728:0xc58837);
        ring(p,b,l,-.051f,.397f,-.025f,.402f,captain?0xd2a141:0xe4b45e);
        if(cone){
            ring(p,b,l,-.025f,.402f,.052f,.24f,captain?0x272731:0xb98540);
            ring(p,b,l,.052f,.24f,.13f,.07f,captain?0x393949:0xd2a45c);
            ring(p,b,l,.13f,.07f,.14f,0,captain?0xb73825:0x86532f);
        }else{
            ring(p,b,l,-.025f,.402f,.004f,.244f,0xf5ce80);
            ring(p,b,l,.004f,.244f,.047f,.234f,role==6?0xb64a32:0xffefd6);
            ring(p,b,l,.047f,.234f,.116f,.194f,0xeab967);
            ring(p,b,l,.116f,.194f,.134f,0,0xf6d081);
        }
        if(captain)crest(p,b,l);
    }
    // In the hood frame the face is -Z. Mount the crest outside the cone.
    private static void crest(PoseStack p,MultiBufferSource b,int l){
        trim(p,b,l,BLACKSTONE,0,.019,-.335,.112f,.067f,.068f);
        for(int side:new int[]{-1,1}){
            p.pushPose();
            p.translate(side*.035,.033,-.349);
            p.mulPose(Axis.ZP.rotationDegrees(-side*48));
            // Pivot at the root so neither horn extends below the brim.
            trim(p,b,l,GOLD_BLOCK,0,.113,0,.045f,.226f,.036f);
            trim(p,b,l,GOLD_BLOCK,0,.248,0,.025f,.052f,.028f);
            p.popPose();
        }
        trim(p,b,l,GOLD_BLOCK,0,.042,-.374,.076f,.076f,.023f);
        trim(p,b,l,RED_TERRACOTTA,0,.042,-.389,.046f,.046f,.012f);
    }
    // Bridge the moving grip to a fixed shoulder, including during recoil and lunges.
    private static void arm(PoseStack p,MultiBufferSource b,int l,org.joml.Matrix4f body,float side,float x,float y,float z){
        var joint=new org.joml.Vector3f(side*.214f,.31f,.10f);
        var origin=new org.joml.Matrix4f(p.last().pose()).invert().mul(body).transformPosition(joint);
        var reach=new org.joml.Vector3f(x,y,z).sub(origin);
        float length=reach.length();
        if(length>.01f){
            p.pushPose();
            p.translate(origin.x,origin.y,origin.z);
            p.mulPose(new org.joml.Quaternionf().rotationTo(0,1,0,reach.x,reach.y,reach.z));
            ring(p,b,l,0,.069f,length,.046f,0xffcd61);
            p.popPose();
        }
        mitten(p,b,l,x,y,z);
    }
    private static void mitten(PoseStack p,MultiBufferSource b,int l,double x,double y,double z){
        p.pushPose();p.translate(x,y,z);
        ring(p,b,l,-.072f,0,-.048f,.06f,0xe89633);
        ring(p,b,l,-.048f,.06f,.025f,.076f,0xffb947);
        ring(p,b,l,.025f,.076f,.069f,.044f,0xffdc76);
        ring(p,b,l,.069f,.044f,.075f,0,0xffdc76);
        p.popPose();
    }
    static void draw(TiansuluoEntity m,float partial,PoseStack p,MultiBufferSource b,int l){
        int role=m.marine();
        float age=m.navalAge(partial);
        p.pushPose();
        float yaw=Mth.rotLerp(partial,m.yBodyRotO,m.yBodyRot);
        if(role==3 && age<21)yaw=Mth.rotLerp(partial,m.yHeadRotO,m.yHeadRot);
        p.mulPose(Axis.YP.rotationDegrees(-yaw));
        var body=new org.joml.Matrix4f(p.last().pose());
        if(role==16)role=2;
        if(role==15){
            mitten(p,b,l,.24,.29,.17);mitten(p,b,l,-.27,.29,.13);
            trim(p,b,l,BAMBOO_BLOCK,0,.345,.35,.67f,.68f,.085f);
            for(int i:new int[]{-1,1})trim(p,b,l,DARK_OAK_PLANKS,0,.34+i*.24,.404,.69f,.062f,.037f);
            trim(p,b,l,GOLD_BLOCK,0,.34,.41,.153f,.153f,.05f);
        }else if(role==17){
            mitten(p,b,l,.24,.29,.17);mitten(p,b,l,-.27,.29,.13);
            trim(p,b,l,RED_WOOL,0,.28,.31,.33f,.18f,.04f);
            trim(p,b,l,WHITE_WOOL,.08,.28,.338,.057f,.125f,.02f);
        }else if(role==13){
            ring(p,b,l,.245f,.292f,.293f,.29f,0x77706b);
            trim(p,b,l,OAK_PLANKS,0,.24,.3,.095f,.124f,.025f);
        }else if(role>=8){
            mitten(p,b,l,.265,.30,.085);mitten(p,b,l,-.265,.30,.085);
            if(role==10){
                trim(p,b,l,BAMBOO_BLOCK,0,.365,-.12,.95f,.035f,.046f);
                for(int side:new int[]{1,-1}){
                    trim(p,b,l,DARK_OAK_PLANKS,side*.4,.265,-.12,.017f,.20f,.021f);
                    trim(p,b,l,HAY_BLOCK,side*.4,.16,-.12,.17f,.16f,.17f);
                }
            }else if(role==9){
                p.translate(-.286,.28,.135);
                p.mulPose(Axis.XP.rotationDegrees(age<16?age*5:12));
                trim(p,b,l,SPRUCE_PLANKS,0,.11,0,.034f,.48f,.034f);
                trim(p,b,l,COBWEB,0,.39,0,.29f,.27f,.05f);
            }else if(role==8){
                trim(p,b,l,SPRUCE_PLANKS,-.25,.34,.17,.044f,.38f,.044f);
                trim(p,b,l,YELLOW_WOOL,-.35,.49,.17,.19f,.12f,.03f);
            }else{
                trim(p,b,l,role==12?RED_WOOL:WHITE_WOOL,0,.26,.26,.15f,.22f,.049f);
                trim(p,b,l,GOLD_BLOCK,-.27,.245,.15,.106f,.115f,.096f);
            }
        }else if(role==4){
            trim(p,b,l,SPRUCE_PLANKS,0,.73,0,1.26f,.1f,1.22f);
            for(int i:new int[]{-1,1})trim(p,b,l,DARK_OAK_LOG,.56*i,.8,0,.12f,.11f,1.25f);
        }else if(role==3){
            float aim=Mth.clamp(Math.min(age/9,(29-age)/9),0,1);
            float recoil=Mth.clamp(1-(age-14)/5,0,1)*(age>=14?1:0);
            p.translate(-.215,.258+.118*aim,.214-.082*recoil);
            p.mulPose(Axis.YP.rotationDegrees(58*(1-aim)+12*aim));
            p.mulPose(Axis.XP.rotationDegrees(-9*(1-aim)+aim*m.getXRot()-11*recoil));
            arm(p,b,l,body,-1,-.06f,-.034f,0);
            arm(p,b,l,body,1,.061f,-.043f,.255f);
            trim(p,b,l,DARK_OAK_PLANKS,0,-.023,-.12,.093f,.112f,.29f);
            trim(p,b,l,SPRUCE_PLANKS,0,.006,.283,.075f,.059f,.605f);
            trim(p,b,l,POLISHED_BLACKSTONE,0,.058,.342,.064f,.059f,.8f);
            for(double z:new double[]{.076,.466,.724})trim(p,b,l,COPPER_BLOCK,0,.059,z,.075f,.073f,.029f);
            trim(p,b,l,BLACK_CONCRETE,0,.059,.744,.042f,.042f,.012f);
            trim(p,b,l,GOLD_BLOCK,-.048,.052,.035,.021f,.1f,.025f);
            trim(p,b,l,ORANGE_WOOL,-.048,.109,.042,.024f,.021f,.03f);
            trim(p,b,l,IRON_BLOCK,0,-.044,.052,.022f,.053f,.02f);
        }else{
            float strike=age<11?Mth.sin(age*Mth.PI/11):0;
            arm(p,b,l,body,1,.288f,.302f,.134f);
            if(role==1){
                trim(p,b,l,DARK_OAK_PLANKS,.294,.32,.225,.31f,.4f,.065f);
                trim(p,b,l,GOLD_BLOCK,.294,.32,.265,.106f,.106f,.035f);
            }
            p.translate(-.297,.304,.156+(role==6||role==2?.34:.095)*strike);
            arm(p,b,l,body,-1,0,0,0);
            p.mulPose(Axis.XP.rotationDegrees(role==6||role==2?58+32*strike:15+94*strike));
            p.mulPose(Axis.ZP.rotationDegrees(role==7?26:9));
            if(role==5){
                trim(p,b,l,BLACK_WOOL,0,0,0,.048f,.26f,.05f);
                trim(p,b,l,GOLD_BLOCK,0,.128,0,.136f,.027f,.135f);
                trim(p,b,l,IRON_BLOCK,0,.35,0,.039f,.43f,.073f);
                trim(p,b,l,IRON_BLOCK,0,.61,-.015,.036f,.09f,.042f);
            }else{
                trim(p,b,l,role==6?BAMBOO_BLOCK:SPRUCE_PLANKS,0,.105,0,.044f,.86f,.044f);
                if(role==7)trim(p,b,l,OAK_PLANKS,0,.56,0,.17f,.36f,.046f);
                else if(role==2){
                    trim(p,b,l,IRON_BLOCK,0,.528,0,.2f,.043f,.05f);
                    for(int i=-1;i<=1;i++)trim(p,b,l,IRON_BLOCK,i*.084,.61,0,.031f,i==0?.26f:.19f,.035f);
                }else{
                    trim(p,b,l,RED_WOOL,0,.505,0,.064f,.077f,.064f);
                    trim(p,b,l,IRON_BLOCK,0,.626,0,.046f,.176f,.047f);
                    trim(p,b,l,IRON_BLOCK,0,.744,0,.024f,.064f,.023f);
                }
            }
        }
        p.popPose();
    }
}
