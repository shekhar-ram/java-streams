import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class EmployeeCsvWriter {
    static void writeLines(Stream<String> lines, Path outFile) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                outFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            lines.forEach(line -> {
                try {
                    writer.write(line);
                    writer.newLine();
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String toCsvLine(EmployeeCsvStream.Employee e) {
        return String.join(",",
                String.valueOf(e.id()),
                e.firstName(),
                e.lastName(),
                e.email(),
                String.valueOf(e.age()),
                e.city(),
                e.department(),
                String.valueOf(e.salary()),
                e.joinDate().toString(),
                String.valueOf(e.active()));
    }

    private static final String CSV_HEADER =
            "id,first_name,last_name,email,age,city,department,salary,join_date,active";

    public static void main(String[] args) {
        Path inFile = Path.of(args.length > 0 ? args[0] : "employees_1m.csv");

        // 1) FILTER + WRITE: active employees earning > 100k -> new CSV
        Path highEarnersFile = Path.of("high_earners.csv");
        Stream<String> highEarnerLines = Stream.concat(
                Stream.of(CSV_HEADER),
                EmployeeCsvStream.parse(inFile)
                        .filter(EmployeeCsvStream.Employee::active)
                        .filter(e -> e.salary() > 100_000)
                        .map(EmployeeCsvWriter::toCsvLine)
        );
        writeLines(highEarnerLines, highEarnersFile);
        System.out.println("Wrote " + highEarnersFile);

        // 2) MAP + WRITE: just emails of everyone in Engineering, one per line
        Path emailsFile = Path.of("engineering_emails.txt");
        writeLines(
                EmployeeCsvStream.parse(inFile)
                        .filter(e -> e.department().equals("Engineering"))
                        .map(EmployeeCsvStream.Employee::email),
                emailsFile
        );
        System.out.println("Wrote " + emailsFile);

        // 3) REDUCE (groupingBy + averaging) + WRITE: department salary report
        Map<String, Double> avgByDept = EmployeeCsvStream.parse(inFile)
                .collect(Collectors.groupingBy(EmployeeCsvStream.Employee::department,
                        Collectors.averagingInt(EmployeeCsvStream.Employee::salary)));

        Path reportFile = Path.of("department_salary_report.csv");
        Stream<String> reportLines = Stream.concat(
                Stream.of("department,average_salary"),
                avgByDept.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(en -> en.getKey() + "," + String.format("%.2f", en.getValue()))
        );
        writeLines(reportLines, reportFile);
        System.out.println("Wrote " + reportFile);

        // 4) Alternative one-liner style using Collectors.joining, for smaller outputs
        //    (loads the whole result into memory as one String — fine for small streams,
        //    avoid this for million-row output).
        try {
            String csv = CSV_HEADER + "\n" + EmployeeCsvStream.parse(inFile)
                    .filter(e -> e.age() > 60)
                    .map(EmployeeCsvWriter::toCsvLine)
                    .collect(Collectors.joining("\n"));
            Files.writeString(Path.of("retiring_soon.csv"), csv,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            System.out.println("Wrote retiring_soon.csv");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

