package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.StairsBlock;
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
    private static final String SCHOOL_TAG = "outcast_school_v3;";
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
        // Raise the entire campus above the highest terrain point in its footprint.
        // This prevents hills and trees from intersecting the floors and rooms.
        int highestGround = level.getY();
        for (int x = -19; x <= 19; x++) for (int z = -17; z <= 33; z++) {
            BlockPos surface = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                level.add(x, 0, z)).down();
            if (world.getBlockState(surface).isSolidBlock(world, surface)
                    && world.getFluidState(surface).isEmpty()) highestGround = Math.max(highestGround, surface.getY());
        }
        origin = new BlockPos(level.getX(), highestGround + 1, level.getZ());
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
        // Select a dry location near spawn. The final school platform is levelled by
        // the generator, so natural terrain does not need to be perfectly flat.
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int r = 0; r <= 48; r += 8) {
            for (int dx = -r; dx <= r; dx += 8) for (int dz = -r; dz <= r; dz += 8) {
                BlockPos top = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    around.add(dx, 0, dz));
                BlockPos floor = top.down();
                if (!world.getBlockState(floor).isSolidBlock(world, floor)
                        || !world.getFluidState(floor).isEmpty()) continue;
                int score = Math.abs(dx) + Math.abs(dz);
                if (score < bestScore) { best = floor.toImmutable(); bestScore = score; }
            }
        }
        return best;
    }

    private static void prepareCampusTerrain(ServerWorld world, BlockPos o) {
        // Make the campus a genuinely level site instead of leaving hills around or
        // above the building. This also removes trees and terrain that would intersect
        // the classrooms, windows, entrance and playground.
        int targetY = o.getY() - 1;
        for (int x = -20; x <= 20; x++) for (int z = -17; z <= 34; z++) {
            BlockPos column = o.add(x, 0, z);
            int surfaceY = world.getTopPosition(
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column).getY() - 1;
            if (surfaceY > targetY) {
                for (int y = targetY + 1; y <= surfaceY; y++)
                    world.setBlockState(o.add(x, y - o.getY(), z), Blocks.AIR.getDefaultState(), 3);
            } else {
                for (int y = surfaceY + 1; y <= targetY; y++)
                    world.setBlockState(new BlockPos(o.getX() + x, y, o.getZ() + z),
                        Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            }
            world.setBlockState(new BlockPos(o.getX() + x, targetY, o.getZ() + z),
                Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            for (int y = o.getY(); y <= o.getY() + 22; y++)
                world.setBlockState(new BlockPos(o.getX() + x, y, o.getZ() + z),
                    Blocks.AIR.getDefaultState(), 3);
        }
    }

    private static void buildShellAndFloors(ServerWorld w, BlockPos o) {
        // Clear the complete building volume so no terrain or trees remain inside it.
        for (int x = -19; x <= 19; x++) for (int z = -16; z <= 16; z++)
            for (int y = 1; y <= 21; y++) w.setBlockState(o.add(x, y, z), Blocks.AIR.getDefaultState(), 3);

        // Raised, level foundation with light-coloured floors on all three storeys.
        for (int x = -18; x <= 18; x++) for (int z = -15; z <= 15; z++) {
            w.setBlockState(o.add(x, 0, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
            w.setBlockState(o.add(x, -1, z), Blocks.QUARTZ_BLOCK.getDefaultState(), 3);
        }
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

        // Invisible perimeter boundary around the campus.
        for (int y = 0; y <= 4; y++) {
            for (int x = -19; x <= 19; x++) {
                w.setBlockState(o.add(x, y, -16), Blocks.STRUCTURE_VOID.getDefaultState(), 3);
                w.setBlockState(o.add(x, y, 33), Blocks.BARRIER.getDefaultState(), 3);
            }
            for (int z = -16; z <= 33; z++) {
                w.setBlockState(o.add(-19, y, z), Blocks.BARRIER.getDefaultState(), 3);
                w.setBlockState(o.add(19, y, z), Blocks.BARRIER.getDefaultState(), 3);
            }
        }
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

                // Desks, chairs and blackboard, kept clear of the doorway.
                for (int z = minZ + 3; z <= maxZ - 2; z += 3) {
                    int deskX = doorX < 0 ? minX + 3 : maxX - 3;
                    w.setBlockState(o.add(deskX, y + 1, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                    w.setBlockState(o.add(deskX, y + 2, z), Blocks.OAK_TRAPDOOR.getDefaultState(), 3);
                    w.setBlockState(o.add(deskX + (doorX < 0 ? 1 : -1), y + 1, z),
                        Blocks.QUARTZ_STAIRS.getDefaultState(), 3);
                }
                for (int x = minX + 2; x <= maxX - 2; x++)
                    w.setBlockState(o.add(x, y + 3, minZ + 1), Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(), 3);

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
                w.setBlockState(o.add(0, y + 1, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
                w.setBlockState(o.add(0, y + 2, z), Blocks.QUARTZ_SLAB.getDefaultState(), 3);
                w.setBlockState(o.add(-2, y + 4, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
                w.setBlockState(o.add(2, y + 4, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
            }
        }
    }

    private static void chooseHiddenClass(ServerWorld w, BlockPos o) {
        int[][] rooms = {{-9,-6},{9,-6},{-9,6},{9,6}};
        int[] chosen = rooms[Math.floorMod(w.getSeed(), rooms.length)];
        hiddenClass = o.add(chosen[0], 6, chosen[1]);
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
        // Level, light-coloured playground behind the school.
        for (int x = -8; x <= 8; x++) for (int z = 18; z <= 30; z++) {
            world.setBlockState(o.add(x, 0, z), Blocks.SMOOTH_QUARTZ.getDefaultState(), 3);
        }
        for (int x : new int[]{-6, 6}) {
            world.setBlockState(o.add(x, 1, 21), Blocks.QUARTZ_PILLAR.getDefaultState(), 3);
            world.setBlockState(o.add(x, 1, 27), Blocks.QUARTZ_PILLAR.getDefaultState(), 3);
        }
        for (int x = -4; x <= 4; x++)
            world.setBlockState(o.add(x, 1, 24), Blocks.QUARTZ_SLAB.getDefaultState(), 3);
        world.setBlockState(o.add(-3, 1, 20), Blocks.QUARTZ_PILLAR.getDefaultState(), 3);
        world.setBlockState(o.add(3, 1, 20), Blocks.QUARTZ_PILLAR.getDefaultState(), 3);
        world.setBlockState(o.add(-3, 2, 20), Blocks.CHAIN.getDefaultState(), 3);
        world.setBlockState(o.add(3, 2, 20), Blocks.CHAIN.getDefaultState(), 3);
        for (int x = -7; x <= 7; x += 7) for (int z = 19; z <= 29; z += 5)
            world.setBlockState(o.add(x, 4, z), Blocks.SEA_LANTERN.getDefaultState(), 3);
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
            bob.refreshPositionAndAngles(hiddenClass.getX() + 1.5, hiddenClass.getY() + 1, hiddenClass.getZ() + 0.5, 180, 0);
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
        String tag = SCHOOL_TAG + schoolWorld.getRegistryKey().getValue() + ";" + origin.getX()
            + ";" + origin.getY() + ";" + origin.getZ();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) p.addCommandTag(tag);
    }

    private static boolean hasCurrentSchoolTag(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
            for (String tag : player.getCommandTags())
                if (tag.startsWith(SCHOOL_TAG)) return true;
        return false;
    }

    private static boolean loadSchool(MinecraftServer server) {
        // Migrate worlds containing the earlier, broken school layout. Remove only
        // the old generated campus volume and its named school NPCs, then let the
        // current generator rebuild it at the same spawn-side location.
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            for (String tag : new HashSet<>(p.getCommandTags())) {
                String legacyTag = tag.startsWith("outcast_school_v2;") ? "outcast_school_v2;"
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
                                Box oldCampus = new Box(ox - 20, oy, oz - 17, ox + 21, oy + 24, oz + 35);
                                for (VillagerEntity npc : oldWorld.getEntitiesByClass(VillagerEntity.class, oldCampus,
                                        entity -> entity.hasCustomName())) npc.discard();
                                for (int x = -18; x <= 18; x++) for (int z = -15; z <= 15; z++)
                                    for (int y = oy; y <= oy + 22; y++)
                                        oldWorld.setBlockState(new BlockPos(ox + x, y, oz + z),
                                            Blocks.AIR.getDefaultState(), 3);
                                for (int x = -9; x <= 9; x++) for (int z = 17; z <= 31; z++)
                                    for (int y = oy; y <= oy + 5; y++)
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
