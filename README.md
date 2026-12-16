# Student Placement Eligibility Checker

A beginner-friendly Java terminal project for managing student academic records and checking placement eligibility.

## Web dashboard

Placement Studio is a responsive web interface built with Java, HTML, CSS and JDBC. It uses an embedded H2 database and requires no JavaScript or separate database server.

### Run on Windows

Install a JDK 17 or newer and make sure `java` and `javac` are on your PATH. Open PowerShell in the project folder and run

```powershell
.\run-dashboard.ps1
```

Open **http://localhost:8080** in your browser. Press Ctrl+C in the terminal to stop the server. To use another port, run `.\run-dashboard.ps1 8081`.

If PowerShell blocks scripts, run the following commands directly from the project folder

```powershell
javac -encoding UTF-8 -cp "web\lib\h2-2.3.232.jar" -d web\out web\PlacementWeb.java
java -cp "web\out;web\lib\h2-2.3.232.jar" PlacementWeb
```

The dashboard includes an overview, student and company forms, eligibility matching, academic rankings, and a CSV download. The database is stored in `placement_data/dashboard.mv.db`. On first startup, existing `students.txt` and `companies.txt` records are imported from `placement_data`. The original files remain available to the terminal program. Subsequent edits in the terminal files are not automatically synced with the database.

The included H2 JDBC driver is in `web/lib/`. The server listens on the local computer only. It has no user login and is intended for a local college demonstration.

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
