package ru.enetoriator.praxis_arcana.util;

import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehavior;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Единый диспетчер для запуска анимаций AzureLib с сервера на клиент.
 * <p>
 * Избавляет от создания отдельных классов-диспетчеров под каждый блок.
 * Кэширует собранные {@link AzCommand}, чтобы не создавать лишние объекты при частых вызовах.
 */
public final class AzAnimHelper {
    /**
     * Кэш готовых команд по ключу "контроллер:анимация:режим_проигрывания".
     */
    private static final Map<String, AzCommand> CACHE = new ConcurrentHashMap<>();

    private AzAnimHelper() {}

    /**
     * Проигрывает анимацию один раз на стандартном контроллере {@code base_controller}.
     * Вызывать строго на стороне сервера ({@code !level.isClientSide()}).
     *
     * @param be            сущность блока, у которой запускается анимация
     * @param animationName точное название анимации из файла {@code .animation.json}
     */
    public static void playOnce(BlockEntity be, String animationName) {
        play(be, "base_controller", animationName, AzPlayBehaviors.PLAY_ONCE);
    }

    /**
     * Запускает зацикленную анимацию на стандартном контроллере {@code base_controller}.
     * Вызывать строго на стороне сервера ({@code !level.isClientSide()}).
     *
     * @param be            сущность блока, у которой запускается анимация
     * @param animationName точное название анимации из файла {@code .animation.json}
     */
    public static void playLoop(BlockEntity be, String animationName) {
        play(be, "base_controller", animationName, AzPlayBehaviors.LOOP);
    }

    /**
     * Базовый метод отправки команды анимации для нестандартных контроллеров или режимов.
     *
     * @param be            сущность блока
     * @param controller    имя контроллера, зарегистрированного в аниматоре
     * @param animationName название анимации в Blockbench
     * @param behavior      режим воспроизведения (один раз, цикл, удержание последнего кадра)
     */
    public static void play(BlockEntity be, String controller, String animationName, AzPlayBehavior behavior) {
        String key = controller + ":" + animationName + ":" + behavior.hashCode();
        AzCommand cmd = CACHE.computeIfAbsent(key, k -> AzCommand.create(controller, animationName, behavior));
        cmd.sendForBlockEntity(be);
    }
}
