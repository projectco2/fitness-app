package gym.model;

public record Client(long id, String name, int age, String phone) implements Entity {
    public Client {
        Checks.id(id);
        name = Checks.text(name, "ФИО");
        Checks.range(age, 1, 120, "Возраст");
        phone = Checks.text(phone, "Телефон");
        if (!phone.matches("\\+?[0-9 ()-]+") || !phone.replaceAll("[^0-9]", "").matches("[0-9]{7,15}")) {
            throw new IllegalArgumentException("Телефон: 7–15 цифр, например +7 (900) 123-45-67.");
        }
    }

    @Override public Kind kind() { return Kind.CLIENT; }
}
