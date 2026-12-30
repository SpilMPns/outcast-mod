package com.spilmpns.outcast;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Transfers the outcast role to Bob after the global iPhone outcome.
 * The persistent world choice is authoritative, so the role survives restarts.
 */
public final class BobOutcastSystem {
    private static final String ROLE_TAG = "outcast_bob_is_outcast";
    private static final long INTERVAL = 180L;
    private static final String[] CROWD_LINES = {
        "[Ученик] Теперь Боб сам знает, каково это — остаться одному.",
        "[Ученик] Странно, сегодня никто не зовёт Боба к себе.",
        "[Ученик] Кажется, его прежние друзья отвернулись.",
        "[Ученик] Боб, теперь ты не главный. Привыкай.",
        "[Ученик] Никто не хочет слушать его оправдания."
    };

    private static long nextSceneAt;
    private static int lineIndex;

    private BobOutcastSystem() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(BobOutcastSystem::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            nextSceneAt = 0L;
            lineIndex = 0;
        });
    }

    private static void tick(MinecraftServer server) {
        Boolean choice = WorldPhoneChoiceState.get(server.getOverworld()).getChoice();
        if (!Boolean.TRUE.equals(choice)) return;

        ServerWorld world = SchoolEventSystem.getSchoolWorld();
        if (world == null) return;
        VillagerEntity bob = findBob(world);
        if (bob == null) return;

        if (!bob.getCommandTags().contains(ROLE_TAG)) {
            bob.addCommandTag(ROLE_TAG);
            bob.setAiDisabled(true);
            bob.setInvulnerable(true);
            bob.setStackInHand(net.minecraft.util.Hand.MAIN_HAND,
                new net.minecraft.item.ItemStack(ModItems.PHONE));
        }

        long now = server.getTicks();
        if (now < nextSceneAt) return;
        nextSceneAt = now + INTERVAL;
        String line = CROWD_LINES[lineIndex++ % CROWD_LINES.length];

        // School NPCs visibly turn away from Bob. They remain passive and
        // inside their school campus; no NPC attacks or player data is shared.
        Box campus = new Box(bob.getBlockPos()).expand(36, 20, 36);
        List<VillagerEntity> villagers = world.getEntitiesByClass(VillagerEntity.class,
            campus, entity -> entity != bob && entity.hasCustomName()
                && !entity.getCustomName().getString().equals("Дядька"));
        for (VillagerEntity npc : villagers) {
            double dx = npc.getX() - bob.getX();
            double dz = npc.getZ() - bob.getZ();
            float awayYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            npc.setYaw(awayYaw);
            npc.setHeadYaw(awayYaw);
        }
        world.playSound(null, bob.getX(), bob.getY(), bob.getZ(),
            SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 0.35F, 0.75F);

        server.getPlayerManager().broadcast(Text.literal(line).formatted(Formatting.GRAY), false);
    }

    private static VillagerEntity findBob(ServerWorld world) {
        BlockPos schoolCenter = SchoolEventSystem.getRoofCenter();
        if (schoolCenter == null) return null;
        return world.getEntitiesByClass(VillagerEntity.class,
            new Box(schoolCenter).expand(64, 32, 64),
            entity -> entity.hasCustomName()
                && entity.getCustomName().getString().equals("Задира Боб"))
            .stream().findFirst().orElse(null);
    }
}
