package com.frieren.magic.mixin;

import com.frieren.magic.client.ClientFlightHandler;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pose de levitación y retraso por inercia de la parte inferior del cuerpo (piernas hacia atrás al acelerar)
 * más alineación de cabeza y brazos en vuelo rápido horizontal.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {

    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void frieren$flightLimbAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                        float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !ClientFlightHandler.isFlying(player.getUUID())) {
            return;
        }

        ClientFlightHandler.MotionState state = ClientFlightHandler.getMotionState(player.getUUID());
        float pitchDeg = state != null ? state.getPitchDeg(0.5f) : 6.0f;
        float legLag = state != null ? state.getLegLagRad(0.5f) : 0.15f;
        float pitchFrac = Mth.clamp(pitchDeg / 78.0f, 0.0f, 1.0f);
        float floatSway = Mth.sin(ageInTicks * 0.12f);

        // Cuando el cuerpo se inclina rápido en horizontal, reducimos el ángulo extra de piernas para estilizar la silueta
        float effectiveLag = legLag * (1.0f - pitchFrac * 0.62f);

        this.leftLeg.xRot = 0.14f + effectiveLag + floatSway * 0.06f * (1.0f - pitchFrac);
        this.rightLeg.xRot = 0.28f + effectiveLag * 0.92f - floatSway * 0.06f * (1.0f - pitchFrac);
        this.leftLeg.yRot = -0.05f;
        this.rightLeg.yRot = 0.05f;
        this.leftLeg.zRot = -0.04f;
        this.rightLeg.zRot = 0.04f;

        // Brazos relajados en levitación o barridos hacia atrás en vuelo rápido (sin pisar el uso de báculo)
        if (!player.isUsingItem()) {
            this.leftArm.xRot = 0.18f + pitchFrac * 0.42f + floatSway * 0.05f;
            this.rightArm.xRot = 0.18f + pitchFrac * 0.42f - floatSway * 0.05f;
            this.leftArm.zRot = -(0.22f + pitchFrac * 0.12f);
            this.rightArm.zRot = 0.22f + pitchFrac * 0.12f;
        }

        // Contrainclinación de la cabeza para mirar hacia el frente al volar horizontal
        float pitchRad = (float) Math.toRadians(pitchDeg);
        this.head.xRot = Mth.clamp(this.head.xRot - pitchRad * 0.72f, -1.35f, 0.85f);
        this.hat.copyFrom(this.head);
    }
}
