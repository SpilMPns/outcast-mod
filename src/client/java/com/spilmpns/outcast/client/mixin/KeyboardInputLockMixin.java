package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * KeyboardInput overrides Input.tick. Injecting only into Input leaves the
 * concrete keyboard implementation moving, which caused residual slow movement.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputLockMixin {
    @Inject(method = "method_3129", at = @At("TAIL"), remap = false)
    private void outcast$lockMovement(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        if (!OutcastClient.isHarassmentActive()) return;
        KeyboardInput input = (KeyboardInput)(Object)this;
        input.movementForward = 0.0F;
        input.movementSideways = 0.0F;
        input.pressingForward = false;
        input.pressingBack = false;
        input.pressingLeft = false;
        input.pressingRight = false;
        input.jumping = false;
        input.sneaking = false;
    }
}
