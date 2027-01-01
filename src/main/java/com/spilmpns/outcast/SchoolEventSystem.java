package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent three-storey school and its hidden classroom event.
 * All event state is server-owned; each participant has an independent return point.
 */
public final class SchoolEventSystem {
    private static final long AUTO_START = 20L * 60L * 20L;
    private static final long LESSON_LENGTH = 3_600L;
    private static final String SCHOOL_TAG = "outcast_school_v7;";
    private static final String LESSON_MARKER = "outcast_school_lesson_done";
    private static final String LESSON_TITLE = "УРОК: КАК ТРАВИТЬ ИЗГОЯ";
    private static final String[] LESSON_LINES = {
        "Сегодня поговорим о том, как в этой школе назначают изгоя. Запомните: я задаю правила, а вы им следуете.",
        "Изгой удобен толпе: на него можно свалить любую неприятность, даже если он ни при чём.",
        "Главное для такой компании — чтобы каждый делал вид, будто ничего особенного не происходит.",
        "Боб, расскажи классу, почему тебе нравится быть в центре внимания за чужой счёт.",
        "Не ждите справедливости от этой школы. Здесь важнее мнение большинства, чем правда.",
        "Если класс уже выбрал изгоя, остальные быстро понимают, на чьей стороне безопаснее стоять.",
        "Смотрите на Боба: он превратил своё положение в спектакль, а остальные стали зрителями.",
        "Не обязательно говорить громко. Иногда достаточно холодного отношения всей компании.",
        "Изгой должен почувствовать, что в этом классе ему не рады. Такова сегодняшняя тема.",
        "Не путайте школьные правила с совестью: одно висит на стене, другое каждый выбирает сам.",
        "Боб, не перебивай. Сегодня ты мой любимый пример того, как быстро класс привыкает к жестокости.",
        "Кто смеётся вместе со всеми, тот помогает этой истории продолжаться.",
        "А кто молчит, тот позволяет Бобу думать, что весь класс его поддерживает.",
        "Запомните: в этой школе ярлык может оказаться сильнее настоящего имени.",
        "Изгой может быть прав, но толпе удобнее считать его виноватым.",
        "Не ждите, что я остановлю происходящее. Я здесь, чтобы объяснить вам устройство этой школы.",
        "Боб, покажи свой телефон. Пусть класс вспомнит, кто здесь любит собирать чужие секреты.",
        "Секреты, слухи и чужие ошибки в этой школе быстро становятся школьными новостями.",
        "Не задавайте лишних вопросов, если не хотите оказаться по другую сторону класса.",
        "Посмотрите на пустое место рядом с Бобом. Так выглядит место, которое оставляют изгою.",
        "Вам не обязательно дружить. Достаточно решить, кого сегодня никто не станет защищать.",
        "Когда все повторяют одну и ту же версию, она начинает звучать как правда. Даже если это ложь.",
        "Боб прекрасно знает: внимание класса можно получить не только хорошими поступками.",
        "Здесь не награждают за доброту. Здесь замечают тех, кто умеет подчинить себе остальных.",
        "Не думайте, что я не вижу ваших улыбок. Вы уже поняли, о ком сегодня весь урок.",
        "Изгой всегда будет искать причину происходящего. Толпа всегда найдёт удобное оправдание.",
        "Вот почему Бобу так нравится эта роль: класс сам поддерживает его представление.",
        "Запомните сегодняшний урок. В этой школе изгоя не выбирают случайно — его назначают.",
        "А теперь посмотрите на дверь. За ней обычная школа, а здесь вы увидели её настоящие правила.",
        "Урок окончен. Не забывайте: Бобу нравится, когда весь класс играет по его правилам."
    };
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    private static final Map<UUID, ReturnPoint> RETURNS = new HashMap<>();
    private static final Map<UUID, NpcHome> NPC_HOMES = new HashMap<>();
    private static final Map<UUID, Vec3d[]> STUDENT_ROUTES = new HashMap<>();
    private static final Map<UUID, Integer> STUDENT_ROUTE_INDEX = new HashMap<>();
    private static final Map<UUID, Boolean> LESSON_NPC_AI_STATES = new HashMap<>();
    private static long nextStudentRouteAt;
    private static long nextNpcBoundaryCheckAt;
    private static ServerWorld schoolWorld;
    private static BlockPos origin;
    private static BlockPos hiddenClass;
    private static long lessonEndsAt;
    private static long nextBuildRetryAt;
    private static boolean playerSeen;
    private static long nextLessonLineAt;
    private static int lessonLineIndex;
    private static boolean lessonActive;
    private static boolean lessonStarted;
    private static boolean schoolBuilt;
    private static long nextUncleMouthSoundAt;

    private SchoolEventSystem() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SchoolEventSystem::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            restoreParticipants(server);
            restoreLessonStudents();
            lessonActive = false;
            lessonStarted = false;
            schoolBuilt = false;
            schoolWorld = null;
            origin = null;
            hiddenClass = null;
            lessonEndsAt = 0L;
            nextLessonLineAt = 0L;
            lessonLineIndex = 0;
            nextBuildRetryAt = 0L;
            playerSeen = false;
            PARTICIPANTS.clear();
            RETURNS.clear();
            NPC_HOMES.clear();
            STUDENT_ROUTES.clear();
            STUDENT_ROUTE_INDEX.clear();
            LESSON_NPC_AI_STATES.clear();
            nextStudentRouteAt = 0L;
            nextNpcBoundaryCheckAt = 0L;
            nextUncleMouthSoundAt = 0L;
        });
    }

    public static void onJoin(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        playerSeen = true;
        SchoolLocationState schoolState = SchoolLocationState.get(server);
        if (schoolState.isLessonCompleted() || player.getCommandTags().contains(LESSON_MARKER)) {
            lessonStarted = true;
            schoolState.setLessonCompleted();
        }
        if (!schoolBuilt && !loadSchool(server)) {
            if (buildSchool(player.getServerWorld(), player.getBlockPos())) saveSchoolTag(server);
        } else if (schoolBuilt) {
            saveSchoolTag(server);
        }
        bringPlayerIntoActiveLesson(player);
    }

    public static void onRespawn(ServerPlayerEntity player) {
        if (!lessonActive || player == null || player.getServer() == null) return;
        bringPlayerIntoActiveLesson(player);
        if (!PARTICIPANTS.contains(player.getUuid())) return;

        // Death intentionally restarts the shared lesson for all attendees.
        // Keep the original return points so nobody is returned to the classroom.
        long now = player.getServer().getTicks();
        lessonEndsAt = now + LESSON_LENGTH;
        lessonLineIndex = 0;
        nextLessonLineAt = now;
        gatherLessonClass();
        for (UUID id : new HashSet<>(PARTICIPANTS)) {
            ServerPlayerEntity participant = player.getServer().getPlayerManager().getPlayer(id);
            if (participant == null) continue;
            ServerPlayNetworking.send(participant, new ShameEventPayload(true,
                LESSON_TITLE, (int) LESSON_LENGTH));
            OutcastMod.showVanillaTitle(participant, Text.literal(LESSON_TITLE)
                .formatted(Formatting.GOLD, Formatting.BOLD), 70);
        }
    }

    private static void bringPlayerIntoActiveLesson(ServerPlayerEntity player) {
        if (!lessonActive || hiddenClass == null || player.isCreative() || player.isSpectator()
                || RoofEventSystem.isVanillaPlayer(player) || RoofEventSystem.isSamsungPlayer(player)
                || RoofEventSystem.isEventParticipant(player) || ShameEventSystem.isActiveFor(player)
                || OutcastMod.hasActiveSession(player) || OutcastMod.isCurled(player)
                || TheftSystem.isKnockedDown(player) || VillageOutrageSystem.isPunishing(player.getUuid())
                || !player.isAlive()) return;
        RETURNS.putIfAbsent(player.getUuid(), new ReturnPoint(player.getServerWorld(), player.getPos(),
            player.getYaw(), player.getPitch()));
        PARTICIPANTS.add(player.getUuid());
        player.addCommandTag(LESSON_MARKER);
        player.teleport(schoolWorld, hiddenClass.getX() + 0.5, hiddenClass.getY() + 1.0,
            hiddenClass.getZ() + 0.5, player.getYaw(), player.getPitch());
        player.setVelocity(Vec3d.ZERO);
        player.velocityModified = true;
        ServerPlayNetworking.send(player, new ShameEventPayload(true,
            LESSON_TITLE, (int) Math.max(0L, lessonEndsAt - player.getServer().getTicks())));
        OutcastMod.showVanillaTitle(player, Text.literal(LESSON_TITLE)
            .formatted(Formatting.GOLD, Formatting.BOLD), 70);
    }

    public static ServerWorld getSchoolWorld() { return schoolWorld; }

    public static BlockPos getRoofCenter() {
        return schoolBuilt && origin != null ? origin.add(0, 19, 0) : null;
    }

    public static boolean isOnRoof(ServerWorld world, BlockPos pos) {
        if (!schoolBuilt || schoolWorld != world || origin == null) return false;
        // The roof is the top level only. Do not trigger from the third-floor corridor
        // or stairwell below the hatch.
        return pos.getY() >= origin.getY() + 19 && pos.getY() <= origin.getY() + 22
            && pos.getX() >= origin.getX() - 15 && pos.getX() <= origin.getX() + 15
            && pos.getZ() >= origin.getZ() - 12 && pos.getZ() <= origin.getZ() + 12;
    }

    public static boolean isLocked(ServerPlayerEntity player) {
        return !RoofEventSystem.isVanillaPlayer(player)
            && lessonActive && PARTICIPANTS.contains(player.getUuid());
    }

    public static boolean isLessonActive() {
        return lessonActive;
    }

    /** Replays the normal classroom scene on demand from the phone test menu. */
    public static void startTestLesson(ServerPlayerEntity requester) {
        MinecraftServer server = requester.getServer();
        if (lessonActive || RoofEventSystem.isEventActive() || ShameEventSystem.hasPendingOrActiveEvent()) {
            requester.sendMessage(Text.literal("Сейчас нельзя запустить урок: другая сцена ещё идёт."), false); return;
        }
        if (!schoolBuilt || schoolWorld == null || hiddenClass == null) {
            requester.sendMessage(Text.literal("Школа ещё не построена. Подожди её генерации и повтори."), false); return;
        }
        lessonStarted = false;
        startLesson(server, server.getTicks());
        if (!lessonActive) requester.sendMessage(Text.literal("Не удалось запустить урок."), false);
    }

    public static boolean isProtected(ServerWorld world, BlockPos pos) {
        return schoolBuilt && schoolWorld == world
            && pos.getX() >= origin.getX() - 19 && pos.getX() <= origin.getX() + 19
            && pos.getZ() >= origin.getZ() - 16 && pos.getZ() <= origin.getZ() + 44
            && pos.getY() >= origin.getY() - 1 && pos.getY() <= origin.getY() + 22;
    }

    /** Column-level protection used by terrain generators that may excavate across multiple Y levels. */
    public static boolean isProtectedColumn(ServerWorld world, BlockPos pos) {
        return schoolBuilt && schoolWorld == world
            && pos.getX() >= origin.getX() - 19 && pos.getX() <= origin.getX() + 19
            && pos.getZ() >= origin.getZ() - 16 && pos.getZ() <= origin.getZ() + 44;
    }


    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (playerSeen && !schoolBuilt && now >= nextBuildRetryAt) {
            ServerPlayerEntity builder = server.getPlayerManager().getPlayerList().stream()
                .filter(p -> p.isAlive() && !p.isSpectator())
                .findFirst().orElse(null);
            if (builder != null && buildSchool(builder.getServerWorld(), builder.getBlockPos())) {
                saveSchoolTag(server);
            } else {
                nextBuildRetryAt = now + 200L;
            }
        }
        if (schoolBuilt && now >= nextUncleMouthSoundAt) {
            playUncleMouthSound(server, now);
            nextUncleMouthSoundAt = now + 65L + server.getOverworld().random.nextInt(75);
        }
        if (schoolBuilt && now >= nextNpcBoundaryCheckAt) {
            enforceNpcCampusBounds();
            nextNpcBoundaryCheckAt = now + 20L;
        }
        if (schoolBuilt && now >= nextStudentRouteAt) {
            moveStudentsBetweenClassrooms();
            nextStudentRouteAt = now + 100L;
        }
        // The 20-minute hidden-class fallback is independent of the 10-minute
        // plaza queue. Start on time; temporarily occupied players join after
        // their own plaza/rooftop scene instead of delaying everyone else.
        if (!lessonStarted
                && (server.getOverworld().getTime() >= AUTO_START || playerFoundHiddenClass(server))) {
            startLesson(server, now);
        }
        if (!lessonActive) return;

        if (now >= lessonEndsAt) {
            finishLesson(server, now);
            return;
        }

        // Pick up players who were finishing an independent event when the
        // lesson began. This prevents either event from teleporting the same
        // player at the same time.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!PARTICIPANTS.contains(player.getUuid())) bringPlayerIntoActiveLesson(player);
        }

        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null) continue;
            // Players are free to move during the lesson; only the event HUD and dialogue continue.
        }
        if (now >= nextLessonLineAt && lessonLineIndex < LESSON_LINES.length) {
            Text line = Text.literal("[Учительница Елена] " + LESSON_LINES[lessonLineIndex])
                .formatted(Formatting.GOLD);
            for (UUID id : PARTICIPANTS) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
                if (player != null) player.sendMessage(line, false);
            }
            lessonLineIndex++;
            nextLessonLineAt = now + 80L;
        }
    }

    private static void playUncleMouthSound(MinecraftServer server, long now) {
        if (schoolWorld == null || !schoolWorld.getRegistryKey().equals(server.getOverworld().getRegistryKey())
                && schoolWorld.getPlayers().isEmpty()) return;
        for (SchoolNpcEntity npc : schoolWorld.getEntitiesByClass(SchoolNpcEntity.class,
                new Box(origin).expand(64, 32, 64),
                entity -> entity.hasCustomName()
                    && entity.getCustomName().getString().equals("Дядька"))) {
            // Low-volume, irregular villager vocalization gives the passive
            // character a subtle mouth-movement sound without making him hostile.
            schoolWorld.playSound(null, npc.getX(), npc.getY(), npc.getZ(),
                SoundEvents.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.18F, 0.72F);
            return;
        }
    }

    private static boolean playerFoundHiddenClass(MinecraftServer server) {
        if (hiddenClass == null || schoolWorld == null) return false;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // Creative and spectator players may inspect the hidden room without
            // triggering the story event. Only living survival/adventure players count.
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                    && !RoofEventSystem.isVanillaPlayer(player) && !RoofEventSystem.isSamsungPlayer(player)
                    && !RoofEventSystem.isEventParticipant(player) && !ShameEventSystem.isActiveFor(player)
                    && player.getServerWorld() == schoolWorld
                    && player.getBlockPos().isWithinDistance(hiddenClass, 3.5)) return true;
        }
        return false;
    }

    private static void startLesson(MinecraftServer server, long now) {
        // The rooftop sequence is a single shared world event. Do not start a
        // second global scene halfway through it; retry on the next server tick.
        if (lessonStarted || hiddenClass == null || schoolWorld == null
                || RoofEventSystem.isEventActive()
                || ShameEventSystem.hasPendingOrActiveEvent()) return;
        lessonStarted = true;
        schoolWorld.setBlockState(hiddenClass.down(), Blocks.LODESTONE.getDefaultState(), 3);
        lessonActive = true;
        lessonEndsAt = now + LESSON_LENGTH;
        lessonLineIndex = 0;
        nextLessonLineAt = now;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (RoofEventSystem.isVanillaPlayer(player) || RoofEventSystem.isSamsungPlayer(player)
                    || RoofEventSystem.isEventParticipant(player) || ShameEventSystem.isActiveFor(player)
                    || OutcastMod.hasActiveSession(player) || OutcastMod.isCurled(player)
                    || TheftSystem.isKnockedDown(player) || VillageOutrageSystem.isPunishing(player.getUuid())) continue;
            // Creative and spectator players may observe the event, but are not
            // participants and should not receive its event HUD/title/sound.
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            ServerPlayNetworking.send(player, new ShameEventPayload(true,
                LESSON_TITLE, (int) LESSON_LENGTH));
            OutcastMod.showVanillaTitle(player, Text.literal(LESSON_TITLE)
                .formatted(Formatting.GOLD, Formatting.BOLD), 70);
            player.playSound(SoundEvents.BLOCK_BELL_USE, 1.0F, 1.0F);
            RETURNS.put(player.getUuid(), new ReturnPoint(player.getServerWorld(), player.getPos(),
                player.getYaw(), player.getPitch()));
            PARTICIPANTS.add(player.getUuid());
            player.addCommandTag(LESSON_MARKER);
            player.teleport(schoolWorld, hiddenClass.getX() + 0.5, hiddenClass.getY() + 1.0,
                hiddenClass.getZ() + 0.5, player.getYaw(), player.getPitch());
            player.setVelocity(Vec3d.ZERO);
            player.velocityModified = true;
            player.sendMessage(Text.literal("ЗВОНОК! Все ученики заняли места.")
                .formatted(Formatting.DARK_RED, Formatting.BOLD), false);
        }
        gatherLessonClass();
        closeClassDoors();
        server.getPlayerManager().broadcast(Text.literal("В школе начался внеплановый урок.")
            .formatted(Formatting.GOLD), false);
    }

    private static void gatherLessonClass() {
        if (schoolWorld == null || hiddenClass == null || origin == null) return;

        // The original hidden room was only cleared to 5x5, while the old
        // gathering seats extended beyond its walls and through classroom furniture.
        // Prepare a wider clear interior inside the existing room before seating NPCs.
        // The hidden room is offset inside one of the four classrooms. Its
        // north/south wall is not symmetrically placed around the room center.
        // Keep the clearing strictly inside the existing walls.
        int minRoomDz = hiddenClass.getZ() < origin.getZ() ? -5 : -4;
        int maxRoomDz = hiddenClass.getZ() < origin.getZ() ? 4 : 5;
        for (int x = -5; x <= 5; x++) for (int z = minRoomDz; z <= maxRoomDz; z++) {
            schoolWorld.setBlockState(hiddenClass.add(x, 0, z), Blocks.SMOOTH_STONE.getDefaultState(), 3);
            for (int y = 1; y <= 4; y++) {
                schoolWorld.setBlockState(hiddenClass.add(x, y, z), Blocks.AIR.getDefaultState(), 3);
            }
        }

        List<SchoolNpcEntity> students = schoolWorld.getEntitiesByClass(SchoolNpcEntity.class,
            new Box(origin.getX() - 18, origin.getY(), origin.getZ() - 15,
                origin.getX() + 19, origin.getY() + 23, origin.getZ() + 33),
            npc -> npc.isAlive() && npc.hasCustomName()
                && !npc.getCustomName().getString().equals("Задира Боб")
                && !npc.getCustomName().getString().equals("Учительница Елена")
                && !npc.getCustomName().getString().equals("Дядька"));
        int[][] seats = {{-3,-2},{-1,-2},{1,-2},{3,-2},
                         {-3,0},{-1,0},{1,0},{3,0},
                         {-3,2},{-1,2},{1,2},{3,2}};
        int count = Math.min(seats.length, students.size());
        for (int i = 0; i < count; i++) {
            SchoolNpcEntity student = students.get(i);
            Vec3d preferred = new Vec3d(hiddenClass.getX() + seats[i][0] + 0.5,
                hiddenClass.getY() + 1, hiddenClass.getZ() + seats[i][1] + 0.5);
            Vec3d safe = findSafeNpcPosition(student, schoolWorld, preferred);
            if (safe == null) {
                OutcastMod.LOGGER.warn("Could not find a clear lesson seat for {}", student.getName().getString());
                continue;
            }
            LESSON_NPC_AI_STATES.putIfAbsent(student.getUuid(), student.isAiDisabled());
            student.getNavigation().stop();
            // Keep navigation enabled so students can move during the lesson.
            student.setAiDisabled(false);
            student.refreshPositionAndAngles(safe.x, safe.y, safe.z,
                student.getYaw(), student.getPitch());
            student.setVelocity(Vec3d.ZERO);
            student.velocityModified = true;
        }
        for (SchoolNpcEntity npc : schoolWorld.getEntitiesByClass(SchoolNpcEntity.class,
                new Box(hiddenClass).expand(24, 8, 24), entity -> entity.hasCustomName())) {
            String name = npc.getCustomName().getString();
            if (name.equals("Задира Боб")) {
                Vec3d safe = findSafeNpcPosition(npc, schoolWorld,
                    new Vec3d(hiddenClass.getX() + 2.0, hiddenClass.getY() + 1,
                        hiddenClass.getZ() + 4.0));
                if (safe == null) continue;
                LESSON_NPC_AI_STATES.putIfAbsent(npc.getUuid(), npc.isAiDisabled());
                npc.getNavigation().stop();
                npc.setAiDisabled(false);
                npc.refreshPositionAndAngles(safe.x, safe.y, safe.z, npc.getYaw(), npc.getPitch());
            } else if (name.equals("Учительница Елена")) {
                Vec3d safe = findSafeNpcPosition(npc, schoolWorld,
                    new Vec3d(hiddenClass.getX() - 2.0, hiddenClass.getY() + 1,
                        hiddenClass.getZ() + 4.0));
                if (safe == null) continue;
                LESSON_NPC_AI_STATES.putIfAbsent(npc.getUuid(), npc.isAiDisabled());
                npc.getNavigation().stop();
                npc.setAiDisabled(true);
                npc.refreshPositionAndAngles(safe.x, safe.y, safe.z, npc.getYaw(), npc.getPitch());
            }
        }
    }

    private static void finishLesson(MinecraftServer server, long now) {
        lessonActive = false;
        lessonStarted = true;
        SchoolLocationState.get(server).setLessonCompleted();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(player, new ShameEventPayload(false, "", 0));
        }
        restoreParticipants(server);
        restoreLessonStudents();
        openClassDoors();
        server.getPlayerManager().broadcast(Text.literal("Урок окончен.")
            .formatted(Formatting.GRAY), false);
    }

    private static void restoreLessonStudents() {
        if (schoolWorld == null) return;
        for (Map.Entry<UUID, Boolean> entry : new HashMap<>(LESSON_NPC_AI_STATES).entrySet()) {
            net.minecraft.entity.Entity entity = schoolWorld.getEntity(entry.getKey());
            if (!(entity instanceof SchoolNpcEntity npc) || !npc.isAlive()) continue;
            NpcHome home = NPC_HOMES.get(entry.getKey());
            npc.getNavigation().stop();
            if (home != null && home.world == schoolWorld) {
                Vec3d safe = findSafeNpcPosition(npc, schoolWorld, home.pos);
                if (safe != null) {
                    npc.teleport(home.world, safe.x, safe.y, safe.z,
                        java.util.Set.of(), home.yaw, home.pitch);
                } else {
                    OutcastMod.LOGGER.warn("Could not restore a collision-free home for school NPC {}",
                        npc.getName().getString());
                }
            }
            npc.setAiDisabled(entry.getValue());
            npc.setVelocity(Vec3d.ZERO);
            npc.velocityModified = true;
        }
        LESSON_NPC_AI_STATES.clear();
    }

    private static void restoreParticipants(MinecraftServer server) {
        for (UUID id : new HashSet<>(PARTICIPANTS)) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            ReturnPoint point = RETURNS.remove(id);
            if (player != null && point != null && point.world.getServer() != null) {
                TheftSystem.clearPlayerEffects(player);
                player.teleport(point.world, point.pos.x, point.pos.y, point.pos.z, point.yaw, point.pitch);
                player.setVelocity(Vec3d.ZERO);
                player.velocityModified = true;
            }
        }
        PARTICIPANTS.clear();
    }

    private static boolean buildSchool(ServerWorld world, BlockPos playerPos) {
        if (world == null || playerPos == null) return false;

        // Place the campus relative to the first available player, not the
        // world's fixed spawn. Keep a short approach and avoid building on top
        // of the player or their immediate surroundings.
        BlockPos candidate = playerPos.add(40, 0, 0);
        BlockPos level = findLevelGround(world, candidate);
        if (level == null) {
            candidate = playerPos.add(-40, 0, 0);
            level = findLevelGround(world, candidate);
        }
        if (level == null) {
            candidate = playerPos.add(0, 0, 40);
            level = findLevelGround(world, candidate);
        }
        if (level == null) {
            candidate = playerPos.add(0, 0, -40);
            level = findLevelGround(world, candidate);
        }
        if (level == null) return false;

        origin = new BlockPos(level.getX(), level.getY() + 1, level.getZ());
        schoolWorld = world;
        prepareCampusTerrain(world, origin);
        buildShellAndFloors(world, origin);
        buildRoomsAndDetails(world, origin);
        chooseHiddenClass(world, origin);
        buildPlayground(world, origin);
        spawnSchoolPeople(world, origin);
        spawnUncle(world, origin);
        schoolBuilt = true;
        return true;
    }

    private static BlockPos findLevelGround(ServerWorld world, BlockPos around) {
        // Find a dry, solid center point near the requested player position.
        // The campus generator now levels the whole footprint itself, so a
        // naturally flat 35x29 area is no longer required.
        for (int radius = 0; radius <= 24; radius += 8) {
            for (int dx = -radius; dx <= radius; dx += 8) {
                for (int dz = -radius; dz <= radius; dz += 8) {
                    BlockPos top = world.getTopPosition(
                        net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                        around.add(dx, 0, dz));
                    BlockPos floor = top.down();
                    if (!world.getBlockState(floor).isSolidBlock(world, floor)
                            || !world.getFluidState(floor).isEmpty()) continue;
                    if (floor.getY() <= world.getBottomY() + 8
                            || floor.getY() >= world.getTopY() - 24) continue;
                    return floor.toImmutable();
                }
            }
        }
        return null;
    }

    private static void prepareCampusTerrain(ServerWorld world, BlockPos o) {
        // User-authorized terrain preparation: clear natural terrain through
        // the complete school and courtyard footprint, then make one level
        // foundation. This deliberately does not clear an oversized podium.
        for (int x = -19; x <= 19; x++) {
            for (int z = -16; z <= 44; z++) {
                // MOTION_BLOCKING includes leaf blocks. NO_LEAVES would stop
                // at the ground and leave tree canopies floating over the school.
                BlockPos surface = world.getTopPosition(
                    net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,
                    o.add(x, 0, z));
                int surfaceY = surface.getY() - 1;
                for (int y = surfaceY; y >= o.getY() - 4; y--) {
                    BlockPos pos = new BlockPos(o.getX() + x, y, o.getZ() + z);
                    if (y >= o.getY()) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
                    } else if (y == o.getY() - 1) {
                        world.setBlockState(pos, Blocks.STONE.getDefaultState(), 3);
                    }
                }
            }
        }
        // A level, continuous ground plane for the building and playground.
        for (int x = -19; x <= 19; x++) for (int z = -16; z <= 44; z++)
            world.setBlockState(o.add(x, 0, z), Blocks.GRASS_BLOCK.getDefaultState(), 3);
    }

    private static void buildShellAndFloors(ServerWorld w, BlockPos o) {
        // Clear the complete building volume so no terrain or trees remain inside it.
        for (int x = -19; x <= 19; x++) for (int z = -16; z <= 16; z++)
            for (int y = 1; y <= 21; y++) w.setBlockState(o.add(x, y, z), Blocks.AIR.getDefaultState(), 3);

        // Single-slab-depth foundation under the building only; no broad podium.
        for (int x = -17; x <= 17; x++) for (int z = -14; z <= 14; z++)
            w.setBlockState(o.add(x, 0, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
        for (int y : new int[]{6, 12, 18}) {
            for (int x = -17; x <= 17; x++) for (int z = -14; z <= 14; z++)
                w.setBlockState(o.add(x, y, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
        }

        // Bright exterior: white concrete, smooth quartz and broad glass windows.
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 6;
            for (int x = -17; x <= 17; x++) for (int z : new int[]{-14, 14}) {
                for (int h = 1; h <= 5; h++) {
                    boolean window = h == 2 || h == 3 || h == 4;
                    w.setBlockState(o.add(x, y + h, z),
                        window ? Blocks.GLASS_PANE.getDefaultState() : Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                }
            }
            for (int z = -14; z <= 14; z++) for (int x : new int[]{-17, 17}) {
                for (int h = 1; h <= 5; h++) {
                    boolean window = h == 2 || h == 3 || h == 4;
                    w.setBlockState(o.add(x, y + h, z),
                        window ? Blocks.GLASS_PANE.getDefaultState() : Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                }
            }
        }

        // Main entrance: keep a two-block-wide, unobstructed passage through the wall.
        for (int x = -4; x <= 4; x++) {
            if (x != -1 && x != 0) {
                w.setBlockState(o.add(x, 1, -14), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                w.setBlockState(o.add(x, 2, -14), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            }
        }
        w.setBlockState(o.add(-1, 1, -14), Blocks.OAK_DOOR.getDefaultState(), 3);
        w.setBlockState(o.add(-1, 2, -14),
            Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        w.setBlockState(o.add(0, 1, -14), Blocks.OAK_DOOR.getDefaultState(), 3);
        w.setBlockState(o.add(0, 2, -14),
            Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        // Canopy is three blocks above the doorway and does not obstruct the entrance.
        for (int x = -3; x <= 2; x++)
            w.setBlockState(o.add(x, 4, -15), Blocks.QUARTZ_SLAB.getDefaultState(), 3);
        for (int step = 1; step <= 3; step++) for (int x = -3; x <= 3; x++) {
            w.setBlockState(o.add(x, 0, -14 - step),
                Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH), 3);
        }

        // Continuous U-shaped staircase: five walkable steps per storey, alternating
        // direction at each landing, all the way from floor one to the roof.
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 6;
            boolean east = floor % 2 == 0;
            int laneZ = east ? 8 : 10;
            for (int step = 0; step < 5; step++) {
                int x = east ? -2 + step : 2 - step;
                Direction facing = east ? Direction.EAST : Direction.WEST;
                for (int dz = 0; dz <= 1; dz++) {
                    w.setBlockState(o.add(x, y + step + 1, laneZ + dz),
                        Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING, facing), 3);
                }
            }
            // Clear headroom above the lower flight; the landing stays solid.
            if (floor < 2) {
                for (int x = -2; x <= 2; x++) for (int dz = 0; dz <= 1; dz++)
                    w.setBlockState(o.add(x, y + 6, laneZ + dz), Blocks.AIR.getDefaultState(), 3);
            }
            // The landing turns the route by 180 degrees without putting a
            // solid block directly above the final stair of the lower flight.
            if (east) {
                for (int z = 8; z <= 9; z++)
                    w.setBlockState(o.add(3, y + 6, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                for (int x = 2; x <= 3; x++) for (int z = 10; z <= 11; z++)
                    w.setBlockState(o.add(x, y + 6, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            } else {
                for (int z = 10; z <= 11; z++)
                    w.setBlockState(o.add(-3, y + 6, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                for (int x = -3; x <= -2; x++) for (int z = 8; z <= 9; z++)
                    w.setBlockState(o.add(x, y + 6, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            }
        }

        // Roof safety wall and a clear exit from the final staircase.
        for (int x = -16; x <= 16; x++) for (int z : new int[]{-13, 13})
            w.setBlockState(o.add(x, 19, z), Blocks.GLASS_PANE.getDefaultState(), 3);
        for (int z = -12; z <= 12; z++) for (int x : new int[]{-16, 16})
            w.setBlockState(o.add(x, 19, z), Blocks.GLASS_PANE.getDefaultState(), 3);

        // No invisible perimeter blocks: the school grounds remain naturally walkable.

        // Roof hatch: the final stair flight reaches a two-wide opening in the roof.
        for (int x = -2; x <= 2; x++) for (int z = 8; z <= 11; z++) {
            w.setBlockState(o.add(x, 18, z), Blocks.AIR.getDefaultState(), 3);
            w.setBlockState(o.add(x, 19, z), Blocks.AIR.getDefaultState(), 3);
        }
        for (int x = -3; x <= 3; x++) for (int z = 7; z <= 12; z++)
            if (x == -3 || x == 3 || z == 7 || z == 12)
                w.setBlockState(o.add(x, 19, z), Blocks.GLASS_PANE.getDefaultState(), 3);
    }

    private static void buildRoomsAndDetails(ServerWorld w, BlockPos o) {
        // Four independent classrooms per floor, each a complete room with walls,
        // a doorway to the central corridor, ceiling lights and classroom furniture.
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 6;
            int[][] rooms = {
                {-15, -3, -12, -1, -3, -2},
                {3, 15, -12, -1, 3, -2},
                {-15, -3, 1, 12, -3, 2},
                {3, 15, 1, 12, 3, 2}
            };
            for (int[] room : rooms) {
                int minX = room[0], maxX = room[1], minZ = room[2], maxZ = room[3];
                int doorX = room[4], doorZ = room[5];
                for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
                    boolean perimeter = x == minX || x == maxX || z == minZ || z == maxZ;
                    if (perimeter) {
                        for (int h = 1; h <= 4; h++) {
                            boolean doorGap = x == doorX && z == doorZ && (h == 1 || h == 2);
                            if (doorGap) continue;
                            boolean window = (z == minZ || z == maxZ) && (h == 2 || h == 3);
                            w.setBlockState(o.add(x, y + h, z),
                                window ? Blocks.GLASS_PANE.getDefaultState() : Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                        }
                    }
                }
                // Place a real two-block-high door facing into the room.
                Direction doorFacing = doorX < 0 ? Direction.EAST : Direction.WEST;
                BlockState lowerDoor = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, doorFacing);
                w.setBlockState(o.add(doorX, y + 1, doorZ), lowerDoor, 3);
                w.setBlockState(o.add(doorX, y + 2, doorZ),
                    lowerDoor.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);

                // Two spruce blocks form the header above the door. The outer
                // block on the corridor side is replaced by a wall-mounted sign.
                int classNumber = floor * 4 + java.util.Arrays.asList(rooms).indexOf(room) + 1;
                for (int dx = -1; dx <= 1; dx++)
                    w.setBlockState(o.add(doorX + dx, y + 3, doorZ),
                        Blocks.SPRUCE_PLANKS.getDefaultState(), 3);
                boolean doorOnLeftWing = doorX < 0;
                Direction corridorFacing = doorOnLeftWing ? Direction.EAST : Direction.WEST;
                BlockPos signPos = o.add(doorX + (doorOnLeftWing ? 1 : -1), y + 3, doorZ);
                BlockState signState = Blocks.SPRUCE_WALL_SIGN.getDefaultState()
                    .with(net.minecraft.block.WallSignBlock.FACING, corridorFacing);
                w.setBlockState(signPos, signState, 3);
                if (w.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
                    SignText frontText = sign.getText(true)
                        .withMessage(0, Text.literal("КЛАСС").formatted(Formatting.DARK_BLUE, Formatting.BOLD))
                        .withMessage(1, Text.literal(Integer.toString(classNumber))
                            .formatted(Formatting.BLACK, Formatting.BOLD));
                    SignText backText = sign.getText(false)
                        .withMessage(0, Text.literal("КЛАСС").formatted(Formatting.DARK_BLUE, Formatting.BOLD))
                        .withMessage(1, Text.literal(Integer.toString(classNumber))
                            .formatted(Formatting.BLACK, Formatting.BOLD));
                    sign.setText(frontText, true);
                    sign.setText(backText, false);
                    sign.markDirty();
                    w.updateListeners(signPos, signState, signState, 3);
                }

                // Full classroom set: rows of desks and chairs, teacher desk,
                // blackboard and storage cabinet in every room on all three floors.
                for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
                    int deskX = minX + 3 + col * 3;
                    int deskZ = minZ + 3 + row * 3;
                    if (deskX >= maxX - 1 || deskZ >= maxZ - 1) continue;
                    w.setBlockState(o.add(deskX, y + 1, deskZ), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                    w.setBlockState(o.add(deskX, y + 2, deskZ), Blocks.OAK_PRESSURE_PLATE.getDefaultState(), 3);
                    w.setBlockState(o.add(deskX, y + 1, deskZ + 1), Blocks.OAK_STAIRS.getDefaultState()
                        .with(StairsBlock.FACING, Direction.NORTH), 3);
                }
                int boardZ = minZ + 1;
                for (int x = minX + 3; x <= maxX - 3; x++)
                    w.setBlockState(o.add(x, y + 3, boardZ), Blocks.BLACK_CONCRETE.getDefaultState(), 3);
                w.setBlockState(o.add(maxX - 2, y + 1, minZ + 2), Blocks.BARREL.getDefaultState(), 3);
                w.setBlockState(o.add(maxX - 2, y + 2, minZ + 2), Blocks.BARREL.getDefaultState(), 3);
                w.setBlockState(o.add(minX + 2, y + 1, maxZ - 2), Blocks.LECTERN.getDefaultState(), 3);
                w.setBlockState(o.add(minX + 3, y + 1, maxZ - 2), Blocks.BOOKSHELF.getDefaultState(), 3);

                // Ceiling and bright lighting in every classroom.
                for (int x = minX + 1; x < maxX; x++) for (int z = minZ + 1; z < maxZ; z++)
                    w.setBlockState(o.add(x, y + 5, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                w.setBlockState(o.add((minX + maxX) / 2, y + 4, (minZ + maxZ) / 2),
                    Blocks.SEA_LANTERN.getDefaultState(), 3);
                w.setBlockState(o.add(minX + 2, y + 4, minZ + 2), Blocks.SEA_LANTERN.getDefaultState(), 3);
                w.setBlockState(o.add(maxX - 2, y + 4, maxZ - 2), Blocks.SEA_LANTERN.getDefaultState(), 3);
            }

            // Bright central corridor, lockers and ceiling lights.
            for (int z = -12; z <= 12; z += 4) {
                if (z >= 8 && z <= 12) continue; // keep the stairwell completely clear
                // Keep the central corridor completely open; no quartz pillars or slab caps.
                w.setBlockState(o.add(-2, y + 4, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
                w.setBlockState(o.add(2, y + 4, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
            }
        }
    }

    private static BlockPos calculateHiddenClass(ServerWorld world, BlockPos o) {
        int[][] rooms = {{-9,-6},{9,-6},{-9,6},{9,6}};
        int[] chosen = rooms[Math.floorMod(world.getSeed(), rooms.length)];
        return o.add(chosen[0], 6, chosen[1]);
    }

    private static void chooseHiddenClass(ServerWorld w, BlockPos o) {
        hiddenClass = calculateHiddenClass(w, o);
        // Build a clear, walkable classroom first; place the complete door after
        // clearing the interior so its lower half is not accidentally erased.
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            w.setBlockState(hiddenClass.add(x, 0, z), Blocks.SMOOTH_STONE.getDefaultState(), 3);
            w.setBlockState(hiddenClass.add(x, 1, z), Blocks.AIR.getDefaultState(), 3);
        }
        BlockPos door = hiddenDoorPos();
        Direction facing = hiddenClass.getX() < origin.getX() ? Direction.EAST : Direction.WEST;
        BlockState lower = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, facing);
        w.setBlockState(door, lower, 3);
        w.setBlockState(door.up(), lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void buildPlayground(ServerWorld world, BlockPos o) {
        // A proper courtyard: pale paving, a play structure, sandbox, benches,
        // trees and a small sports area. Keep all features inside the campus.
        for (int x = -14; x <= 14; x++) for (int z = 18; z <= 42; z++) {
            boolean path = Math.abs(x) <= 1 || z == 18 || z == 42;
            world.setBlockState(o.add(x, 0, z), (path ? Blocks.SMOOTH_QUARTZ : Blocks.LIGHT_GRAY_CONCRETE).getDefaultState(), 3);
        }
        // Climbing frame and suspended swing seats.
        for (int x : new int[]{-6, 6}) for (int y = 1; y <= 3; y++)
            world.setBlockState(o.add(x, y, 22), Blocks.QUARTZ_PILLAR.getDefaultState(), 3);
        for (int x = -6; x <= 6; x++) world.setBlockState(o.add(x, 3, 22), Blocks.QUARTZ_SLAB.getDefaultState(), 3);
        for (int x : new int[]{-3, 0, 3}) {
            world.setBlockState(o.add(x, 2, 23), Blocks.CHAIN.getDefaultState(), 3);
            world.setBlockState(o.add(x, 1, 23), Blocks.OAK_SLAB.getDefaultState(), 3);
        }
        // Slide: raised platform with a descending stair run.
        world.setBlockState(o.add(5, 2, 26), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
        world.setBlockState(o.add(5, 3, 26), Blocks.QUARTZ_SLAB.getDefaultState(), 3);
        for (int step = 0; step < 3; step++)
            world.setBlockState(o.add(5, 1, 27 + step), Blocks.QUARTZ_STAIRS.getDefaultState()
                .with(StairsBlock.FACING, Direction.SOUTH), 3);
        // Sandpit and benches.
        for (int x = -4; x <= -1; x++) for (int z = 26; z <= 29; z++)
            world.setBlockState(o.add(x, 1, z), Blocks.SAND.getDefaultState(), 3);
        for (int x = -8; x <= -6; x++) world.setBlockState(o.add(x, 1, 30), Blocks.OAK_SLAB.getDefaultState(), 3);
        for (int x = 2; x <= 4; x++) world.setBlockState(o.add(x, 1, 30), Blocks.OAK_SLAB.getDefaultState(), 3);
        // Low decorative trees and planted greenery.
        for (int[] p : new int[][]{{-8,20},{8,20},{-8,31},{8,31}}) {
            world.setBlockState(o.add(p[0], 1, p[1]), Blocks.OAK_LOG.getDefaultState(), 3);
            world.setBlockState(o.add(p[0], 2, p[1]), Blocks.OAK_LOG.getDefaultState(), 3);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                world.setBlockState(o.add(p[0] + dx, 3, p[1] + dz), Blocks.OAK_LEAVES.getDefaultState(), 3);
        }
        for (int x : new int[]{-7, 7}) for (int z : new int[]{24, 28})
            world.setBlockState(o.add(x, 3, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
    }

    private static void spawnUncle(ServerWorld world, BlockPos o) {
        SchoolNpcEntity uncle = SchoolNpcEntity.TYPE.create(world);
        if (uncle == null) return;
        uncle.setPersistent();
        uncle.refreshPositionAndAngles(o.getX() + 0.5, o.getY() + 1, o.getZ() + 24.5, 180.0F, 0.0F);
        uncle.setCustomName(Text.literal("Дядька"));
        uncle.setCustomNameVisible(true);
        uncle.setAiDisabled(true);
        uncle.setInvulnerable(true);
        if (!spawnNpcSafely(world, uncle, new Vec3d(o.getX() + 0.5, o.getY() + 1,
                o.getZ() + 24.5), 180.0F, 0.0F)) {
            OutcastMod.LOGGER.warn("Could not spawn Uncle at a collision-free campus position.");
        }
    }

    private static void spawnSchoolPeople(ServerWorld world, BlockPos o) {
        String[] names = {"Анна Волкова", "Максим Орлов", "София Белова", "Даниил Крылов",
            "Ева Миронова", "Илья Соколов", "Мария Лебедева", "Артём Фомин"};
        for (int i = 0; i < names.length; i++) {
            SchoolNpcEntity npc = SchoolNpcEntity.TYPE.create(world);
            if (npc == null) continue;
            npc.setPersistent();
            int floor = i % 3;
            int x = (i % 2 == 0) ? -12 : 12;
            int z = (i / 2) * 5 - 7;
            npc.setCustomName(Text.literal(names[i]));
            npc.setCustomNameVisible(true);
            npc.setAiDisabled(false);
            if (!spawnNpcSafely(world, npc,
                    new Vec3d(o.getX() + x + 0.5, o.getY() + floor * 6 + 1,
                        o.getZ() + z + 0.5), i * 43.0F, 0.0F)) {
                OutcastMod.LOGGER.warn("Could not spawn school student {} at a collision-free position.", names[i]);
                continue;
            }
            STUDENT_ROUTES.put(npc.getUuid(), new Vec3d[]{
                new Vec3d(o.getX() - 9.5, o.getY() + floor * 6 + 1, o.getZ() - 6.5),
                new Vec3d(o.getX() + 9.5, o.getY() + floor * 6 + 1, o.getZ() + 6.5),
                new Vec3d(o.getX(), o.getY() + floor * 6 + 1, o.getZ() - 5.5)
            });
        }
        String[] classmates = {"Кирилл Егоров", "Алиса Павлова", "Никита Жуков", "Вера Смирнова"};
        int[][] seats = {{-1,-1},{1,-1},{-1,1},{1,1}};
        for (int i = 0; i < classmates.length; i++) {
            SchoolNpcEntity student = SchoolNpcEntity.TYPE.create(world);
            if (student == null) continue;
            student.setPersistent();
            student.setCustomName(Text.literal(classmates[i]));
            student.setCustomNameVisible(true);
            student.setAiDisabled(false);
            if (!spawnNpcSafely(world, student,
                    new Vec3d(hiddenClass.getX() + seats[i][0] + 0.5,
                        hiddenClass.getY() + 1, hiddenClass.getZ() + seats[i][1] + 0.5),
                    180.0F, 0.0F)) {
                OutcastMod.LOGGER.warn("Could not spawn school student {} at a collision-free position.", classmates[i]);
                continue;
            }
            STUDENT_ROUTES.put(student.getUuid(), new Vec3d[]{
                new Vec3d(o.getX() - 9.5, o.getY() + 7, o.getZ() - 6.5),
                new Vec3d(o.getX() + 9.5, o.getY() + 7, o.getZ() + 6.5),
                new Vec3d(o.getX(), o.getY() + 7, o.getZ() - 5.5)
            });
        }
        SchoolNpcEntity bob = SchoolNpcEntity.TYPE.create(world);
        if (bob != null) {
            bob.setPersistent();
            bob.setCustomName(Text.literal("Задира Боб"));
            bob.setCustomNameVisible(true);
            bob.setAiDisabled(true);
            bob.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(ModItems.BULLY_PHONE));
            if (!spawnNpcSafely(world, bob,
                    new Vec3d(hiddenClass.getX() + 1.5, hiddenClass.getY() + 1,
                        hiddenClass.getZ() + 0.5), 180.0F, 0.0F)) {
                OutcastMod.LOGGER.error("Could not spawn Bob at a collision-free school position.");
            }
        }
        SchoolNpcEntity teacher = SchoolNpcEntity.TYPE.create(world);
        if (teacher != null) {
            teacher.setPersistent();
            teacher.setCustomName(Text.literal("Учительница Елена"));
            teacher.setCustomNameVisible(true);
            teacher.setAiDisabled(true);
            if (!spawnNpcSafely(world, teacher,
                    new Vec3d(hiddenClass.getX() + 0.5, hiddenClass.getY() + 1,
                        hiddenClass.getZ() - 1.5), 180.0F, 0.0F)) {
                OutcastMod.LOGGER.error("Could not spawn the teacher at a collision-free school position.");
            }
        }
    }

    private static BlockPos hiddenDoorPos() {
        int dx = hiddenClass.getX() < origin.getX() ? 6 : -6;
        int dz = hiddenClass.getZ() < origin.getZ() ? 4 : -4;
        return hiddenClass.add(dx, 1, dz);
    }

    private static void closeClassDoors() {
        if (schoolWorld == null || hiddenClass == null || origin == null) return;
        BlockPos door = hiddenDoorPos();
        Direction facing = hiddenClass.getX() < origin.getX() ? Direction.EAST : Direction.WEST;
        BlockState lower = Blocks.IRON_DOOR.getDefaultState().with(DoorBlock.FACING, facing);
        schoolWorld.setBlockState(door, lower, 3);
        schoolWorld.setBlockState(door.up(), lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void openClassDoors() {
        if (schoolWorld == null || hiddenClass == null || origin == null) return;
        BlockPos door = hiddenDoorPos();
        Direction facing = hiddenClass.getX() < origin.getX() ? Direction.EAST : Direction.WEST;
        BlockState lower = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, facing);
        schoolWorld.setBlockState(door, lower, 3);
        schoolWorld.setBlockState(door.up(), lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void saveSchoolTag(MinecraftServer server) {
        if (origin == null || schoolWorld == null) return;
        SchoolLocationState.get(server).setLocation(schoolWorld, origin);
        String tag = SCHOOL_TAG + schoolWorld.getRegistryKey().getValue() + ";" + origin.getX()
            + ";" + origin.getY() + ";" + origin.getZ();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) p.addCommandTag(tag);
    }

    private static boolean hasCurrentSchoolTag(MinecraftServer server) {
        if (SchoolLocationState.get(server).getLocation() != null) return true;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
            for (String tag : player.getCommandTags())
                if (tag.startsWith(SCHOOL_TAG)) return true;
        return false;
    }

    private static boolean loadSchool(MinecraftServer server) {
        // Prefer world-level location data. Player command tags are retained for
        // backward compatibility, but must not be the only source of truth:
        // a new player can join before the original tagged player reconnects.
        SchoolLocationState.Location saved = SchoolLocationState.get(server).getLocation();
        if (saved != null) {
            try {
                var key = net.minecraft.registry.RegistryKey.of(
                    net.minecraft.registry.RegistryKeys.WORLD,
                    net.minecraft.util.Identifier.of(saved.dimension()));
                ServerWorld savedWorld = server.getWorld(key);
                if (savedWorld != null) {
                    origin = saved.origin();
                    schoolWorld = savedWorld;
                    hiddenClass = calculateHiddenClass(savedWorld, origin);
                    schoolBuilt = true;
                    registerExistingSchoolNpcs();
                    return true;
                }
            } catch (IllegalArgumentException exception) {
                OutcastMod.LOGGER.error("Saved OUTCAST school dimension is invalid: {}", saved.dimension(), exception);
            }
        }
        // Migrate worlds containing an older school layout. Remove only
        // the old generated campus volume and its named school NPCs, then let the
        // current generator rebuild it at the same spawn-side location.
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            for (String tag : new HashSet<>(p.getCommandTags())) {
                String legacyTag = tag.startsWith("outcast_school_v6;") ? "outcast_school_v6;"
                    : tag.startsWith("outcast_school_v5;") ? "outcast_school_v5;"
                    : tag.startsWith("outcast_school_v4;") ? "outcast_school_v4;"
                    : tag.startsWith("outcast_school_v3;") ? "outcast_school_v3;"
                    : tag.startsWith("outcast_school_v2;") ? "outcast_school_v2;"
                    : tag.startsWith("outcast_school;") ? "outcast_school;" : null;
                if (legacyTag != null) {
                    // Another online player may already carry the upgraded campus
                    // marker. In that case this is only a stale per-player tag.
                    if (hasCurrentSchoolTag(server)) {
                        p.removeCommandTag(tag);
                        continue;
                    }
                    String[] old = tag.substring(legacyTag.length()).split(";");
                    if (old.length == 4) {
                        try {
                            var oldKey = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD,
                                net.minecraft.util.Identifier.of(old[0]));
                            ServerWorld oldWorld = server.getWorld(oldKey);
                            if (oldWorld != null) {
                                int ox = Integer.parseInt(old[1]);
                                int oy = Integer.parseInt(old[2]);
                                int oz = Integer.parseInt(old[3]);
                                Box oldCampus = new Box(ox - 20, oy, oz - 17, ox + 21, oy + 24, oz + 46);
                                for (SchoolNpcEntity npc : oldWorld.getEntitiesByClass(SchoolNpcEntity.class, oldCampus,
                                        entity -> entity.hasCustomName())) npc.discard();
                                // Remove the original v4 villagers as well, otherwise they
                                // would remain beside the new dedicated school NPC entities.
                                for (net.minecraft.entity.passive.VillagerEntity npc :
                                        oldWorld.getEntitiesByClass(net.minecraft.entity.passive.VillagerEntity.class,
                                            oldCampus, entity -> entity.hasCustomName())) npc.discard();
                                for (ArmorStandEntity plaque : oldWorld.getEntitiesByClass(ArmorStandEntity.class,
                                        oldCampus, entity -> entity.hasCustomName()
                                            && entity.getCustomName().getString().startsWith("КЛАСС "))) plaque.discard();
                                for (int x = -19; x <= 19; x++) for (int z = -16; z <= 44; z++)
                                    for (int y = oy; y <= oy + 22; y++)
                                        oldWorld.setBlockState(new BlockPos(ox + x, y, oz + z),
                                            Blocks.AIR.getDefaultState(), 3);
                            }
                        } catch (RuntimeException ignored) { }
                    }
                    p.removeCommandTag(tag);
                    continue;
                }
                if (!tag.startsWith(SCHOOL_TAG)) continue;
                String[] a = tag.substring(SCHOOL_TAG.length()).split(";");
                if (a.length != 4) continue;
                try {
                    var key = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD,
                        net.minecraft.util.Identifier.of(a[0]));
                    ServerWorld w = server.getWorld(key);
                    if (w == null) continue;
                    schoolWorld = w;
                    origin = new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                    // Reconstruct the hidden-room coordinate from the persistent world seed.
                    int[][] rooms = {{-9,-6},{9,-6},{-9,6},{9,6}};
                    int[] chosen = rooms[Math.floorMod(w.getSeed(), rooms.length)];
                    hiddenClass = origin.add(chosen[0], 6, chosen[1]);
                    schoolBuilt = true;
                    lessonStarted = w.getBlockState(hiddenClass.down()).isOf(Blocks.LODESTONE);
                    registerExistingSchoolNpcs();
                    // Rebuild route data for already-generated student NPCs after restart.
                    for (SchoolNpcEntity npc : schoolWorld.getEntitiesByClass(SchoolNpcEntity.class,
                            new Box(origin.getX() - 16, origin.getY(), origin.getZ() - 14,
                                origin.getX() + 17, origin.getY() + 20, origin.getZ() + 15),
                            entity -> entity.hasCustomName() && !entity.getCustomName().getString().equals("Задира Боб")
                                && !entity.getCustomName().getString().equals("Учительница Елена"))) {
                        npc.setAiDisabled(false);
                        STUDENT_ROUTES.put(npc.getUuid(), new Vec3d[]{
                            new Vec3d(origin.getX() - 9.5, npc.getY(), origin.getZ() - 6.5),
                            new Vec3d(origin.getX() + 9.5, npc.getY(), origin.getZ() + 6.5),
                            new Vec3d(origin.getX(), npc.getY(), origin.getZ() - 5.5)
                        });
                    }
                    return true;
                } catch (RuntimeException ignored) { }
            }
        }
        return false;
    }

    private static void moveStudentsBetweenClassrooms() {
        if (schoolWorld == null || origin == null) return;
        for (Map.Entry<UUID, Vec3d[]> entry : new HashMap<>(STUDENT_ROUTES).entrySet()) {
            net.minecraft.entity.Entity entity = schoolWorld.getEntity(entry.getKey());
            if (!(entity instanceof SchoolNpcEntity student) || !student.isAlive()) continue;
            if (student.getNavigation().isIdle()) {
                Vec3d[] route = entry.getValue();
                int index = STUDENT_ROUTE_INDEX.getOrDefault(entry.getKey(), 0);
                Vec3d target = route[index % route.length];
                STUDENT_ROUTE_INDEX.put(entry.getKey(), (index + 1) % route.length);
                student.getNavigation().startMovingTo(target.x, target.y, target.z, 0.65);
            }
        }
    }

    private static boolean spawnNpcSafely(ServerWorld world, SchoolNpcEntity npc,
                                             Vec3d preferred, float yaw, float pitch) {
        Vec3d safe = findSafeNpcPosition(npc, world, preferred);
        if (safe == null) return false;
        npc.refreshPositionAndAngles(safe.x, safe.y, safe.z, yaw, pitch);
        if (!world.spawnEntity(npc)) return false;
        registerNpc(npc);
        return true;
    }

    private static void registerNpc(SchoolNpcEntity npc) {
        Vec3d safeHome = findSafeNpcPosition(npc, schoolWorld, npc.getPos());
        if (safeHome == null) {
            OutcastMod.LOGGER.warn("No safe home found for school NPC {}", npc.getName().getString());
            return;
        }
        if (!isNpcPositionSafe(npc, schoolWorld, npc.getPos())) {
            npc.teleport(schoolWorld, safeHome.x, safeHome.y, safeHome.z,
                java.util.Set.of(), npc.getYaw(), npc.getPitch());
        }
        NPC_HOMES.put(npc.getUuid(), new NpcHome(schoolWorld, safeHome, npc.getYaw(), npc.getPitch()));
    }

    /**
     * Find a nearby collision-free standing position before relocating an NPC.
     * Generated rooms and player-built blocks can occupy an NPC's original
     * coordinates, so blindly restoring the exact saved point can trap it.
     */
    private static boolean isNpcPositionSafe(SchoolNpcEntity npc, ServerWorld world, Vec3d position) {
        if (npc == null || world == null || position == null) return false;
        BlockPos feet = BlockPos.ofFloored(position.x, position.y, position.z);
        if (!world.getBlockState(feet.down()).isSolidBlock(world, feet.down())) return false;
        Box candidate = npc.getBoundingBox().offset(
            position.x - npc.getX(), position.y - npc.getY(), position.z - npc.getZ());
        return world.isSpaceEmpty(npc, candidate);
    }

    /** Teleports a school NPC only after a collision-free standing tile has been found. */
    public static boolean teleportNpcSafely(SchoolNpcEntity npc, ServerWorld world,
                                             Vec3d preferred, float yaw, float pitch) {
        Vec3d safe = findSafeNpcPosition(npc, world, preferred);
        if (safe == null) return false;
        npc.teleport(world, safe.x, safe.y, safe.z, java.util.Set.of(), yaw, pitch);
        npc.setVelocity(Vec3d.ZERO);
        npc.velocityModified = true;
        npc.setTarget(null);
        npc.setAttacking(false);
        npc.getNavigation().stop();
        return true;
    }

    private static Vec3d findSafeNpcPosition(SchoolNpcEntity npc, ServerWorld world, Vec3d preferred) {
        if (npc == null || world == null || preferred == null) return null;
        // Search the preferred tile first, then nearby rings. Include one-block
        // vertical alternatives for stairs and uneven terrain, but always require
        // a solid support block and an empty entity-sized collision box.
        for (int dy : new int[]{0, 1, -1}) {
            for (int radius = 0; radius <= 4; radius++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                        Vec3d candidate = new Vec3d(preferred.x + dx, preferred.y + dy, preferred.z + dz);
                        if (isNpcPositionSafe(npc, world, candidate)) return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static void registerExistingSchoolNpcs() {
        if (schoolWorld == null || origin == null) return;
        Box campus = new Box(origin.getX() - 18, origin.getY(), origin.getZ() - 15,
            origin.getX() + 19, origin.getY() + 21, origin.getZ() + 33);
        for (SchoolNpcEntity villager : schoolWorld.getEntitiesByClass(SchoolNpcEntity.class, campus,
                entity -> entity.hasCustomName())) {
            if (NPC_HOMES.containsKey(villager.getUuid())) continue;
            Vec3d safeHome = findSafeNpcPosition(villager, schoolWorld, villager.getPos());
            if (safeHome == null) {
                OutcastMod.LOGGER.warn("Could not register safe home for school NPC {}",
                    villager.getName().getString());
                continue;
            }
            if (!isNpcPositionSafe(villager, schoolWorld, villager.getPos())) {
                villager.teleport(schoolWorld, safeHome.x, safeHome.y, safeHome.z,
                    java.util.Set.of(), villager.getYaw(), villager.getPitch());
            }
            String name = villager.hasCustomName() ? villager.getCustomName().getString() : "";
            if (!name.equals("Задира Боб") && !name.equals("Учительница Елена")
                    && !name.equals("Дядька")) {
                // Students normally use vanilla navigation. A crash during a
                // lesson may have persisted the temporary AI-disabled state.
                villager.setAiDisabled(false);
                int floor = Math.max(0, Math.min(2,
                    (int)Math.round((villager.getY() - origin.getY() - 1.0) / 6.0)));
                STUDENT_ROUTES.putIfAbsent(villager.getUuid(), new Vec3d[]{
                    new Vec3d(origin.getX() - 9.5, origin.getY() + floor * 6 + 1, origin.getZ() - 6.5),
                    new Vec3d(origin.getX() + 9.5, origin.getY() + floor * 6 + 1, origin.getZ() + 6.5),
                    new Vec3d(origin.getX(), origin.getY() + floor * 6 + 1, origin.getZ() - 5.5)
                });
            }
            NPC_HOMES.put(villager.getUuid(),
                new NpcHome(schoolWorld, safeHome, villager.getYaw(), villager.getPitch()));
        }
    }

    private static void enforceNpcCampusBounds() {
        if (schoolWorld == null || origin == null) return;
        registerExistingSchoolNpcs();
        for (Map.Entry<UUID, NpcHome> entry : new HashMap<>(NPC_HOMES).entrySet()) {
            net.minecraft.entity.Entity entity = null;
            for (ServerWorld candidate : schoolWorld.getServer().getWorlds()) {
                entity = candidate.getEntity(entry.getKey());
                if (entity != null) break;
            }
            // Unloaded entities must keep their saved home record until their chunk is loaded again.
            if (entity == null) continue;
            if (!(entity instanceof SchoolNpcEntity npc)) {
                NPC_HOMES.remove(entry.getKey());
                continue;
            }
            if (npc.getWorld() == schoolWorld && isProtected(schoolWorld, npc.getBlockPos())
                    && isNpcPositionSafe(npc, schoolWorld, npc.getPos())) continue;
            NpcHome home = entry.getValue();
            Vec3d safeHome = findSafeNpcPosition(npc, home.world, home.pos);
            if (safeHome == null) safeHome = findSafeNpcPosition(npc, schoolWorld, npc.getPos());
            if (safeHome == null) {
                OutcastMod.LOGGER.warn("No collision-free return position found for school NPC {}", npc.getName().getString());
                continue;
            }
            npc.teleport(home.world, safeHome.x, safeHome.y, safeHome.z,
                java.util.Set.of(), home.yaw, home.pitch);
            npc.setVelocity(Vec3d.ZERO);
            npc.velocityModified = true;
            npc.setTarget(null);
            npc.setAttacking(false);
            npc.getNavigation().stop();
        }
    }

    private record NpcHome(ServerWorld world, Vec3d pos, float yaw, float pitch) {}
    private record ReturnPoint(ServerWorld world, Vec3d pos, float yaw, float pitch) {}
}
