package com.frieren.magic.mixin;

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

        this.setPosition(targetPos.x, targetPos.y, targetPos.z);
    }
}
