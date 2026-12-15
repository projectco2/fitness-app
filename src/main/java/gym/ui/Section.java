package gym.ui;

import gym.model.Kind;

enum Section {
    HOME(null, "Обзор", "Новый клиент"),
    CLIENTS(Kind.CLIENT, "Клиенты", "Новый клиент"),
    TRAINERS(Kind.TRAINER, "Тренеры", "Новый тренер"),
    SUBSCRIPTIONS(Kind.SUBSCRIPTION, "Абонементы", "Новый абонемент"),
    TRAININGS(Kind.TRAINING, "Тренировки", "Новая тренировка"),
    PAYMENTS(Kind.PAYMENT, "Оплаты", "Новая оплата");

    final Kind kind;
    final String title;
    final String create;

    Section(Kind kind, String title, String create) {
        this.kind = kind;
        this.title = title;
        this.create = create;
    }
}
