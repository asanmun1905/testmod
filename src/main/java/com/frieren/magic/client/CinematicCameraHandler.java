package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;


/**
 * Añade una perspectiva extra al pulsar F5:
 * Primera persona -> Tercera persona (hombro/espalda) -> Cámara lejana lateral -> Tercera persona frontal -> Primera persona.
 * Permite apreciar cómodamente los efectos visuales de los hechizos a gran escala.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class CinematicCameraHandler {

    private static boolean sideFarActive = false;
    private static CameraType lastCameraType = CameraType.FIRST_PERSON;
    private static CameraType saved;
    private static boolean cancelled;
    private static int previous, blend;
    private static final int TRANSITION = 6;

    public static boolean isSideFarActive() {
        return sideFarActive;
    }

    public static double largeWeight(float partial) {
        return LargeCamera.ease((previous + (blend - previous) * partial) / TRANSITION);
    }

    private static void restore(Minecraft mc) {
        if (saved != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK)
            mc.options.setCameraType(saved);
        saved = null;
        previous = blend = 0;
        lastCameraType = mc.options.getCameraType();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getCameraEntity() != mc.player || !mc.player.isAlive()
                || mc.player.isSpectator() || mc.player.isSleeping()) {
            restore(mc);
            cancelled = sideFarActive = false;
            return;
        }

        CameraType current = mc.options.getCameraType();
        boolean casting = mc.player.isUsingItem() && com.frieren.magic.ModConfig.LARGE_SIDE_CAMERA.get()
                && com.frieren.magic.client.renderer.SpellEffectRenderer.isSustaining(mc.player.getUUID(), "zoltraak_large");
        if (!casting) cancelled = false;
        if (saved != null && current != CameraType.THIRD_PERSON_BACK) {
            // An explicit F5 belongs to the player, including during the return.
            restore(mc);
            cancelled = casting;
            sideFarActive = false;
            return;
        }
        if (casting && !cancelled && saved == null) {
            saved = current;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (saved != null) {
            previous = blend;
            blend = Math.clamp(blend + (casting ? 1 : -1), 0, TRANSITION);
            if (previous == 0 && blend == 0) restore(mc);
            return;
        }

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

}
