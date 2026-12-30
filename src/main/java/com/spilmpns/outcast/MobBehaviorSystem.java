package com.spilmpns.outcast;

import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.LlamaEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

/**
 * Central behavior profiles for the outcast system.
 * All MobEntity types can participate; common mob families and bosses have
 * their own taunts, while unknown/future mobs receive a generic profile.
 */
public final class MobBehaviorSystem {
    private static final long LLAMA_SPIT_COOLDOWN = 100L;
    private static final Map<UUID, Long> NEXT_LLAMA_SPIT = new HashMap<>();

    private static final String[] DEFAULT_BULLY = {
        "Тебя даже прогонять скучно.", "Ты здесь лишний. Все уже поняли.",
        "Неужели это твой лучший план?", "Даже смотреть на тебя утомительно.",
        "Ты опять решил, что тебя здесь ждут?", "Серьёзно? Это весь твой ответ?",
        "Даже случайный моб справился бы лучше.", "Не мешай, взрослые мобы разговаривают.",
        "Твоё появление — главный повод разойтись.", "Ты всегда так неловко стоишь?",
        "Мы уже спорим, когда ты наконец уйдёшь.", "Не переживай, тебя никто не звал.",
        "Даже блоки стараются от тебя отвернуться.", "У тебя талант всё испортить.",
        "Сделай одолжение — постой тихо.", "Ты снова перепутал своё место.",
        "Никто не впечатлён. Даже я.", "Вот это выступление. Можно заканчивать?",
        "Тебя заметили. К сожалению.", "Кажется, ты опять не понял намёк."
    };
    private static final String[] DEFAULT_CROWD = {
        "Смотрите, он опять пытается.", "Кто-нибудь, запишите это.",
        "Не вмешивайтесь, это представление.", "Он правда думает, что справится?",
        "Камеру держи ровнее, это исторический момент.", "Я это пересмотрю ещё раз.",
        "Он даже не заметил, что мы снимаем.", "Тихо, сейчас будет самое смешное.",
        "Отправлю запись в общий чат.", "У него каждый день премьера провала.",
        "Ставлю телефон на запись. Продолжайте.", "Кто-нибудь принёс попкорн?",
        "Он опять пытается выглядеть уверенно.", "Не моргай, пропустишь кульминацию.",
        "Снимай вертикально, это для всех.", "Я бы помог, но мне интереснее смотреть.",
        "Такое даже специально не повторить.", "Запись получилась отличная. Позор — тоже.",
        "Улыбнись в камеру! Хотя ладно.", "Ещё один момент в нашу коллекцию."
    };

    private MobBehaviorSystem() {}

    public static void reset() {
        NEXT_LLAMA_SPIT.clear();
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (now % 10L != 0L) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator() || player.isCreative() || RoofEventSystem.isVanillaPlayer(player)
                    || RoofEventSystem.isLockedOnRoof(player)
                    || ShameEventSystem.isQueuedOrActive(player.getUuid()) || SchoolEventSystem.isLocked(player)
                    || OutcastMod.isHarassmentSceneActive(player) || OutcastMod.isCurled(player)) continue;
            ServerWorld world = player.getServerWorld();

            List<LlamaEntity> llamas = world.getEntitiesByClass(
                LlamaEntity.class,
                player.getBoundingBox().expand(8.0),
                llama -> llama.isAlive() && !llama.isRemoved()
                    && llama.squaredDistanceTo(player) <= 64.0
                    && now >= NEXT_LLAMA_SPIT.getOrDefault(llama.getUuid(), 0L)
            );

            for (LlamaEntity llama : llamas) {
                llama.lookAtEntity(player, 45.0F, 45.0F);
                llama.shootAt(player, 1.0F);
                NEXT_LLAMA_SPIT.put(llama.getUuid(), now + LLAMA_SPIT_COOLDOWN);
            }
        }

        if (now % 1200L == 0L) {
            NEXT_LLAMA_SPIT.keySet().removeIf(id -> {
                for (ServerWorld world : server.getWorlds()) {
                    if (world.getEntity(id) != null) return false;
                }
                return true;
            });
        }
    }

    public static String bullyComment(MobEntity mob, Random random) {
        String path = Registries.ENTITY_TYPE.getId(mob.getType()).getPath();
        String[] lines = switch (path) {
            case "creeper" -> new String[] {
                "Подойди поближе. У меня для тебя сюрприз.",
                "Твои планы сейчас громко закончатся.",
                "Даже мой фитиль работает увереннее тебя.",
                "Я уже передумал взрываться. Ты и так всё испортил.",
                "Твои попытки спрятаться смешнее любого фейерверка.",
                "Подойди. Хочу рассмотреть этот провал поближе.",
                "Ты медленнее моего собственного таймера."
            };
            case "zombie", "husk", "drowned", "zombie_villager" -> new String[] {
                "Бу! И это всё равно страшнее твоих идей.",
                "Я медленный, но даже так тебя догнал.",
                "От тебя уже давно все отвернулись.",
                "Я встал из могилы, а ты всё ещё не собрался.",
                "Даже мои шаги звучат увереннее твоих решений.",
                "Ты выглядишь так, будто проиграл ещё до начала.",
                "Не бойся, я не кусаюсь. Просто осуждаю."
            };
            case "skeleton", "stray", "bogged", "wither_skeleton",
                 "pillager", "vindicator", "evoker", "illusioner" -> new String[] {
                "Стой смирно. Так проще попасть в цель.",
                "У тебя даже уклонение не получается.",
                "Смотри, как надо действовать.",
                "Ты даже мимо собственной цели промахиваешься.",
                "Я бы объяснил, но ты всё равно не попадёшь в тему.",
                "Постой ровно. Хотя это тебе тоже сложно.",
                "Твоя меткость — отдельная комедия."
            };
            case "spider", "cave_spider" -> new String[] {
                "Паутина уже готова. Место для тебя тоже.",
                "Куда ни побежишь — я найду дорогу.",
                "Даже стены от тебя отворачиваются.",
                "Я плету сеть быстрее, чем ты строишь планы.",
                "Не суетись. Ты уже запутался.",
                "Я бы показал выход, но ты опять потеряешься.",
                "Даже моя паутина выглядит организованнее тебя."
            };
            case "enderman" -> new String[] {
                "Не смотри на меня. Хотя кому ты нужен?",
                "Я переношу блоки, а ты только проблемы.",
                "Исчезни. Это мой совет.",
                "Я перемещаюсь между измерениями, а ты не можешь найти выход.",
                "Не смотри так. Мне и без тебя неловко.",
                "Даже эндер-жемчуг не спасёт твою репутацию.",
                "Ты здесь случайно или всегда такой потерянный?"
            };
            case "slime", "magma_cube" -> new String[] {
                "Прыг-прыг. А ты всё ещё на месте.",
                "Даже кубик умеет двигаться лучше тебя.",
                "Отскочи, пока не поздно."
            };
            case "witch" -> new String[] {
                "Мне даже зелье не нужно, чтобы тебя осудить.",
                "У меня есть рецепт. Тебе он не поможет.",
                "Твоя репутация хуже любого эффекта."
            };
            case "warden" -> new String[] {
                "Я услышал твою неудачу ещё издалека.",
                "Тише. Даже тьма не хочет тебя слушать.",
                "Тебе не спрятаться от внимания."
            };
            case "wither" -> new String[] {
                "Три головы — и ни одной причины тебя уважать.",
                "Даже пустота выглядит перспективнее тебя.",
                "Тебя заметили. Это плохая новость."
            };
            case "ender_dragon" -> new String[] {
                "Ты заблудился даже в собственном мире.",
                "Край был спокойнее до твоего появления.",
                "Возвращайся туда, откуда пришёл."
            };
            case "ravager" -> new String[] {
                "Отойди с дороги. Здесь решают не словами.",
                "Ты даже не выглядишь препятствием.",
                "Деревня уже знает, кто здесь лишний."
            };
            case "iron_golem" -> new String[] {
                "Я охраняю деревню. От таких, как ты.",
                "Тебе здесь не рады. Это приказ.",
                "Не испытывай моё терпение."
            };
            case "piglin", "piglin_brute", "hoglin", "zoglin" -> new String[] {
                "Твои вещи выглядят лучше, чем твои решения.",
                "Ты не заслужил даже нашего внимания.",
                "Уходи, пока мы не передумали."
            };
            case "phantom" -> new String[] {
                "Даже ночью от тебя нет покоя.",
                "Ты не выспался? Мир тоже.",
                "Я прилетел посмотреть на твой очередной провал."
            };
            case "wolf" -> new String[] {
                "Кость оставь себе. Я не собираюсь быть твоим питомцем.",
                "Ты решил купить мою преданность одной косточкой?",
                "Я сам выбираю стаю. И тебя там нет.",
                "Не командуй мной. Даже волки так не делают."
            };
            case "cat" -> new String[] {
                "Рыбой меня не подкупить. Иди погуляй.",
                "Думаешь, я подойду к тебе за этой рыбой? Мечтай.",
                "Я не твой питомец. Даже не начинай.",
                "Сначала научись вести себя, потом зови."
            };
            case "parrot" -> new String[] {
                "Повторяю за тобой: не-а, не-а!",
                "Зёрна оставь. Я лучше полечу подальше.",
                "Даже я не стану сидеть у тебя на плече.",
                "Ты зовёшь меня? А я делаю вид, что не слышу."
            };
            case "horse", "donkey", "mule", "camel" -> new String[] {
                "Седло приготовил? А разрешение спросить забыл.",
                "На мне не поедешь. Найди себе другой транспорт.",
                "Я не повезу того, кто даже спросить нормально не умеет.",
                "Отойди. Я сам решаю, кого подпускать."
            };
            case "llama", "trader_llama" -> new String[] {
                "Пф-ф! Думаешь, я пойду за тобой?",
                "Мешки на меня не вешай. Сам тащи свои проблемы.",
                "Пф-ф! Это мой караван, а ты тут лишний.",
                "Угощение оставь себе. Я никуда с тобой не пойду."
            };
            default -> DEFAULT_BULLY;
        };
        return lines[random.nextInt(lines.length)];
    }

    public static String crowdComment(MobEntity mob, Random random) {
        String path = Registries.ENTITY_TYPE.getId(mob.getType()).getPath();
        String[] lines = switch (path) {
            case "creeper" -> new String[] {
                "Сейчас будет громко. Снимайте!",
                "Я бы взорвался от такого позора."
            };
            case "skeleton", "stray", "bogged", "wither_skeleton" -> new String[] {
                "У меня уже готова стрела для этого цирка.",
                "Даже мишень ведёт себя увереннее."
            };
            case "spider", "cave_spider" -> new String[] {
                "Запутался ещё до начала.",
                "Я бы сплёл сеть, но он и так застрял.",
                "Снимай крупнее, он опять не знает, что делать.",
                "Мне нравится момент, когда он делает вид, что всё под контролем.",
                "Кто-нибудь объяснит ему, что это не тренировка?",
                "Не отвлекайтесь, он сейчас снова удивит нас."
            };
            case "villager", "wandering_trader" -> new String[] {
                "Хм. Торговля с ним всё равно закрыта.",
                "Я такого покупателя не обслуживаю."
            };
            case "warden" -> new String[] {
                "Даже без звука понятно, что происходит.",
                "Тишина была бы лучше."
            };
            case "ender_dragon", "wither" -> new String[] {
                "Даже нам пришлось отвлечься на это.",
                "Запомните этот момент. Такое не каждый день."
            };
            case "llama", "trader_llama" -> new String[] {
                "Пф-ф! Вот это зрелище.",
                "Не подходи. Я просто наблюдаю.",
                "Пф-ф! Даже мой плевок был бы содержательнее.",
                "Снимай, пока он не убежал.",
                "Я бы отвернулась, но это слишком смешно.",
                "Вот это зрелище. Даже жевать перестала."
            };
            case "wolf" -> new String[] {
                "Он правда думал, что волк станет его слушаться?",
                "Запиши это. Даже кость не помогла.",
                "Я бы завыл, но и так смешно."
            };
            case "cat" -> new String[] {
                "Рыба не сработала. Какая неожиданность.",
                "Кот уже решил, что он неудачник. И правильно.",
                "Снимай, пока он ещё пытается."
            };
            case "parrot" -> new String[] {
                "Повторяю: не-а! Не-а!",
                "Даже попугай отказался его слушать.",
                "Вот это отказ. Запись сохрани."
            };
            case "horse", "donkey", "mule", "camel" -> new String[] {
                "Даже прокатиться ему не дали.",
                "Лошадь увидела его и сразу передумала.",
                "Кто-нибудь, снимите это фиаско."
            };
            default -> DEFAULT_CROWD;
        };
        return lines[random.nextInt(lines.length)];
    }

    public static boolean isBoss(MobEntity mob) {
        return mob instanceof EnderDragonEntity
            || mob instanceof WitherEntity
            || mob instanceof WardenEntity;
    }

    public static MobEntity chooseEscalationAttacker(List<MobEntity> attackers, Random random) {
        List<MobEntity> bosses = new ArrayList<>();
        for (MobEntity mob : attackers) {
            if (isBoss(mob)) bosses.add(mob);
        }

        if (!bosses.isEmpty() && random.nextFloat() < 0.75F) {
            return bosses.get(random.nextInt(bosses.size()));
        }
        return attackers.get(random.nextInt(attackers.size()));
    }
}
