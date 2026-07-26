import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class EmployeeCsvStream {
    static final class Employee {
        private final int id;
        private final String firstName;
        private final String lastName;
        private final String email;
        private final int age;
        private final String city;
        private final String department;
        private final int salary;
        private final LocalDate joinDate;
        private final boolean active;

        Employee(int id, String firstName, String lastName, String email, int age,
                 String city, String department, int salary, LocalDate joinDate, boolean active) {
            this.id = id;
            this.firstName = firstName;
            this.lastName = lastName;
            this.email = email;
            this.age = age;
            this.city = city;
            this.department = department;
            this.salary = salary;
            this.joinDate = joinDate;
            this.active = active;
        }

        int id() { return id; }
        String firstName() { return firstName; }
        String lastName() { return lastName; }
        String email() { return email; }
        int age() { return age; }
        String city() { return city; }
        String department() { return department; }
        int salary() { return salary; }
        LocalDate joinDate() { return joinDate; }
        boolean active() { return active; }

        String fullName() {
            return firstName + " " + lastName;
        }

        @Override
        public String toString() {
            return fullName() + " (" + department + ", $" + salary + ")";
        }
    }

    static Stream<Employee> parse(Path csvFile) {
        try {
            return Files.lines(csvFile)
                    .skip(1)                       // skip header row
                    .filter(line -> !line.isBlank())
                    .map(EmployeeCsvStream::toEmployee);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Employee toEmployee(String line) {
        String[] f = line.split(",");
        return new Employee(
                Integer.parseInt(f[0].trim()),
                f[1].trim(),
                f[2].trim(),
                f[3].trim(),
                Integer.parseInt(f[4].trim()),
                f[5].trim(),
                f[6].trim(),
                Integer.parseInt(f[7].trim()),
                LocalDate.parse(f[8].trim()),
                Boolean.parseBoolean(f[9].trim())
        );
    }

    public static void main(String[] args) {
        Path csvFile = Path.of(args.length > 0 ? args[0] : "random_data.csv");

        // 1) FILTER: active employees in Engineering earning over 80k
        List<Employee> filtered = parse(csvFile)
                .filter(e -> e.active())
                .filter(e -> e.department().equals("Engineering"))
                .filter(e -> e.salary() > 80_000)
                .collect(Collectors.toList());
        System.out.println("Active Engineering employees earning > 80k: " + filtered.size());
        filtered.forEach(e -> System.out.println("  " + e.fullName() + " - $" + e.salary()));

        // 2) MAP: full name + email for everyone under 30
        List<String> youngContacts = parse(csvFile)
                .filter(e -> e.age() < 30)
                .map(e -> e.fullName() + " <" + e.email() + ">")
                .sorted()
                .collect(Collectors.toList());
        System.out.println("\nContacts under 30 (" + youngContacts.size() + "):");
        youngContacts.forEach(c -> System.out.println("  " + c));

        // 3) REDUCE: total payroll (sum of salaries)
        int totalPayroll = parse(csvFile)
                .map(Employee::salary)
                .reduce(0, Integer::sum);
        System.out.println("\nTotal payroll: $" + totalPayroll);

        // 3b) REDUCE: highest-paid employee
        parse(csvFile)
                .reduce((a, b) -> a.salary() >= b.salary() ? a : b)
                .ifPresent(top -> System.out.println("Highest paid: " + top.fullName() + " ($" + top.salary() + ")"));

        // 4) Combined pipeline: average salary by department (filter -> group -> reduce)
        Map<String, Double> avgSalaryByDept = parse(csvFile)
                .filter(Employee::active)
                .collect(Collectors.groupingBy(
                        Employee::department,
                        Collectors.averagingInt(Employee::salary)
                ));
        System.out.println("\nAverage salary by department (active only):");
        avgSalaryByDept.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(en -> System.out.printf("  %-12s $%.2f%n", en.getKey(), en.getValue()));

        // 5) Count active vs inactive using reduce-style collector
        Map<Boolean, Long> activeCounts = parse(csvFile)
                .collect(Collectors.partitioningBy(Employee::active, Collectors.counting()));
        System.out.println("\nActive: " + activeCounts.get(true) + ", Inactive: " + activeCounts.get(false));

        // 6) Oldest employee per city (map -> reduce via groupingBy + maxBy)
        Map<String, Employee> oldestPerCity = parse(csvFile)
                .collect(Collectors.groupingBy(
                        Employee::city,
                        Collectors.collectingAndThen(
                                Collectors.maxBy(Comparator.comparingInt(Employee::age)),
                                opt -> opt.orElseThrow()
                        )
                ));
        System.out.println("\nOldest employee per city:");
        oldestPerCity.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(en -> System.out.println("  " + en.getKey() + ": " + en.getValue().fullName()
                        + " (" + en.getValue().age() + ")"));

		// 7) Active New York Employees
        List<Employee> newYorkers = parse(csvFile)
                .filter(e -> e.active())
                .filter(e -> e.city().equals("New York"))
                .filter(e -> e.age() == 57)
                .collect(Collectors.toList());
        System.out.println("Active New York employees: " + newYorkers.size());
        newYorkers.forEach(e -> System.out.println("  " + e.fullName()));
    }
}
