package gym.model;

import java.util.List;

/** Все вкладки видят один и тот же срез данных, в том числе имена для связанных записей. */
public record Snapshot(List<Client> clients, List<Trainer> trainers, List<Subscription> subscriptions,
                       List<Training> trainings, List<Payment> payments) {
    public Snapshot {
        clients = List.copyOf(clients);
        trainers = List.copyOf(trainers);
        subscriptions = List.copyOf(subscriptions);
        trainings = List.copyOf(trainings);
        payments = List.copyOf(payments);
    }

    public static Snapshot empty() {
        return new Snapshot(List.of(), List.of(), List.of(), List.of(), List.of());
    }

    public List<? extends Entity> rows(Kind kind) {
        return switch (kind) {
            case CLIENT -> clients;
            case TRAINER -> trainers;
            case SUBSCRIPTION -> subscriptions;
            case TRAINING -> trainings;
            case PAYMENT -> payments;
        };
    }
}
