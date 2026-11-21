/** Комплектовщик: единственная роль, которой можно назначить задание на комплектацию. */
public class Picker extends Employee {

    public static final String ROLE = "комплектовщик";

    public Picker(String id, String fullName) {
        super(id, fullName, ROLE);
    }

    @Override
    public boolean canPick() {
        return true;
    }
}
