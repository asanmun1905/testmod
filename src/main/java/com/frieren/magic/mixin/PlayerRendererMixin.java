package com.frieren.magic.mixin;

import com.frieren.magic.client.ClientFlightHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Aplica flotación suave, inclinación progresiva con la velocidad hasta vuelo horizontal (tipo elitras)
 * y alabeo lateral durante la Magia de Vuelo.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void frieren$flightBodyRotations(AbstractClientPlayer entity, PoseStack poseStack, float bob,
                                             float yBodyRot, float partialTick, float scale, CallbackInfo ci) {
        if (entity == null || !ClientFlightHandler.isFlying(entity.getUUID())) {
            return;
        }

        ClientFlightHandler.MotionState state = ClientFlightHandler.getMotionState(entity.getUUID());
        float time = entity.tickCount + partialTick;

        float pitchDeg = state != null ? state.getPitchDeg(partialTick) : 6.0f;
        float rollDeg = state != null ? state.getRollDeg(partialTick) : 0.0f;
        float speed = state != null ? state.getSpeed(partialTick) : 0.0f;

        // Oscilación suave de levitación (se reduce al volar rápido en horizontal)
        float hoverFactor = 1.0f - Mth.clamp(speed / 0.6f, 0.0f, 1.0f);
        float hoverBob = Mth.sin(time * 0.14f) * 0.09f * hoverFactor;

        poseStack.translate(0.0, 0.90 + hoverBob, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitchDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        poseStack.translate(0.0, -0.90, 0.0);
    }
}
