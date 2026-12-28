package com.spilmpns.outcast.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.LlamaEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the vanilla llama spit routine so it keeps its projectile and animation. */
@Mixin(LlamaEntity.class)
public interface LlamaSpitInvoker {
    @Invoker("spitAt")
    void outcast$spitAt(LivingEntity target);
}
