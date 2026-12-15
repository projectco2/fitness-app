package gym.model;

/** Нулевой ID означает новую запись. Положительные ID выдаёт только база. */
public sealed interface Entity permits Client, Trainer, Subscription, Training, Payment {
    long id();
    Kind kind();

    // После миграции время/дата могут быть неизвестны. Для новой записи и правки они нужны.
    default void validateForSave() {}
}
