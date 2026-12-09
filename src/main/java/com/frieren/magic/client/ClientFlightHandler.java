package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Física de vuelo mágico en cliente con inercia, control tipo creativo y estado suavizado
 * de inclinación corporal / retraso de piernas para animaciones en 3ª persona.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class ClientFlightHandler {

    private static final Set<UUID> FLYING_PLAYERS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, MotionState> MOTION_STATES = new ConcurrentHashMap<>();

    private static Vec3 localFlightVel = Vec3.ZERO;
    private static boolean wasLocalFlying = false;

    public static void setFlying(UUID playerId, boolean active) {
        if (active) {
            FLYING_PLAYERS.add(playerId);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getUUID().equals(playerId) && !wasLocalFlying) {
                Vec3 cur = mc.player.getDeltaMovement();
                double lift = mc.player.onGround() ? 0.26 : Math.max(cur.y, 0.08);
                localFlightVel = new Vec3(cur.x, lift, cur.z);
                mc.player.setOnGround(false);
                mc.player.setNoGravity(true);
                wasLocalFlying = true;
            }
        } else {
            FLYING_PLAYERS.remove(playerId);
            MOTION_STATES.remove(playerId);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getUUID().equals(playerId)) {
                mc.player.setNoGravity(false);
                wasLocalFlying = false;
            }
        }
    }

    public static boolean isFlying(UUID playerId) {
        return FLYING_PLAYERS.contains(playerId);
    }

    public static boolean hasFlyingPlayers() {
        return !FLYING_PLAYERS.isEmpty();
    }

    public static Set<UUID> getFlyingPlayers() {
        return FLYING_PLAYERS;
    }

    public static MotionState getMotionState(UUID playerId) {
        return MOTION_STATES.get(playerId);
    }

    @SubscribeEvent
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getEntity() != mc.player) return;

        if (!isFlying(mc.player.getUUID())) {
            if (wasLocalFlying) {
                mc.player.setNoGravity(false);
                wasLocalFlying = false;
            }
            return;
        }

        if (mc.player.isSpectator() || !mc.player.isAlive()) {
            mc.player.setNoGravity(false);
            return;
        }

        mc.player.setNoGravity(true);
        mc.player.fallDistance = 0.0f;

        float forward = mc.player.input != null ? mc.player.input.forwardImpulse : 0.0f;
        float left = mc.player.input != null ? mc.player.input.leftImpulse : 0.0f;
        boolean jump = mc.player.input != null && mc.player.input.jumping;
        boolean sneak = mc.player.input != null && mc.player.input.shiftKeyDown;
        boolean sprinting = mc.options.keySprint.isDown() && forward > 0.1f;

        double yawRad = Math.toRadians(mc.player.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);

        double wishX = left * cos - forward * sin;
        double wishZ = forward * cos + left * sin;
        double wishLen = Math.hypot(wishX, wishZ);
        if (wishLen > 1e-4) {
            wishX /= wishLen;
            wishZ /= wishLen;
        }

        // Velocidad moderada/decente con inercia (más lenta que espectador)
        double maxHoriz = sprinting ? 1.15 : 0.68;
        double accelHoriz = sprinting ? 0.105 : 0.074;
        double dragHoriz = 0.895;

        double vx = localFlightVel.x * dragHoriz + wishX * accelHoriz;
        double vz = localFlightVel.z * dragHoriz + wishZ * accelHoriz;
        double hSpeed = Math.hypot(vx, vz);
        if (hSpeed > maxHoriz) {
            double smoothed = Mth.lerp(0.28, hSpeed, maxHoriz);
            vx *= smoothed / hSpeed;
            vz *= smoothed / hSpeed;
        }

        double wishY = (jump ? 1.0 : 0.0) - (sneak ? 1.0 : 0.0);
        double maxVert = sprinting ? 0.65 : 0.50;
        double vy = localFlightVel.y * 0.84 + wishY * 0.082;
        if (mc.player.onGround() && jump) {
            vy = Math.max(vy, 0.34);
            mc.player.setOnGround(false);
        } else if (Math.abs(wishY) < 0.01 && Math.abs(vy) < 0.04 && !mc.player.onGround()) {
            vy += Math.sin(mc.player.tickCount * 0.13) * 0.0032;
        }
        vy = Mth.clamp(vy, -maxVert, maxVert);

        localFlightVel = new Vec3(vx, vy, vz);
        mc.player.setDeltaMovement(localFlightVel);
        if (sprinting) {
            mc.player.setSprinting(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getEntity() != mc.player) return;
        if (!isFlying(mc.player.getUUID())) return;

        // Evitar acumular inercia contra paredes o suelo
        Vec3 actual = mc.player.getDeltaMovement();
        double vx = mc.player.horizontalCollision ? actual.x : localFlightVel.x;
        double vz = mc.player.horizontalCollision ? actual.z : localFlightVel.z;
        double vy = mc.player.verticalCollision ? Math.min(actual.y, 0.0) : localFlightVel.y;
        localFlightVel = new Vec3(vx, vy, vz);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            FLYING_PLAYERS.clear();
            MOTION_STATES.clear();
            wasLocalFlying = false;
            return;
        }
        if (mc.isPaused()) return;

        for (Player p : mc.level.players()) {
            UUID id = p.getUUID();
            if (!FLYING_PLAYERS.contains(id)) continue;

            MotionState st = MOTION_STATES.computeIfAbsent(id, k -> new MotionState(p.position()));
            Vec3 pos = p.position();
            Vec3 vel = (p == mc.player) ? localFlightVel : pos.subtract(st.prevPos);
            Vec3 accel = vel.subtract(st.prevVel);

            double yawRad = Math.toRadians(p.getYRot());
            double fwdX = -Math.sin(yawRad);
            double fwdZ = Math.cos(yawRad);
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);

            double fwdSpeed = vel.x * fwdX + vel.z * fwdZ;
            double fwdAccel = accel.x * fwdX + accel.z * fwdZ;
            double sideSpeed = vel.x * rightX + vel.z * rightZ;
            double sideAccel = accel.x * rightX + accel.z * rightZ;
            double hSpeed = Math.hypot(vel.x, vel.z);

            // Inclinación corporal progresiva: levitación erguida -> inclinado -> horizontal como elitras a alta velocidad
            float speedT = Mth.clamp((float) ((hSpeed - 0.16) / 0.84), 0.0f, 1.0f);
            float smoothT = speedT * speedT * (3.0f - 2.0f * speedT);
            float targetPitchDeg;
            if (fwdSpeed < -0.10 && hSpeed < 0.45) {
                targetPitchDeg = Mth.clamp((float) (fwdSpeed * 32.0), -18.0f, 0.0f);
            } else {
                targetPitchDeg = Mth.lerp(smoothT, 8.0f, 78.0f);
            }

            // Alabeo lateral en giros
            float targetRollDeg = Mth.clamp((float) (sideAccel * 110.0 + sideSpeed * 18.0), -22.0f, 22.0f);

            // Retraso de piernas hacia atrás al acelerar por inercia
            float targetLegLag = Mth.clamp(
                    (float) (fwdAccel * 6.2 + Math.max(0.0, fwdSpeed) * 0.48 - vel.y * 0.25),
                    -0.30f, 1.05f
            );

            st.prevPitchDeg = st.pitchDeg;
            st.prevRollDeg = st.rollDeg;
            st.prevLegLagRad = st.legLagRad;
            st.prevSpeed = st.speed;

            st.pitchDeg = Mth.lerp(0.24f, st.pitchDeg, targetPitchDeg);
            st.rollDeg = Mth.lerp(0.24f, st.rollDeg, targetRollDeg);
            st.legLagRad = Mth.lerp(0.28f, st.legLagRad, targetLegLag);
            st.speed = Mth.lerp(0.25f, st.speed, (float) hSpeed);

            st.prevPos = pos;
            st.prevVel = vel;
        }
    }

    public static class MotionState {
        Vec3 prevPos;
        Vec3 prevVel = Vec3.ZERO;
        float prevPitchDeg = 0.0f;
        float pitchDeg = 0.0f;
        float prevRollDeg = 0.0f;
        float rollDeg = 0.0f;
        float prevLegLagRad = 0.0f;
        float legLagRad = 0.0f;
        float prevSpeed = 0.0f;
        float speed = 0.0f;

        MotionState(Vec3 initialPos) {
            this.prevPos = initialPos;
        }

        public float getPitchDeg(float partialTick) {
            return Mth.lerp(partialTick, prevPitchDeg, pitchDeg);
        }

        public float getRollDeg(float partialTick) {
            return Mth.lerp(partialTick, prevRollDeg, rollDeg);
        }

        public float getLegLagRad(float partialTick) {
            return Mth.lerp(partialTick, prevLegLagRad, legLagRad);
        }

        public float getSpeed(float partialTick) {
            return Mth.lerp(partialTick, prevSpeed, speed);
        }
    }
}
