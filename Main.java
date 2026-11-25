import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

/**
 * Student Placement Eligibility Checker
 * A small terminal-based college project using basic classes, lists and files.
 */
public class Main {
    private static final Scanner input = new Scanner(System.in);
    private static final List<Student> students = new ArrayList<>();
    private static final List<Company> companies = new ArrayList<>();
    private static final Path DATA_FOLDER = Paths.get("placement_data");
    private static final Path STUDENT_FILE = DATA_FOLDER.resolve("students.txt");
    private static final Path COMPANY_FILE = DATA_FOLDER.resolve("companies.txt");
    private static final Path REPORT_FILE = DATA_FOLDER.resolve("placement_report.csv");

    public static void main(String[] args) {
        try {
            Files.createDirectories(DATA_FOLDER);
        } catch (IOException e) {
            System.out.println("Could not create data folder: " + e.getMessage());
            return;
        }
        migrateOldData();
        loadStudents();
        loadCompanies();

        System.out.println("==========================================");
        System.out.println("  STUDENT PLACEMENT ELIGIBILITY CHECKER");
        System.out.println("==========================================");

        boolean running = true;
        while (running) {
            showMenu();
            int choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1: addStudent(); break;
                case 2: showStudents(); break;
                case 3: addCompany(); break;
                case 4: showCompanies(); break;
                case 5: checkEligibility(); break;
                case 6: rankStudents(); break;
                case 7: exportReport(); break;
                case 8:
                    saveStudents();
                    saveCompanies();
                    System.out.println("Data saved. Goodbye!");
                    running = false;
                    break;
                default: System.out.println("Please choose a number from 1 to 8.");
            }
        }
        input.close();
    }

    private static void showMenu() {
        System.out.println("\n--------------- MENU ----------------");
        System.out.println("1. Add student academic record");
        System.out.println("2. View student records");
        System.out.println("3. Add company eligibility criteria");
        System.out.println("4. View company criteria");
        System.out.println("5. Generate eligible student list");
        System.out.println("6. Rank students by CGPA");
        System.out.println("7. Export placement report");
        System.out.println("8. Save and exit");
    }

    private static void addStudent() {
        System.out.println("\nAdd Student");
        String id = readNonEmpty("Student ID: ");
        if (findStudent(id) != null) {
            System.out.println("That student ID already exists.");
            return;
        }
        String name = readNonEmpty("Student name: ");
        String department = readNonEmpty("Department: ");
        double cgpa = readDouble("CGPA (0.0 to 10.0): ", 0.0, 10.0);
        int backlogs = readIntInRange("Number of active backlogs: ", 0, 100);
        students.add(new Student(id, name, department, cgpa, backlogs));
        saveStudents();
        System.out.println("Student record saved.");
    }

    private static void showStudents() {
        if (students.isEmpty()) {
            System.out.println("No student records found. Add a student first.");
            return;
        }
        printStudentHeader();
        for (Student student : students) printStudent(student);
    }

    private static void addCompany() {
        System.out.println("\nAdd Company Eligibility Criteria");
        String name = readNonEmpty("Company name: ");
        for (Company company : companies) {
            if (company.name.equalsIgnoreCase(name)) {
                System.out.println("A company with that name already exists.");
                return;
            }
        }
        double minCgpa = readDouble("Minimum CGPA (0.0 to 10.0): ", 0.0, 10.0);
        int maxBacklogs = readIntInRange("Maximum active backlogs allowed: ", 0, 100);
        String departmentText = readNonEmpty("Allowed departments (comma-separated, or ALL): ");
        List<String> allowedDepartments = new ArrayList<>();
        if (!departmentText.equalsIgnoreCase("ALL")) {
            for (String department : departmentText.split(",")) {
                if (!department.trim().isEmpty()) allowedDepartments.add(department.trim());
            }
        }
        companies.add(new Company(name, minCgpa, maxBacklogs, allowedDepartments));
        saveCompanies();
        System.out.println("Company criteria saved.");
    }

    private static void showCompanies() {
        if (companies.isEmpty()) {
            System.out.println("No company criteria found. Add a company first.");
            return;
        }
        System.out.printf("\n%-24s %-12s %-12s %s%n", "COMPANY", "MIN CGPA", "MAX BACKLOGS", "DEPARTMENTS");
        System.out.println("--------------------------------------------------------------------------");
        for (Company company : companies) {
            System.out.printf("%-24s %-12.2f %-12d %s%n", company.name, company.minCgpa,
                    company.maxBacklogs, company.departmentText());
        }
    }

    private static void checkEligibility() {
        if (companies.isEmpty()) {
            System.out.println("Add company criteria before checking eligibility.");
            return;
        }
        showCompanies();
        String companyName = readNonEmpty("Enter company name: ");
        Company company = findCompany(companyName);
        if (company == null) {
            System.out.println("Company not found.");
            return;
        }
        List<Student> eligible = getEligibleStudents(company);
        eligible.sort(Comparator.comparingDouble((Student s) -> s.cgpa).reversed());
        System.out.println("\nEligible students for " + company.name + ": " + eligible.size());
        if (eligible.isEmpty()) {
            System.out.println("No students meet this company's criteria.");
        } else {
            printStudentHeader();
            for (Student student : eligible) printStudent(student);
        }
    }

    private static void rankStudents() {
        if (students.isEmpty()) {
            System.out.println("No student records found. Add a student first.");
            return;
        }
        List<Student> ranked = new ArrayList<>(students);
        ranked.sort(Comparator.comparingDouble((Student s) -> s.cgpa).reversed()
                .thenComparingInt(s -> s.backlogs));
        System.out.println("\nStudents ranked by CGPA (higher CGPA ranks first)");
        System.out.printf("%-6s %-12s %-22s %-18s %-8s %-10s%n", "RANK", "ID", "NAME", "DEPARTMENT", "CGPA", "BACKLOGS");
        System.out.println("-----------------------------------------------------------------------------");
        for (int i = 0; i < ranked.size(); i++) {
            Student s = ranked.get(i);
            System.out.printf("%-6d %-12s %-22s %-18s %-8.2f %-10d%n", i + 1, s.id,
                    s.name, s.department, s.cgpa, s.backlogs);
        }
    }

    private static void exportReport() {
        if (companies.isEmpty()) {
            System.out.println("Add company criteria before exporting a placement report.");
            return;
        }
        try (BufferedWriter writer = Files.newBufferedWriter(REPORT_FILE, StandardCharsets.UTF_8)) {
            writer.write("Company,Student ID,Student Name,Department,CGPA,Backlogs,Status");
            writer.newLine();
            for (Company company : companies) {
                List<Student> eligible = getEligibleStudents(company);
                eligible.sort(Comparator.comparingDouble((Student s) -> s.cgpa).reversed());
                for (Student student : eligible) {
                    writer.write(csv(company.name) + "," + csv(student.id) + "," + csv(student.name) + ","
                            + csv(student.department) + "," + student.cgpa + "," + student.backlogs + ",Eligible");
                    writer.newLine();
                }
            }
            System.out.println("Placement report exported to " + REPORT_FILE.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("Could not export report: " + e.getMessage());
        }
    }

    private static List<Student> getEligibleStudents(Company company) {
        List<Student> eligible = new ArrayList<>();
        for (Student student : students) {
            boolean cgpaOk = student.cgpa >= company.minCgpa;
            boolean backlogOk = student.backlogs <= company.maxBacklogs;
            boolean departmentOk = company.allowedDepartments.isEmpty();
            for (String department : company.allowedDepartments) {
                if (department.equalsIgnoreCase(student.department)) departmentOk = true;
            }
            if (cgpaOk && backlogOk && departmentOk) eligible.add(student);
        }
        return eligible;
    }

    private static void printStudentHeader() {
        System.out.printf("\n%-12s %-22s %-18s %-8s %-10s%n", "ID", "NAME", "DEPARTMENT", "CGPA", "BACKLOGS");
        System.out.println("------------------------------------------------------------------------");
    }

    private static void printStudent(Student s) {
        System.out.printf("%-12s %-22s %-18s %-8.2f %-10d%n", s.id, s.name, s.department, s.cgpa, s.backlogs);
    }

    private static Student findStudent(String id) {
        for (Student student : students) if (student.id.equalsIgnoreCase(id)) return student;
        return null;
    }

    private static Company findCompany(String name) {
        for (Company company : companies) if (company.name.equalsIgnoreCase(name)) return company;
        return null;
    }

    private static String readNonEmpty(String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = input.nextLine().trim();
            if (!value.isEmpty()) return value;
            System.out.println("This value cannot be empty.");
        }
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return Integer.parseInt(input.nextLine().trim()); }
            catch (NumberFormatException e) { System.out.println("Enter a whole number."); }
        }
    }

    private static int readIntInRange(String prompt, int min, int max) {
        while (true) {
            int value = readInt(prompt);
            if (value >= min && value <= max) return value;
            System.out.println("Enter a value from " + min + " to " + max + ".");
        }
    }

    private static double readDouble(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            try {
                double value = Double.parseDouble(input.nextLine().trim());
                if (value >= min && value <= max) return value;
                System.out.println("Enter a value from " + min + " to " + max + ".");
            } catch (NumberFormatException e) { System.out.println("Enter a valid number."); }
        }
    }

    private static void loadStudents() {
        if (!Files.exists(STUDENT_FILE)) return;
        try {
            for (String line : Files.readAllLines(STUDENT_FILE, StandardCharsets.UTF_8)) {
                String[] p = line.split("\\t", -1);
                if (p.length == 5) students.add(new Student(p[0], p[1], p[2], Double.parseDouble(p[3]), Integer.parseInt(p[4])));
            }
        } catch (Exception e) { System.out.println("Could not read student data: " + e.getMessage()); }
    }

    // Copy files from the old location used by earlier versions of the project.
    // Existing originals are left in place, and files already in placement_data are not replaced.
    private static void migrateOldData() {
        Path oldFolder = Paths.get(System.getProperty("user.home"));
        copyIfMissing(oldFolder.resolve("students.txt"), STUDENT_FILE);
        copyIfMissing(oldFolder.resolve("companies.txt"), COMPANY_FILE);
        copyIfMissing(oldFolder.resolve("placement_report.csv"), REPORT_FILE);
    }

    private static void copyIfMissing(Path oldFile, Path newFile) {
        if (!Files.exists(newFile) && Files.exists(oldFile)) {
            try {
                Files.copy(oldFile, newFile);
                System.out.println("Copied existing data to " + newFile.toAbsolutePath());
            } catch (IOException e) {
                System.out.println("Could not copy " + oldFile.getFileName() + ": " + e.getMessage());
            }
        }
    }

    private static void saveStudents() {
        try (BufferedWriter writer = Files.newBufferedWriter(STUDENT_FILE, StandardCharsets.UTF_8)) {
            for (Student s : students) {
                writer.write(clean(s.id) + "\t" + clean(s.name) + "\t" + clean(s.department) + "\t" + s.cgpa + "\t" + s.backlogs);
                writer.newLine();
            }
        } catch (IOException e) { System.out.println("Could not save student data: " + e.getMessage()); }
    }

    private static void loadCompanies() {
        if (!Files.exists(COMPANY_FILE)) return;
        try {
            for (String line : Files.readAllLines(COMPANY_FILE, StandardCharsets.UTF_8)) {
                String[] p = line.split("\\t", -1);
                if (p.length == 4) {
                    List<String> departments = new ArrayList<>();
                    if (!p[3].isEmpty()) for (String d : p[3].split(",")) departments.add(d);
                    companies.add(new Company(p[0], Double.parseDouble(p[1]), Integer.parseInt(p[2]), departments));
                }
            }
        } catch (Exception e) { System.out.println("Could not read company data: " + e.getMessage()); }
    }

    private static void saveCompanies() {
        try (BufferedWriter writer = Files.newBufferedWriter(COMPANY_FILE, StandardCharsets.UTF_8)) {
            for (Company c : companies) {
                StringBuilder departments = new StringBuilder();
                for (String d : c.allowedDepartments) {
                    if (departments.length() > 0) departments.append(',');
                    departments.append(clean(d));
                }
                writer.write(clean(c.name) + "\t" + c.minCgpa + "\t" + c.maxBacklogs + "\t" + departments);
                writer.newLine();
            }
        } catch (IOException e) { System.out.println("Could not save company data: " + e.getMessage()); }
    }

    private static String clean(String value) { return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' '); }

    private static String csv(String value) { return "\"" + value.replace("\"", "\"\"") + "\""; }

    private static class Student {
        String id, name, department;
        double cgpa;
        int backlogs;
        Student(String id, String name, String department, double cgpa, int backlogs) {
            this.id = id; this.name = name; this.department = department; this.cgpa = cgpa; this.backlogs = backlogs;
        }
    }

    private static class Company {
        String name;
        double minCgpa;
        int maxBacklogs;
        List<String> allowedDepartments;
        Company(String name, double minCgpa, int maxBacklogs, List<String> allowedDepartments) {
            this.name = name; this.minCgpa = minCgpa; this.maxBacklogs = maxBacklogs; this.allowedDepartments = allowedDepartments;
        }
        String departmentText() {
            if (allowedDepartments.isEmpty()) return "ALL";
            StringBuilder result = new StringBuilder();
            for (String department : allowedDepartments) {
                if (result.length() > 0) result.append(", ");
                result.append(department);
            }
            return result.toString();
        }
    }
}
