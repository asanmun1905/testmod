package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.lang.reflect.Method;

/**
 * Añade una perspectiva extra al pulsar F5:
 * Primera persona -> Tercera persona (hombro/espalda) -> Cámara lejana lateral -> Tercera persona frontal -> Primera persona.
 * Permite apreciar cómodamente los efectos visuales de los hechizos a gran escala.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class CinematicCameraHandler {

    private static boolean sideFarActive = false;
    private static CameraType lastCameraType = CameraType.FIRST_PERSON;
    private static Method setPositionMethod;
    private static boolean reflectionFailed = false;

    public static boolean isSideFarActive() {
        return sideFarActive;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            sideFarActive = false;
            lastCameraType = CameraType.FIRST_PERSON;
            return;
        }

        CameraType current = mc.options.getCameraType();
        if (lastCameraType == CameraType.THIRD_PERSON_BACK && current == CameraType.THIRD_PERSON_FRONT) {
            if (!sideFarActive) {
                sideFarActive = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                lastCameraType = CameraType.THIRD_PERSON_BACK;
                return;
            } else {
                sideFarActive = false;
            }
        } else if (current != CameraType.THIRD_PERSON_BACK) {
            sideFarActive = false;
        }
        lastCameraType = current;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!sideFarActive) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK || mc.level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Entity entity = camera.getEntity();
        if (entity == null) return;

        float partialTick = (float) event.getPartialTick();
        Vec3 eyePos = entity.getEyePosition(partialTick);
        float playerYaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float playerPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());

        // Vector hacia delante horizontal + vectores lateral y vertical para encuadrar el hechizo desde un lado
        double yawRad = Math.toRadians(playerYaw);
        Vec3 forwardFlat = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad)).normalize();
        Vec3 rightFlat = new Vec3(-forwardFlat.z, 0.0, forwardFlat.x).normalize();

        // Posición lejana en diagonal: 14.0 atrás, 34.0 a la derecha, 4.5 arriba
        Vec3 desiredPos = eyePos
                .subtract(forwardFlat.scale(14.0))
                .add(rightFlat.scale(34.0))
                .add(0.0, 4.5, 0.0);

        // Evitar atravesar bloques sólidos
        BlockHitResult hit = mc.level.clip(new ClipContext(
                eyePos, desiredPos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
        Vec3 finalPos = (hit.getType() != HitResult.Type.MISS)
                ? hit.getLocation().add(eyePos.subtract(desiredPos).normalize().scale(0.35))
                : desiredPos;

        if (setCameraPosition(camera, finalPos)) {
            // Apuntar hacia un punto delante del jugador para ver al lanzador y el hechizo completo en diagonal
            Vec3 lookDir = Vec3.directionFromRotation(playerPitch * 0.45f, playerYaw);
            Vec3 focusPoint = eyePos.add(lookDir.scale(12.0));
            Vec3 toFocus = focusPoint.subtract(finalPos);
            double horiz = Math.sqrt(toFocus.x * toFocus.x + toFocus.z * toFocus.z);
            float camYaw = (float) (Mth.atan2(-toFocus.x, toFocus.z) * Mth.RAD_TO_DEG);
            float camPitch = (float) (-Mth.atan2(toFocus.y, horiz) * Mth.RAD_TO_DEG);
            event.setYaw(camYaw);
            event.setPitch(camPitch);
        }
    }

    private static boolean setCameraPosition(Camera camera, Vec3 pos) {
        if (reflectionFailed) return false;
        try {
            if (setPositionMethod == null) {
                setPositionMethod = Camera.class.getDeclaredMethod("setPosition", Vec3.class);
                setPositionMethod.setAccessible(true);
            }
            setPositionMethod.invoke(camera, pos);
            return true;
        } catch (Throwable t) {
            reflectionFailed = true;
            FrierenMagic.LOGGER.warn("No se pudo posicionar la cámara lateral cinemática", t);
            return false;
        }
    }
}
