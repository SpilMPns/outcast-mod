package com.spilmpns.outcast.client;

import net.minecraft.util.Identifier;

/**
 * Purpose-made 64x64 Steve-layout skins for OUTCAST scene NPCs.
 * The textures are authored for the player UV layout; mob textures are never stretched.
 */
public final class NpcSkinTextures {
    private static final String ROOT = "textures/entity/npc/";
    private NpcSkinTextures() {}

    public static Identifier forTranslationKey(String key) {
        String file;
        if (key.contains("zombie") || key.contains("husk") || key.contains("drowned")) {
            file = "zombie";
        } else if (key.contains("skeleton") || key.contains("stray")) {
            file = "skeleton";
        } else if (key.contains("creeper")) {
            file = "creeper";
        } else if (key.contains("pig") || key.contains("hoglin") || key.contains("zoglin")) {
            file = "pig";
        } else if (key.contains("cow") || key.contains("mooshroom")) {
            file = "cow";
        } else if (key.contains("enderman")) {
            file = "enderman";
        } else if (key.contains("chicken")) {
            file = "chicken";
        } else {
            file = "default";
        }
        return Identifier.of("outcast", ROOT + file + ".png");
    }
}
