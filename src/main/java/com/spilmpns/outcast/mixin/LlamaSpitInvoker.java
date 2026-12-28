package com.spilmpns.outcast.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.LlamaEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the vanilla llama spit routine while targeting its stable intermediary name. */
@Mixin(LlamaEntity.class)
public interface LlamaSpitInvoker {
    @Invoker(value = "method_6792", remap = false)
    void outcast$spitAt(LivingEntity target);
}
