package com.spilmpns.outcast.client.mixin;

import com.spilmpns.outcast.client.OutcastClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientInteractionLockMixin {
    @Inject(method = "attackBlock", at = @At("HEAD"), cancellable = true)
    private void outcast$denyStartBreaking(BlockPos pos, Direction direction,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (OutcastClient.isHarassmentActive()) cir.setReturnValue(false);
    }

    @Inject(method = "updateBlockBreakingProgress", at = @At("HEAD"), cancellable = true)
    private void outcast$denyBreakingProgress(BlockPos pos, Direction direction,
                                              CallbackInfoReturnable<Boolean> cir) {
        if (OutcastClient.isHarassmentActive()) cir.setReturnValue(false);
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void outcast$denyBlockUse(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
                                      CallbackInfoReturnable<ActionResult> cir) {
        if (OutcastClient.isHarassmentActive()) cir.setReturnValue(ActionResult.FAIL);
    }
}
