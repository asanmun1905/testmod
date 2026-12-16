package com.frieren.magic.mixin;

import com.frieren.magic.client.CinematicCameraHandler;
import com.frieren.magic.client.LargeCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shifts the standard 3rd-person (F5) camera to an anime-style over-the-shoulder view
 * so the caster, magic circle, and Zoltraak beam are clearly visible alongside the crosshair.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    @Final
    private Vector3f forwards;

    @Shadow
    @Final
    private Vector3f up;

    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void frieren$shoulderCamera(BlockGetter level, Entity entity, boolean detached,
                                        boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!detached || thirdPersonReverse || entity == null) {
            return;
        }

        Vec3 basePos = this.getPosition();
        // Move right (-left), slightly up (+up), and slightly closer (+forwards) for over-the-shoulder framing
        Vec3 shoulderOffset = new Vec3(
                (-this.left.x * 0.72) + (this.up.x * 0.16) + (this.forwards.x * 1.15),
                (-this.left.y * 0.72) + (this.up.y * 0.16) + (this.forwards.y * 1.15),
                (-this.left.z * 0.72) + (this.up.z * 0.16) + (this.forwards.z * 1.15)
        );
        Vec3 targetPos = basePos.add(shoulderOffset);

        BlockHitResult hit = level.clip(new ClipContext(
                basePos, targetPos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity
        ));
        if (hit.getType() != HitResult.Type.MISS) {
            double dist = basePos.distanceTo(hit.getLocation());
            double safeRatio = Math.max(0.0, (dist - 0.15) / Math.max(1e-4, shoulderOffset.length()));
            targetPos = basePos.add(shoulderOffset.scale(safeRatio));
        }

        // NeoForge posts ComputeCameraAngles before vanilla resets the position.
        // Apply the complete shot here, after the normal shoulder camera.
        Minecraft mc = Minecraft.getInstance();
        double weight = CinematicCameraHandler.largeWeight(partialTick);
        boolean manual = CinematicCameraHandler.isSideFarActive();
        if (entity == mc.player && (weight > 0 || manual)) {
            Vec3 eye = entity.getEyePosition(partialTick);
            Vec3 forward = entity.getViewVector(partialTick).normalize();
            float yaw = entity.getViewYRot(partialTick);
            var shot = LargeCamera.frame(forward, yaw, com.frieren.magic.ModConfig.largeBell()*1.18,
                    mc.options.fov().get(), mc.getWindow().getWidth() / (double)Math.max(1,mc.getWindow().getHeight()));
            Vec3 offset = shot.offset(), focus = shot.focus();
            if (manual) {
                double angle = Math.toRadians(yaw);
                Vec3 far = new Vec3(-44, 6, -8).yRot((float)-angle);
                offset = far.lerp(offset, weight);
                focus = forward.scale(22).lerp(focus, weight);
                weight = 1;
            }
            Vec3 path = targetPos.subtract(eye).lerp(offset, weight);
            BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(path),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            double distance = wall.getType() == HitResult.Type.MISS ? path.length()
                    : Math.max(0, eye.distanceTo(wall.getLocation()) - .35);
            Vec3 safe = path.normalize().scale(distance);
            targetPos = eye.add(safe);
            Vec3 aim = forward.lerp(focus.subtract(safe).normalize(), weight * LargeCamera.clearance(distance));
            this.setRotation((float)(Mth.atan2(-aim.x, aim.z)*Mth.RAD_TO_DEG),
                    (float)(-Mth.atan2(aim.y, aim.horizontalDistance())*Mth.RAD_TO_DEG));
        }
        this.setPosition(targetPos.x, targetPos.y, targetPos.z);
    }
}
