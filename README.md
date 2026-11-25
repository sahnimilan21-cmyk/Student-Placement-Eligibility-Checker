# Student Placement Eligibility Checker

A beginner-friendly Java terminal project for managing student academic records and checking placement eligibility.

## Requirements

- Java JDK (so `java` and `javac` commands are available)

## Run

Open a terminal in this folder and run:

```text
javac Main.java
java Main
```

## Menu features

1. Add and save student records (ID, name, department, CGPA and active backlogs)
2. View saved student records
3. Add company criteria (minimum CGPA, maximum backlogs and allowed departments)
4. View company criteria
5. List eligible students for a company, ordered by CGPA
6. Rank all students by CGPA (ties use fewer backlogs)
7. Export eligible students for all companies to `placement_data/placement_report.csv`
8. Save and exit

Enter `ALL` for a company's allowed departments if every department is eligible. Otherwise, enter department names separated by commas.

When the program starts, it creates a `placement_data` subfolder in the project folder. Student records, company criteria, and the exported report are stored there as `students.txt`, `companies.txt`, and `placement_report.csv`. On the first run, if matching old files are found in your user folder, the program copies them into `placement_data` without deleting or replacing the originals. The report can be opened with a spreadsheet application.
