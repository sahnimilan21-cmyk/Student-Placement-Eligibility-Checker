import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Executors;

// Runs the browser dashboard and connects it to the H2 database.
public class PlacementWeb {
    // H2 stores the database in the project’s placement_data folder.
    static final String DB = "jdbc:h2:./placement_data/dashboard;DB_CLOSE_ON_EXIT=FALSE";
    static final String TOKEN = UUID.randomUUID().toString();
    static Connection connect() throws SQLException { return DriverManager.getConnection(DB, "sa", ""); }
    // Records hold the student and company fields used by the dashboard.
    record Student(String id, String name, String department, double cgpa, int backlogs) {}
    record Company(String name, double min, int max, String departments) {}

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("placement_data"));
        Class.forName("org.h2.Driver");
        initialize();
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        // Listen locally and send browser requests to the request handler.
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", PlacementWeb::handle);
        server.setExecutor(Executors.newFixedThreadPool(6));
        server.start();
        System.out.println("Placement Studio running at http://localhost:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }

    // Create the tables and import old text records on the first database startup.
    static void initialize() throws Exception {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS students (id VARCHAR(80) PRIMARY KEY, name VARCHAR(150) NOT NULL, department VARCHAR(150) NOT NULL, cgpa DOUBLE PRECISION NOT NULL, backlogs INT NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS companies (name VARCHAR(150) PRIMARY KEY, min_cgpa DOUBLE PRECISION NOT NULL, max_backlogs INT NOT NULL, departments VARCHAR(1000) NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS app_meta (key_name VARCHAR(80) PRIMARY KEY)");
            try (ResultSet r = s.executeQuery("SELECT key_name FROM app_meta WHERE key_name='import_v1'")) {
                if (r.next()) return;
            }
            c.setAutoCommit(false);
            Path sf = Path.of("placement_data/students.txt"), cf = Path.of("placement_data/companies.txt");
            if (Files.exists(sf)) for (String line : Files.readAllLines(sf)) {
                String[] p = line.split("\\t", -1);
                if (p.length != 5) continue;
                try { insertStudent(c, new Student(p[0], p[1], p[2], Double.parseDouble(p[3]), Integer.parseInt(p[4]))); }
                catch (NumberFormatException e) { System.out.println("Skipped an invalid student record."); }
            }
            if (Files.exists(cf)) for (String line : Files.readAllLines(cf)) {
                String[] p = line.split("\\t", -1);
                if (p.length != 4) continue;
                try { insertCompany(c, new Company(p[0], Double.parseDouble(p[1]), Integer.parseInt(p[2]), p[3])); }
                catch (NumberFormatException e) { System.out.println("Skipped invalid company criteria."); }
            }
            s.executeUpdate("INSERT INTO app_meta VALUES ('import_v1')");
            c.commit();
        }
    }

    // Prepared statements pass values separately from SQL commands.
    static void insertStudent(Connection c, Student s) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("INSERT INTO students VALUES (?,?,?,?,?)")) {
            p.setString(1,s.id()); p.setString(2,s.name()); p.setString(3,s.department()); p.setDouble(4,s.cgpa()); p.setInt(5,s.backlogs()); p.executeUpdate();
        }
    }
    static void insertCompany(Connection c, Company x) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("INSERT INTO companies VALUES (?,?,?,?)")) {
            p.setString(1,x.name()); p.setDouble(2,x.min()); p.setInt(3,x.max()); p.setString(4,x.departments()); p.executeUpdate();
        }
    }
    // Read students in ranking order, using fewer backlogs to break CGPA ties.
    static List<Student> students() throws SQLException {
        List<Student> list = new ArrayList<>();
        try (Connection c=connect(); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT * FROM students ORDER BY cgpa DESC, backlogs ASC, id ASC")) {
            while(r.next()) list.add(new Student(r.getString("id"),r.getString("name"),r.getString("department"),r.getDouble("cgpa"),r.getInt("backlogs")));
        } return list;
    }
    static List<Company> companies() throws SQLException {
        List<Company> list=new ArrayList<>();
        try(Connection c=connect(); Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT * FROM companies ORDER BY name")) {
            while(r.next()) list.add(new Company(r.getString("name"),r.getDouble("min_cgpa"),r.getInt("max_backlogs"),r.getString("departments")));
        } return list;
    }
    // A student must satisfy the CGPA, backlog and department requirements.
    static boolean eligible(Student s, Company c) {
        boolean dept=c.departments().isBlank() || c.departments().equalsIgnoreCase("ALL");
        for(String d:c.departments().split(",")) if(d.trim().equalsIgnoreCase(s.department())) dept=true;
        return s.cgpa()>=c.min() && s.backlogs()<=c.max() && dept;
    }
    // Escape user text before placing it in an HTML page.
    static String esc(Object v) {
        return String.valueOf(v).replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
    }
    static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    static Map<String,String> params(String data) {
        Map<String,String> m=new HashMap<>();
        if(data!=null && !data.isEmpty()) for(String part:data.split("&")) {
            String[] p=part.split("=",2);
            m.put(URLDecoder.decode(p[0],StandardCharsets.UTF_8),URLDecoder.decode(p.length>1?p[1]:"",StandardCharsets.UTF_8));
        } return m;
    }
    // Route page requests and process submitted student and company forms.
    static void handle(HttpExchange x) throws IOException {
        String route=x.getRequestURI().getPath();
        try {
            if(route.equals("/style.css")) {
                send(x,200,"text/css; charset=utf-8",Files.readString(Path.of("web/style.css"))); return;
            }
            if(x.getRequestMethod().equals("POST")) {
                byte[] body=x.getRequestBody().readNBytes(16385);
                if(body.length>16384) { send(x,413,"text/plain","Request too large"); return; }
                Map<String,String> f=params(new String(body,StandardCharsets.UTF_8));
                if(!TOKEN.equals(f.get("token"))) { send(x,403,"text/plain","Invalid form token"); return; }
                if(!route.equals("/students") && !route.equals("/companies")) { send(x,404,"text/plain","Not found"); return; }
                try {
                    if(route.equals("/students")) {
                        Student s=new Student(required(f,"id",80),required(f,"name",150),required(f,"department",150),decimal(f,"cgpa"),integer(f,"backlogs"));
                        try(Connection c=connect()) {
                            if(f.containsKey("original")) {
                                try(PreparedStatement p=c.prepareStatement("UPDATE students SET id=?, name=?, department=?, cgpa=?, backlogs=? WHERE id=?")) {
                                    p.setString(1,s.id()); p.setString(2,s.name()); p.setString(3,s.department()); p.setDouble(4,s.cgpa()); p.setInt(5,s.backlogs()); p.setString(6,f.get("original"));
                                    if(p.executeUpdate()==0) throw new IllegalArgumentException();
                                }
                            } else insertStudent(c,s);
                        }
                    } else {
                        String d=required(f,"departments",1000);
                        Company c=new Company(required(f,"name",150),decimal(f,"min"),integer(f,"max"),d.equalsIgnoreCase("ALL")?"":d);
                        try(Connection db=connect()) {
                            if(f.containsKey("original")) {
                                try(PreparedStatement p=db.prepareStatement("UPDATE companies SET name=?, min_cgpa=?, max_backlogs=?, departments=? WHERE name=?")) {
                                    p.setString(1,c.name()); p.setDouble(2,c.min()); p.setInt(3,c.max()); p.setString(4,c.departments()); p.setString(5,f.get("original"));
                                    if(p.executeUpdate()==0) throw new IllegalArgumentException();
                                }
                            } else insertCompany(db,c);
                        }
                    }
                    redirect(x,route+"?notice=saved");
                } catch(IllegalArgumentException e) { redirect(x,route+"?error=invalid"); }
                catch(SQLException e) { if("23505".equals(e.getSQLState())) redirect(x,route+"?error=duplicate"); else throw e; }
                return;
            }
            if(!x.getRequestMethod().equals("GET")) { send(x,405,"text/plain","Method not allowed"); return; }
            Map<String,String> q=params(x.getRequestURI().getRawQuery());
            List<Student> ss=students(); List<Company> cc=companies();
            if(route.equals("/report.csv")) { report(x,ss,cc); return; }
            String page=switch(route) {
                case "/" -> dashboard(ss,cc);
                case "/students" -> studentPage(ss,q);
                case "/companies" -> companyPage(cc,q);
                case "/eligibility" -> eligibilityPage(ss,cc,q);
                case "/ranking" -> rankingPage(ss);
                default -> null;
            };
            if(page==null) { send(x,404,"text/plain","Not found"); return; }
            send(x,200,"text/html; charset=utf-8",shell(route,page));
        } catch(Exception e) {
            e.printStackTrace();
            send(x,500,"text/html; charset=utf-8",shell("","<h1>Unable to complete request</h1><p>Please check the server terminal and try again.</p>"));
        }
    }
    static String required(Map<String,String> f,String k,int max) {
        String v=f.getOrDefault(k,"").trim();
        if(v.isEmpty() || v.length()>max || v.contains("\n") || v.contains("\r")) throw new IllegalArgumentException();
        return v;
    }
    static double decimal(Map<String,String> f,String k) {
        double v=Double.parseDouble(f.getOrDefault(k,"")); if(!Double.isFinite(v)||v<0||v>10) throw new IllegalArgumentException(); return v;
    }
    static int integer(Map<String,String> f,String k) {
        int v=Integer.parseInt(f.getOrDefault(k,"")); if(v<0||v>100) throw new IllegalArgumentException(); return v;
    }
    static void send(HttpExchange x,int status,String type,String body) throws IOException {
        sendBytes(x,status,type,body.getBytes(StandardCharsets.UTF_8));
    }
    static void sendBytes(HttpExchange x,int status,String type,byte[] b) throws IOException {
        x.getResponseHeaders().set("Content-Type",type);
        x.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        x.getResponseHeaders().set("Content-Security-Policy","default-src 'self'; style-src 'self'; form-action 'self'; frame-ancestors 'none'");
        x.sendResponseHeaders(status,b.length); try(OutputStream out=x.getResponseBody()) { out.write(b); }
    }
    static void redirect(HttpExchange x,String location) throws IOException {
        x.getResponseHeaders().set("Location",location); x.sendResponseHeaders(303,-1); x.close();
    }
    static String csv(String s) {
        // Prefix spreadsheet formula characters to keep exported user input safe.
        if(!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0))>=0) s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
    // Write one CSV row for each eligible student and company pair.
    static void report(HttpExchange x,List<Student> ss,List<Company> cc) throws IOException {
        StringBuilder b=new StringBuilder("Company,Student ID,Student Name,Department,CGPA,Backlogs,Status\r\n");
        for(Company c:cc) for(Student s:ss) if(eligible(s,c)) b.append(csv(c.name())).append(',').append(csv(s.id())).append(',').append(csv(s.name())).append(',').append(csv(s.department())).append(',').append(s.cgpa()).append(',').append(s.backlogs()).append(",Eligible\r\n");
        x.getResponseHeaders().set("Content-Disposition","attachment; filename=placement_report.csv");
        send(x,200,"text/csv; charset=utf-8",b.toString());
    }

    static String icon(String name) {
        String p=switch(name) {
            case "grid" -> "<rect x='3' y='3' width='7' height='7' rx='1.5'/><rect x='14' y='3' width='7' height='7' rx='1.5'/><rect x='3' y='14' width='7' height='7' rx='1.5'/><rect x='14' y='14' width='7' height='7' rx='1.5'/>";
            case "users" -> "<circle cx='9' cy='8' r='3.5'/><path d='M2.5 20v-2a6.5 6.5 0 0 1 13 0v2M16 4.5a3.5 3.5 0 0 1 0 7M18 14a5.5 5.5 0 0 1 3.5 5.5'/>";
            case "building" -> "<rect x='4' y='3' width='16' height='18' rx='2'/><path d='M8 7h2m4 0h2M8 11h2m4 0h2M8 15h2m4 0h2M10 21v-3h4v3'/>";
            case "check" -> "<path d='M12 22s8-3.5 8-10V5l-8-3-8 3v7c0 6.5 8 10 8 10Z'/><path d='m8.5 12 2.5 2.5 5-5'/>";
            case "rank" -> "<path d='M3 21h18M5 21v-8h5v8m0 0V5h5v16m0 0v-5h5v5'/>";
            case "download" -> "<path d='M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4'/>";
            case "plus" -> "<path d='M12 5v14M5 12h14'/>";
            case "arrow" -> "<path d='M5 12h14m-6-6 6 6-6 6'/>";
            case "cap" -> "<path d='m2 9 10-5 10 5-10 5L2 9Zm4 3v5l6 3 6-3v-5m4-3v7'/>";
            case "file" -> "<path d='M6 2h8l5 5v15H6zM14 2v6h5M9 13h7m-7 4h7'/>";
            default -> "";
        };
        return "<svg class='icon' viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round' aria-hidden='true'>"+p+"</svg>";
    }
    static String nav(String route,String path,String label,String symbol) {
        return "<a class='nav-link"+(route.equals(path)?" active":"")+"' href='"+path+"'>"+icon(symbol)+"<span>"+label+"</span></a>";
    }
    // Build the shared page layout, including the sidebar and top bar.
    static String shell(String route,String content) {
        String title=switch(route) {
            case "/students" -> "Students"; case "/companies" -> "Companies";
            case "/eligibility" -> "Eligibility"; case "/ranking" -> "Rankings"; default -> "Overview";
        };
        return """
            <!doctype html><html lang='en'><head><meta charset='utf-8'>
            <meta name='viewport' content='width=device-width, initial-scale=1'>
            <title>PAGE_TITLE | Placement Studio</title><link rel='stylesheet' href='/style.css'></head><body>
            <div class='app'><aside class='sidebar'>
            <a class='brand' href='/'><span class='brand-mark'>"""+icon("cap")+"""
            </span><span><strong>Placement Studio</strong><small>Campus workspace</small></span></a>
            <div class='nav-label'>WORKSPACE</div><nav aria-label='Main navigation'>"""
            +nav(route,"/","Overview","grid")+nav(route,"/students","Students","users")
            +nav(route,"/companies","Companies","building")+nav(route,"/eligibility","Eligibility","check")
            +nav(route,"/ranking","Rankings","rank")+"""
            </nav><div class='sidebar-foot'><span class='status-dot'></span><span>JDBC workspace</span></div>
            </aside><main class='main'><header class='topbar'><div class='crumb'>Workspace <span>/</span> <strong>"""
            +title+"""
            </strong></div><div class='workspace-badge'><span class='avatar'>PS</span><span>Placement Office</span></div></header>
            <div class='content'>"""+content+"""
            </div><footer class='footer'>Placement Studio <span>•</span> Student placement workspace</footer></main></div></body></html>
            """.replace("PAGE_TITLE", title);
    }
    static String link(String path,String label,String symbol,String style) {
        return "<a class='button "+style+"' href='"+path+"'>"+icon(symbol)+label+"</a>";
    }
    static String head(String eyebrow,String title,String description,String action) {
        return "<div class='page-head'><div><div class='eyebrow'>"+eyebrow+"</div><h1>"+title+"</h1><p>"+description+"</p></div>"+action+"</div>";
    }
    static String stat(String label,String value,String detail,String symbol,String tone) {
        return "<article class='stat'><div class='stat-icon "+tone+"'>"+icon(symbol)+"</div><div class='stat-label'>"+label+"</div><div class='stat-value'>"+value+"</div><div class='stat-detail'>"+detail+"</div></article>";
    }
    // Calculate overview counts and display the highest-ranked students.
    static String dashboard(List<Student> ss,List<Company> cc) {
        long matches=0, qualified=0;
        for(Student s:ss) {
            boolean any=false;
            for(Company c:cc) if(eligible(s,c)) { matches++; any=true; }
            if(any) qualified++;
        }
        StringBuilder b=new StringBuilder(head("PLACEMENT MANAGEMENT","Overview","Your campus placement activity at a glance.",link("/report.csv","Export report","download","primary")));
        b.append("""
            <section class='hero'><div class='hero-copy'><div class='hero-kicker'><span class='live-dot'></span> PLACEMENT WORKSPACE</div>
            <h2>From academic records<br>to placement shortlists.</h2>
            <p>Manage students and company criteria, then review eligible candidates in one workspace.</p>
            """).append(link("/eligibility","Review eligibility","arrow","light")).append("""
            </div><div class='hero-art' aria-hidden='true'><div class='art-orbit orbit-one'></div><div class='art-orbit orbit-two'></div>
            <div class='art-sheet'><div class='art-sheet-head'>""").append(icon("file")).append("""
            <span>Candidate profile</span></div><div class='art-line long'></div><div class='art-line'></div>
            <div class='art-check'>""").append(icon("check")).append(" Criteria matched</div></div></div></section>").append("""
            <section class='stats' aria-label='Workspace statistics'>""");
        b.append(stat("Students",String.valueOf(ss.size()),"Academic records","users","blue"));
        b.append(stat("Companies",String.valueOf(cc.size()),"Eligibility profiles","building","purple"));
        b.append(stat("Eligible students",String.valueOf(qualified),"For at least one company","check","teal"));
        b.append(stat("Placement matches",String.valueOf(matches),"Student and company pairs","rank","gold")).append("</section>");
        b.append("<section class='panel'><div class='panel-head'><div><div class='eyebrow'>ACADEMIC RECORDS</div><h2>Student leaderboard</h2><p>Highest CGPA first, with fewer backlogs breaking ties.</p></div>")
          .append(link("/ranking","View rankings","arrow","secondary")).append("</div>");
        b.append(studentTable(ss.subList(0,Math.min(5,ss.size())),true)).append("</section>");
        return b.toString();
    }
    static String studentTable(List<Student> ss,boolean ranks) {
        if(ss.isEmpty()) return empty("No student records yet.","Add a student to get started.","/students","Manage students");
        StringBuilder b=new StringBuilder("<div class='table-wrap'><table><thead><tr>");
        if(ranks) b.append("<th>Rank</th>");
        b.append("<th>Student</th><th>ID</th><th>Department</th><th>CGPA</th><th>Backlogs</th>");
        if(!ranks) b.append("<th>Action</th>");
        b.append("</tr></thead><tbody>");
        int i=0;
        for(Student s:ss) {
            i++;
            b.append("<tr>");
            if(ranks) b.append("<td><span class='rank-num'>").append(String.format("%02d",i)).append("</span></td>");
            b.append("<td><div class='person'><span class='initial'>").append(esc(s.name().substring(0,1).toUpperCase(Locale.ROOT)))
             .append("</span><strong>").append(esc(s.name())).append("</strong></div></td><td class='muted'>").append(esc(s.id()))
             .append("</td><td>").append(esc(s.department())).append("</td><td><span class='cgpa'>")
             .append(String.format(Locale.ROOT,"%.2f",s.cgpa())).append("</span></td><td><span class='pill ")
             .append(s.backlogs()==0?"good":"warn").append("'>").append(s.backlogs()).append("</span></td>");
            if(!ranks) b.append("<td>").append(editLink("/students",s.id())).append("</td>");
            b.append("</tr>");
        }
        return b.append("</tbody></table></div>").toString();
    }
    static String empty(String title,String description,String path,String label) {
        return "<div class='empty'>"+icon("file")+"<strong>"+title+"</strong><p>"+description+"</p>"+link(path,label,"arrow","secondary")+"</div>";
    }
    static String notice(Map<String,String> q) {
        if(q.containsKey("notice")) return "<div class='notice success'>Record saved successfully.</div>";
        if("duplicate".equals(q.get("error"))) return "<div class='notice error'>That ID or company name already exists.</div>";
        if(q.containsKey("error")) return "<div class='notice error'>Please enter valid values in all fields.</div>";
        return "";
    }
    static String field(String label,String name,String type,String extra) {
        return "<label class='field'><span>"+label+"</span><input name='"+name+"' type='"+type+"' required "+extra+"></label>";
    }
    static String editLink(String route,String key) {
        return "<a class='edit-link' href='"+route+"?edit="+enc(key)+"'>Edit</a>";
    }
    static String value(String s) { return "value='"+esc(s)+"'"; }
    static String editStart(String route,String key,String title) {
        return "<section class='panel form-panel'><div class='panel-head'><div><h2>"+title+"</h2><p>Update the saved record.</p></div></div><form method='post' action='"+route+"'>"
            +token()+"<input type='hidden' name='original' value='"+esc(key)+"'><div class='form-grid'>";
    }
    static String editEnd(String route) {
        return "</div><div class='form-actions'><button class='button primary' type='submit'>Save changes</button> "
            +"<a class='button secondary' href='"+route+"'>Cancel</a></div></form></section>";
    }
    static String token() { return "<input type='hidden' name='token' value='"+TOKEN+"'>"; }
    // Show the student form and saved records, including the edit form when selected.
    static String studentPage(List<Student> ss,Map<String,String> q) {
        StringBuilder b=new StringBuilder(head("ACADEMIC RECORDS","Students","Maintain student academic records used in placement checks.",""));
        for(Student s:ss) if(s.id().equals(q.get("edit"))) {
            b.append(editStart("/students",s.id(),"Edit student"))
             .append(field("Student ID","id","text","maxlength='80' "+value(s.id())))
             .append(field("Full name","name","text","maxlength='150' "+value(s.name())))
             .append(field("Department","department","text","maxlength='150' "+value(s.department())))
             .append(field("CGPA","cgpa","number","min='0' max='10' step='0.01' "+value(String.valueOf(s.cgpa()))))
             .append(field("Active backlogs","backlogs","number","min='0' max='100' step='1' "+value(String.valueOf(s.backlogs()))))
             .append(editEnd("/students"));
        }
        b.append(notice(q)).append("<section class='panel form-panel'><div class='panel-head'><div><h2>Add student</h2><p>Enter the academic details for a new student.</p></div></div><form method='post' action='/students'>")
         .append(token()).append("<div class='form-grid'>")
         .append(field("Student ID","id","text","maxlength='80' placeholder='e.g. ST101'"))
         .append(field("Full name","name","text","maxlength='150' placeholder='Student name'"))
         .append(field("Department","department","text","maxlength='150' placeholder='e.g. Computer Science'"))
         .append(field("CGPA","cgpa","number","min='0' max='10' step='0.01' placeholder='0.00 – 10.00'"))
         .append(field("Active backlogs","backlogs","number","min='0' max='100' step='1' value='0'"))
         .append("</div><div class='form-actions'><button class='button primary' type='submit'>").append(icon("plus"))
         .append("Save student</button></div></form></section><section class='panel'><div class='panel-head'><div><h2>Student records</h2><p>")
         .append(ss.size()).append(" records in the database</p></div></div>").append(studentTable(ss,false)).append("</section>");
        return b.toString();
    }
    // Show the company criteria form and saved profiles.
    static String companyPage(List<Company> cc,Map<String,String> q) {
        StringBuilder b=new StringBuilder(head("COMPANY PROFILES","Companies","Define the criteria students must meet for each company.",""));
        for(Company c:cc) if(c.name().equals(q.get("edit"))) {
            b.append(editStart("/companies",c.name(),"Edit company criteria"))
             .append(field("Company name","name","text","maxlength='150' "+value(c.name())))
             .append(field("Minimum CGPA","min","number","min='0' max='10' step='0.01' "+value(String.valueOf(c.min()))))
             .append(field("Maximum backlogs","max","number","min='0' max='100' step='1' "+value(String.valueOf(c.max()))))
             .append(field("Allowed departments","departments","text","maxlength='1000' "+value(c.departments().isBlank()?"ALL":c.departments())))
             .append(editEnd("/companies"));
        }
        b.append(notice(q)).append("<section class='panel form-panel'><div class='panel-head'><div><h2>Add company criteria</h2><p>Set academic requirements and eligible departments.</p></div></div><form method='post' action='/companies'>")
         .append(token()).append("<div class='form-grid'>")
         .append(field("Company name","name","text","maxlength='150' placeholder='e.g. Acme Technologies'"))
         .append(field("Minimum CGPA","min","number","min='0' max='10' step='0.01' placeholder='e.g. 7.50'"))
         .append(field("Maximum backlogs","max","number","min='0' max='100' step='1' value='0'"))
         .append(field("Allowed departments","departments","text","maxlength='1000' placeholder='ALL or comma-separated names'"))
         .append("</div><div class='form-actions'><button class='button primary' type='submit'>").append(icon("plus"))
         .append("Save criteria</button></div></form></section><section class='panel'><div class='panel-head'><div><h2>Company criteria</h2><p>")
         .append(cc.size()).append(" profiles in the database</p></div></div>");
        if(cc.isEmpty()) b.append(empty("No company profiles yet.","Add criteria to start checking eligibility.","/companies","Add criteria"));
        else {
            b.append("<div class='table-wrap'><table><thead><tr><th>Company</th><th>Min CGPA</th><th>Max backlogs</th><th>Departments</th><th>Action</th></tr></thead><tbody>");
            for(Company c:cc) b.append("<tr><td><strong>").append(esc(c.name())).append("</strong></td><td><span class='cgpa'>")
              .append(String.format(Locale.ROOT,"%.2f",c.min())).append("</span></td><td>").append(c.max()).append("</td><td>")
              .append(esc(c.departments().isBlank()?"ALL":c.departments())).append("</td><td>")
              .append(editLink("/companies",c.name())).append("</td></tr>");
            b.append("</tbody></table></div>");
        }
        return b.append("</section>").toString();
    }
    // Filter students using the selected company's requirements.
    static String eligibilityPage(List<Student> ss,List<Company> cc,Map<String,String> q) {
        StringBuilder b=new StringBuilder(head("PLACEMENT MATCHING","Eligibility","Review candidates who meet a company's requirements.",""));
        if(cc.isEmpty()) return b.append("<section class='panel'>").append(empty("No company criteria yet.","Add a company before checking eligibility.","/companies","Add company")).append("</section>").toString();
        Company chosen=cc.get(0);
        for(Company c:cc) if(c.name().equals(q.get("company"))) chosen=c;
        b.append("<section class='panel'><div class='panel-head'><div><h2>Select company</h2><p>Results update when you review a company.</p></div></div>")
         .append("<form class='select-form' method='get' action='/eligibility'><label class='field'><span>Company</span><select name='company'>");
        for(Company c:cc) b.append("<option value='").append(esc(c.name())).append("'")
           .append(c.equals(chosen)?" selected":"").append(">").append(esc(c.name())).append("</option>");
        b.append("</select></label><button class='button primary' type='submit'>").append(icon("check")).append("Review results</button></form></section>");
        List<Student> matches=new ArrayList<>();
        for(Student s:ss) if(eligible(s,chosen)) matches.add(s);
        b.append("<section class='panel'><div class='panel-head'><div><div class='eyebrow'>MATCH RESULTS</div><h2>")
         .append(esc(chosen.name())).append("</h2><p>Minimum CGPA ").append(String.format(Locale.ROOT,"%.2f",chosen.min()))
         .append(" · Maximum backlogs ").append(chosen.max()).append(" · Departments ")
         .append(esc(chosen.departments().isBlank()?"ALL":chosen.departments())).append("</p></div><span class='pill good'>")
         .append(matches.size()).append(" eligible</span></div>");
        if(matches.isEmpty()) b.append("<div class='empty'><strong>No matching students</strong><p>No records currently meet all three criteria.</p></div>");
        else b.append(studentTable(matches,true));
        return b.append("</section>").toString();
    }
    static String rankingPage(List<Student> ss) {
        return head("ACADEMIC PERFORMANCE","Rankings","Students are ordered by descending CGPA, then ascending backlogs.","")
            +"<section class='panel'><div class='panel-head'><div><h2>Student rankings</h2><p>"+ss.size()+" academic records</p></div></div>"
            +studentTable(ss,true)+"</section>";
    }
}
