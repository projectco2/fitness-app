package gym.model;

public enum Kind {
    CLIENT(Client.class), TRAINER(Trainer.class), SUBSCRIPTION(Subscription.class),
    TRAINING(Training.class), PAYMENT(Payment.class);

    private final Class<? extends Entity> type;

    Kind(Class<? extends Entity> type) {
        this.type = type;
    }

    public Class<? extends Entity> type() {
        return type;
    }
}
