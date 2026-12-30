package com.spilmpns.outcast.client;

import net.minecraft.util.Identifier;

import java.util.Map;

/** Textures for generic mob avatars and individually designed school characters. */
public final class NpcSkinTextures {
    private static final String ROOT = "textures/entity/npc/";
    private static final Map<String, String> SCHOOL_SKINS = Map.ofEntries(
        Map.entry("Анна Волкова", "anna_volkova"),
        Map.entry("Максим Орлов", "maksim_orlov"),
        Map.entry("София Белова", "sofia_belova"),
        Map.entry("Даниил Крылов", "daniil_krylov"),
        Map.entry("Ева Миронова", "eva_mironova"),
        Map.entry("Илья Соколов", "ilya_sokolov"),
        Map.entry("Мария Лебедева", "maria_lebedeva"),
        Map.entry("Артём Фомин", "artem_fomin"),
        Map.entry("Кирилл Егоров", "kirill_egorov"),
        Map.entry("Алиса Павлова", "alisa_pavlova"),
        Map.entry("Никита Жуков", "nikita_zhukov"),
        Map.entry("Вера Смирнова", "vera_smirnova"),
        Map.entry("Задира Боб", "bob"),
        Map.entry("Учительница Елена", "elena"),
        Map.entry("Дядька", "uncle")
    );

    private NpcSkinTextures() {}

    public static boolean isSchoolCharacter(String name) {
        return name != null && SCHOOL_SKINS.containsKey(name);
    }

    public static Identifier forSchoolCharacter(String name) {
        String file = SCHOOL_SKINS.get(name);
        return file == null ? forTranslationKey("entity.minecraft.villager")
            : Identifier.of("outcast", ROOT + file + ".png");
    }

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
