package com.ruletas.client;

import net.minecraft.client.model.PlayerModel;

/**
 * Pose del sacrificado (referencia: Cíclope arrodillado): rodillas en el suelo, torso recto, brazos abajo y un poco abiertos,
 * cabeza echada hacia atrás mirando al cielo. La usan el jugador sacrificado, su cuerpo de ceniza y el rayo (para saber dónde están los ojos).
 */
public final class KneelPose {
    /** Inclinación de la cabeza (negativo = mirando hacia arriba). */
    public static final float HEAD_PITCH = -1.25f;
    /** Cuánto baja el cuerpo al arrodillarse, en unidades de modelo. */
    public static final float DOWN = 0.34f;
    private static final float SC = 0.9375f / 16f;           // píxeles de modelo -> bloques

    private KneelPose() {}

    /**
     * k = 0..1 cuánto está armada la pose, drop = 0..1 desplome final, shake = temblor de los brazos.
     * Devuelve cuánto hay que bajar el modelo (en unidades de modelo) para que apoye las rodillas.
     */
    public static float apply(PlayerModel<?> m, float k, float drop, float shake) {
        m.setAllVisible(true);
        m.young = false;
        m.crouching = false;
        m.head.xRot = HEAD_PITCH * k + 0.9f * drop;            // cabeza atrás, al cielo (y al suelo al desplomarse)
        m.head.yRot = 0f;
        m.head.zRot = 0f;
        m.body.xRot = -0.10f * k + 0.30f * drop;               // pecho un poco hacia fuera
        m.body.yRot = 0f;
        m.rightArm.xRot = 0.04f * k; m.leftArm.xRot = 0.04f * k;
        m.rightArm.yRot = 0f; m.leftArm.yRot = 0f;
        m.rightArm.zRot = 0.42f * k + shake;                   // brazos abajo y un poco abiertos (derecho = +, izquierdo = -)
        m.leftArm.zRot = -0.42f * k - shake;
        m.rightLeg.xRot = 1.05f * k; m.leftLeg.xRot = 1.05f * k;   // piernas plegadas hacia atrás
        m.rightLeg.yRot = 0f; m.leftLeg.yRot = 0f;
        m.rightLeg.zRot = 0.08f * k; m.leftLeg.zRot = -0.08f * k;
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);
        return DOWN * k + 0.16f * drop;
    }

    /**
     * Posición de un ojo (side = +1 / -1) con la pose completa, respecto a los pies del jugador:
     * {lateral, altura, adelante} en bloques. Sale de rotar el punto del ojo del modelo (±2, -3.5, -4.1 px respecto al cuello)
     * por la inclinación de la cabeza: sube ~0,6 bloques y queda ~0,1 hacia atrás del eje del cuello.
     */
    public static float[] eye(int side) {
        float ex = 2f * side, ey = -3.5f, ez = -4.1f;
        float c = (float) Math.cos(HEAD_PITCH), s = (float) Math.sin(HEAD_PITCH);
        float y2 = ey * c - ez * s, z2 = ey * s + ez * c;
        float height = 0.9375f * (1.501f - DOWN) - y2 * SC;
        return new float[]{ex * SC, height, -z2 * SC};
    }

    /** Dirección de la mirada: {componente hacia adelante, componente hacia arriba} (unitario). */
    public static float[] gaze() {
        return new float[]{(float) Math.cos(HEAD_PITCH), (float) -Math.sin(HEAD_PITCH)};
    }
}
