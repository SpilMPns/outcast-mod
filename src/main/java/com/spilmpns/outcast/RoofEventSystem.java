package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative rooftop invitation and conversation. Every player's
 * invitation is player-scoped, while the rooftop phone decision is made once
 * by the first player to reach the roof. Bob never initiates combat.
 */
public final class RoofEventSystem {
    private static final long INVITE_AT_WORLD_AGE = 35L * 60L * 20L;
    private static final long PERFORMANCE_LENGTH = 60L * 20L;
    private static final String INVITE_TAG = "outcast_bob_invite_seen";
    private static final String CHOICE_TAG = "outcast_roof_choice_done";
    public static final String SAMSUNG_GROUND_CHOICE_TAG = "outcast_roof_choice_samsung";
    public static final String IPHONE_GROUND_CHOICE_TAG = "outcast_roof_choice_iphone";
    private static final String[] BOB_LINES = {
        "Ха-ха! Ты и правда пришёл. Я думал, ты хотя бы сообщение проигнорируешь.",
        "Не спеши отвечать. Я позвал тебя не ради очередной драки.",
        "Знаешь, у меня есть одна вещь, которой я обычно никому не показываю.",
        "Все думают, что я всегда должен быть главным. Надоело это доказывать.",
        "Но сегодня я привёл кое-кого, кто, по-моему, справится лучше меня.",
        "Не волнуйся, первым я не нападаю. Это вообще не мой стиль.",
        "Сейчас увидишь, почему я так уверен в своём телефоне."
    };
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    private static final Map<UUID, Boolean> CHOICES = new HashMap<>();
    private static final Map<UUID, List<PhoneSlotSnapshot>> PERSONAL_PHONES = new HashMap<>();
    private static UUID choiceLeaderId;
    private static UUID pendingLeaderId;
    private static Boolean globalPhoneChoice;
    private static boolean bobPhoneApplied;
    private static final Set<UUID> PENDING_RECONNECT = new HashSet<>();
    private static final Map<UUID, ReturnPoint> RETURNS = new HashMap<>();
    // Last safe rooftop position, recorded only after a participant physically reaches the roof.
    private static final Map<UUID, ReturnPoint> ROOF_POSITIONS = new HashMap<>();
    private static boolean inviteSent;
    private static boolean orphanFightersChecked;
    private static boolean performanceActive;
    private static boolean choicePhase;
    private static boolean battleActive;
    private static boolean drawPhase;
    private static boolean phoneTransformationStarted;
    private static long drawEndsAt;
    private static UUID iphoneFighterId;
    private static UUID samsungFighterId;
    private static long nextDuelAttackAt;
    private static long iphoneAttackPoseUntil;
    private static long samsungAttackPoseUntil;
    private static boolean nextDuelAttackerIphone = true;
    private static ServerBossBar iphoneBossBar;
    private static ServerBossBar samsungBossBar;
    private static long performanceEndsAt;
    private static long nextLineAt;
    private static int lineIndex;
    private static long nextBobTeleportAt;
    private static int bobLocationIndex;

    private RoofEventSystem() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RoofEventSystem::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(RoofEventSystem::reset);
    }

    public static boolean isEventActive() {
        return performanceActive || battleActive || drawPhase || choicePhase;
    }

    private static void tick(MinecraftServer server) {
        ServerWorld world = server.getOverworld();
        if (!orphanFightersChecked && !isEventActive()
                && SchoolEventSystem.getSchoolWorld() != null) {
            removeOrphanPhoneFighters();
            orphanFightersChecked = true;
        }
        tickBobRoaming(server);
        WorldPhoneChoiceState phoneChoiceState = WorldPhoneChoiceState.get(world);
        Boolean savedWorldChoice = phoneChoiceState.getChoice();
        if (savedWorldChoice != null) {
            // The global outcome survives server restarts and applies to players
            // who join the world after the rooftop event has already finished.
            globalPhoneChoice = savedWorldChoice;
            if (!bobPhoneApplied) bobPhoneApplied = setBobPhone(server, savedWorldChoice);
            return;
        }
        if (phoneChoiceState.hasPendingChoice() && !drawPhase && !choicePhase) {
            restorePendingPhoneChoice(server);
        }
        if (!inviteSent && world.getTime() >= INVITE_AT_WORLD_AGE) {
            inviteSent = true;
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (!player.getCommandTags().contains(INVITE_TAG)) invite(player);
            }
        }

        if (!inviteSent) return;
        if (isEventActive()) enforceRoofPresence(server);
        if (performanceActive) { tickPerformance(server); return; }
        if (battleActive) { tickPhoneBattle(server); return; }
        if (drawPhase) { tickDrawPhase(server); return; }
        if (choicePhase) { tickChoicePhase(server); return; }

        BlockPos roof = SchoolEventSystem.getRoofCenter();
        ServerWorld schoolWorld = SchoolEventSystem.getSchoolWorld();
        if (roof == null || schoolWorld == null) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // Pass the player's actual dimension. Passing schoolWorld here
            // would make coordinates in the Nether/End look like roof coordinates.
            if (!player.getCommandTags().contains(CHOICE_TAG)
                    && isPlayerPhysicallyOnRoof(player)) {
                // Capture the first eligible roof entrant even if another event
                // temporarily delays the cutscene. Do not silently replace them
                // with whichever player happens to be first in the online list.
                if (pendingLeaderId == null) pendingLeaderId = player.getUuid();
                ServerPlayerEntity leader = server.getPlayerManager().getPlayer(pendingLeaderId);
                if (leader != null) beginPerformance(server, schoolWorld, roof, leader);
                return;
            }
        }
    }

    public static void onRespawn(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        if (!PARTICIPANTS.contains(id) || !isEventActive()) return;

        // A participant who dies after reaching the roof returns to their last
        // safe rooftop position. Players who have not reached it yet may still
        // walk there normally.
        ReturnPoint safe = ROOF_POSITIONS.get(id);
        if (safe != null) {
            player.teleport(safe.world(), safe.pos().x, safe.pos().y, safe.pos().z,
                safe.yaw(), safe.pitch());
            player.setVelocity(Vec3d.ZERO);
        }

        if (battleActive) {
            if (iphoneBossBar != null) iphoneBossBar.addPlayer(player);
            if (samsungBossBar != null) samsungBossBar.addPlayer(player);
            sendDuelState(player, true, false,
                phoneHealthPercent(player.getServer(), true),
                phoneHealthPercent(player.getServer(), false),
                "БИТВА ТЕЛЕФОНОВ");
        } else if (drawPhase) {
            sendDuelState(player, false, true, 0, 0, "НИЧЬЯ!");
        } else if (choicePhase) {
            boolean isLeader = id.equals(choiceLeaderId);
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
                isLeader
                    ? "Подойди и подбери один из двух телефонов на крыше. Твой выбор станет общим для всех."
                    : "Ожидай выбора главного игрока. Он должен подобрать один из двух телефонов на крыше."));
        } else if (performanceActive) {
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
                "Боб ждёт всех на крыше школы. Поднимись на крышу и дождись продолжения события."));
        }
    }

    public static void onJoin(ServerPlayerEntity player) {
        if (!isEventActive()) removeOrphanPhoneFighters();
        WorldPhoneChoiceState joinChoiceState = WorldPhoneChoiceState.get(player.getServer().getOverworld());
        Boolean savedWorldChoice = joinChoiceState.getChoice();
        if (savedWorldChoice != null) {
            globalPhoneChoice = savedWorldChoice;
            boolean wasPending = PENDING_RECONNECT.remove(player.getUuid());
            if (wasPending || !player.getCommandTags().contains(CHOICE_TAG)) {
                applyGlobalChoice(player, savedWorldChoice);
                PERSONAL_PHONES.remove(player.getUuid());
                player.sendMessage(Text.literal("Ты получил итоговый телефон по решению главного игрока.")
                    .formatted(Formatting.AQUA), false);
            }
            if (!bobPhoneApplied) bobPhoneApplied = setBobPhone(player.getServer(), savedWorldChoice);
        } else if (joinChoiceState.hasPendingChoice() && !drawPhase && !choicePhase) {
            restorePendingPhoneChoice(player.getServer());
        } else if (globalPhoneChoice != null && PENDING_RECONNECT.remove(player.getUuid())) {
            applyGlobalChoice(player, globalPhoneChoice);
            PERSONAL_PHONES.remove(player.getUuid());
        } else if (!performanceActive && !battleActive && !drawPhase && !choicePhase
                && !WorldPhoneSnapshotState.get(player.getServer().getOverworld())
                    .get(player.getUuid()).isEmpty()) {
            // If the server stopped during the duel before a world choice was
            // committed, restore the exact saved inventory instead of leaving
            // the player permanently without their phone.
            restorePersonalPhone(player);
        }
        if (inviteSent && !player.getCommandTags().contains(INVITE_TAG)) {
            invite(player);
        } else if (player.getCommandTags().contains(INVITE_TAG)
                && !player.getCommandTags().contains(CHOICE_TAG)) {
            // Rehydrate the client-side app tile after reconnect/restart; the persistent
            // command tag proves the invitation was already delivered.
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false, invitationMessage()));
        }
        if (PARTICIPANTS.contains(player.getUuid())
                && (performanceActive || battleActive || drawPhase || choicePhase)) {
            
        }
        if (choicePhase && PARTICIPANTS.contains(player.getUuid())) {
            boolean isLeader = player.getUuid().equals(choiceLeaderId);
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
                isLeader
                    ? "Подойди и подбери один из двух телефонов на крыше. Твой выбор станет общим для всех."
                    : "Ожидай выбора главного игрока. Он должен подобрать один из двух телефонов на крыше."));
        }
        if (PARTICIPANTS.contains(player.getUuid())
                && (performanceActive || battleActive || drawPhase
                    || (choicePhase && !CHOICES.containsKey(player.getUuid())))) {
            holdPlayer(player);
            if (battleActive) {
                if (iphoneBossBar != null) iphoneBossBar.addPlayer(player);
                if (samsungBossBar != null) samsungBossBar.addPlayer(player);
            }
            if (battleActive || drawPhase) sendDuelState(player, battleActive, drawPhase,
                battleActive ? phoneHealthPercent(player.getServer(), true) : 0,
                battleActive ? phoneHealthPercent(player.getServer(), false) : 0,
                drawPhase ? "НИЧЬЯ!" : "БИТВА ТЕЛЕФОНОВ");
        }
    }

    public static void onLeave(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        MinecraftServer server = player.getServer();
        // Keep a disconnected participant and their exact phone snapshot during
        // transformation/choice so reconnecting players receive the same global
        // outcome and their original personal phone data.
        if (id.equals(pendingLeaderId)) pendingLeaderId = null;
        boolean wasLeader = id.equals(choiceLeaderId);
        if (!phoneTransformationStarted && !choicePhase) {
            PARTICIPANTS.remove(id);
            CHOICES.remove(id);
            RETURNS.remove(id);
        }
        if (wasLeader) {
            // Promote a remaining participant in every phase, not only after
            // phone removal. Otherwise a leader leaving during the speech/battle
            // leaves choiceLeaderId null and nobody can submit the final choice.
            choiceLeaderId = null;
            if (server != null) {
                for (ServerPlayerEntity candidate : server.getPlayerManager().getPlayerList()) {
                    if (PARTICIPANTS.contains(candidate.getUuid())) {
                        choiceLeaderId = candidate.getUuid();
                        if (choicePhase) {
                            ServerPlayNetworking.send(candidate, new BobInvitePayload(true, false,
                                "Главный игрок отключился. Теперь подбери один из двух телефонов на крыше — твой выбор станет общим."));
                            candidate.sendMessage(Text.literal("Главный игрок отключился. Теперь подбери один из двух телефонов на крыше.")
                                .formatted(Formatting.GOLD, Formatting.BOLD), false);
                        }
                        break;
                    }
                }
            }
        }
        if (iphoneBossBar != null) iphoneBossBar.removePlayer(player);
        if (samsungBossBar != null) samsungBossBar.removePlayer(player);
        // Disconnect callbacks can run while the player is being detached.
        // Never dereference a missing server just to close the shared choice phase.
        if (server != null && choicePhase && CHOICES.keySet().containsAll(PARTICIPANTS)
                && !hasPendingPlayers(server)) {
            finishChoice(server);
        }
    }

    private static String invitationMessage() {
        return "Боб: «Я хочу тебе кое в чём признаться. Не подумай, что это очередная подстава. Есть одна вещь, которую я давно хотел показать. Встретимся на крыше школы».";
    }

    private static void invite(ServerPlayerEntity player) {
        player.addCommandTag(INVITE_TAG);
        ServerPlayNetworking.send(player, new BobInvitePayload(true, false, invitationMessage()));
        player.sendMessage(Text.literal("На телефон пришло уведомление от Боба.")
            .formatted(Formatting.GOLD), false);
    }

    private static void beginPerformance(MinecraftServer server, ServerWorld world, BlockPos roof,
                                         ServerPlayerEntity leader) {
        if (performanceActive || WorldPhoneChoiceState.get(server.getOverworld()).getChoice() != null
                || !isPlayerPhysicallyOnRoof(leader)) return;
        // The rooftop scene is global: every online player must receive the
        // complete one-minute speech, not a late choice screen. Wait until
        // already-running private plaza/classroom scenes have released their
        // participants before registering the full group for the rooftop event.
        // Wait for the entire plaza queue, not just its currently active player.
        // Otherwise a queued participant could be registered for the roof and then
        // pulled into the plaza as soon as the previous participant finishes.
        if (SchoolEventSystem.isLessonActive() || ShameEventSystem.hasPendingOrActiveEvent()) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // Do not interrupt a player halfway through another OUTCAST scene:
            // harassment, curling, theft knockdown, village punishment, school,
            // or plaza. The rooftop cutscene starts only when everyone is free.
            if (SchoolEventSystem.isLocked(player)
                    || OutcastMod.hasActiveSession(player)
                    || OutcastMod.isCurled(player)
                    || TheftSystem.isKnockedDown(player)
                    || VillageOutrageSystem.isPunishing(player.getUuid())) return;
        }
        // Never start the cutscene without its single named Bob entity.
        // If his chunk/entity is not available yet, the roof trigger retries on the next tick.
        SchoolNpcEntity bob = findBob(world);
        if (bob == null) return;
        if (!SchoolEventSystem.teleportNpcSafely(bob, world,
                new Vec3d(roof.getX() + 0.5, roof.getY(), roof.getZ() + 2.5),
                bob.getYaw(), bob.getPitch())) {
            OutcastMod.LOGGER.warn("Could not find a collision-free rooftop position for Bob; delaying the scene.");
            return;
        }
        performanceActive = true;
        // A previous harassment/curl packet can leave the client-side camera and
        // movement lock active even after its server event has ended. Explicitly
        // synchronize every participant before the rooftop cutscene begins.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!player.getCommandTags().contains(CHOICE_TAG) && !isBusyWithOtherEvent(player)) {
                OutcastMod.releasePlayerControlsForStoryScene(player);
            }
        }
        pendingLeaderId = null;
        choicePhase = false;
        performanceEndsAt = server.getTicks() + PERFORMANCE_LENGTH;
        nextLineAt = server.getTicks();
        lineIndex = 0;
        PARTICIPANTS.clear();
        CHOICES.clear();
        PERSONAL_PHONES.clear();
        choiceLeaderId = leader.getUuid();
        globalPhoneChoice = null;
        RETURNS.clear();
        ROOF_POSITIONS.clear();

        bob.setAiDisabled(true);

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            addPerformanceParticipant(server, player);
        }
        server.getPlayerManager().broadcast(Text.literal("Боб ждёт всех на крыше школы.")
            .formatted(Formatting.DARK_RED, Formatting.BOLD), false);
    }

    private static void addPerformanceParticipant(MinecraftServer server, ServerPlayerEntity player) {
        UUID id = player.getUuid();
        if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(id)
                || isBusyWithOtherEvent(player)) return;
        RETURNS.putIfAbsent(id, new ReturnPoint(player.getServerWorld(), player.getPos(),
            player.getYaw(), player.getPitch()));
        PARTICIPANTS.add(id);
        if (choiceLeaderId == null) choiceLeaderId = id;

        // Late participants must receive the same stale-lock cleanup as the
        // players present when the cutscene was first started.
        OutcastMod.releasePlayerControlsForStoryScene(player);
        holdPlayer(player);
        ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
            "Боб: «Ха-ха, ты действительно пришёл. Подожди минуту — я кое-кого тебе покажу»."));
    }

    private static void tickBobRoaming(MinecraftServer server) {
        if (performanceActive || battleActive || drawPhase || choicePhase
                || server.getTicks() < nextBobTeleportAt) return;
        ServerWorld schoolWorld = SchoolEventSystem.getSchoolWorld();
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        if (schoolWorld == null || roof == null) return;
        SchoolNpcEntity bob = findBob(schoolWorld);
        if (bob == null) return;
        BlockPos origin = roof.add(0, -19, 0);
        int[][] stops = {
            {-12, 1, -7},
            {12, 7, -2},
            {-12, 13, 3},
            {12, 13, 8}
        };
        int[] stop = stops[bobLocationIndex++ % stops.length];
        Vec3d preferred = new Vec3d(origin.getX() + stop[0] + 0.5,
            origin.getY() + stop[1], origin.getZ() + stop[2] + 0.5);
        if (!SchoolEventSystem.teleportNpcSafely(bob, schoolWorld, preferred,
                bob.getYaw(), bob.getPitch())) {
            OutcastMod.LOGGER.warn("Could not find a collision-free roaming position for Bob.");
            nextBobTeleportAt = server.getTicks() + 10L * 20L;
            return;
        }
        nextBobTeleportAt = server.getTicks() + 50L * 20L;
    }

    private static SchoolNpcEntity findBob(ServerWorld world) {
        return world.getEntitiesByClass(SchoolNpcEntity.class,
            new Box(SchoolEventSystem.getRoofCenter()).expand(160.0),
            entity -> entity.hasCustomName()
                && entity.getCustomName().getString().equals("Задира Боб"))
            .stream().findFirst().orElse(null);
    }

    private static void tickPerformance(MinecraftServer server) {
        // The speech and its timer only advance while at least one participant
        // is physically standing on the school roof. This prevents Bob from
        // talking to an empty roof after the initiating player disconnects.
        if (!hasParticipantPhysicallyOnRoof(server)) {
            performanceEndsAt++;
            nextLineAt++;
            return;
        }
        // Players already in another private scene join after it ends. Never
        // pull them out of the plaza or classroom event midway through.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!player.getCommandTags().contains(CHOICE_TAG) && !PARTICIPANTS.contains(player.getUuid())) {
                addPerformanceParticipant(server, player);
            }
        }
        if (server.getTicks() >= performanceEndsAt) {
            startPhoneBattle(server);
            return;
        }

        ServerWorld schoolWorld = SchoolEventSystem.getSchoolWorld();
        SchoolNpcEntity bob = schoolWorld == null ? null : findBob(schoolWorld);
        ServerPlayerEntity conversationTarget = server.getPlayerManager().getPlayer(choiceLeaderId);
        if (conversationTarget == null || !isPlayerPhysicallyOnRoof(conversationTarget)) {
            conversationTarget = findRoofParticipant(server);
        }
        if (bob != null && conversationTarget != null) {
            bob.lookAtEntity(conversationTarget, 360.0F, 360.0F);
        }

        if (server.getTicks() >= nextLineAt && lineIndex < BOB_LINES.length) {
            Text line = Text.literal("[Задира Боб] " + BOB_LINES[lineIndex])
                .formatted(Formatting.RED);
            for (UUID id : PARTICIPANTS) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
                if (player != null && isPlayerPhysicallyOnRoof(player)) {
                    holdPlayer(player);
                    player.sendMessage(line, false);
                }
            }
            lineIndex++;
            nextLineAt = server.getTicks() + 8L * 20L;
        }
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player != null) holdPlayer(player);
        }
    }

    /**
     * Starts a server-timed duel after Bob's speech. Health is authoritative on
     * the server and mirrored to every participant; both phones reach zero
     * from the server and mirrored to every participant. The match ends in
     * a draw when either actor is defeated or unexpectedly disappears.
     */
    private static void startPhoneBattle(MinecraftServer server) {
        performanceActive = false;
        battleActive = true;
        drawPhase = false;
        phoneTransformationStarted = false;
        clearBossBars();
        ServerWorld schoolWorld = SchoolEventSystem.getSchoolWorld();
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        if (schoolWorld == null || roof == null || !spawnPhoneFighters(server, schoolWorld, roof)) {
            // Do not strand everyone on the roof if entity creation is rejected
            // (for example, because the school world is temporarily unavailable).
            // Continue through the normal draw and choice phases instead.
            OutcastMod.LOGGER.error("Could not spawn both phone fighters for the rooftop duel; skipping to draw result");
            battleActive = false;
            drawPhase = true;
            drawEndsAt = server.getTicks() + 5L * 20L;
            if (schoolWorld != null && roof != null) {
                spawnGroundChoicePhones(schoolWorld, null, null, roof);
                WorldPhoneChoiceState.get(server.getOverworld()).beginPendingChoice();
            }
            removePhoneFighters(server);
            clearBossBars();
            for (UUID id : PARTICIPANTS) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
                if (player == null) continue;
                sendDuelState(player, false, true, 0, 0, "НИЧЬЯ!");
                player.sendMessage(Text.literal("НИЧЬЯ!")
                    .formatted(Formatting.GOLD, Formatting.BOLD), false);
            }
            return;
        }
        // Only remove personal phones after both shared fighters have spawned.
        // If entity creation fails, preserve everyone's phone instead of consuming
        // it without the promised transformation.
        phoneTransformationStarted = true;
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player != null) PERSONAL_PHONES.put(id, removePersonalPhone(player));
        }
        // spawnPhoneFighters clears stale actors and their previous attack timer.
        // Set the first strike only after spawning, otherwise it would fire immediately.
        nextDuelAttackAt = server.getTicks() + 30L;
        iphoneBossBar = new ServerBossBar(Text.literal("iPhone 17"),
            BossBar.Color.RED, BossBar.Style.PROGRESS);
        samsungBossBar = new ServerBossBar(Text.literal("Samsung Galaxy S7 Edge Olympic Games Limited Edition"),
            BossBar.Color.BLUE, BossBar.Style.PROGRESS);
        iphoneBossBar.setPercent(1.0F);
        samsungBossBar.setPercent(1.0F);
        iphoneBossBar.setVisible(true);
        samsungBossBar.setVisible(true);
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null) continue;
            holdPlayer(player);
            iphoneBossBar.addPlayer(player);
            samsungBossBar.addPlayer(player);
            sendDuelState(player, true, false, 100, 100,
                "Боб: «Даже мой телефон тебя отпинает!»");
            OutcastMod.showVanillaTitle(player,
                Text.literal("БИТВА ТЕЛЕФОНОВ").formatted(Formatting.GOLD, Formatting.BOLD),
                70);
            player.sendMessage(Text.literal("Боб: «Даже мой телефон тебя отпинает!»")
                .formatted(Formatting.RED, Formatting.BOLD), false);
        }
    }

    private static List<PhoneSlotSnapshot> removePersonalPhone(ServerPlayerEntity player) {
        List<PhoneSlotSnapshot> saved = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (!stack.isOf(ModItems.PHONE)) continue;
            saved.add(new PhoneSlotSnapshot(slot, stack.copy()));
            player.getInventory().setStack(slot, ItemStack.EMPTY);
        }
        // A missing item should not prevent the story from completing, but keep a
        // fallback Samsung in the player's selected slot for the Samsung outcome.
        if (saved.isEmpty()) {
            saved.add(new PhoneSlotSnapshot(player.getInventory().selectedSlot,
                new ItemStack(ModItems.PHONE)));
        }
        player.getInventory().markDirty();
        List<WorldPhoneSnapshotState.Snapshot> durable = new ArrayList<>();
        for (PhoneSlotSnapshot snapshot : saved) {
            durable.add(new WorldPhoneSnapshotState.Snapshot(snapshot.slot(), snapshot.stack()));
        }
        WorldPhoneSnapshotState.get(player.getServer().getOverworld()).save(player.getUuid(), durable);
        return saved;
    }

    private static void restorePersonalPhone(ServerPlayerEntity player) {
        List<PhoneSlotSnapshot> saved = PERSONAL_PHONES.get(player.getUuid());
        if (saved == null || saved.isEmpty()) {
            List<WorldPhoneSnapshotState.Snapshot> durable =
                WorldPhoneSnapshotState.get(player.getServer().getOverworld()).get(player.getUuid());
            if (!durable.isEmpty()) {
                saved = new ArrayList<>();
                for (WorldPhoneSnapshotState.Snapshot snapshot : durable) {
                    saved.add(new PhoneSlotSnapshot(snapshot.slot(), snapshot.stack()));
                }
            }
        }
        if (saved == null || saved.isEmpty()) {
            boolean alreadyHasPhone = false;
            for (int slot = 0; slot < player.getInventory().size(); slot++) {
                if (player.getInventory().getStack(slot).isOf(ModItems.PHONE)) {
                    alreadyHasPhone = true;
                    break;
                }
            }
            if (!alreadyHasPhone) player.giveItemStack(new ItemStack(ModItems.PHONE));
            player.getInventory().markDirty();
            return;
        }
        for (PhoneSlotSnapshot snapshot : saved) {
            ItemStack copy = snapshot.stack().copy();
            int slot = snapshot.slot();
            if (slot >= 0 && slot < player.getInventory().size()
                    && player.getInventory().getStack(slot).isEmpty()) {
                player.getInventory().setStack(slot, copy);
            } else if (!player.getInventory().insertStack(copy)) {
                player.dropItem(copy, false);
            }
        }
        player.getInventory().markDirty();
        PERSONAL_PHONES.remove(player.getUuid());
        WorldPhoneSnapshotState.get(player.getServer().getOverworld()).remove(player.getUuid());
    }

    private static void giveIPhone(ServerPlayerEntity player) {
        boolean hasIPhone = false;
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isOf(ModItems.PHONE)) {
                player.getInventory().setStack(slot, ItemStack.EMPTY);
            } else if (stack.isOf(ModItems.BULLY_PHONE)) {
                if (hasIPhone) player.getInventory().setStack(slot, ItemStack.EMPTY);
                hasIPhone = true;
            }
        }
        if (!hasIPhone) player.giveItemStack(new ItemStack(ModItems.BULLY_PHONE));
        player.getInventory().markDirty();
    }

    private static boolean setBobPhone(MinecraftServer server, boolean bobGetsSamsung) {
        ServerWorld world = SchoolEventSystem.getSchoolWorld();
        if (world == null) return false;
        SchoolNpcEntity bob = findBob(world);
        if (bob == null) return false;
        bob.setStackInHand(Hand.MAIN_HAND,
            new ItemStack(bobGetsSamsung ? ModItems.PHONE : ModItems.BULLY_PHONE));
        return true;
    }

    private static void tickPhoneBattle(MinecraftServer server) {
        // Players who finish another private event during the duel are enrolled
        // before the next update, so the global scene remains consistent.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(id)
                    || isBusyWithOtherEvent(player)) continue;
            RETURNS.putIfAbsent(id, new ReturnPoint(player.getServerWorld(), player.getPos(),
                player.getYaw(), player.getPitch()));
            PARTICIPANTS.add(id);
            
            PERSONAL_PHONES.put(id, removePersonalPhone(player));
            holdPlayer(player);
            if (iphoneBossBar != null) iphoneBossBar.addPlayer(player);
            if (samsungBossBar != null) samsungBossBar.addPlayer(player);
            sendDuelState(player, true, false,
                phoneHealthPercent(server, true), phoneHealthPercent(server, false),
                "БИТВА ТЕЛЕФОНОВ");
        }

        ServerWorld schoolWorld = SchoolEventSystem.getSchoolWorld();
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        VillagerEntity iphone = getPhoneFighter(schoolWorld, iphoneFighterId);
        VillagerEntity samsung = getPhoneFighter(schoolWorld, samsungFighterId);

        if (iphone != null && samsung != null && iphone.isAlive() && samsung.isAlive()) {
            // Keep the visible attack pose active long enough for clients to render
            // the swing; the entities have vanilla AI disabled, so this is scripted.
            iphone.setAttacking(server.getTicks() < iphoneAttackPoseUntil);
            samsung.setAttacking(server.getTicks() < samsungAttackPoseUntil);

            // The fighters close the distance themselves. Damage is only applied
            // when the two entities actually reach melee range, not on a timer
            // from opposite ends of the roof.
            movePhoneFighterToward(iphone, samsung);
            movePhoneFighterToward(samsung, iphone);

            if (server.getTicks() >= nextDuelAttackAt
                    && iphone.squaredDistanceTo(samsung) <= 4.0) {
                // One fighter attacks per turn. The next fighter waits for the
                // following beat, so the duel reads as an exchange rather than
                // two simultaneous swings.
                boolean iphoneHit;
                boolean samsungHit;
                if (nextDuelAttackerIphone) {
                    iphoneHit = strikePhoneFighter(iphone, samsung, schoolWorld);
                    samsungHit = false;
                } else {
                    iphoneHit = false;
                    samsungHit = strikePhoneFighter(samsung, iphone, schoolWorld);
                }
                nextDuelAttackerIphone = !nextDuelAttackerIphone;
                nextDuelAttackAt = server.getTicks() + 12L;
                if (iphoneHit || samsungHit) {
                    int iphoneHealth = phoneHealthPercent(iphone);
                    int samsungHealth = phoneHealthPercent(samsung);
                    if (iphoneBossBar != null) iphoneBossBar.setPercent(iphoneHealth / 100.0F);
                    if (samsungBossBar != null) samsungBossBar.setPercent(samsungHealth / 100.0F);
                    for (UUID id : PARTICIPANTS) {
                        ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
                        if (player != null) {
                            holdPlayer(player);
                            sendDuelState(player, true, false, iphoneHealth, samsungHealth,
                                nextDuelAttackerIphone
                                    ? "iPhone 17 атаковал!"
                                    : "Samsung атаковал!");
                        }
                    }
                }
            }
        }

        // Keep every participant on the roof every server tick, independently
        // of the slower attack animation cadence.
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            
        }

        int iphoneHealth = phoneHealthPercent(iphone);
        int samsungHealth = phoneHealthPercent(samsung);
        // The result is a draw when either fighter is defeated or disappears.
        // Requiring both health values to reach zero could leave the event stuck
        // forever if one entity is unloaded, externally removed, or takes a
        // different amount of damage.
        if (iphoneHealth > 0 && samsungHealth > 0) return;

        battleActive = false;
        drawPhase = true;
        drawEndsAt = server.getTicks() + 5L * 20L;
        if (schoolWorld != null && roof != null) {
            spawnGroundChoicePhones(schoolWorld, iphone, samsung, roof);
            WorldPhoneChoiceState.get(server.getOverworld()).beginPendingChoice();
        }
        removePhoneFighters(server);
        clearBossBars();
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null) continue;
            sendDuelState(player, false, true, 0, 0, "НИЧЬЯ!");
            player.sendMessage(Text.literal("НИЧЬЯ!")
                .formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
    }

    private static void movePhoneFighterToward(VillagerEntity fighter, VillagerEntity target) {
        double dx = target.getX() - fighter.getX();
        double dz = target.getZ() - fighter.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= 2.0) {
            fighter.setVelocity(0.0, fighter.getVelocity().y, 0.0);
            return;
        }

        // These are scripted fighters with vanilla AI disabled. Move them
        // explicitly on the server instead of relying on MobEntity navigation.
        double speed = 0.12;
        double step = Math.min(speed, distance - 1.65);
        double moveX = dx / distance * step;
        double moveZ = dz / distance * step;
        fighter.setPosition(fighter.getX() + moveX, fighter.getY(), fighter.getZ() + moveZ);
        fighter.setVelocity(0.0, fighter.getVelocity().y, 0.0);
        fighter.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        fighter.setBodyYaw(fighter.getYaw());
        fighter.setHeadYaw(fighter.getYaw());
        fighter.velocityModified = true;
    }

    private static boolean strikePhoneFighter(VillagerEntity attacker, VillagerEntity target,
                                               ServerWorld world) {
        if (!attacker.isAlive() || !target.isAlive()) return false;
        double dx = target.getX() - attacker.getX();
        double dz = target.getZ() - attacker.getZ();
        if (dx * dx + dz * dz > 4.0) return false;
        // Face the opponent and trigger both the normal hand-swing packet and
        // the mob attacking state. The latter is needed because these fighters
        // use a player-shaped model rather than the villager's stock renderer.
        attacker.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        attacker.setBodyYaw(attacker.getYaw());
        attacker.setHeadYaw(attacker.getYaw());
        attacker.swingHand(Hand.MAIN_HAND);
        attacker.setAttacking(true);
        long poseUntil = world.getServer().getTicks() + 8L;
        if ("iPhone 17".equals(attacker.getCustomName().getString())) {
            iphoneAttackPoseUntil = poseUntil;
        } else {
            samsungAttackPoseUntil = poseUntil;
        }

        // Add a short forward lunge and a visible recoil to make each exchange
        // readable even if a renderer does not animate the hand-swing state.
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.001) {
            attacker.setPosition(attacker.getX() + dx / distance * 0.22,
                attacker.getY(), attacker.getZ() + dz / distance * 0.22);
            target.setVelocity(-dx / distance * 0.20, 0.06,
                -dz / distance * 0.20);
            target.velocityModified = true;
        }

        target.setInvulnerable(false);
        boolean hit = target.damage(world.getDamageSources().mobAttack(attacker), 1.0F);
        target.setInvulnerable(true);
        return hit;
    }

    private static boolean spawnPhoneFighters(MinecraftServer server, ServerWorld world, BlockPos roof) {
        removePhoneFighters(server);
        VillagerEntity iphone = EntityType.VILLAGER.create(world);
        VillagerEntity samsung = EntityType.VILLAGER.create(world);
        if (iphone == null || samsung == null) {
            if (iphone != null) iphone.discard();
            if (samsung != null) samsung.discard();
            return false;
        }

        configurePhoneFighter(iphone, "iPhone 17",
            roof.getX() - 3.5, roof.getY() + 0.2, roof.getZ() + 0.5, -90.0F);
        configurePhoneFighter(samsung, "Samsung Galaxy S7 Edge Olympic Games Limited Edition",
            roof.getX() + 3.5, roof.getY() + 0.2, roof.getZ() + 0.5, 90.0F);
        if (!world.spawnEntity(iphone) || !world.spawnEntity(samsung)) {
            iphone.discard();
            samsung.discard();
            return false;
        }
        iphoneFighterId = iphone.getUuid();
        samsungFighterId = samsung.getUuid();
        nextDuelAttackerIphone = true;
        return true;
    }

    private static void configurePhoneFighter(VillagerEntity fighter, String name,
                                               double x, double y, double z, float yaw) {
        fighter.refreshPositionAndAngles(x, y, z, yaw, 0.0F);
        fighter.setCustomName(Text.literal(name));
        fighter.setCustomNameVisible(false);
        fighter.setAiDisabled(true);
        fighter.setInvulnerable(true);
        fighter.setSilent(true);
        fighter.setHealth(20.0F);
        fighter.setAttacking(false);
        fighter.setVelocity(Vec3d.ZERO);
    }

    private static VillagerEntity getPhoneFighter(ServerWorld world, UUID id) {
        if (world == null || id == null) return null;
        Entity entity = world.getEntity(id);
        return entity instanceof VillagerEntity villager ? villager : null;
    }

    private static int phoneHealthPercent(VillagerEntity fighter) {
        if (fighter == null || !fighter.isAlive()) return 0;
        return Math.max(0, Math.min(100, Math.round(fighter.getHealth() * 5.0F)));
    }

    private static int phoneHealthPercent(MinecraftServer server, boolean iphone) {
        return phoneHealthPercent(getPhoneFighter(SchoolEventSystem.getSchoolWorld(),
            iphone ? iphoneFighterId : samsungFighterId));
    }

    /**
     * A hard server crash can bypass SERVER_STOPPING and leave persistent phone
     * fighters in the school. They are only valid during an active duel.
     */
    private static void removeOrphanPhoneFighters() {
        ServerWorld world = SchoolEventSystem.getSchoolWorld();
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        if (world == null || roof == null) return;
        Box area = new Box(roof).expand(32.0, 12.0, 32.0);
        for (VillagerEntity fighter : world.getEntitiesByClass(VillagerEntity.class, area,
                entity -> entity.hasCustomName()
                    && (entity.getCustomName().getString().equals("iPhone 17")
                        || entity.getCustomName().getString().equals(
                            "Samsung Galaxy S7 Edge Olympic Games Limited Edition")))) {
            fighter.discard();
        }
        iphoneFighterId = null;
        samsungFighterId = null;
    }

    private static void removePhoneFighters(MinecraftServer server) {
        if (server != null) {
            for (ServerWorld world : server.getWorlds()) {
                Entity iphone = iphoneFighterId == null ? null : world.getEntity(iphoneFighterId);
                Entity samsung = samsungFighterId == null ? null : world.getEntity(samsungFighterId);
                if (iphone != null) iphone.discard();
                if (samsung != null) samsung.discard();
            }
        }
        iphoneFighterId = null;
        samsungFighterId = null;
        nextDuelAttackAt = 0L;
        iphoneAttackPoseUntil = 0L;
        samsungAttackPoseUntil = 0L;
        nextDuelAttackerIphone = true;
    }

    private static void tickDrawPhase(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(id)
                    || isBusyWithOtherEvent(player)) continue;
            RETURNS.putIfAbsent(id, new ReturnPoint(player.getServerWorld(), player.getPos(),
                player.getYaw(), player.getPitch()));
            PARTICIPANTS.add(id);
            if (choiceLeaderId == null) choiceLeaderId = id;
            
            if (phoneTransformationStarted) PERSONAL_PHONES.put(id, removePersonalPhone(player));
            holdPlayer(player);
            sendDuelState(player, false, true, 0, 0, "НИЧЬЯ!");
        }
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player != null) holdPlayer(player);
        }
        if (server.getTicks() < drawEndsAt) return;
        drawPhase = false;
        removePhoneFighters(server);
        choicePhase = true;
        if (choiceLeaderId == null && !PARTICIPANTS.isEmpty()) choiceLeaderId = PARTICIPANTS.iterator().next();
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null) continue;
            sendDuelState(player, false, false, 0, 0, "");
            boolean isLeader = id.equals(choiceLeaderId);
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
                isLeader
                    ? "Подойди и подбери один из двух телефонов на крыше. Твой выбор станет общим для всех."
                    : "Ожидай выбора главного игрока. Он должен подобрать один из двух телефонов на крыше."));
            player.sendMessage(Text.literal(isLeader
                ? "НИЧЬЯ! Подойди и подбери на крыше iPhone 17 или Samsung. Какой телефон подберёшь — тот и выберут все."
                : "НИЧЬЯ! Ожидай: главный игрок должен подобрать один из двух телефонов.")
                .formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
    }

    private static void sendDuelState(ServerPlayerEntity player, boolean active, boolean draw,
                                      int iphoneHealth, int samsungHealth, String message) {
        ServerPlayNetworking.send(player, new PhoneDuelPayload(active, draw,
            iphoneHealth, samsungHealth, message));
    }

    private static void tickChoicePhase(MinecraftServer server) {
        // A leader can disconnect before or during the choice phase. If no
        // replacement was online at that instant, appoint the first participant
        // who is online now so the world cannot become permanently undecidable.
        if (choiceLeaderId == null) {
            for (UUID id : PARTICIPANTS) {
                if (server.getPlayerManager().getPlayer(id) != null) {
                    choiceLeaderId = id;
                    ServerPlayerEntity promoted = server.getPlayerManager().getPlayer(id);
                    ServerPlayNetworking.send(promoted, new BobInvitePayload(true, false,
                        "Теперь ты главный игрок. Подбери один из двух телефонов на крыше, чтобы выбрать за всех."));
                    break;
                }
            }
        }
        // Late participants are added after their independent plaza/classroom
        // scene. They receive the choice directly and cannot be left behind.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(id)
                    || isBusyWithOtherEvent(player)) continue;
            RETURNS.putIfAbsent(id, new ReturnPoint(player.getServerWorld(), player.getPos(),
                player.getYaw(), player.getPitch()));
            PARTICIPANTS.add(id);
            if (choiceLeaderId == null) choiceLeaderId = id;
            
            if (phoneTransformationStarted) PERSONAL_PHONES.put(id, removePersonalPhone(player));
            holdPlayer(player);
            boolean isLeader = id.equals(choiceLeaderId);
            ServerPlayNetworking.send(player, new BobInvitePayload(true, false,
                isLeader
                    ? "Подойди и подбери один из двух телефонов на крыше. Твой выбор станет общим для всех."
                    : "Ожидай выбора главного игрока. Он должен подобрать один из двух телефонов на крыше."));
            player.sendMessage(Text.literal(isLeader
                ? "Подбери на крыше iPhone 17 или Samsung. Твой выбор станет общим для всех."
                : "Ожидай: главный игрок должен подобрать один из двух телефонов.")
                .formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        // A player is released as soon as they make their own choice. Other
        // participants remain held until they choose, matching the per-player
        // exit rule and preventing one player's decision from trapping another.
        for (UUID id : PARTICIPANTS) {
            if (CHOICES.containsKey(id)) continue;
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player != null) holdPlayer(player);
        }
        if (CHOICES.keySet().containsAll(PARTICIPANTS) && !hasPendingPlayers(server)) {
            finishChoice(server);
        }
    }

    private static boolean hasPendingPlayers(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(player.getUuid())) continue;
            if (isBusyWithOtherEvent(player)) return true;
        }
        return false;
    }

    /**
     * A rooftop scene must not pull a player out of an already-running private
     * OUTCAST sequence. Recheck this for late joiners in every phase, not only
     * when the global cutscene first starts.
     */
    private static boolean isBusyWithOtherEvent(ServerPlayerEntity player) {
        return ShameEventSystem.isActiveFor(player)
            || SchoolEventSystem.isLocked(player)
            || OutcastMod.hasActiveSession(player)
            || OutcastMod.isCurled(player)
            || TheftSystem.isKnockedDown(player)
            || VillageOutrageSystem.isPunishing(player.getUuid());
    }

    // Players must walk to the roof themselves. Once they physically arrive, remember
    // their latest safe roof position and return them there if they try the stairs or jump off.
    private static void enforceRoofPresence(MinecraftServer server) {
        ServerWorld roofWorld = SchoolEventSystem.getSchoolWorld();
        if (roofWorld == null || SchoolEventSystem.getRoofCenter() == null) return;
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player == null) continue;
            if (isPlayerPhysicallyOnRoof(player)) {
                ROOF_POSITIONS.put(id, new ReturnPoint(roofWorld, player.getPos(),
                    player.getYaw(), player.getPitch()));
                continue;
            }
            ReturnPoint safe = ROOF_POSITIONS.get(id);
            // Participants who have not reached the roof yet remain free to walk there.
            if (safe == null) continue;
            player.teleport(safe.world(), safe.pos().x, safe.pos().y, safe.pos().z,
                safe.yaw(), safe.pitch());
            player.setVelocity(Vec3d.ZERO);
        }
    }

    private static boolean isPlayerPhysicallyOnRoof(ServerPlayerEntity player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        ServerWorld roofWorld = SchoolEventSystem.getSchoolWorld();
        // Use the player's actual feet position and roof bounds. Requiring isOnGround
        // or a full solid support block incorrectly rejects slabs, trapdoors, jumps,
        // and brief server/client ground-state differences, freezing the dialogue timer.
        return roofWorld != null && player.getServerWorld() == roofWorld
            && SchoolEventSystem.isOnRoof(roofWorld, player.getBlockPos());
    }

    private static boolean hasParticipantPhysicallyOnRoof(MinecraftServer server) {
        return findRoofParticipant(server) != null;
    }

    private static ServerPlayerEntity findRoofParticipant(MinecraftServer server) {
        for (UUID id : PARTICIPANTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (isPlayerPhysicallyOnRoof(player)) return player;
        }
        return null;
    }

    private static void holdPlayer(ServerPlayerEntity player) {
        // Movement is handled by enforceRoofPresence; this remains for phase call sites.
    }

    /** Starts the same shared rooftop cutscene as the normal roof trigger. */
    public static void startTestPerformance(ServerPlayerEntity requester) {
        MinecraftServer server = requester.getServer();
        ServerWorld world = SchoolEventSystem.getSchoolWorld();
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        if (isEventActive() || world == null || roof == null) {
            requester.sendMessage(Text.literal("Крыша недоступна или другая сцена уже запущена."), false);
            return;
        }
        if (SchoolEventSystem.isLessonActive() || ShameEventSystem.hasPendingOrActiveEvent()) {
            requester.sendMessage(Text.literal("Сначала дождись завершения текущей сцены."), false);
            return;
        }
        if (findBob(world) == null) {
            requester.sendMessage(Text.literal("Не найден NPC «Задира Боб». Сцена не может начаться."), false);
            OutcastMod.LOGGER.error("Rooftop test scene could not start: school NPC Bob was not found.");
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getCommandTags().contains(CHOICE_TAG) || PARTICIPANTS.contains(player.getUuid())) continue;
            if (SchoolEventSystem.isLocked(player) || OutcastMod.hasActiveSession(player)
                    || OutcastMod.isCurled(player) || TheftSystem.isKnockedDown(player)
                    || VillageOutrageSystem.isPunishing(player.getUuid())) {
                requester.sendMessage(Text.literal("Сцена на крыше ждёт: игрок "
                    + player.getName().getString() + " ещё занят другим событием. Заверши его и нажми кнопку снова."), false);
                return;
            }
        }
        inviteSent = true;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList())
            if (!player.getCommandTags().contains(INVITE_TAG)) invite(player);
        beginPerformance(server, world, roof, requester);
        if (!performanceActive) {
            requester.sendMessage(Text.literal("Сцена на крыше не стартовала. Проверь журнал сервера."), false);
            OutcastMod.LOGGER.error("Rooftop test scene passed prechecks but beginPerformance did not activate.");
        }
    }

    public static boolean isEventParticipant(ServerPlayerEntity player) {
        return PARTICIPANTS.contains(player.getUuid()) && isEventActive();
    }

    public static boolean isVanillaPlayer(ServerPlayerEntity player) {
        return player.getCommandTags().contains("outcast_vanilla_choice")
            && !isLockedOnRoof(player);
    }

    public static boolean isLockedOnRoof(ServerPlayerEntity player) {
        // Keep movement unrestricted, but prevent participants from using items,
        // changing blocks, or attacking entities during the shared story scene.
        return player != null && PARTICIPANTS.contains(player.getUuid()) && isEventActive();
    }

    public static boolean isSamsungPlayer(ServerPlayerEntity player) {
        return player.getCommandTags().contains("outcast_samsung_choice")
            && !isVanillaPlayer(player);
    }

    /**
     * Legacy packet endpoint retained for compatibility with older clients.
     * The final world choice is now made only by physically picking up one of
     * the two marked phone entities on the school roof.
     */
    public static void choosePhone(ServerPlayerEntity player, boolean chooseBobPhone) {
        if (choicePhase && player.getUuid().equals(choiceLeaderId)) {
            player.sendMessage(Text.literal("Выбор делается только подбором одного из двух телефонов на крыше.")
                .formatted(Formatting.YELLOW), true);
        }
    }

    public static boolean isGroundChoicePhone(ItemEntity item) {
        return item != null && (item.getCommandTags().contains(SAMSUNG_GROUND_CHOICE_TAG)
            || item.getCommandTags().contains(IPHONE_GROUND_CHOICE_TAG));
    }

    public static void onGroundChoicePhonePickup(ServerPlayerEntity player, ItemEntity item) {
        if (!isGroundChoicePhone(item) || !choicePhase || globalPhoneChoice != null
                || choiceLeaderId == null || !choiceLeaderId.equals(player.getUuid())
                || !PARTICIPANTS.contains(player.getUuid())) return;

        boolean chooseIphone = item.getCommandTags().contains(IPHONE_GROUND_CHOICE_TAG);
        commitPhoneChoice(player, chooseIphone);
    }

    private static void commitPhoneChoice(ServerPlayerEntity player, boolean chooseIphone) {
        UUID chooserId = player.getUuid();
        if (!choicePhase || choiceLeaderId == null || !choiceLeaderId.equals(chooserId)
                || globalPhoneChoice != null || !PARTICIPANTS.contains(chooserId)) return;

        globalPhoneChoice = chooseIphone;
        WorldPhoneChoiceState.get(player.getServer().getOverworld()).setChoice(chooseIphone);
        CHOICES.put(chooserId, chooseIphone);
        for (UUID id : new HashSet<>(PARTICIPANTS)) {
            ServerPlayerEntity participant = player.getServer().getPlayerManager().getPlayer(id);
            if (participant == null) {
                PENDING_RECONNECT.add(id);
                continue;
            }
            applyGlobalChoice(participant, chooseIphone);
            ServerPlayNetworking.send(participant, new BobInvitePayload(true, false,
                chooseIphone
                    ? "Главный игрок подобрал iPhone 17. Все игроки получили iPhone, а Боб — Samsung."
                    : "Главный игрок подобрал Samsung. Каждый вернул свой личный телефон, а Боб — iPhone 17."));
            participant.sendMessage(Text.literal(chooseIphone
                ? "Решение главного игрока: iPhone 17. Мир для всех стал ванильным."
                : "Решение главного игрока: Samsung. Все сохраняют свои личные телефоны, OUTCAST продолжается.")
                .formatted(Formatting.AQUA), false);
        }
        bobPhoneApplied = setBobPhone(player.getServer(), chooseIphone);
        finishChoice(player.getServer());
    }

    private static void applyGlobalChoice(ServerPlayerEntity participant, boolean chooseBobPhone) {
        participant.addCommandTag(CHOICE_TAG);
        if (chooseBobPhone) {
            participant.addCommandTag("outcast_vanilla_choice");
            participant.getCommandTags().remove("outcast_samsung_choice");
            giveIPhone(participant);
            WorldPhoneSnapshotState.get(participant.getServer().getOverworld()).remove(participant.getUuid());
            OutcastMod.applyVanillaChoice(participant);
        } else {
            participant.addCommandTag("outcast_samsung_choice");
            participant.getCommandTags().remove("outcast_vanilla_choice");
            restorePersonalPhone(participant);
            ShameEventSystem.onSamsungChoice(participant);
        }
    }

    private static void finishChoice(MinecraftServer server) {
        removeGroundChoicePhones(server);
        choicePhase = false;
        for (UUID id : new HashSet<>(PARTICIPANTS)) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            if (player != null) {
                sendDuelState(player, false, false, 0, 0, "");
                // The global outcome has already been applied to every participant;
                // do not teleport anyone back after the event ends.
                player.sendMessage(Text.literal("Событие на крыше завершено.")
                    .formatted(Formatting.GRAY), false);
            }
        }
        PARTICIPANTS.clear();
        CHOICES.clear();
        PERSONAL_PHONES.keySet().removeIf(id -> !PENDING_RECONNECT.contains(id));
        choiceLeaderId = null;
        RETURNS.clear();
        ROOF_POSITIONS.clear();
    }

    private static void restorePendingPhoneChoice(MinecraftServer server) {
        WorldPhoneChoiceState state = WorldPhoneChoiceState.get(server.getOverworld());
        if (!state.hasPendingChoice() || state.getChoice() != null) return;
        performanceActive = false;
        battleActive = false;
        drawPhase = false;
        choicePhase = true;
        phoneTransformationStarted = true;
        for (ServerPlayerEntity online : server.getPlayerManager().getPlayerList()) {
            if (online.getCommandTags().contains(CHOICE_TAG)) continue;
            PARTICIPANTS.add(online.getUuid());
            if (choiceLeaderId == null) choiceLeaderId = online.getUuid();
        }
    }

    private static void spawnGroundChoicePhones(ServerWorld world, VillagerEntity iphone,
                                                 VillagerEntity samsung, BlockPos roof) {
        removeGroundChoicePhones(world);
        Vec3d iphonePos = iphone == null
            ? new Vec3d(roof.getX() - 2.5, roof.getY() + 0.25, roof.getZ() + 0.5)
            : iphone.getPos();
        Vec3d samsungPos = samsung == null
            ? new Vec3d(roof.getX() + 2.5, roof.getY() + 0.25, roof.getZ() + 0.5)
            : samsung.getPos();

        ItemEntity iphoneItem = new ItemEntity(world, iphonePos.x, iphonePos.y + 0.15,
            iphonePos.z, new ItemStack(ModItems.BULLY_PHONE));
        iphoneItem.setCustomName(Text.literal("iPhone 17"));
        iphoneItem.setCustomNameVisible(true);
        iphoneItem.setNeverDespawn();
        iphoneItem.setInvulnerable(true);
        iphoneItem.setPickupDelay(10);
        iphoneItem.addCommandTag(IPHONE_GROUND_CHOICE_TAG);
        if (!world.spawnEntity(iphoneItem)) {
            OutcastMod.LOGGER.error("Could not spawn the dropped iPhone 17 choice item.");
        }

        ItemEntity samsungItem = new ItemEntity(world, samsungPos.x, samsungPos.y + 0.15,
            samsungPos.z, new ItemStack(ModItems.PHONE));
        samsungItem.setCustomName(Text.literal("Samsung Galaxy S7 Edge Olympic Games Limited Edition"));
        samsungItem.setCustomNameVisible(true);
        samsungItem.setNeverDespawn();
        samsungItem.setInvulnerable(true);
        samsungItem.setPickupDelay(10);
        samsungItem.addCommandTag(SAMSUNG_GROUND_CHOICE_TAG);
        if (!world.spawnEntity(samsungItem)) {
            OutcastMod.LOGGER.error("Could not spawn the dropped Samsung choice item.");
        }
    }

    private static void removeGroundChoicePhones(MinecraftServer server) {
        if (server == null) return;
        removeGroundChoicePhones(SchoolEventSystem.getSchoolWorld());
    }

    private static void removeGroundChoicePhones(ServerWorld world) {
        if (world == null) return;
        BlockPos roof = SchoolEventSystem.getRoofCenter();
        if (roof == null) return;
        Box area = new Box(roof).expand(48.0, 16.0, 48.0);
        for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, area,
                RoofEventSystem::isGroundChoicePhone)) {
            item.discard();
        }
    }

    private static void clearBossBars() {
        if (iphoneBossBar != null) {
            iphoneBossBar.setVisible(false);
            iphoneBossBar.clearPlayers();
            iphoneBossBar = null;
        }
        if (samsungBossBar != null) {
            samsungBossBar.setVisible(false);
            samsungBossBar.clearPlayers();
            samsungBossBar = null;
        }
    }

    private static void reset(MinecraftServer server) {
        removePhoneFighters(server);
        PARTICIPANTS.clear();
        CHOICES.clear();
        PERSONAL_PHONES.clear();
        PENDING_RECONNECT.clear();
        choiceLeaderId = null;
        pendingLeaderId = null;
        globalPhoneChoice = null;
        bobPhoneApplied = false;
        RETURNS.clear();
        ROOF_POSITIONS.clear();
        inviteSent = false;
        orphanFightersChecked = false;
        performanceActive = false;
        choicePhase = false;
        battleActive = false;
        drawPhase = false;
        phoneTransformationStarted = false;
        clearBossBars();
        drawEndsAt = 0L;
        performanceEndsAt = 0L;
        nextLineAt = 0L;
        lineIndex = 0;
        nextBobTeleportAt = 0L;
        bobLocationIndex = 0;
    }

    private record PhoneSlotSnapshot(int slot, ItemStack stack) {}
    private record ReturnPoint(ServerWorld world, Vec3d pos, float yaw, float pitch) {}
}
