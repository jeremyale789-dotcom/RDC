package com.ruletas.client;

import net.minecraft.client.model.PlayerModel;

/** Pose arrodillada mirando al cielo con los brazos abiertos (la usan el jugador sacrificado y su cuerpo de ceniza). */
public final class KneelPose {
    private KneelPose() {}

    /**
     * k = 0..1 cuánto está armada la pose, drop = 0..1 desplome final, shake = temblor de los brazos.
     * Devuelve cuánto hay que bajar el modelo (en unidades de modelo) para que apoye las rodillas.
     */
    public static float apply(PlayerModel<?> m, float k, float drop, float shake) {
        m.setAllVisible(true);
        m.young = false;
        m.crouching = false;
        m.head.xRot = -1.2f * k + 0.9f * drop;                 // mirando al cielo (y al suelo al desplomarse)
        m.head.yRot = 0f;
        m.head.zRot = 0f;
        m.body.xRot = -0.18f * k + 0.30f * drop;
        m.body.yRot = 0f;
        m.rightArm.xRot = -0.35f * k; m.leftArm.xRot = -0.35f * k;
        m.rightArm.yRot = 0f; m.leftArm.yRot = 0f;
        m.rightArm.zRot = 1.45f * k + shake;                   // brazos abiertos hacia arriba (derecho = +, izquierdo = -)
        m.leftArm.zRot = -1.45f * k - shake;
        m.rightLeg.xRot = 1.05f * k; m.leftLeg.xRot = 1.05f * k;   // piernas plegadas hacia atrás
        m.rightLeg.yRot = 0f; m.leftLeg.yRot = 0f;
        m.rightLeg.zRot = 0.08f * k; m.leftLeg.zRot = -0.08f * k;
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);
        return 0.34f * k + 0.16f * drop;
    }
}
