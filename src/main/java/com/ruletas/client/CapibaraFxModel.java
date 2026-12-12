package com.ruletas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruletas.RuletasMod;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** El modelo del capibara (mismas piezas que tu CapibaraModel.java) para dibujarlo en la animación, sin necesidad de entidad. */
public final class CapibaraFxModel {
    public static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, "textures/entity/capibara.png");

    private final ModelPart root, cintura, pecho, cabeza, mandibula, orejaD, orejaI, hombroD, hombroI, musloD, musloI;

    public CapibaraFxModel() {
        root = crear().bakeRoot();
        cintura = root.getChild("cintura");
        pecho = cintura.getChild("pecho");
        cabeza = pecho.getChild("cabeza");
        mandibula = cabeza.getChild("mandibula");
        orejaD = cabeza.getChild("orejaD");
        orejaI = cabeza.getChild("orejaI");
        hombroD = pecho.getChild("hombroD");
        hombroI = pecho.getChild("hombroI");
        musloD = root.getChild("musloD");
        musloI = root.getChild("musloI");
    }

    private static LayerDefinition crear() {
        MeshDefinition malla = new MeshDefinition();
        PartDefinition r = malla.getRoot();
        PartDefinition cintura = r.addOrReplaceChild("cintura", CubeListBuilder.create()
                .texOffs(120, 0).addBox(-15, -10, -9, 30, 10, 18), PartPose.offset(0, -8, 0));
        PartDefinition pecho = cintura.addOrReplaceChild("pecho", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-20, -24, -10, 40, 24, 20), PartPose.offset(0, -10, 0));
        PartDefinition cabeza = pecho.addOrReplaceChild("cabeza", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-9, -14, -10, 18, 16, 18)
                .texOffs(72, 44).addBox(-7, -10, -18, 14, 10, 8), PartPose.offset(0, -24, -2));
        cabeza.addOrReplaceChild("mandibula", CubeListBuilder.create()
                .texOffs(72, 44).addBox(-6, 0, -8, 12, 3, 8), PartPose.offset(0, 0, -10));
        cabeza.addOrReplaceChild("orejaD", CubeListBuilder.create()
                .texOffs(116, 44).addBox(-2, -5, -1.5f, 4, 5, 3), PartPose.offset(-7, -14, 3.5f));
        cabeza.addOrReplaceChild("orejaI", CubeListBuilder.create()
                .texOffs(116, 44).addBox(-2, -5, -1.5f, 4, 5, 3), PartPose.offset(7, -14, 3.5f));
        for (int lado = -1; lado <= 1; lado += 2) {
            String s = lado < 0 ? "D" : "I";
            PartDefinition hombro = pecho.addOrReplaceChild("hombro" + s, CubeListBuilder.create()
                    .texOffs(72, 84).addBox(-7, -6, -8, 14, 20, 16), PartPose.offset(lado * 27, -18, 0));
            PartDefinition codo = hombro.addOrReplaceChild("codo", CubeListBuilder.create()
                    .texOffs(132, 84).addBox(-8, 0, -9, 16, 16, 18), PartPose.offset(0, 14, 0));
            codo.addOrReplaceChild("muneca", CubeListBuilder.create()
                    .texOffs(0, 120).addBox(-7.5f, 0, -8, 15, 12, 16), PartPose.offset(0, 16, 0));
            PartDefinition muslo = r.addOrReplaceChild("muslo" + s, CubeListBuilder.create()
                    .texOffs(130, 44).addBox(-7, 0, -7, 14, 13, 14), PartPose.offset(lado * 9, -8, 0));
            PartDefinition rodilla = muslo.addOrReplaceChild("rodilla", CubeListBuilder.create()
                    .texOffs(130, 44).addBox(-7, 0, -7, 14, 13, 14), PartPose.offset(0, 13, 0));
            rodilla.addOrReplaceChild("tobillo", CubeListBuilder.create()
                    .texOffs(0, 84).addBox(-8, 0, -12, 16, 6, 20), PartPose.offset(0, 13, 0));
        }
        return LayerDefinition.create(malla, 256, 256);
    }

    /** Coloca el modelo: solo la cabeza (con cuello oculto) o el cuerpo entero. t = segundos de animación. */
    public void pose(boolean soloCabeza, float t) {
        root.getAllParts().forEach(ModelPart::resetPose);
        cintura.skipDraw = soloCabeza;
        pecho.skipDraw = soloCabeza;
        hombroD.visible = hombroI.visible = musloD.visible = musloI.visible = !soloCabeza;
        float resp = Mth.sin(t * 2f);
        mandibula.xRot = 0.12f + 0.30f * (0.5f + 0.5f * Mth.sin(t * 7f));   // mastica
        orejaD.zRot = 0.15f + Mth.sin(t * 9f) * 0.25f;
        orejaI.zRot = -0.15f - Mth.sin(t * 8f + 1f) * 0.25f;
        pecho.xRot = resp * 0.03f;
        hombroD.zRot = 0.08f; hombroI.zRot = -0.08f;
    }

    public void render(PoseStack ps, VertexConsumer vc, int argb) {
        root.render(ps, vc, 15728880, OverlayTexture.NO_OVERLAY, argb);
    }
}
