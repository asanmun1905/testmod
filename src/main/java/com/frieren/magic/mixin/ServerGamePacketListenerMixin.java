package com.frieren.magic.mixin;

import com.frieren.magic.spell.FlightManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Evita que el servidor expulse al jugador por "Flying is not enabled" mientras usa la Magia de Vuelo.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {

    @Shadow
    public ServerPlayer player;

    @Shadow
    private int aboveGroundTickCount;

    @Shadow
    private boolean clientIsFloating;

    @Inject(method = "tick", at = @At("HEAD"))
    private void frieren$preventFlightKick(CallbackInfo ci) {
        if (this.player != null && (FlightManager.isFlying(this.player.getUUID()) || FlightManager.hasFallGrace(this.player))) {
            this.aboveGroundTickCount = 0;
            this.clientIsFloating = false;
        }
    }
}
