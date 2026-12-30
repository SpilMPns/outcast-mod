package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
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
    private static final String SCHOOL_TAG = "outcast_school;";
    private static final String LESSON_MARKER = "outcast_school_lesson_done";
    private static final String[] LESSON_LINES = {
        "Сегодня разбираем, как толпа превращает обычную ошибку в повод для травли.",
        "Первый приём травли — вырвать поступок из контекста и представить его как всю личность.",
        "Не повторяйте слухи: непроверенная история не становится правдой от числа пересказов.",
        "Публичное высмеивание рассчитано на зрителей, а не на решение проблемы.",
        "Съёмка чужого унижения ради развлечения делает наблюдателя частью происходящего.",
        "Если человеку говорят, что он всем мешает, это давление, а не аргумент.",
        "Изоляция работает через молчание группы: никто не возражает, и это выглядит как согласие.",
        "Не путайте популярность с правотой. Большинство тоже может ошибаться.",
        "Прозвище, которое человеку неприятно, — не безобидная шутка.",
        "Повторять одну колкость снова и снова — способ измотать, а не пошутить.",
        "Сравнение с другими часто используют, чтобы заставить человека стыдиться себя.",
        "Угроза распространить запись — это попытка управлять человеком страхом.",
        "Если кто-то просит прекратить, продолжать — уже осознанный выбор.",
        "Молчаливые зрители подкрепляют травлю вниманием и отсутствием возражений.",
        "Не пересылайте унизительные фотографии и сообщения дальше.",
        "Сохраните доказательства безопасно, но не превращайте их в развлечение.",
        "Поддержка начинается с простого вопроса: «Ты в порядке? Нужна помощь?»",
        "Не требуйте от пострадавшего немедленно отвечать обидчику.",
        "Не обвиняйте человека в том, что он не сумел остановить толпу.",
        "Шутка заканчивается там, где одному смешно, а другому страшно или неприятно.",
        "Группа может назначить виноватого без фактов. Это не делает обвинение справедливым.",
        "Не используйте чужие ошибки, внешность или особенности как повод для нападок.",
        "Не подталкивайте других присоединяться к насмешкам ради одобрения.",
        "Если конфликт можно решить спокойно, не превращайте его в представление.",
        "Не отвечайте травлей на травлю: это только расширяет круг участников.",
        "Назовите конкретное поведение, которое нужно прекратить, вместо нападок на личность.",
        "Если ситуация повторяется, обратитесь к взрослому или модератору, которому доверяете.",
        "Свидетель может изменить ситуацию: не поддерживайте толпу и позовите помощь.",
        "Не требуйте от человека доказывать, что ему действительно больно.",
        "Личные сообщения тоже могут быть публичным давлением, если их показывают группе.",
        "Не выдавайте слух за новость и не добавляйте к нему выдуманные подробности.",
        "Не используйте голосование толпы, чтобы решать, достоин ли кто-то уважения.",
        "Ответственность несёт тот, кто выбрал унижать, а не тот, кого выбрали мишенью.",
        "Если вы сами присоединились к травле, остановитесь и исправьте причинённый вред.",
        "Извинение не отменяет последствий, но честное исправление — важный первый шаг.",
        "Не просите пострадавшего молчать, чтобы сохранить репутацию группы.",
        "Не превращайте отказ участвовать в насмешках в новый повод для давления.",
        "Хорошая группа умеет остановить шутку, когда она становится унижением.",
        "Сила — не в том, чтобы заставить одного замолчать, а в том, чтобы защитить границы.",
        "Запомните: зритель, который распространяет запись, тоже влияет на происходящее.",
        "Вместо прозвища используйте имя человека и говорите с ним уважительно.",
        "Если вы не знаете всей истории, не выносите приговор по одному слуху.",
        "Не оправдывайте травлю словами «все так делают». Ответственность личная.",
        "Уважение не нужно заслуживать победой, популярностью или полезностью.",
        "Урок окончен: не становитесь частью толпы, которая выбирает одного для унижения."
    };
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    private static final Map<UUID, ReturnPoint> RETURNS = new HashMap<>();
    private static final Map<UUID, NpcHome> NPC_HOMES = new HashMap<>();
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
            nextNpcBoundaryCheckAt = 0L;
            nextUncleMouthSoundAt = 0L;
        });
    }

    public static void onJoin(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        playerSeen = true;
        if (player.getCommandTags().contains(LESSON_MARKER)) lessonStarted = true;
        if (!schoolBuilt && !loadSchool(server)) {
            if (buildSchool(server.getOverworld())) saveSchoolTag(server);
        } else if (schoolBuilt) {
            saveSchoolTag(server);
        }
        bringPlayerIntoActiveLesson(player);
    }

    public static void onRespawn(ServerPlayerEntity player) {
        bringPlayerIntoActiveLesson(player);
    }

    private static void bringPlayerIntoActiveLesson(ServerPlayerEntity player) {
        if (!lessonActive || hiddenClass == null || player.isCreative() || player.isSpectator()
                || RoofEventSystem.isVanillaPlayer(player) || RoofEventSystem.isSamsungPlayer(player)
                || RoofEventSystem.isEventParticipant(player) || ShameEventSystem.isActiveFor(player)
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
            "УРОК: КАК НЕ СТАТЬ ЧАСТЬЮ ТРАВЛИ", (int) Math.max(0L, lessonEndsAt - player.getServer().getTicks())));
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

    public static boolean isProtected(ServerWorld world, BlockPos pos) {
        return schoolBuilt && schoolWorld == world
            && pos.getX() >= origin.getX() - 18 && pos.getX() <= origin.getX() + 18
            && pos.getZ() >= origin.getZ() - 15 && pos.getZ() <= origin.getZ() + 32
            && pos.getY() >= origin.getY() && pos.getY() <= origin.getY() + 22;
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (playerSeen && !schoolBuilt && now >= nextBuildRetryAt) {
            if (buildSchool(server.getOverworld())) saveSchoolTag(server);
            else nextBuildRetryAt = now + 200L;
        }
        if (schoolBuilt && now >= nextUncleMouthSoundAt) {
            playUncleMouthSound(server, now);
            nextUncleMouthSoundAt = now + 65L + server.getOverworld().random.nextInt(75);
        }
        if (schoolBuilt && now >= nextNpcBoundaryCheckAt) {
            enforceNpcCampusBounds();
            nextNpcBoundaryCheckAt = now + 20L;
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
            player.setVelocity(Vec3d.ZERO);
            player.velocityModified = true;
            player.setSprinting(false);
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
        for (VillagerEntity npc : schoolWorld.getEntitiesByClass(VillagerEntity.class,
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
            if (!RoofEventSystem.isVanillaPlayer(player) && !RoofEventSystem.isSamsungPlayer(player)
                    && player.getServerWorld() == schoolWorld
                    && player.getBlockPos().isWithinDistance(hiddenClass, 3.5)) return true;
        }
        return false;
    }

    private static void startLesson(MinecraftServer server, long now) {
        if (lessonStarted || hiddenClass == null || schoolWorld == null) return;
        lessonStarted = true;
        schoolWorld.setBlockState(hiddenClass.down(), Blocks.LODESTONE.getDefaultState(), 3);
        lessonActive = true;
        lessonEndsAt = now + LESSON_LENGTH;
        lessonLineIndex = 0;
        nextLessonLineAt = now;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (RoofEventSystem.isVanillaPlayer(player) || RoofEventSystem.isSamsungPlayer(player)
                    || RoofEventSystem.isEventParticipant(player) || ShameEventSystem.isActiveFor(player)) continue;
            ServerPlayNetworking.send(player, new ShameEventPayload(true,
                "УРОК: КАК НЕ СТАТЬ ЧАСТЬЮ ТРАВЛИ", (int) LESSON_LENGTH));
            player.playSound(SoundEvents.BLOCK_BELL_USE, 1.0F, 1.0F);
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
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
        closeClassDoors();
        server.getPlayerManager().broadcast(Text.literal("В школе начался внеплановый урок.")
            .formatted(Formatting.GOLD), false);
    }

    private static void finishLesson(MinecraftServer server, long now) {
        lessonActive = false;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(player, new ShameEventPayload(false, "", 0));
        }
        restoreParticipants(server);
        openClassDoors();
        server.getPlayerManager().broadcast(Text.literal("Урок окончен.")
            .formatted(Formatting.GRAY), false);
    }

    private static void restoreParticipants(MinecraftServer server) {
        for (UUID id : new HashSet<>(PARTICIPANTS)) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            ReturnPoint point = RETURNS.remove(id);
            if (player != null && point != null && point.world.getServer() != null) {
                player.teleport(point.world, point.pos.x, point.pos.y, point.pos.z, point.yaw, point.pitch);
                player.setVelocity(Vec3d.ZERO);
                player.velocityModified = true;
            }
        }
        PARTICIPANTS.clear();
    }

    private static boolean buildSchool(ServerWorld world) {
        BlockPos spawn = world.getSpawnPos();
        BlockPos base = findLevelGround(world, spawn);
        if (base == null) return false;
        // Keep the school away from the actual spawn point and leave a clear approach.
        BlockPos candidate = base.add(34, 0, 0);
        BlockPos level = findLevelGround(world, candidate);
        if (level == null) return false;
        long dx = (long) level.getX() - spawn.getX();
        long dz = (long) level.getZ() - spawn.getZ();
        if (dx * dx + dz * dz < 28L * 28L) {
            level = findLevelGround(world, spawn.add(80, 0, 0));
            if (level == null) return false;
            dx = (long) level.getX() - spawn.getX();
            dz = (long) level.getZ() - spawn.getZ();
            if (dx * dx + dz * dz < 28L * 28L) return false;
        }
        origin = level.toImmutable();
        schoolWorld = world;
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
        // Prefer a naturally flat site, but remember the nearest dry solid surface as
        // a fallback. The school builds its own continuous floor/platform, so requiring
        // a naturally flat 35x29 clearing can otherwise prevent the school from ever
        // appearing in forests, hills, and most normal survival terrain.
        BlockPos fallback = null;
        for (int r = 0; r <= 48; r += 4) {
            for (int dx = -r; dx <= r; dx += 4) for (int dz = -r; dz <= r; dz += 4) {
                BlockPos top = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    around.add(dx, 0, dz));
                BlockPos floor = top.down();
                if (!world.getBlockState(floor).isSolidBlock(world, floor)
                        || !world.getFluidState(floor).isEmpty()) continue;
                if (fallback == null) fallback = floor.toImmutable();
                boolean flat = true;
                for (int x = -17; x <= 17 && flat; x += 2) for (int z = -14; z <= 14; z += 2) {
                    BlockPos p = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                        floor.add(x, 0, z)).down();
                    if (p.getY() != floor.getY() || !world.getFluidState(p).isEmpty()) {
                        flat = false; break;
                    }
                }
                if (flat) return floor;
            }
        }
        return fallback;
    }

    private static void buildShellAndFloors(ServerWorld w, BlockPos o) {
        // Clear the interior volume first so the rooms are not obstructed by trees or terrain.
        for (int x = -17; x <= 17; x++) for (int z = -14; z <= 14; z++)
            for (int y = 1; y <= 19; y++) w.setBlockState(o.add(x, y, z), Blocks.AIR.getDefaultState(), 3);
        // Footprint 35x29, three storeys, five blocks clear height per storey.
        for (int y : new int[]{0, 6, 12, 18}) {
            for (int x = -17; x <= 17; x++) for (int z = -14; z <= 14; z++)
                w.setBlockState(o.add(x, y, z), y == 0 ? Blocks.POLISHED_ANDESITE.getDefaultState()
                    : Blocks.SMOOTH_STONE.getDefaultState(), 3);
        }
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 6;
            for (int x = -17; x <= 17; x++) for (int z : new int[]{-14, 14}) {
                w.setBlockState(o.add(x, y + 1, z), Blocks.BRICKS.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 2, z), Blocks.BRICKS.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 3, z), Blocks.GLASS_PANE.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 4, z), Blocks.GLASS_PANE.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 5, z), Blocks.BRICKS.getDefaultState(), 3);
            }
            for (int z = -14; z <= 14; z++) for (int x : new int[]{-17, 17}) {
                w.setBlockState(o.add(x, y + 1, z), Blocks.BRICKS.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 2, z), Blocks.GLASS_PANE.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 3, z), Blocks.GLASS_PANE.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 4, z), Blocks.BRICKS.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 5, z), Blocks.BRICKS.getDefaultState(), 3);
            }
            // Corridor partitions and classroom doors.
            for (int z = -12; z <= 12; z++) {
                if (Math.abs(z) == 5) continue;
                w.setBlockState(o.add(0, y + 1, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                w.setBlockState(o.add(0, y + 2, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                w.setBlockState(o.add(0, y + 3, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
            }
            for (int x : new int[]{-11, -5, 5, 11}) {
                for (int z = -12; z <= 12; z++) {
                    if (z >= -2 && z <= 2) continue;
                    w.setBlockState(o.add(x, y + 1, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                    w.setBlockState(o.add(x, y + 2, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                    w.setBlockState(o.add(x, y + 3, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                }
            }
        }
        // Grand entrance, double doors, canopy and front steps.
        for (int x = -4; x <= 4; x++) {
            w.setBlockState(o.add(x, 1, -14), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            w.setBlockState(o.add(x, 2, -15), Blocks.SMOOTH_QUARTZ_SLAB.getDefaultState(), 3);
        }
        w.setBlockState(o.add(-1, 1, -14), Blocks.OAK_DOOR.getDefaultState(), 3);
        w.setBlockState(o.add(-1, 2, -14), Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        w.setBlockState(o.add(0, 1, -14), Blocks.OAK_DOOR.getDefaultState(), 3);
        w.setBlockState(o.add(0, 2, -14), Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        for (int step = 1; step <= 3; step++) for (int x = -3; x <= 3; x++)
            w.setBlockState(o.add(x, 0, -14 - step), Blocks.STONE_BRICK_STAIRS.getDefaultState(), 3);
    }

    private static void buildRoomsAndDetails(ServerWorld w, BlockPos o) {
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 6;
            // Lockers, classroom desks, blackboards, lights and corridor benches.
            for (int x : new int[]{-15, -14, 14, 15}) for (int z = -10; z <= 10; z += 2)
                w.setBlockState(o.add(x, y + 1, z), Blocks.IRON_BLOCK.getDefaultState(), 3);
            for (int x : new int[]{-13, -9, 7, 13}) for (int z : new int[]{-10, -6, 7, 11}) {
                w.setBlockState(o.add(x, y + 1, z), Blocks.OAK_PLANKS.getDefaultState(), 3);
                w.setBlockState(o.add(x, y + 2, z), Blocks.OAK_STAIRS.getDefaultState(), 3);
            }
            for (int x : new int[]{-15, -14, -13}) w.setBlockState(o.add(x, y + 3, -11), Blocks.BLACK_CONCRETE.getDefaultState(), 3);
            // Bathrooms on the rear corner: stalls, sinks and water-free fixtures.
            for (int x = 12; x <= 15; x++) for (int z = 9; z <= 12; z++) {
                if (x == 12 || z == 9) w.setBlockState(o.add(x, y + 1, z), Blocks.WHITE_CONCRETE.getDefaultState(), 3);
                if (x == 13 && z == 10) w.setBlockState(o.add(x, y + 1, z), Blocks.CAULDRON.getDefaultState(), 3);
                if (x == 14 && z == 10) w.setBlockState(o.add(x, y + 1, z), Blocks.IRON_TRAPDOOR.getDefaultState(), 3);
            }
            // Stairwell with alternating landings.
            for (int i = 0; i < 5; i++) {
                w.setBlockState(o.add(-2 + i, y + 1 + i, 8), Blocks.STONE_BRICK_STAIRS.getDefaultState(), 3);
                w.setBlockState(o.add(2 - i, y + 1 + i, 9), Blocks.STONE_BRICK_STAIRS.getDefaultState(), 3);
            }
            w.setBlockState(o.add(0, y + 4, 8), Blocks.LANTERN.getDefaultState(), 3);
        }
        for (int x = -5; x <= 5; x++) {
            w.setBlockState(o.add(x, 1, -13), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            w.setBlockState(o.add(x, 2, -13), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
        }

        // Accessible flat roof: the final stair flight reaches a guarded roof hatch.
        // The hatch is kept clear so players can step out of the stairwell onto the roof.
        for (int x = -1; x <= 1; x++) for (int z = 7; z <= 10; z++) {
            w.setBlockState(o.add(x, 18, z), Blocks.AIR.getDefaultState(), 3);
        }
        for (int x = -16; x <= 16; x++) {
            w.setBlockState(o.add(x, 19, -13), Blocks.STONE_BRICK_WALL.getDefaultState(), 3);
            w.setBlockState(o.add(x, 19, 13), Blocks.STONE_BRICK_WALL.getDefaultState(), 3);
        }
        for (int z = -12; z <= 12; z++) {
            w.setBlockState(o.add(-16, 19, z), Blocks.STONE_BRICK_WALL.getDefaultState(), 3);
            w.setBlockState(o.add(16, 19, z), Blocks.STONE_BRICK_WALL.getDefaultState(), 3);
        }
        w.setBlockState(o.add(0, 19, 8), Blocks.LANTERN.getDefaultState(), 3);
    }

    private static void chooseHiddenClass(ServerWorld w, BlockPos o) {
        int[][] rooms = {{-13,-10},{-13,10},{13,-10},{13,10},{-7,10},{7,-10},{7,10}};
        int[] chosen = rooms[Math.floorMod(w.getSeed(), rooms.length)];
        hiddenClass = o.add(chosen[0], 6, chosen[1]);
        // Build a clear, walkable classroom first; place the complete door after
        // clearing the interior so its lower half is not accidentally erased.
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            w.setBlockState(hiddenClass.add(x, 0, z), Blocks.SMOOTH_STONE.getDefaultState(), 3);
            w.setBlockState(hiddenClass.add(x, 1, z), Blocks.AIR.getDefaultState(), 3);
        }
        w.setBlockState(hiddenClass.add(-2, 1, 0), Blocks.OAK_DOOR.getDefaultState(), 3);
        w.setBlockState(hiddenClass.add(-2, 2, 0),
            Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void buildPlayground(ServerWorld world, BlockPos o) {
        // A small schoolyard playground behind the school, inside the protected campus.
        for (int x = -8; x <= 8; x++) for (int z = 18; z <= 30; z++) {
            world.setBlockState(o.add(x, 0, z), Blocks.GRASS_BLOCK.getDefaultState(), 3);
        }
        for (int x : new int[]{-6, 6}) {
            world.setBlockState(o.add(x, 1, 21), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(x, 2, 21), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(x, 3, 21), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(x, 1, 27), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(x, 2, 27), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(x, 3, 27), Blocks.OAK_FENCE.getDefaultState(), 3);
        }
        for (int z = 21; z <= 27; z++) {
            world.setBlockState(o.add(-6, 4, z), Blocks.OAK_FENCE.getDefaultState(), 3);
            world.setBlockState(o.add(6, 4, z), Blocks.OAK_FENCE.getDefaultState(), 3);
        }
        for (int x = -4; x <= 4; x++) {
            world.setBlockState(o.add(x, 1, 24), Blocks.OAK_SLAB.getDefaultState(), 3);
        }
        world.setBlockState(o.add(-3, 1, 20), Blocks.OAK_FENCE.getDefaultState(), 3);
        world.setBlockState(o.add(3, 1, 20), Blocks.OAK_FENCE.getDefaultState(), 3);
        world.setBlockState(o.add(-3, 2, 20), Blocks.CHAIN.getDefaultState(), 3);
        world.setBlockState(o.add(3, 2, 20), Blocks.CHAIN.getDefaultState(), 3);
    }

    private static void spawnUncle(ServerWorld world, BlockPos o) {
        VillagerEntity uncle = EntityType.VILLAGER.create(world);
        if (uncle == null) return;
        uncle.refreshPositionAndAngles(o.getX() + 0.5, o.getY() + 1, o.getZ() + 24.5, 180.0F, 0.0F);
        uncle.setCustomName(Text.literal("Дядька"));
        uncle.setCustomNameVisible(true);
        uncle.setAiDisabled(true);
        uncle.setInvulnerable(true);
        world.spawnEntity(uncle);
        registerNpc(uncle);
    }

    private static void spawnSchoolPeople(ServerWorld world, BlockPos o) {
        String[] names = {"Анна Волкова", "Максим Орлов", "София Белова", "Даниил Крылов",
            "Ева Миронова", "Илья Соколов", "Мария Лебедева", "Артём Фомин"};
        for (int i = 0; i < names.length; i++) {
            VillagerEntity npc = EntityType.VILLAGER.create(world);
            if (npc == null) continue;
            int floor = i % 3;
            int x = (i % 2 == 0) ? -12 : 12;
            int z = (i / 2) * 5 - 7;
            npc.refreshPositionAndAngles(o.getX() + x + 0.5, o.getY() + floor * 6 + 1,
                o.getZ() + z + 0.5, i * 43.0F, 0.0F);
            npc.setCustomName(Text.literal(names[i]));
            npc.setCustomNameVisible(true);
            npc.setAiDisabled(true);
            world.spawnEntity(npc);
            registerNpc(npc);
        }
        String[] classmates = {"Кирилл Егоров", "Алиса Павлова", "Никита Жуков", "Вера Смирнова"};
        int[][] seats = {{-1,-1},{1,-1},{-1,1},{1,1}};
        for (int i = 0; i < classmates.length; i++) {
            VillagerEntity student = EntityType.VILLAGER.create(world);
            if (student == null) continue;
            student.refreshPositionAndAngles(hiddenClass.getX() + seats[i][0] + 0.5,
                hiddenClass.getY() + 1, hiddenClass.getZ() + seats[i][1] + 0.5, 180, 0);
            student.setCustomName(Text.literal(classmates[i]));
            student.setCustomNameVisible(true);
            student.setAiDisabled(true);
            world.spawnEntity(student);
            registerNpc(student);
        }
        VillagerEntity bob = EntityType.VILLAGER.create(world);
        if (bob != null) {
            bob.refreshPositionAndAngles(hiddenClass.getX() + 2.5, hiddenClass.getY() + 1, hiddenClass.getZ() + 0.5, 180, 0);
            bob.setCustomName(Text.literal("Задира Боб"));
            bob.setCustomNameVisible(true);
            bob.setAiDisabled(true);
            bob.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(ModItems.BULLY_PHONE));
            world.spawnEntity(bob);
            registerNpc(bob);
        }
        VillagerEntity teacher = EntityType.VILLAGER.create(world);
        if (teacher != null) {
            teacher.refreshPositionAndAngles(hiddenClass.getX() + 0.5, hiddenClass.getY() + 1, hiddenClass.getZ() - 1.5, 180, 0);
            teacher.setCustomName(Text.literal("Учительница Елена"));
            teacher.setCustomNameVisible(true);
            teacher.setAiDisabled(true);
            world.spawnEntity(teacher);
            registerNpc(teacher);
        }
    }

    private static void closeClassDoors() {
        if (schoolWorld == null || hiddenClass == null) return;
        schoolWorld.setBlockState(hiddenClass.add(-2, 1, 0), Blocks.IRON_DOOR.getDefaultState(), 3);
        schoolWorld.setBlockState(hiddenClass.add(-2, 2, 0), Blocks.IRON_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void openClassDoors() {
        if (schoolWorld == null || hiddenClass == null) return;
        schoolWorld.setBlockState(hiddenClass.add(-2, 1, 0), Blocks.OAK_DOOR.getDefaultState(), 3);
        schoolWorld.setBlockState(hiddenClass.add(-2, 2, 0), Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private static void saveSchoolTag(MinecraftServer server) {
        if (origin == null || schoolWorld == null) return;
        String tag = SCHOOL_TAG + schoolWorld.getRegistryKey().getValue() + ";" + origin.getX()
            + ";" + origin.getY() + ";" + origin.getZ();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) p.addCommandTag(tag);
    }

    private static boolean loadSchool(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            for (String tag : p.getCommandTags()) {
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
                    int[][] rooms = {{-13,-10},{-13,10},{13,-10},{13,10},{-7,10},{7,-10},{7,10}};
                    int[] chosen = rooms[Math.floorMod(w.getSeed(), rooms.length)];
                    hiddenClass = origin.add(chosen[0], 6, chosen[1]);
                    schoolBuilt = true;
                    lessonStarted = w.getBlockState(hiddenClass.down()).isOf(Blocks.LODESTONE);
                    registerExistingSchoolNpcs();
                    return true;
                } catch (RuntimeException ignored) { }
            }
        }
        return false;
    }

    private static void registerNpc(VillagerEntity npc) {
        NPC_HOMES.put(npc.getUuid(), new NpcHome(schoolWorld, npc.getPos(), npc.getYaw(), npc.getPitch()));
    }

    private static void registerExistingSchoolNpcs() {
        if (schoolWorld == null || origin == null) return;
        Box campus = new Box(origin.getX() - 18, origin.getY(), origin.getZ() - 15,
            origin.getX() + 19, origin.getY() + 21, origin.getZ() + 33);
        for (VillagerEntity villager : schoolWorld.getEntitiesByClass(VillagerEntity.class, campus,
                entity -> entity.hasCustomName())) {
            NPC_HOMES.putIfAbsent(villager.getUuid(),
                new NpcHome(schoolWorld, villager.getPos(), villager.getYaw(), villager.getPitch()));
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
            if (!(entity instanceof VillagerEntity npc)) {
                NPC_HOMES.remove(entry.getKey());
                continue;
            }
            if (npc.getWorld() == schoolWorld && isProtected(schoolWorld, npc.getBlockPos())) continue;
            NpcHome home = entry.getValue();
            npc.teleport(home.world, home.pos.x, home.pos.y, home.pos.z,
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
