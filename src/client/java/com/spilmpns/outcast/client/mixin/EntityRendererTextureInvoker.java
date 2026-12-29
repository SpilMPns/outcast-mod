package com.spilmpns.outcast.client.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Accesses the protected texture resolver declared by EntityRenderer. */
@Mixin(EntityRenderer.class)
public interface EntityRendererTextureInvoker {
    @Invoker(value = "method_3931", remap = false)
    Identifier outcast$invokeGetTexture(Entity entity);
}
