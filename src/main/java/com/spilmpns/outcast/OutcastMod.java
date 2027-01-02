package com.spilmpns.outcast;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.util.TypedActionResult;
import net.minecraft.sound.SoundEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.LlamaSpitEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Hand;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OutcastMod implements ModInitializer {
    public static final String MOD_ID = "outcast";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Displays a normal Minecraft title with vanilla fade-in, stay and fade-out timing. */
    public static void showVanillaTitle(ServerPlayerEntity player, Text title, int stayTicks) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, Math.max(20, stayTicks), 20));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
    }

    private static final long MESSAGE_INTERVAL = 20L * 60L;
    private static final long COOLDOWN = 20L * 30L;

    private static final Map<UUID, Long> NEXT_MESSAGE = new HashMap<>();
    private static final Map<UUID, Long> NEXT_ATTEMPT = new HashMap<>();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    // A mob may be controlled by only one OUTCAST player session at a time.
    private static final Map<UUID, UUID> MOB_SESSION_OWNERS = new HashMap<>();
    private static final Map<UUID, UrineState> URINE_STATES = new HashMap<>();
    private static final Set<UUID> URINE_DEATHS = new HashSet<>();
    private static final Set<UUID> CURLED_PLAYERS = new HashSet<>();
    private static final Map<UUID, EntityPose> CURL_ORIGINAL_POSES = new HashMap<>();
    private static final List<PendingCrop> PENDING_CROPS = new ArrayList<>();

    private static final String[] MINING_INSULTS = {
        "Даже блоки устали от тебя.", "Руки прочь, немощь.", "Копаешь? Лучше бы не начинал.",
        "Вот это производительность... нет.", "Поздравляем, ты сломал ещё один блок. И что?",
        "Даже камень крепче твоей репутации.", "Тебе бы лопату доверить — и ту жалко.",
        "Ещё один блок пал от твоей бесполезности.", "Мир заметил твою возню. И осуждает.",
        "Ты называешь это добычей?", "Блок хотя бы выполнил свою задачу.",
        "Продолжай. Всем очень смешно.", "Твои достижения впечатляют только тебя.",
        "Опять занят ерундой.", "Даже шахта хочет, чтобы ты ушёл."
    };

    private static final String[] PHONE_MESSAGES = {
        "[Житель] Ты снова здесь? Надоел.",
        "[Скелет] Видели твою добычу. Сочувствуем инструменту.",
        "[Лама] Не подходи. Это не просьба.",
        "[Крипер] У тебя даже планов нормальных нет.",
        "[Паук] Мы тут обсуждали тебя. Было неловко даже за тебя.",
        "[Неизвестный] В деревне тебя помнят. К сожалению.",
        "[Житель] Торговля закрыта. Причина очевидна.",
        "[Зомби] Буу. Это всё, что ты заслужил.",
        "[Неизвестный] Мы знаем, где ты прячешь свои сундуки. Не расслабляйся.",
        "[Житель] У нас есть свидетели того, что ты сделал в деревне.",
        "[Скелет] Отдай найденные ресурсы — и мы забудем о твоём тайнике.",
        "[Неизвестный] Ещё раз появишься у деревни — увидишь, как быстро все соберутся.",
        "[Паук] Мы сохранили запись твоего позора. Она уже у всех.",
        "[Житель] Верни украденное. У нас достаточно доказательств.",
        "[Лама] Думаешь, спрятался? За тобой наблюдают.",
        "[Неизвестный] Последнее предупреждение: твои вещи больше не в безопасности."
    };

    @Override
    public void onInitialize() {
        LOGGER.info("OUTCAST 0.10.0 initializing");
        ModItems.initialize();
        SchoolNpcEntity.initialize();
        PayloadTypeRegistry.playC2S().register(CurlPayload.ID, CurlPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HarassmentStatePayload.ID, HarassmentStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CurlStatePayload.ID, CurlStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RecordingStatePayload.ID, RecordingStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PhoneNewsPayload.ID, PhoneNewsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PhonePhotoPayload.ID, PhonePhotoPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HumiliationStatusPayload.ID, HumiliationStatusPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MobAnimationPayload.ID, MobAnimationPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ShameEventPayload.ID, ShameEventPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BobInvitePayload.ID, BobInvitePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PhoneDuelPayload.ID, PhoneDuelPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PhoneChoicePayload.ID, PhoneChoicePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(TestScenePayload.ID, TestScenePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhoneChoicePayload.ID, (payload, context) ->
            RoofEventSystem.choosePhone(context.player(), payload.chooseBobPhone())
        );
        ServerPlayNetworking.registerGlobalReceiver(TestScenePayload.ID, (payload, context) -> {
            switch (payload.scene()) {
                case TestScenePayload.SHAME -> ShameEventSystem.startTest(context.player());
                case TestScenePayload.LESSON -> SchoolEventSystem.startTestLesson(context.player());
                case TestScenePayload.ROOF -> RoofEventSystem.startTestPerformance(context.player());
                default -> context.player().sendMessage(Text.literal("Неизвестная тестовая сцена."), false);
            }
        });
        RoofEventSystem.register();
        ShameEventSystem.register();
        SchoolEventSystem.register();
        BobOutcastSystem.register();
        ServerLifecycleEvents.SERVER_STOPPING.register(OutcastMod::resetServerState);
        ServerPlayNetworking.registerGlobalReceiver(CurlPayload.ID, (payload, context) ->
            setCurlState(context.player(), payload.curled())
        );
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity joining = handler.getPlayer();
            for (UUID curledId : new HashSet<>(CURLED_PLAYERS)) {
                ServerPlayNetworking.send(joining, new CurlStatePayload(curledId, true));
            }
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClient() && world instanceof ServerWorld plazaWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && ShameEventSystem.blocksNonParticipantInteraction(serverPlayer, plazaWorld, player.getBlockPos())) {
                return TypedActionResult.fail(player.getStackInHand(hand));
            }
            if (player.isCreative() || player.isSpectator()) return TypedActionResult.pass(player.getStackInHand(hand));
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return TypedActionResult.pass(player.getStackInHand(hand));
            if (!world.isClient() && player instanceof ServerPlayerEntity roofPlayer
                    && RoofEventSystem.isLockedOnRoof(roofPlayer)) {
                return TypedActionResult.fail(player.getStackInHand(hand));
            }
            if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer && (isCurled(serverPlayer) || ShameEventSystem.isActiveFor(serverPlayer) || SchoolEventSystem.isLocked(serverPlayer))) {
                return TypedActionResult.fail(player.getStackInHand(hand));
            }
            return TypedActionResult.pass(player.getStackInHand(hand));
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!world.isClient() && world instanceof ServerWorld plazaWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && ShameEventSystem.blocksNonParticipantInteraction(serverPlayer, plazaWorld, hitResult.getBlockPos())) return ActionResult.FAIL;
            if (!world.isClient() && world instanceof ServerWorld schoolWorld) {
                BlockPos clickedPos = hitResult.getBlockPos();
                boolean clickedSchoolBlock = SchoolEventSystem.isProtected(schoolWorld, clickedPos)
                    && !(world.getBlockState(clickedPos).getBlock() instanceof net.minecraft.block.DoorBlock);
                boolean placingIntoSchool = player.getStackInHand(hand).getItem()
                    instanceof net.minecraft.item.BlockItem
                    && SchoolEventSystem.isProtected(schoolWorld, clickedPos.offset(hitResult.getSide()));
                if (clickedSchoolBlock || placingIntoSchool) return ActionResult.FAIL;
            }
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return ActionResult.PASS;
            if (player.isCreative() || player.isSpectator()) return ActionResult.PASS;
            if (!world.isClient() && player instanceof ServerPlayerEntity roofPlayer
                    && RoofEventSystem.isLockedOnRoof(roofPlayer)) return ActionResult.FAIL;
            if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer
                    && (isCurled(serverPlayer) || isSessionLocked(serverPlayer) || ShameEventSystem.isActiveFor(serverPlayer) || SchoolEventSystem.isLocked(serverPlayer))) return ActionResult.FAIL;
            ActionResult theftResult = TheftSystem.onUseBlock(player, world, hand, hitResult);
            if (theftResult != ActionResult.PASS) return theftResult;

            if (world instanceof ServerWorld serverWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && world.getBlockState(hitResult.getBlockPos()).isOf(Blocks.FARMLAND)
                    && isCropSeed(player.getStackInHand(hand))) {
                PENDING_CROPS.add(new PendingCrop(serverWorld, hitResult.getBlockPos().up(), serverPlayer.getUuid()));
            }
            return ActionResult.PASS;
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient() && world instanceof ServerWorld plazaWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && ShameEventSystem.blocksNonParticipantInteraction(serverPlayer, plazaWorld, entity.getBlockPos())) return ActionResult.FAIL;
            if ((entity instanceof VillagerEntity || entity instanceof SchoolNpcEntity)
                    && entity.hasCustomName() && entity.getCustomName().getString().equals("Дядька")) return ActionResult.FAIL;
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return ActionResult.PASS;
            if (player.isCreative() || player.isSpectator()) return ActionResult.PASS;
            if (!world.isClient() && player instanceof ServerPlayerEntity roofPlayer
                    && RoofEventSystem.isLockedOnRoof(roofPlayer)) return ActionResult.FAIL;
            if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer && (isSessionLocked(serverPlayer) || ShameEventSystem.isActiveFor(serverPlayer) || SchoolEventSystem.isLocked(serverPlayer))) return ActionResult.FAIL;
            if (entity instanceof MobEntity mob && isTamingAttempt(player, mob, hand)
                    && !isMobAlreadyTamed(mob)) {
                if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer
                        && !isMobAlreadyTamed(mob)) {
                    startTamingRejectionSession(serverPlayer, mob, serverPlayer.getServer().getTicks());
                }
                return ActionResult.FAIL;
            }
            if (entity instanceof VillagerEntity || entity instanceof WanderingTraderEntity) {
                if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer) {
                    serverPlayer.sendMessage(Text.literal("Тебе здесь ничего не продадут. Уходи.")
                        .formatted(Formatting.RED, Formatting.ITALIC), true);
                }
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!world.isClient() && world instanceof ServerWorld plazaWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && ShameEventSystem.blocksNonParticipantInteraction(serverPlayer, plazaWorld, pos)) return false;
            if (!world.isClient() && world instanceof ServerWorld schoolWorld
                    && SchoolEventSystem.isProtected(schoolWorld, pos)) return false;
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return true;
            if (player.isCreative() || player.isSpectator()) return true;
            if (!world.isClient() && player instanceof ServerPlayerEntity roofPlayer
                    && RoofEventSystem.isLockedOnRoof(roofPlayer)) return false;
            if (!world.isClient() && world instanceof ServerWorld serverWorld
                    && player instanceof ServerPlayerEntity serverPlayer) {
                if (isCurled(serverPlayer) || isSessionLocked(serverPlayer) || ShameEventSystem.isActiveFor(serverPlayer) || SchoolEventSystem.isLocked(serverPlayer) || SchoolEventSystem.isProtected(serverWorld, pos)) return false;
                return VillageOutrageSystem.allowBlockBreak(serverWorld, serverPlayer, pos, state);
            }
            return true;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player.isCreative() || player.isSpectator()) return;
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return;
            if (!world.isClient() && world instanceof ServerWorld serverWorld) {
                TheftSystem.onBlockBroken(serverWorld, pos);
                if (player instanceof ServerPlayerEntity serverPlayer) {
                    String line = MINING_INSULTS[world.getRandom().nextInt(MINING_INSULTS.length)];
                    serverPlayer.sendMessage(Text.literal(line).formatted(Formatting.RED, Formatting.ITALIC), true);
                }
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (!world.isClient() && world instanceof ServerWorld plazaWorld
                    && player instanceof ServerPlayerEntity serverPlayer
                    && ShameEventSystem.blocksNonParticipantInteraction(serverPlayer, plazaWorld, target.getBlockPos())) return ActionResult.FAIL;
            if ((target instanceof VillagerEntity || target instanceof SchoolNpcEntity)
                    && target.hasCustomName() && target.getCustomName().getString().equals("Дядька")) return ActionResult.FAIL;
            if (player instanceof ServerPlayerEntity chosen && RoofEventSystem.isVanillaPlayer(chosen)) return ActionResult.PASS;
            if (player.isCreative() || player.isSpectator()) return ActionResult.PASS;
            if (!world.isClient() && player instanceof ServerPlayerEntity roofPlayer
                    && RoofEventSystem.isLockedOnRoof(roofPlayer)) return ActionResult.FAIL;
            if (!world.isClient() && world instanceof ServerWorld serverWorld
                    && player instanceof ServerPlayerEntity serverPlayer) {
                if (isCurled(serverPlayer) || ShameEventSystem.isActiveFor(serverPlayer) || SchoolEventSystem.isLocked(serverPlayer)) return ActionResult.FAIL;
                if (target instanceof VillagerEntity villager) {
                    VillageOutrageSystem.onVillagerAttacked(serverWorld, serverPlayer, villager);
                }
                Session session = SESSIONS.get(serverPlayer.getUuid());
                if (session != null && !session.escalated && target instanceof MobEntity) {
                    session.recordingSuppressed = true;
                    setRecordingActive(serverPlayer, session, false);
                }
                long now = serverPlayer.getServer().getTicks();
                boolean truceActive = session == null
                    && now < NEXT_ATTEMPT.getOrDefault(serverPlayer.getUuid(), 0L);
                if (truceActive && target instanceof MobEntity mob
                        && mob.isAlive() && !mob.isTeammate(serverPlayer)) {
                    // Breaking the post-harassment truce by attacking any mob immediately triggers the crowd.
                    session = new Session(mob.getUuid(), mob.getName().getString(), 20, now, serverPlayer.getPose());
                    session.escalated = true;
                    session.nextEscalation = now;
                    SESSIONS.put(serverPlayer.getUuid(), session);
                    List<MobEntity> joining = serverPlayer.getWorld().getEntitiesByClass(
                        MobEntity.class, serverPlayer.getBoundingBox().expand(16.0),
                        nearby -> nearby.isAlive() && !nearby.isTeammate(serverPlayer)
                            && isMobAvailableTo(serverPlayer, nearby)
                    );
                    for (MobEntity nearby : joining) {
                        if (claimMob(serverPlayer, nearby)) session.escalationMobIds.add(nearby.getUuid());
                    }
                    if (claimMob(serverPlayer, mob)) session.escalationMobIds.add(mob.getUuid());
                    setCurlState(serverPlayer, true);
                    ServerPlayNetworking.send(serverPlayer, new HarassmentStatePayload(false, false, true));
                    serverPlayer.sendMessage(Text.literal("Фу он возомнил что может дать сдачи, А ТЕПЕРЬ ТО ЧТО?")
                        .formatted(Formatting.DARK_RED, Formatting.BOLD), false);
                } else if (session != null && !session.escalated) {
                    if (!target.getUuid().equals(session.bullyId)) return ActionResult.FAIL;
                    session.escalated = true;
                    session.nextEscalation = now;
                    restoreMobStates(serverPlayer.getServer(), session);
                    // Re-reserve the original bully after restoring the pre-escalation AI state.
                    if (target instanceof MobEntity originalBully && claimMob(serverPlayer, originalBully)) {
                        session.escalationMobIds.add(originalBully.getUuid());
                    }
                    // The crowd escalation is a forced surrender: curl up and stay still until death.
                    setCurlState(serverPlayer, true);
                    ServerPlayNetworking.send(serverPlayer, new HarassmentStatePayload(false, false, true));
                    List<MobEntity> joining = serverPlayer.getWorld().getEntitiesByClass(
                        MobEntity.class, serverPlayer.getBoundingBox().expand(16.0),
                        mob -> mob.isAlive() && !mob.isTeammate(serverPlayer)
                            && isMobAvailableTo(serverPlayer, mob)
                    );
                    for (MobEntity mob : joining) {
                        if (claimMob(serverPlayer, mob)) session.escalationMobIds.add(mob.getUuid());
                    }
                    // The original bully is already reserved by this player's session.
                    serverPlayer.sendMessage(Text.literal("Фу он возомнил что может дать сдачи, А ТЕПЕРЬ ТО ЧТО?")
                        .formatted(Formatting.DARK_RED, Formatting.BOLD), false);
                }
            }
            return ActionResult.PASS;
        });

        // Keep the active plaza participant isolated from outside damage sources.
        // The plaza scene has no damage phase; projectiles and environmental hits
        // must not let bystanders interrupt the private one-minute sequence.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity participant && ShameEventSystem.isActiveFor(participant)) {
                return false;
            }
            return true;
        });

        // Creative attacks may deal damage, but must never trigger OUTCAST retaliation.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!(entity instanceof MobEntity mob)
                    || !(source.getAttacker() instanceof ServerPlayerEntity attacker)
                    || !attacker.isCreative()) return;
            mob.setTarget(null);
            mob.setAttacker(null);
            mob.setAttacking(false);
            if (mob instanceof Angerable angerable) angerable.stopAnger();
        });

        ServerTickEvents.START_WORLD_TICK.register(world -> {
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (RoofEventSystem.isVanillaPlayer(player)) continue;
                if (SchoolEventSystem.isLocked(player)) {
                    Vec3d velocity = player.getVelocity();
                    player.setVelocity(0.0, velocity.y, 0.0);
                    player.velocityModified = true;
                    player.setSprinting(false);
                } else if (isCurled(player)) {
                    Vec3d velocity = player.getVelocity();
                    Session activeSession = SESSIONS.get(player.getUuid());
                    // Curling must never cancel gravity: airborne players keep falling,
                    // while grounded players have no residual vertical movement.
                    double verticalVelocity = activeSession != null && activeSession.humiliationTriggered
                        ? 0.0 : activeSession != null && activeSession.escalated
                        ? Math.min(0.0, velocity.y) : player.isOnGround()
                        ? 0.0 : Math.min(velocity.y, -0.08);
                    player.setVelocity(0.0, verticalVelocity, 0.0);
                    player.velocityModified = true;
                    if (activeSession != null && activeSession.airborneAtStart && !player.isOnGround()) {
                        player.fallDistance = Math.max(player.fallDistance, activeSession.fallDistanceAtStart);
                    }
                    player.setSprinting(false);
                    if (activeSession == null || !activeSession.escalated) {
                        pacifyNearbyForCurl(player);
                    }
                } else if (isSessionLocked(player) && !isForcedApproach(player)) {
                    Vec3d velocity = player.getVelocity();
                    player.setVelocity(0.0, velocity.y, 0.0);
                    player.velocityModified = true;
                    player.setSprinting(false);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(OutcastMod::tick);
        ServerTickEvents.END_SERVER_TICK.register(MobBehaviorSystem::tick);
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (isCurled(player)) pacifyNearbyForCurl(player);
            }
            processPlayerCrops(world);
            TheftSystem.tickWorld(world);
        });
        ServerPlayerEvents.JOIN.register(player -> {
            long now = player.getServer().getTicks();
            NEXT_MESSAGE.put(player.getUuid(), now + MESSAGE_INTERVAL);
            NEXT_ATTEMPT.put(player.getUuid(), now + 200L);
            ShameEventSystem.onJoin(player);
            SchoolEventSystem.onJoin(player);
            RoofEventSystem.onJoin(player);
            for (ServerPlayerEntity affected : player.getServer().getPlayerManager().getPlayerList()) {
                UrineState urineState = URINE_STATES.get(affected.getUuid());
                if (urineState != null && urineState.expiresAt > now) {
                    ServerPlayNetworking.send(player, new HumiliationStatusPayload(affected.getUuid(), true,
                        urineState.stage, (int)(urineState.expiresAt - now)));
                }
            }
            boolean vanillaChoice = RoofEventSystem.isVanillaPlayer(player);
            boolean hasExpectedPhone = false;
            for (int slot = 0; slot < player.getInventory().size(); slot++) {
                ItemStack stack = player.getInventory().getStack(slot);
                if (vanillaChoice && stack.isOf(ModItems.PHONE)) {
                    // A persisted iPhone outcome must not leave the old Samsung
                    // beside the replacement phone after a reconnect.
                    player.getInventory().setStack(slot, ItemStack.EMPTY);
                    continue;
                }
                if (stack.isOf(vanillaChoice ? ModItems.BULLY_PHONE : ModItems.PHONE)) {
                    hasExpectedPhone = true;
                }
            }
            if (!hasExpectedPhone) {
                player.giveItemStack(new ItemStack(vanillaChoice ? ModItems.BULLY_PHONE : ModItems.PHONE));
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            UUID playerId = oldPlayer.getUuid();
            Session oldSession = SESSIONS.get(playerId);
            if (oldSession != null && newPlayer.getServer() != null) {
                removePhonesFromSessionMobs(newPlayer.getServer(), oldSession);
                restoreMobStates(newPlayer.getServer(), oldSession);
                SESSIONS.remove(playerId);
            }
            CURLED_PLAYERS.remove(playerId);
            CURL_ORIGINAL_POSES.remove(playerId);
            // Respawn replaces the entity; clear the old UUID's remote curl pose
            // on every connected client so it cannot remain stuck after death.
            broadcastCurlState(newPlayer, false);
            boolean diedFromUrine = URINE_DEATHS.remove(playerId);
            if (diedFromUrine) URINE_STATES.remove(playerId);
            newPlayer.setPose(EntityPose.STANDING);
            newPlayer.setVelocity(Vec3d.ZERO);
            newPlayer.fallDistance = 0.0F;
            ServerPlayNetworking.send(newPlayer, new HarassmentStatePayload(false, true));
            RoofEventSystem.onRespawn(newPlayer);
            SchoolEventSystem.onRespawn(newPlayer);
            NEXT_ATTEMPT.put(playerId, newPlayer.getServer().getTicks() + COOLDOWN);
            UrineState urineState = URINE_STATES.get(playerId);
            if (urineState != null && urineState.expiresAt > newPlayer.getServer().getTicks()) {
                broadcastHumiliationStatus(newPlayer, true, urineState.stage,
                    (int)(urineState.expiresAt - newPlayer.getServer().getTicks()));
            } else if (diedFromUrine) {
                broadcastHumiliationStatus(newPlayer, false, 0, 0);
            }
        });
        ServerPlayerEvents.LEAVE.register(player -> {
            RoofEventSystem.onLeave(player);
            ShameEventSystem.onLeave(player);
            UUID leavingId = player.getUuid();
            NEXT_MESSAGE.remove(leavingId);
            NEXT_ATTEMPT.remove(leavingId);
            if (CURLED_PLAYERS.contains(leavingId) && player.getServer() != null) {
                broadcastCurlState(player, false);
            }
            CURLED_PLAYERS.remove(leavingId);
            CURL_ORIGINAL_POSES.remove(leavingId);
            if (URINE_STATES.remove(leavingId) != null) {
                broadcastHumiliationStatus(player, false, 0, 0);
            }
            URINE_DEATHS.remove(leavingId);
            Session session = SESSIONS.get(leavingId);
            if (session != null) {
                if (player.getServer() != null) {
                    removePhonesFromSessionMobs(player.getServer(), session);
                    restoreMobStates(player.getServer(), session);
                }
                SESSIONS.remove(leavingId);
            }
            // Remove stale mob ownership even if the session was already cleared.
            MOB_SESSION_OWNERS.entrySet().removeIf(entry -> entry.getValue().equals(leavingId));
            VillageOutrageSystem.clear(player);
        });
    }

    private static void resetServerState(MinecraftServer server) {
        for (Map.Entry<UUID, Session> entry : new HashMap<>(SESSIONS).entrySet()) {
            Session session = entry.getValue();
            removePhonesFromSessionMobs(server, session);
            restoreMobStates(server, session);
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (CURLED_PLAYERS.contains(player.getUuid())) {
                player.setPose(CURL_ORIGINAL_POSES.getOrDefault(player.getUuid(), EntityPose.STANDING));
                player.calculateDimensions();
            }
            ServerPlayNetworking.send(player, new HarassmentStatePayload(false, true));
            ServerPlayNetworking.send(player, new RecordingStatePayload(false));
        }
        // Humiliation status is intentionally broadcast to every viewer. Clear every
        // affected UUID on every client, not only the UUID of the receiving player.
        for (UUID affectedPlayerId : new HashSet<>(URINE_STATES.keySet())) {
            HumiliationStatusPayload cleared = new HumiliationStatusPayload(affectedPlayerId, false, 0, 0);
            for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList()) {
                ServerPlayNetworking.send(viewer, cleared);
            }
        }
        SESSIONS.clear();
        MOB_SESSION_OWNERS.clear();
        NEXT_MESSAGE.clear();
        NEXT_ATTEMPT.clear();
        URINE_STATES.clear();
        URINE_DEATHS.clear();
        CURLED_PLAYERS.clear();
        CURL_ORIGINAL_POSES.clear();
        PENDING_CROPS.clear();
        TheftSystem.reset(server);
        VillageOutrageSystem.reset(server);
        MobBehaviorSystem.reset();
    }

    private static void setCurlState(ServerPlayerEntity player, boolean curled) {
        UUID playerId = player.getUuid();
        Session session = SESSIONS.get(playerId);
        if (curled) {
            if (!CURLED_PLAYERS.add(playerId)) return;
            CURL_ORIGINAL_POSES.put(playerId, player.getPose());
            if (session != null && !session.escalated) {
                session.playerCurled = true;
                session.requiredKicks = 4 + player.getRandom().nextInt(2);
            }
            // Keep the player upright in the world collision system; the client model supplies the seated curl pose.
            player.setPose(EntityPose.CROUCHING);
            player.calculateDimensions();
            broadcastCurlState(player, true);
            player.sendMessage(Text.literal(session != null && session.escalated
                ? "Ты свернулся клубочком и больше не можешь сопротивляться."
                : "Ты свернулся клубочком. Мобы тебя не тронут, пока ты не развернёшься."), true);
            pacifyNearbyForCurl(player);
        } else {
            if (session != null && !session.escalated && session.playerCurled && !session.humiliationTriggered
                    && !player.isCreative() && !player.isSpectator()) {
                session.humiliationTriggered = true;
                session.humiliationEndsAt = player.getServer().getTicks() + 7L * 20L;
                ServerPlayNetworking.send(player, new HarassmentStatePayload(false, false, true));
                player.sendMessage(Text.literal("Ты застыл. Осталось семь секунд...").formatted(Formatting.YELLOW), true);
                return;
            }
            if (!CURLED_PLAYERS.remove(playerId)) return;
            EntityPose originalPose = CURL_ORIGINAL_POSES.remove(playerId);
            if (originalPose != null && !player.isTouchingWater() && !player.isInLava()) player.setPose(originalPose);
            player.calculateDimensions();
            broadcastCurlState(player, false);
            if (session != null) {
                session.playerCurled = false;
                if (!session.escalated) session.requiredKicks = 20;
                else restoreMobStates(player.getServer(), session);
            }
            player.sendMessage(Text.literal("Ты развернулся."), true);
        }
    }

    private static void broadcastCurlState(ServerPlayerEntity player, boolean curled) {
        CurlStatePayload payload = new CurlStatePayload(player.getUuid(), curled);
        for (ServerPlayerEntity viewer : player.getServer().getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }

    /**
     * Clears stale client-side movement/camera locks before a shared story scene.
     * The caller must first verify that the player is not in an active OUTCAST session.
     */
    public static void releasePlayerControlsForStoryScene(ServerPlayerEntity player) {
        if (player == null || player.getServer() == null) return;
        UUID playerId = player.getUuid();
        if (CURLED_PLAYERS.remove(playerId)) {
            EntityPose originalPose = CURL_ORIGINAL_POSES.remove(playerId);
            if (originalPose != null && !player.isTouchingWater() && !player.isInLava()) {
                player.setPose(originalPose);
            }
            player.calculateDimensions();
            broadcastCurlState(player, false);
        } else {
            // Also clear a stale pose on clients if the server state was already reset.
            broadcastCurlState(player, false);
        }
        ServerPlayNetworking.send(player, new HarassmentStatePayload(false, true));
    }

    public static boolean isCurled(ServerPlayerEntity player) {
        return CURLED_PLAYERS.contains(player.getUuid());
    }

    public static boolean hasActiveSession(ServerPlayerEntity player) {
        return SESSIONS.containsKey(player.getUuid());
    }

    public static boolean isMobReservedForSession(UUID mobId) {
        return MOB_SESSION_OWNERS.containsKey(mobId);
    }

    private static void pacifyNearbyForCurl(ServerPlayerEntity player) {
        Session session = SESSIONS.get(player.getUuid());
        // Group escalation is meant to attack, even if the player is curled.
        if (session != null && session.escalated) return;

        List<MobEntity> mobs = player.getServerWorld().getEntitiesByClass(
            MobEntity.class, player.getBoundingBox().expand(32.0),
            mob -> mob.isAlive() && !mob.isTeammate(player)
                && isMobAvailableTo(player, mob)
        );
        for (MobEntity mob : mobs) {
            if (session != null && mob.getUuid().equals(session.bullyId)) continue;
            // Remove hostility without disabling AI or immobilizing the mob.
            pacifyMob(mob, player);
        }
    }

    private static void pacifyMob(MobEntity mob, ServerPlayerEntity player) {
        if (mob.getTarget() == player) {
            mob.setTarget(null);
            mob.setAttacking(false);
            mob.getNavigation().stop();
        }
    }

    private static boolean isCropSeed(ItemStack stack) {
        return stack.isOf(Items.WHEAT_SEEDS)
            || stack.isOf(Items.CARROT)
            || stack.isOf(Items.POTATO)
            || stack.isOf(Items.BEETROOT_SEEDS)
            || stack.isOf(Items.PUMPKIN_SEEDS)
            || stack.isOf(Items.MELON_SEEDS)
            || stack.isOf(Items.TORCHFLOWER_SEEDS)
            || stack.isOf(Items.PITCHER_POD);
    }

    private static void processPlayerCrops(ServerWorld world) {
        Iterator<PendingCrop> pendingIterator = PENDING_CROPS.iterator();
        while (pendingIterator.hasNext()) {
            PendingCrop pending = pendingIterator.next();
            if (pending.world != world) continue;
            if (world.getBlockState(pending.pos).isIn(BlockTags.CROPS)) {
                CropOwnershipState.get(world).claim(pending.pos, pending.owner);
            }
            pendingIterator.remove();
        }

        if (world.getServer().getTicks() % 20L != 0L) return;

        CropOwnershipState ownership = CropOwnershipState.get(world);
        Set<UUID> assignedMobs = new HashSet<>();

        for (BlockPos cropPos : ownership.getOwnedCrops().keySet()) {
            if (!world.getBlockState(cropPos).isIn(BlockTags.CROPS)) {
                ownership.remove(cropPos);
                continue;
            }

            List<MobEntity> nearbyMobs = world.getEntitiesByClass(
                MobEntity.class, new Box(cropPos).expand(8.0),
                mob -> mob.isAlive() && !assignedMobs.contains(mob.getUuid())
            );
            if (nearbyMobs.isEmpty()) continue;

            MobEntity closest = null;
            double closestDistance = Double.MAX_VALUE;
            for (MobEntity mob : nearbyMobs) {
                double distance = mob.squaredDistanceTo(
                    cropPos.getX() + 0.5, cropPos.getY() + 0.5, cropPos.getZ() + 0.5
                );
                if (distance < closestDistance) {
                    closestDistance = distance;
                    closest = mob;
                }
            }

            if (closest == null) continue;
            assignedMobs.add(closest.getUuid());

            if (closestDistance <= 2.25) {
                world.breakBlock(cropPos, false, closest);
                ownership.remove(cropPos);
            } else {
                closest.getNavigation().startMovingTo(
                    cropPos.getX() + 0.5, cropPos.getY(), cropPos.getZ() + 0.5, 1.0
                );
            }
        }
    }

    private record PendingCrop(ServerWorld world, BlockPos pos, UUID owner) {}

    private static boolean isTamingAttempt(net.minecraft.entity.player.PlayerEntity player,
                                           MobEntity mob, Hand hand) {
        String type = Registries.ENTITY_TYPE.getId(mob.getType()).getPath();
        ItemStack stack = player.getStackInHand(hand);
        return switch (type) {
            case "wolf" -> stack.isOf(Items.BONE);
            case "cat" -> stack.isOf(Items.COD) || stack.isOf(Items.SALMON);
            case "parrot" -> stack.isOf(Items.WHEAT_SEEDS) || stack.isOf(Items.MELON_SEEDS)
                || stack.isOf(Items.PUMPKIN_SEEDS) || stack.isOf(Items.BEETROOT_SEEDS);
            case "horse", "donkey", "mule", "camel" ->
                stack.isEmpty() || stack.isOf(Items.APPLE) || stack.isOf(Items.GOLDEN_APPLE)
                    || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) || stack.isOf(Items.GOLDEN_CARROT)
                    || stack.isOf(Items.CARROT) || stack.isOf(Items.WHEAT)
                    || stack.isOf(Items.SUGAR) || stack.isOf(Items.HAY_BLOCK);
            case "llama", "trader_llama" ->
                stack.isEmpty() || stack.isOf(Items.WHEAT) || stack.isOf(Items.HAY_BLOCK);
            default -> false;
        };
    }

    private static boolean isMobAlreadyTamed(MobEntity mob) {
        if (mob instanceof net.minecraft.entity.passive.TameableEntity tameable) {
            return tameable.isTamed();
        }
        if (mob instanceof net.minecraft.entity.passive.AbstractHorseEntity horse) {
            return horse.isTame();
        }
        return false;
    }

    private static void startTamingRejectionSession(ServerPlayerEntity player, MobEntity bully, long now) {
        if (SESSIONS.containsKey(player.getUuid()) || isCurled(player) || !claimMob(player, bully)) return;
        Session session = new Session(bully.getUuid(), bully.getName().getString(), 20, now, player.getPose());
        session.airborneAtStart = !player.isOnGround();
        session.fallDistanceAtStart = player.fallDistance;
        session.lastBullyDistance = bully.squaredDistanceTo(player);
        session.lastBullyProgressAt = now;
        session.bullyEntityId = bully.getId();
        SESSIONS.put(player.getUuid(), session);
        NEXT_ATTEMPT.put(player.getUuid(), now + COOLDOWN);
        ServerPlayNetworking.send(player, new HarassmentStatePayload(true));
        ServerPlayNetworking.send(player, new MobAnimationPayload(bully.getId(), 1));
        String line = MobBehaviorSystem.bullyComment(bully, player.getRandom());
        player.sendMessage(Text.literal("[" + bully.getType().getName().getString()
            + "] " + line).formatted(Formatting.RED, Formatting.ITALIC), false);
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        VillageOutrageSystem.tick(server);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // The rooftop cutscene owns participant state until the global choice.
            // Do not start a parallel harassment session while the player is held there.
            if (RoofEventSystem.isLockedOnRoof(player) || ShameEventSystem.isQueuedOrActive(player.getUuid())) continue;
            // The iPhone outcome is a permanent end to OUTCAST harassment for
            // this player. Do not send news or start new sessions after the choice.
            if (RoofEventSystem.isVanillaPlayer(player)) {
                Session vanillaSession = SESSIONS.get(player.getUuid());
                if (vanillaSession != null) finish(player, vanillaSession, now, "");
                if (isCurled(player)) setCurlState(player, false);
                continue;
            }
            if (player.isCreative() || player.isSpectator()) {
                Session creativeSession = SESSIONS.get(player.getUuid());
                if (creativeSession != null) finish(player, creativeSession, now, "Тебя оставили в покое.");
                continue;
            }
            long messageAt = NEXT_MESSAGE.getOrDefault(player.getUuid(), now + MESSAGE_INTERVAL);
            if (now >= messageAt) {
                String message = PHONE_MESSAGES[Random.create().nextInt(PHONE_MESSAGES.length)];
                ServerPlayNetworking.send(player, new PhoneNewsPayload(player.getUuid(), message));
                NEXT_MESSAGE.put(player.getUuid(), now + MESSAGE_INTERVAL);
            }

            tickUrineEffect(player, now);

            Session session = SESSIONS.get(player.getUuid());
            if (session != null) {
                if (player.isSpectator() || player.isCreative()) finish(player, session, now, "Тебя оставили в покое.");
                else tickSession(player, session, now);
                continue;
            }
            if (isCurled(player) || player.isSpectator() || player.isCreative() || now % 20L != 0L) continue;
            if (now >= NEXT_ATTEMPT.getOrDefault(player.getUuid(), now + 1L)) startSession(player, now);
        }
    }

    /**
     * Mobs can notice the player across the normal harassment radius when they have
     * a clear line of sight. If sight is blocked, they can still pick up the player's
     * "scent" nearby and try to navigate around the obstruction.
     */
    private static boolean canDetectPlayer(MobEntity mob, ServerPlayerEntity player) {
        if (mob.canSee(player)) return true;

        // Short-range scent detection works through walls, but not across the whole search radius.
        double scentRange = 5.0;
        return mob.squaredDistanceTo(player) <= scentRange * scentRange;
    }

    private static void startSession(ServerPlayerEntity player, long now) {
        List<MobEntity> mobs = player.getWorld().getEntitiesByClass(
            MobEntity.class, player.getBoundingBox().expand(10.0),
            mob -> mob.isAlive() && !mob.isAiDisabled() && !mob.isTeammate(player)
                && isMobAvailableTo(player, mob) && canDetectPlayer(mob, player)
        );
        if (mobs.isEmpty()) {
            NEXT_ATTEMPT.put(player.getUuid(), now + 100L);
            return;
        }

        MobEntity bully = mobs.get(player.getRandom().nextInt(mobs.size()));
        if (!claimMob(player, bully)) {
            NEXT_ATTEMPT.put(player.getUuid(), now + 40L);
            return;
        }
        Session session = new Session(bully.getUuid(), bully.getName().getString(), 20, now, player.getPose());
        session.airborneAtStart = !player.isOnGround();
        session.fallDistanceAtStart = player.fallDistance;
        session.lastBullyDistance = bully.squaredDistanceTo(player);
        session.lastBullyProgressAt = now;
        session.bullyEntityId = bully.getId();
        SESSIONS.put(player.getUuid(), session);
        NEXT_ATTEMPT.put(player.getUuid(), now + COOLDOWN);
        ServerPlayNetworking.send(player, new HarassmentStatePayload(true));
        ServerPlayNetworking.send(player, new MobAnimationPayload(bully.getId(), 1));
        player.sendMessage(Text.literal("Кажется, кто-то решил к тебе прицепиться...")
            .formatted(Formatting.RED, Formatting.ITALIC), false);
    }

    private static void tickSession(ServerPlayerEntity player, Session session, long now) {
        if (session.humiliationTriggered) {
            tickHumiliation(player, session, now);
            return;
        }
        if (session.escalated) {
            // Group escalation continues even when the player curls up.
            tickEscalation(player, session, now);
            return;
        }
        if (isCurled(player) || session.playerCurled) {
            // Keep bystanders mobile while removing their hostility toward the curled player.
            pacifyNearbyForCurl(player);
        }

        if (!session.forcedApproach) {
            Vec3d velocity = player.getVelocity();
            player.setVelocity(0.0, velocity.y, 0.0);
            player.velocityModified = true;
            if (session.airborneAtStart && !player.isOnGround()) {
                player.fallDistance = Math.max(player.fallDistance, session.fallDistanceAtStart);
            }
            player.setSprinting(false);
        }

        Entity entity = player.getServerWorld().getEntity(session.bullyId);
        if (!(entity instanceof MobEntity bully) || !bully.isAlive() || now - session.startedAt > 600L) {
            finish(player, session, now, "На этот раз от тебя отстали.");
            return;
        }

        if (now - session.lastKick > 6L) bully.setAttacking(false);

        // The bully periodically spits at the player throughout one-sided harassment.
        if (!isCurled(player) && !session.playerCurled && now >= session.nextSpitAt
                && bully.squaredDistanceTo(player) <= 144.0) {
            spitAtPlayer(bully, player);
            session.nextSpitAt = now + 60L + player.getRandom().nextInt(41);
        }

        List<MobEntity> nearbyMobs = player.getWorld().getEntitiesByClass(
            MobEntity.class, player.getBoundingBox().expand(10.0),
            mob -> mob.isAlive() && !mob.getUuid().equals(bully.getUuid())
                && isMobAvailableTo(player, mob) && mob.canSee(player)
        );
        for (MobEntity nearby : nearbyMobs) {
            if (isCurled(player)) {
                pacifyMob(nearby, player);
            } else {
                freezeMob(nearby, session);
            }
        }

        List<MobEntity> observers = player.getWorld().getEntitiesByClass(
            MobEntity.class, player.getBoundingBox().expand(8.0),
            mob -> mob.isAlive() && !mob.getUuid().equals(bully.getUuid())
                && isMobAvailableTo(player, mob) && mob.canSee(player)
        );
        observers = observers.stream().filter(observer -> claimMob(player, observer)).toList();
        setRecordingActive(player, session, !observers.isEmpty() && !session.recordingSuppressed);
        if (!observers.isEmpty() && !session.photoRequested) {
            // Prefer a more distant observer so the whole player fits inside the camera's field of view.
            List<MobEntity> framedObservers = observers.stream()
                .filter(mob -> mob.squaredDistanceTo(player) >= 9.0)
                .toList();
            List<MobEntity> cameraCandidates = framedObservers.isEmpty() ? observers : framedObservers;
            MobEntity cameraMob = cameraCandidates.stream()
                .max(java.util.Comparator.comparingDouble(mob -> mob.squaredDistanceTo(player)))
                .orElse(cameraCandidates.get(0));
            ServerPlayNetworking.send(player, new PhonePhotoPayload(player.getUuid(), cameraMob.getId()));
            session.photoRequested = true;
        }
        for (MobEntity observer : observers) {
            observer.setTarget(null);
            if (!isCurled(player)) observer.getNavigation().stop();
            observer.lookAtEntity(player, 20.0F, 20.0F);
            if (!session.originalObserverHands.containsKey(observer.getUuid())) {
                session.originalObserverHands.put(observer.getUuid(), observer.getMainHandStack().copy());
            }
            if (!observer.getMainHandStack().isOf(ModItems.BULLY_PHONE)) {
                observer.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.BULLY_PHONE));
            }
        }

        // The bully first tries to reach the player. If its distance stops
        // improving for three seconds, it calls the player over and guides them
        // by movement velocity instead of teleporting.
        double bullyDistance = bully.squaredDistanceTo(player);
        if (bullyDistance > 4.0) {
            bully.setTarget(null);
            if (bullyDistance + 0.12 < session.lastBullyDistance) {
                session.lastBullyDistance = bullyDistance;
                session.lastBullyProgressAt = now;
            } else if (now - session.lastBullyProgressAt >= 60L) {
                session.forcedApproach = true;
                if (!session.calloutSent) {
                    player.sendMessage(Text.literal("[" + bully.getType().getName().getString()
                        + "] Эй, подойди сюда!").formatted(Formatting.RED, Formatting.BOLD), false);
                    session.calloutSent = true;
                }
            }

            if (now % 10L == 0L && !session.forcedApproach) {
                bully.getNavigation().startMovingTo(player, 1.05);
            }
            if (session.forcedApproach) guidePlayerTowardBully(player, bully);
            bully.lookAtEntity(player, 30.0F, 30.0F);
            return;
        }

        session.forcedApproach = false;
        freezeMob(bully, session);
        bully.setTarget(null);
        bully.getNavigation().stop();
        bully.lookAtEntity(player, 360.0F, 360.0F);
        // Curling during one-sided harassment suspends kicks; releasing Z starts the seven-second humiliation sequence.
        if (isCurled(player) || session.playerCurled) return;
        if (now - session.lastKick < 20L) return;

        session.lastKick = now;
        session.kicks++;
        if (!session.theftChecked) {
            session.theftChecked = true;
            if (player.getRandom().nextFloat() < 0.10F) {
                TheftSystem.stealInventoryItem(player, bully);
            }
        }
        bully.lookAtEntity(player, 360.0F, 360.0F);
        bully.swingHand(Hand.MAIN_HAND);
        bully.setAttacking(true);
        // One-sided bullying is staged feedback, not real combat damage.
        applyBullyHit(bully, player);

        String bullyComment = MobBehaviorSystem.bullyComment(bully, player.getRandom());
        player.sendMessage(Text.literal("[" + bully.getType().getName().getString()
            + "] наносит тебе удар! " + bullyComment)
            .formatted(Formatting.RED, Formatting.ITALIC), false);

        if (!observers.isEmpty() && now >= session.nextCrowdComment) {
            MobEntity observer = observers.get(player.getRandom().nextInt(observers.size()));
            String comment = MobBehaviorSystem.crowdComment(observer, player.getRandom());
            ServerPlayNetworking.send(player, new PhoneNewsPayload(player.getUuid(),
                observer.getType().getName().getString(), comment));
            session.nextCrowdComment = now + 60L;
        }

        if (session.kicks >= session.requiredKicks) {
            String endMessage = session.playerCurled
                ? "Ты свернулся, пережил все пинки, и им наскучило."
                : "Им наскучило. Следующий раз будет не скоро.";
            finish(player, session, now, endMessage);
        }
    }

    private static void applyBullyHit(MobEntity attacker, ServerPlayerEntity player) {
        // Crowd and one-sided bullying attacks must deal real damage to the player.
        double attackDamage = attacker.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        float damage = (float) Math.max(1.0D, Math.min(8.0D, attackDamage > 0.0D ? attackDamage : 2.0D));
        player.damage(attacker.getDamageSources().mobAttack(attacker), damage);
        player.getServerWorld().sendEntityStatus(player, (byte) 2);
        player.playSound(SoundEvents.ENTITY_PLAYER_HURT, 0.65F,
            0.88F + player.getRandom().nextFloat() * 0.18F);
    }

    private static void spitAtPlayer(MobEntity bully, ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        Vec3d direction = player.getEyePos().subtract(bully.getEyePos()).normalize();
        Vec3d origin = bully.getEyePos().add(direction.multiply(0.45));

        LlamaSpitEntity spit = new LlamaSpitEntity(EntityType.LLAMA_SPIT, world);
        spit.setOwner(bully);
        spit.setPosition(origin.x, origin.y, origin.z);
        spit.setVelocity(direction.x * 1.35, direction.y * 1.35 + 0.08, direction.z * 1.35);
        world.spawnEntity(spit);

        bully.lookAtEntity(player, 360.0F, 360.0F);
        world.playSound(null, bully.getBlockPos(), SoundEvents.ENTITY_LLAMA_SPIT,
            bully.getSoundCategory(), 0.8F, 0.85F + world.getRandom().nextFloat() * 0.25F);
    }

    private static void tickHumiliation(ServerPlayerEntity player, Session session, long now) {
        Entity entity = player.getServerWorld().getEntity(session.bullyId);
        if (entity instanceof MobEntity bully && bully.isAlive()) {
            freezeMob(bully, session);
            bully.setAttacking(false);
            bully.lookAtEntity(player, 360.0F, 360.0F);
            if (!session.urinationPoseSent) {
                ServerPlayNetworking.send(player, new MobAnimationPayload(bully.getId(), 2));
                session.urinationPoseSent = true;
            }
        }

        player.setVelocity(Vec3d.ZERO);
        player.velocityModified = true;
        player.setSprinting(false);

        if (now < session.humiliationEndsAt) return;

        Text announcement = Text.literal(session.bullyName + " обоссал " + player.getName().getString())
            .formatted(Formatting.YELLOW, Formatting.BOLD);
        player.getServer().getPlayerManager().broadcast(announcement, false);

        applyHumiliationStage(player, now);

        setCurlState(player, false);
        ServerPlayNetworking.send(player, new HarassmentStatePayload(false, true));
        finish(player, session, now, "");
    }

    private static void applyHumiliationStage(ServerPlayerEntity player, long now) {
        UrineState state = URINE_STATES.computeIfAbsent(player.getUuid(), ignored -> new UrineState());
        while (!state.humiliationTimes.isEmpty() && now - state.humiliationTimes.peekFirst() > 2L * 60L * 20L) {
            state.humiliationTimes.removeFirst();
        }
        state.humiliationTimes.addLast(now);
        state.stage = Math.min(3, state.humiliationTimes.size());
        state.expiresAt = now + 2L * 60L * 20L;

        if (state.stage == 3 && state.suffocationAt == 0L) {
            state.suffocationAt = now + 10L * 20L;
            player.getServer().getPlayerManager().broadcast(
                Text.literal(player.getName().getString() + " начинает задыхаться в моче...")
                    .formatted(Formatting.YELLOW, Formatting.BOLD), false);
        }
        broadcastHumiliationStatus(player, true, state.stage, (int)(state.expiresAt - now));
    }

    private static void broadcastHumiliationStatus(ServerPlayerEntity affected, boolean active, int stage, int durationTicks) {
        MinecraftServer server = affected.getServer();
        if (server == null) return;
        HumiliationStatusPayload payload = new HumiliationStatusPayload(affected.getUuid(), active, stage, durationTicks);
        for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }

    private static void tickUrineEffect(ServerPlayerEntity player, long now) {
        UrineState state = URINE_STATES.get(player.getUuid());
        if (state == null) return;

        if (player.isTouchingWater()) {
            URINE_STATES.remove(player.getUuid());
            URINE_DEATHS.remove(player.getUuid());
            broadcastHumiliationStatus(player, false, 0, 0);
            player.sendMessage(Text.literal("Вода смыла всю мочу. Ты спасся.").formatted(Formatting.AQUA), true);
            return;
        }

        // The two-minute window is checked when a new humiliation is added.
        // Once stage three is reached, it remains dangerous until water or death.

        if (now >= state.expiresAt || state.stage == 0) {
            URINE_STATES.remove(player.getUuid());
            broadcastHumiliationStatus(player, false, 0, 0);
            return;
        }

        // Any nearby mob with a clear line of sight can photograph the humiliated player.
        // Retry frequently when nobody is nearby, then limit successful photos to one per 10 seconds.
        if (now >= state.nextPhotoAt) {
            List<MobEntity> photographers = player.getServerWorld().getEntitiesByClass(
                MobEntity.class, player.getBoundingBox().expand(12.0),
                mob -> mob.isAlive() && mob.canSee(player)
                    && mob.squaredDistanceTo(player) >= 9.0
                    && mob.squaredDistanceTo(player) <= 144.0
            );
            if (!photographers.isEmpty()) {
                MobEntity photographer = photographers.stream()
                    .max(java.util.Comparator.comparingDouble(mob -> mob.squaredDistanceTo(player)))
                    .orElse(photographers.get(0));
                ServerPlayNetworking.send(player, new PhonePhotoPayload(player.getUuid(), photographer.getId()));
                state.nextPhotoAt = now + 200L;
            } else {
                state.nextPhotoAt = now + 40L;
            }
        }

        if (state.stage == 3 && state.suffocationAt > 0L && now >= state.suffocationAt && player.isAlive()) {
            URINE_DEATHS.add(player.getUuid());
            player.damage(player.getDamageSources().drown(), 1000.0F);
        }
    }

    private static void guidePlayerTowardBully(ServerPlayerEntity player, MobEntity bully) {
        Vec3d delta = bully.getPos().subtract(player.getPos());
        Vec3d horizontal = new Vec3d(delta.x, 0.0, delta.z);
        if (horizontal.lengthSquared() < 0.16) {
            double yaw = Math.toRadians(bully.getYaw());
            horizontal = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw));
        }
        horizontal = horizontal.normalize();
        Vec3d current = player.getVelocity();
        double vertical = current.y;
        if (delta.y < -1.0 && player.isOnGround()) vertical = -0.08;
        player.setVelocity(horizontal.x * 0.16, vertical, horizontal.z * 0.16);
        player.velocityModified = true;
        player.setSprinting(false);
    }

    public static boolean isForcedApproach(ServerPlayerEntity player) {
        Session session = SESSIONS.get(player.getUuid());
        return session != null && !session.escalated && session.forcedApproach;
    }

    private static void tickEscalation(ServerPlayerEntity player, Session session, long now) {
        ServerWorld world = player.getServerWorld();

        // Keep the original crowd involved even after the player moves away from
        // the initial 10-block harassment area. New mobs can join the pursuit.
        List<MobEntity> newcomers = world.getEntitiesByClass(
            MobEntity.class, player.getBoundingBox().expand(16.0),
            mob -> mob.isAlive() && !mob.isTeammate(player)
                && canDetectPlayer(mob, player)
        );
        for (MobEntity mob : newcomers) {
            if (claimMob(player, mob)) session.escalationMobIds.add(mob.getUuid());
        }

        List<MobEntity> attackers = new ArrayList<>();
        keepObserverPhones(world, session);

        for (UUID mobId : session.escalationMobIds) {
            Entity entity = world.getEntity(mobId);
            if (!(entity instanceof MobEntity mob) || !mob.isAlive()) continue;

            // Mark only actual members of this escalation crowd for the client-side NPC renderer.
            if (mob.squaredDistanceTo(player) <= 256.0D
                    && session.npcParticipantEntityIds.add(mob.getId())) {
                ServerPlayNetworking.send(player, new MobAnimationPayload(mob.getId(), 1));
            }

            if (!player.getUuid().equals(MOB_SESSION_OWNERS.get(mob.getUuid()))) continue;
            mob.setTarget(player);
            mob.getNavigation().startMovingTo(player, 1.15);
            mob.lookAtEntity(player, 30.0F, 30.0F);
            attackers.add(mob);
        }

        if (now - session.nextEscalation >= 20L && !attackers.isEmpty()) {
            List<MobEntity> inRange = new ArrayList<>();
            for (MobEntity mob : attackers) {
                double range = MobBehaviorSystem.isBoss(mob) ? 12.25 : 6.25;
                if (mob.squaredDistanceTo(player) <= range) {
                    inRange.add(mob);
                }
            }

            if (!inRange.isEmpty()) {
                MobEntity attacker = MobBehaviorSystem.chooseEscalationAttacker(inRange, player.getRandom());
                // Crowd attacks deal damage using the selected mob's attack attribute.
                applyBullyHit(attacker, player);
                // The crowd should still visibly hit the curled player without launching them upward or sideways.
                Vec3d velocityAfterHit = player.getVelocity();
                player.setVelocity(0.0, Math.min(0.0, velocityAfterHit.y), 0.0);
                player.velocityModified = true;
            }
            session.nextEscalation = now;
        }

        if (!player.isAlive()) finish(player, session, now, "");
    }

    private static void setRecordingActive(ServerPlayerEntity player, Session session, boolean active) {
        if (session.recordingActive == active) return;
        session.recordingActive = active;
        ServerPlayNetworking.send(player, new RecordingStatePayload(active));
    }

    private static void keepObserverPhones(ServerWorld world, Session session) {
        for (UUID mobId : session.originalObserverHands.keySet()) {
            Entity entity = world.getEntity(mobId);
            if (entity instanceof MobEntity mob && mob.isAlive()
                    && !mob.getMainHandStack().isOf(ModItems.BULLY_PHONE)) {
                mob.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.BULLY_PHONE));
            }
        }
    }

    private static void finish(ServerPlayerEntity player, Session session, long now, String message) {
        setRecordingActive(player, session, false);
        boolean leavingOutcastLock = player.isCreative() || player.isSpectator();
        if (leavingOutcastLock && isCurled(player)) {
            // Creative/spectator mode must always release a forced curl immediately.
            setCurlState(player, false);
        }
        if (player.getServer() != null) {
            removePhonesFromSessionMobs(player.getServer(), session);
        }
        restoreMobStates(player.getServer(), session);
        SESSIONS.remove(player.getUuid());
        if (session.bullyEntityId >= 0) {
            ServerPlayNetworking.send(player, new MobAnimationPayload(session.bullyEntityId, 0));
        }
        for (int entityId : session.npcParticipantEntityIds) {
            ServerPlayNetworking.send(player, new MobAnimationPayload(entityId, 0));
        }
        if (!isCurled(player) && !player.isTouchingWater() && !player.isInLava()) player.setPose(session.originalPose);
        if (isCurled(player)) pacifyNearbyForCurl(player);
        ServerPlayNetworking.send(player, leavingOutcastLock
            ? new HarassmentStatePayload(false, true)
            : new HarassmentStatePayload(false));
        NEXT_ATTEMPT.put(player.getUuid(), now + COOLDOWN);
        if (!message.isBlank()) {
            player.sendMessage(Text.literal(message).formatted(Formatting.GRAY), false);
        }
    }

    public static Text getOutcastDeathMessage(ServerPlayerEntity player) {
        if (URINE_DEATHS.contains(player.getUuid())) {
            return Text.literal(player.getName().getString() + " задохнулся в моче")
                .formatted(Formatting.YELLOW, Formatting.BOLD);
        }
        Session session = SESSIONS.get(player.getUuid());
        if (session == null || !session.escalated) return null;

        return Text.literal(player.getName().getString() + " попытался/ась не стерпеть "
            + session.bullyName);
    }

    public static void applyVanillaChoice(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        Session session = SESSIONS.get(playerId);
        if (session != null) finish(player, session, player.getServer().getTicks(), "");
        if (isCurled(player)) setCurlState(player, false);
        URINE_STATES.remove(playerId);
        URINE_DEATHS.remove(playerId);
        broadcastHumiliationStatus(player, false, 0, 0);
        VillageOutrageSystem.clear(player);
        TheftSystem.clearPlayerEffects(player);
        NEXT_ATTEMPT.remove(playerId);
        NEXT_MESSAGE.remove(playerId);
    }

    public static boolean isHarassmentSceneActive(ServerPlayerEntity player) {
        return isSessionLocked(player);
    }

    private static boolean isSessionLocked(ServerPlayerEntity player) {
        Session session = SESSIONS.get(player.getUuid());
        return session != null && !session.escalated;
    }

    private static UUID sessionOwner(Session session) {
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            if (entry.getValue() == session) return entry.getKey();
        }
        return null;
    }

    private static boolean isMobAvailableTo(ServerPlayerEntity player, MobEntity mob) {
        // School characters have dedicated schedules and must never be borrowed
        // as generic OUTCAST bullies or frozen as session bystanders.
        if (mob instanceof SchoolNpcEntity) return false;
        UUID owner = MOB_SESSION_OWNERS.get(mob.getUuid());
        if (owner == null) return true;
        if (!SESSIONS.containsKey(owner)) {
            MOB_SESSION_OWNERS.remove(mob.getUuid());
            return true;
        }
        return owner.equals(player.getUuid());
    }

    private static boolean claimMob(ServerPlayerEntity player, MobEntity mob) {
        UUID mobId = mob.getUuid();
        UUID owner = MOB_SESSION_OWNERS.get(mobId);
        if (owner != null && !SESSIONS.containsKey(owner)) {
            MOB_SESSION_OWNERS.remove(mobId);
            owner = null;
        }
        if (owner != null && !owner.equals(player.getUuid())) return false;
        MOB_SESSION_OWNERS.put(mobId, player.getUuid());
        return true;
    }

    private static void freezeMob(MobEntity mob, Session session) {
        UUID owner = MOB_SESSION_OWNERS.get(mob.getUuid());
        UUID sessionPlayer = sessionOwner(session);
        if (sessionPlayer == null || (owner != null && !owner.equals(sessionPlayer))) return;
        MOB_SESSION_OWNERS.put(mob.getUuid(), sessionPlayer);
        session.originalMobAiDisabled.putIfAbsent(mob.getUuid(), mob.isAiDisabled());
        mob.setTarget(null);
        mob.getNavigation().stop();
        mob.setVelocity(Vec3d.ZERO);
        mob.setAiDisabled(true);
    }

    private static void restoreMobStates(MinecraftServer server, Session session) {
        if (server == null || session == null) return;
        UUID owner = sessionOwner(session);
        if (owner == null) return;
        for (Map.Entry<UUID, Boolean> entry : session.originalMobAiDisabled.entrySet()) {
            if (!owner.equals(MOB_SESSION_OWNERS.get(entry.getKey()))) continue;
            for (ServerWorld world : server.getWorlds()) {
                Entity entity = world.getEntity(entry.getKey());
                if (entity instanceof MobEntity mob) {
                    mob.setAiDisabled(entry.getValue());
                    mob.setAttacking(false);
                    break;
                }
            }
        }
        session.originalMobAiDisabled.clear();
        for (Map.Entry<UUID, UUID> entry : new HashMap<>(MOB_SESSION_OWNERS).entrySet()) {
            if (!owner.equals(entry.getValue())) continue;
            for (ServerWorld world : server.getWorlds()) {
                Entity entity = world.getEntity(entry.getKey());
                if (entity instanceof MobEntity mob
                        && mob.getTarget() instanceof ServerPlayerEntity target
                        && target.getUuid().equals(owner)) {
                    mob.setTarget(null);
                    mob.setAttacking(false);
                    mob.getNavigation().stop();
                }
            }
        }
        MOB_SESSION_OWNERS.entrySet().removeIf(entry -> entry.getValue().equals(owner));
    }

    private static void removePhonesFromSessionMobs(MinecraftServer server, Session session) {
        if (server == null || session == null) return;
        Set<UUID> mobIds = new HashSet<>(session.originalObserverHands.keySet());
        mobIds.addAll(session.escalationMobIds);
        mobIds.add(session.bullyId);

        for (UUID mobId : mobIds) {
            for (ServerWorld world : server.getWorlds()) {
                Entity entity = world.getEntity(mobId);
                if (!(entity instanceof MobEntity mob)) continue;
                ItemStack originalMainHand = session.originalObserverHands.get(mobId);
                if (originalMainHand != null && mob.getMainHandStack().isOf(ModItems.BULLY_PHONE)) {
                    mob.setStackInHand(Hand.MAIN_HAND, originalMainHand.copy());
                } else if (mob.getMainHandStack().isOf(ModItems.BULLY_PHONE)) {
                    mob.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
                }
                if (mob.getOffHandStack().isOf(ModItems.BULLY_PHONE)) {
                    mob.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
                }
                break;
            }
        }
    }

    private static final class UrineState {
        private final ArrayDeque<Long> humiliationTimes = new ArrayDeque<>();
        private int stage;
        private long expiresAt;
        private long suffocationAt;
        private long nextPhotoAt;
    }

    private static final class Session {
        private final UUID bullyId;
        private final String bullyName;
        private int bullyEntityId = -1;
        private boolean urinationPoseSent;
        private int requiredKicks;
        private final long startedAt;
        private long nextCrowdComment;
        private int kicks;
        private long lastKick;
        private boolean escalated;
        private boolean playerCurled;
        private final EntityPose originalPose;
        private boolean theftChecked;
        private boolean forcedApproach;
        private boolean calloutSent;
        private boolean humiliationTriggered;
        private long humiliationEndsAt;
        private long nextSpitAt;
        private boolean recordingActive;
        private boolean recordingSuppressed;
        private boolean photoRequested;
        private boolean airborneAtStart;
        private float fallDistanceAtStart;
        private double lastBullyDistance = Double.MAX_VALUE;
        private long lastBullyProgressAt;
        private long nextEscalation;
        private final Set<UUID> escalationMobIds = new HashSet<>();
        private final Set<Integer> npcParticipantEntityIds = new HashSet<>();
        private final Map<UUID, ItemStack> originalObserverHands = new HashMap<>();
        private final Map<UUID, Boolean> originalMobAiDisabled = new HashMap<>();

        private Session(UUID bullyId, String bullyName, int requiredKicks, long startedAt, EntityPose originalPose) {
            this.bullyId = bullyId;
            this.bullyName = bullyName;
            this.requiredKicks = requiredKicks;
            this.startedAt = startedAt;
            this.originalPose = originalPose;
            this.nextCrowdComment = startedAt + 40L;
            this.nextSpitAt = startedAt + 20L;
            this.lastKick = startedAt - 10L;
        }
    }
}