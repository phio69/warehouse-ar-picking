/**
 * Сотрудник склада (сущность employee).
 * Базовый класс для контролера и диспетчера: комплектовать заказы они не могут.
 */
public class Employee {

    private final String id;
    private final String fullName;
    private final String role;

    public Employee(String id, String fullName, String role) {
        this.id = id;
        this.fullName = fullName;
        this.role = role;
    }

    /** Создает объект нужного класса по роли из файла сотрудников. */
    public static Employee create(String id, String fullName, String role) {
        if (Picker.ROLE.equals(role)) {
            return new Picker(id, fullName);
        }
        return new Employee(id, fullName, role);
    }

    /** Может ли сотрудник выполнять задание на комплектацию. */
    public boolean canPick() {
        return false;
    }

    public String getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }
}
