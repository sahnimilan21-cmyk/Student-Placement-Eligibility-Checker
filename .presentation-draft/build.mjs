import fs from "node:fs/promises";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { Presentation, PresentationFile } from "file:///C:/Program%20Files/WindowsApps/OpenAI.CodexPrimaryRuntime.v26-1215-218-0_26.1215.218.0_x64__3k8sg7r9htsxt/dependencies/node/node_modules/@oai/artifact-tool/dist/artifact_tool.mjs";

const workspaceDir = "E:/java project";
const draftDir = path.join(workspaceDir, ".presentation-draft", "thank-you-revision");
const outputDir = path.join(workspaceDir, "presentation_output");
const candidatePath = path.join(draftDir, "candidate.pptx");
const finalPath = path.join(outputDir, "Student-Placement-Eligibility-Checker-Final.pptx");
const coverImage = path.join(workspaceDir, "presentation_assets", "placement-cover.png");
const skillDir = "C:/Users/losti/.codex/plugins/cache/openai-primary-runtime/presentations/26.1215.10338/skills/presentations";
const helperUrl = pathToFileURL(path.join(skillDir, "container_tools", "artifact_tool_utils.mjs")).href;
const layoutHelperUrl = pathToFileURL(path.join(skillDir, "container_tools", "native_layout_slots.mjs")).href;
const {
  resolvePresentationFont,
  makeNativeBulletParagraphs,
  makeSpeakerNotesParagraphs,
  finalizePresentation,
} = await import(helperUrl);
const { defineLayoutSlot, fillLayoutSlot } = await import(layoutHelperUrl);

const C = {
  navy: "#08283D",
  navy2: "#123B50",
  ink: "#173444",
  muted: "#546A76",
  teal: "#12877F",
  mint: "#DFF2EB",
  paper: "#F6F4EE",
  white: "#FFFFFF",
  line: "#D4E0DE",
  amber: "#E5A540",
  paleBlue: "#E9F1F4",
  green: "#248B5A",
  red: "#B85D4A",
};
const font = resolvePresentationFont();
const presentation = Presentation.create({ slideSize: { width: 1280, height: 720 } });
presentation.theme.colorScheme = {
  name: "Placement checker",
  themeColors: {
    accent1: C.teal, accent2: C.navy2, accent3: C.amber, accent4: C.green,
    accent5: C.red, accent6: "#708B95", bg1: C.white, bg2: C.paper,
    tx1: C.ink, tx2: C.muted, dk1: "#000000", dk2: C.navy,
    lt1: C.white, lt2: C.paper, hlink: C.teal, folHlink: C.navy2,
  },
};

const coverMaster = presentation.masters.add("Cover master");
const coverLayout = presentation.layouts.add("Cover layout");
coverLayout.setParentLayoutId(coverMaster.id);
const coverTitleSlot = defineLayoutSlot(coverLayout, {
  name: "Cover title", type: "title", index: 0,
  position: { left: 72, top: 232, width: 500, height: 174 },
  style: { typeface: font, fontSize: "42pt", bold: true, color: C.white, insets: 0, autoFit: "shrinkText", wrap: "square" },
});
const coverSubtitleSlot = defineLayoutSlot(coverLayout, {
  name: "Cover subtitle", type: "subtitle", index: 1,
  position: { left: 76, top: 428, width: 470, height: 72 },
  style: { typeface: font, fontSize: "20pt", color: "#C8E2E0", insets: 0, autoFit: "shrinkText", wrap: "square" },
  bodySubtitle: false,
});

const bodyMaster = presentation.masters.add("Body master");
const bodyLayout = presentation.layouts.add("Body layout");
bodyLayout.setParentLayoutId(bodyMaster.id);
const bodyTitleSlot = defineLayoutSlot(bodyLayout, {
  name: "Slide title", type: "title", index: 0,
  position: { left: 72, top: 42, width: 1136, height: 62 },
  style: { typeface: font, fontSize: "32pt", bold: true, color: C.navy, insets: 0, autoFit: "shrinkText", wrap: "none" },
});

function addText(slide, name, text, position, style = {}) {
  const shape = slide.shapes.add({
    name,
    geometry: "textbox",
    position,
    fill: "none",
    line: { style: "solid", fill: "none", width: 0 },
  });
  shape.text = text;
  shape.text.style = {
    typeface: font,
    fontSize: "18pt",
    color: C.ink,
    insets: 0,
    autoFit: "shrinkText",
    wrap: "square",
    verticalAlignment: "top",
    ...style,
  };
  return shape;
}

function addRect(slide, name, position, fill, line = "none", radius = 0) {
  const config = {
    name,
    geometry: radius ? "roundRect" : "rect",
    position,
    fill,
    line: { style: "solid", fill: line, width: line === "none" ? 0 : 1.2 },
  };
  if (radius) config.borderRadius = radius;
  return slide.shapes.add(config);
}

function addRule(slide, x, y, width, color = C.line, height = 2) {
  return addRect(slide, `rule-${x}-${y}`, { left: x, top: y, width, height }, color);
}

function addBulletList(slide, name, items, position, fontSize = "18pt", color = C.ink) {
  const shape = slide.shapes.add({
    name,
    geometry: "textbox",
    position,
    fill: "none",
    line: { style: "solid", fill: "none", width: 0 },
  });
  shape.text = makeNativeBulletParagraphs(items, {
    marginLeftPoints: 22,
    hangingPoints: 9,
    spaceAfterPoints: 12,
  });
  shape.text.style = {
    typeface: font,
    fontSize,
    color,
    insets: 0,
    autoFit: "shrinkText",
    wrap: "square",
    verticalAlignment: "top",
  };
  return shape;
}

function addArrow(slide, name, x, y, width = 40, color = C.teal) {
  return slide.shapes.add({
    name,
    geometry: "rightArrow",
    position: { left: x, top: y, width, height: 28 },
    fill: color,
    line: { style: "solid", fill: "none", width: 0 },
  });
}

function addBodySlide(title, note, source) {
  const slide = presentation.slides.add({ layoutId: bodyLayout.id, background: { fill: C.paper } });
  fillLayoutSlot(slide, bodyTitleSlot, title);
  slide.speakerNotes.text = makeSpeakerNotesParagraphs({
    cues: [note],
    sources: [source],
  });
  return slide;
}

function addStep(slide, number, heading, detail, x, y, width, height) {
  addRect(slide, `step-${number}`, { left: x, top: y, width, height }, C.white, C.line, 16);
  addText(slide, `step-${number}-number`, String(number).padStart(2, "0"),
    { left: x + 18, top: y + 16, width: 42, height: 28 },
    { fontSize: "14pt", bold: true, color: C.teal });
  addText(slide, `step-${number}-heading`, heading,
    { left: x + 18, top: y + 51, width: width - 36, height: 46 },
    { fontSize: "21pt", bold: true, color: C.navy });
  addText(slide, `step-${number}-detail`, detail,
    { left: x + 18, top: y + 101, width: width - 36, height: height - 112 },
    { fontSize: "16pt", color: C.muted });
}

function addNotes(slide, note, source) {
  slide.speakerNotes.text = makeSpeakerNotesParagraphs({ cues: [note], sources: [source] });
}

// Slide 1: cover
{
  const slide = presentation.slides.add({ layoutId: coverLayout.id, background: { fill: C.navy } });
  addRect(slide, "cover-terminal-card", { left: 700, top: 135, width: 490, height: 450 }, C.white, C.line, 22);
  addRect(slide, "cover-terminal-header", { left: 700, top: 135, width: 490, height: 66 }, C.navy2, "none", 22);
  addText(slide, "cover-terminal-label", "PLACEMENT CHECK", { left: 740, top: 155, width: 390, height: 28 },
    { fontSize: "17pt", bold: true, color: C.white });
  addText(slide, "cover-terminal-student", "Student record", { left: 742, top: 235, width: 300, height: 30 },
    { fontSize: "18pt", bold: true, color: C.navy });
  addText(slide, "cover-terminal-fields", "CGPA                 8.4\nBacklogs              0\nDepartment       Computer Science",
    { left: 742, top: 278, width: 390, height: 118 }, { fontSize: "16pt", color: C.ink });
  addRect(slide, "cover-rule-line", { left: 742, top: 412, width: 400, height: 2 }, C.line, "none", 0);
  addRect(slide, "cover-eligible-band", { left: 742, top: 442, width: 400, height: 82 }, C.mint, "none", 14);
  addText(slide, "cover-eligible", "✓   ELIGIBLE", { left: 774, top: 466, width: 340, height: 36 },
    { fontSize: "23pt", bold: true, color: C.green, alignment: "center", verticalAlignment: "middle" });
  addText(slide, "cover-ranked-caption", "Filtered by company rules • ranked by CGPA",
    { left: 714, top: 612, width: 462, height: 28 },
    { fontSize: "14pt", color: C.muted, alignment: "center" });
  addRect(slide, "cover-title-panel", { left: 0, top: 0, width: 590, height: 720 }, C.navy);
  addRect(slide, "cover-accent", { left: 72, top: 205, width: 78, height: 6 }, C.teal);
  fillLayoutSlot(slide, coverTitleSlot, "Student Placement\nEligibility Checker");
  fillLayoutSlot(slide, coverSubtitleSlot, "Java web dashboard and terminal application");
  addText(slide, "cover-topic", "PROJECT PRESENTATION",
    { left: 76, top: 165, width: 450, height: 28 },
    { fontSize: "13pt", bold: true, color: "#90C7C3" });
  addNotes(slide,
    "Introduce the project as a Java application that compares academic records with company placement rules. The web dashboard is called Placement Studio.",
    "Project source: Main.java, web/PlacementWeb.java and README.md.");
}

// Slide 2: purpose and feature flow
{
  const slide = addBodySlide(
    "The program turns records into placement shortlists",
    "Walk the audience through the five main things the menu supports.",
    "Main.java: showMenu(), addStudent(), addCompany(), checkEligibility(), rankStudents(), exportReport().",
  );
  const y = 220;
  const w = 184;
  const h = 148;
  const xs = [72, 309, 546, 783, 1020];
  const steps = [
    ["Student\nrecords", "CGPA, department, backlogs"],
    ["Company\nrules", "Minimum CGPA and limits"],
    ["Eligibility\ncheck", "Apply all required rules"],
    ["Academic\nranking", "Higher CGPA first"],
    ["CSV\nreport", "Save eligible matches"],
  ];
  steps.forEach((item, i) => {
    addRect(slide, `feature-${i + 1}`, { left: xs[i], top: y, width: w, height: h }, C.white, C.line, 14);
    addText(slide, `feature-${i + 1}-title`, item[0],
      { left: xs[i] + 16, top: y + 20, width: w - 32, height: 58 },
      { fontSize: "21pt", bold: true, color: C.navy });
    addText(slide, `feature-${i + 1}-detail`, item[1],
      { left: xs[i] + 16, top: y + 92, width: w - 32, height: 44 },
      { fontSize: "15pt", color: C.muted });
    if (i < steps.length - 1) addArrow(slide, `feature-arrow-${i + 1}`, xs[i] + w + 7, y + 60, 38);
  });
  addText(slide, "feature-summary",
    "Placement Studio provides a browser dashboard for these tasks. The terminal application remains available.",
    { left: 92, top: 430, width: 1096, height: 72 },
    { fontSize: "20pt", color: C.ink, alignment: "center", verticalAlignment: "middle" });
  addRule(slide, 170, 550, 940, C.line, 2);
  addText(slide, "scope-note",
    "The dashboard supports adding, viewing and editing student records and company criteria.",
    { left: 150, top: 576, width: 980, height: 38 },
    { fontSize: "15pt", color: C.muted, alignment: "center" });
}

// Slide 3: records and saved data
{
  const slide = addBodySlide(
    "Student and company records hold the data the checker needs",
    "Explain that each class represents one kind of saved record.",
    "Main.java: Student, Company, addStudent(), addCompany(), saveStudents(), saveCompanies().",
  );
  addText(slide, "student-record-heading", "Student record",
    { left: 88, top: 156, width: 490, height: 44 },
    { fontSize: "25pt", bold: true, color: C.teal });
  addBulletList(slide, "student-record-fields", [
    "Student ID and name",
    "Department",
    "CGPA from 0.0 to 10.0",
    "Number of active backlogs",
  ], { left: 92, top: 222, width: 470, height: 260 }, "18pt");

  addRect(slide, "records-divider", { left: 625, top: 160, width: 2, height: 350 }, C.line);
  addText(slide, "company-record-heading", "Company criteria",
    { left: 682, top: 156, width: 510, height: 44 },
    { fontSize: "25pt", bold: true, color: C.teal });
  addBulletList(slide, "company-record-fields", [
    "Company name",
    "Minimum CGPA",
    "Maximum active backlogs",
    "Allowed departments, or ALL",
  ], { left: 686, top: 222, width: 500, height: 260 }, "18pt");

  addRect(slide, "data-storage-band", { left: 92, top: 546, width: 1096, height: 82 }, C.mint, "none", 12);
  addText(slide, "data-storage-label", "Dashboard records are saved in the H2 database",
    { left: 116, top: 554, width: 1048, height: 30 },
    { fontSize: "16pt", bold: true, color: C.navy, alignment: "center", verticalAlignment: "middle" });
  addText(slide, "data-storage-files", "placement_data/dashboard.mv.db",
    { left: 116, top: 591, width: 1048, height: 28 },
    { fontSize: "15pt", color: C.navy, alignment: "center", verticalAlignment: "middle" });
}

// Slide 4: application flow
{
  const slide = addBodySlide(
    "The browser sends requests to the Java server",
    "Explain that the browser loads HTML and CSS. Java handles each request and uses JDBC to read or write H2.",
    "web/PlacementWeb.java: main(), handle(), connect(), students(), companies(). web/style.css.",
  );
  const y = 238;
  const w = 232;
  const h = 172;
  const xs = [84, 376, 668, 960];
  const data = [
    ["Browser", "Open a page or submit a form"],
    ["Java server", "Route the request and validate input"],
    ["JDBC", "Read or write H2 records"],
    ["Response", "Return HTML or a CSV download"],
  ];
  data.forEach((item, i) => {
    addStep(slide, i + 1, item[0], item[1], xs[i], y, w, h);
    if (i < data.length - 1) addArrow(slide, `flow-arrow-${i + 1}`, xs[i] + w + 14, y + 76, 40);
  });
  addText(slide, "flow-loop-label", "HTML forms and CSS work without JavaScript",
    { left: 210, top: 474, width: 860, height: 42 },
    { fontSize: "20pt", bold: true, color: C.teal, alignment: "center" });
  addRect(slide, "exit-band", { left: 288, top: 546, width: 704, height: 64 }, C.navy, "none", 12);
  addText(slide, "exit-text", "The local Java server listens on port 8080 by default",
    { left: 316, top: 563, width: 648, height: 32 },
    { fontSize: "18pt", bold: true, color: C.white, alignment: "center", verticalAlignment: "middle" });
}

// Slide 5: eligibility rules
{
  const slide = addBodySlide(
    "A student qualifies only when every required rule passes",
    "Use one student as an example and evaluate all three checks against one company.",
    "web/PlacementWeb.java: eligible(Student, Company). Main.java: getEligibleStudents(Company).",
  );
  const x0 = 82;
  const y = 228;
  const w = 336;
  const h = 180;
  const gap = 48;
  const rules = [
    ["CGPA", "student.cgpa >= company.minCgpa"],
    ["Backlogs", "student.backlogs <= company.maxBacklogs"],
    ["Department", "Allowed department, or ALL"],
  ];
  rules.forEach((r, i) => {
    const x = x0 + i * (w + gap);
    addRect(slide, `eligibility-rule-${i + 1}`, { left: x, top: y, width: w, height: h }, C.white, C.line, 16);
    addText(slide, `eligibility-rule-${i + 1}-title`, r[0],
      { left: x + 22, top: y + 24, width: w - 44, height: 42 },
      { fontSize: "24pt", bold: true, color: C.teal });
    addText(slide, `eligibility-rule-${i + 1}-logic`, r[1],
      { left: x + 22, top: y + 84, width: w - 44, height: 70 },
      { fontSize: "17pt", color: C.ink });
  });
  addText(slide, "and-label", "AND",
    { left: 603, top: 426, width: 74, height: 34 },
    { fontSize: "18pt", bold: true, color: C.teal, alignment: "center" });
  addRect(slide, "eligible-result", { left: 340, top: 478, width: 600, height: 84 }, C.navy, "none", 14);
  addText(slide, "eligible-result-text", "All true  →  add student to eligible list",
    { left: 372, top: 502, width: 536, height: 38 },
    { fontSize: "22pt", bold: true, color: C.white, alignment: "center", verticalAlignment: "middle" });
  addText(slide, "eligibility-case-note",
    "The department check uses equalsIgnoreCase(), so capitalization does not affect a match.",
    { left: 180, top: 592, width: 920, height: 28 },
    { fontSize: "14pt", color: C.muted, alignment: "center" });
}

// Slide 6: ranking logic
{
  const slide = addBodySlide(
    "Ranking sorts CGPA first and backlogs second",
    "The web dashboard orders students in SQL. The terminal version uses a Java Comparator and sorts a copy of the list.",
    "Main.java: rankStudents(). web/PlacementWeb.java: students() SQL query.",
  );
  addRect(slide, "ranking-code-panel", { left: 84, top: 190, width: 610, height: 304 }, C.navy, "none", 16);
  addText(slide, "ranking-code-label", "SORT RULE",
    { left: 118, top: 222, width: 530, height: 30 },
    { fontSize: "14pt", bold: true, color: "#90C7C3" });
  addText(slide, "ranking-code",
    "Comparator.comparingDouble(s -> s.cgpa)\n    .reversed()\n    .thenComparingInt(s -> s.backlogs)",
    { left: 118, top: 270, width: 542, height: 170 },
    { fontSize: "19pt", color: C.white, autoFit: "shrinkText" });
  addText(slide, "ranking-rule-1-number", "1",
    { left: 760, top: 212, width: 45, height: 45 },
    { fontSize: "26pt", bold: true, color: C.teal });
  addText(slide, "ranking-rule-1", "Higher CGPA ranks first",
    { left: 812, top: 216, width: 368, height: 50 },
    { fontSize: "21pt", bold: true, color: C.navy });
  addRule(slide, 812, 277, 338, C.line, 2);
  addText(slide, "ranking-rule-2-number", "2",
    { left: 760, top: 314, width: 45, height: 45 },
    { fontSize: "26pt", bold: true, color: C.teal });
  addText(slide, "ranking-rule-2", "If CGPA ties, fewer backlogs ranks first",
    { left: 812, top: 318, width: 368, height: 80 },
    { fontSize: "21pt", bold: true, color: C.navy });
  addText(slide, "ranking-copy-note",
    "The dashboard uses SQL ORDER BY cgpa DESC, backlogs ASC.",
    { left: 760, top: 438, width: 400, height: 64 },
    { fontSize: "17pt", color: C.muted });
  addRect(slide, "ranking-output-band", { left: 84, top: 540, width: 1096, height: 74 }, C.mint, "none", 12);
  addText(slide, "ranking-output", "Terminal code shown. The dashboard uses the same ranking criteria.",
    { left: 112, top: 561, width: 1040, height: 34 },
    { fontSize: "17pt", bold: true, color: C.navy, alignment: "center", verticalAlignment: "middle" });
}

// Slide 7: persistence and export
{
  const slide = addBodySlide(
    "JDBC saves records and the dashboard downloads CSV",
    "Explain the JDBC connection and prepared statements. Existing text records are imported once when the database is initialized.",
    "web/PlacementWeb.java: initialize(), connect(), insertStudent(), insertCompany(), report().",
  );
  addText(slide, "stored-data-heading", "Saved records",
    { left: 94, top: 162, width: 420, height: 40 },
    { fontSize: "23pt", bold: true, color: C.teal });
  addText(slide, "stored-files", "H2 database\nplacement_data/dashboard.mv.db",
    { left: 94, top: 220, width: 456, height: 86 },
    { fontSize: "18pt", bold: true, color: C.ink });
  addText(slide, "stored-details",
    "JDBC opens a connection to H2. Prepared statements insert and update records. SQL queries read them back.",
    { left: 94, top: 330, width: 456, height: 100 },
    { fontSize: "17pt", color: C.muted });
  addArrow(slide, "export-process-arrow", 565, 268, 72, C.teal);
  addText(slide, "report-heading", "Exported report",
    { left: 680, top: 162, width: 470, height: 40 },
    { fontSize: "23pt", bold: true, color: C.teal });
  addText(slide, "report-path", "placement_report.csv",
    { left: 680, top: 220, width: 510, height: 42 },
    { fontSize: "18pt", bold: true, color: C.navy });
  addBulletList(slide, "report-process", [
    "Checks each saved company",
    "Reuses the eligibility rules",
    "Uses students ordered by CGPA",
    "Downloads one row per eligible match",
  ], { left: 686, top: 278, width: 500, height: 210 }, "16pt");
  addRule(slide, 94, 518, 1090, C.line, 2);
  addText(slide, "report-columns",
    "CSV columns: company, student ID and name, department, CGPA, backlogs, status",
    { left: 94, top: 548, width: 1090, height: 54 },
    { fontSize: "18pt", color: C.ink, alignment: "center", verticalAlignment: "middle" });
}

// Dashboard overview
{
  const slide = addBodySlide(
    "Placement Studio brings the workflow into a browser",
    "Show the Overview page live if possible. The counts come from the database. Use the sidebar to open Students, Companies, Eligibility and Rankings.",
    "web/PlacementWeb.java: shell(), dashboard(), studentPage(), companyPage(), eligibilityPage(), rankingPage(). web/style.css.",
  );
  addRect(slide, "dashboard-preview", { left: 94, top: 160, width: 570, height: 360 }, C.white, C.line, 14);
  addRect(slide, "dashboard-preview-sidebar", { left: 94, top: 160, width: 152, height: 360 }, C.navy, "none", 0);
  addText(slide, "dashboard-preview-brand", "Placement\nStudio",
    { left: 108, top: 178, width: 126, height: 60 }, { fontSize: "17pt", bold: true, color: C.white });
  addText(slide, "dashboard-preview-nav", "Overview\nStudents\nCompanies\nEligibility\nRankings",
    { left: 108, top: 250, width: 126, height: 220 }, { fontSize: "15pt", color: C.white });
  addText(slide, "dashboard-preview-title", "Overview",
    { left: 270, top: 184, width: 368, height: 42 }, { fontSize: "23pt", bold: true, color: C.navy });
  addRect(slide, "dashboard-preview-banner", { left: 270, top: 238, width: 368, height: 90 }, C.navy2, "none", 8);
  addText(slide, "dashboard-preview-banner-text", "Placement workspace",
    { left: 286, top: 265, width: 336, height: 40 }, { fontSize: "17pt", bold: true, color: C.white });
  ["Students", "Companies", "Matches"].forEach((label, i) => {
    addRect(slide, "preview-stat-"+i, { left: 270+i*125, top: 344, width: 118, height: 74 }, C.mint, "none", 8);
    addText(slide, "preview-stat-label-"+i, label, { left: 274+i*125, top: 366, width: 110, height: 32 },
      { fontSize: "14pt", bold: true, color: C.navy, alignment: "center" });
  });
  addText(slide, "dashboard-preview-leaderboard", "Student leaderboard",
    { left: 270, top: 446, width: 368, height: 40 }, { fontSize: "17pt", bold: true, color: C.navy });
  addText(slide, "dashboard-stack-title", "Pages and technology",
    { left: 704, top: 160, width: 480, height: 44 },
    { fontSize: "24pt", bold: true, color: C.teal });
  addBulletList(slide, "dashboard-stack", [
    "HTML forms add and edit records",
    "CSS adapts the layout to screen size",
    "Eligibility and Rankings show results",
    "Java HttpServer handles requests",
  ], { left: 704, top: 222, width: 480, height: 300 }, "18pt");
  addRect(slide, "dashboard-band", { left: 94, top: 554, width: 1092, height: 70 }, C.mint, "none", 12);
  addText(slide, "dashboard-band-text", "The browser connects to the local Java server at localhost:8080",
    { left: 116, top: 574, width: 1048, height: 34 },
    { fontSize: "18pt", bold: true, color: C.navy, alignment: "center" });
}

// Slide 8: code concepts
{
  const slide = addBodySlide(
    "The project uses familiar Java building blocks",
    "Connect each Java concept to the code feature that uses it.",
    "web/PlacementWeb.java: records, ArrayList, JDBC, PreparedStatement, HttpServer, eligible(). Main.java: Comparator and Scanner.",
  );
  addText(slide, "java-left-heading", "Organize and check data",
    { left: 92, top: 158, width: 500, height: 42 },
    { fontSize: "22pt", bold: true, color: C.teal });
  addBulletList(slide, "java-left-list", [
    "Student and Company records hold data",
    "ArrayList stores objects while the app runs",
    "for-each loops inspect records and departments",
    "if conditions and booleans decide eligibility",
  ], { left: 96, top: 222, width: 505, height: 280 }, "17pt");
  addRect(slide, "java-divider", { left: 634, top: 162, width: 2, height: 362 }, C.line);
  addText(slide, "java-right-heading", "Interact, rank and save",
    { left: 690, top: 158, width: 490, height: 42 },
    { fontSize: "22pt", bold: true, color: C.teal });
  addBulletList(slide, "java-right-list", [
    "HttpServer routes pages and form submissions",
    "JDBC and PreparedStatement access H2",
    "SQL ORDER BY ranks CGPA and backlogs",
    "Validation checks input before saving",
  ], { left: 694, top: 222, width: 490, height: 280 }, "17pt");
  addRect(slide, "java-note-band", { left: 168, top: 554, width: 944, height: 68 }, C.paleBlue, "none", 12);
  addText(slide, "java-note", "The web interface uses HTML and CSS with Java on the server.",
    { left: 196, top: 574, width: 888, height: 30 },
    { fontSize: "17pt", color: C.navy, alignment: "center", verticalAlignment: "middle" });
}

// Slide 9: four contribution areas
{
  const slide = addBodySlide(
    "Work can be divided across four feature areas",
    "Use these as suggested areas for the four presenters. Adjust the descriptions to reflect each person's actual contribution.",
    "Main.java and web/PlacementWeb.java. Suggested responsibilities, not a record of individual authorship.",
  );
  const columns = [
    {
      x: 92, y: 172, number: "01", title: "Student records",
      desc: "Student forms, records and database operations",
      methods: "studentPage(), students(), insertStudent()",
    },
    {
      x: 682, y: 172, number: "02", title: "Company criteria",
      desc: "Company forms, criteria and database operations",
      methods: "companyPage(), companies(), insertCompany()",
    },
    {
      x: 92, y: 388, number: "03", title: "Eligibility and ranking",
      desc: "Apply company rules, list qualifying students, sort academic results",
      methods: "eligible(), eligibilityPage(), rankingPage()",
    },
    {
      x: 682, y: 388, number: "04", title: "Interface and reports",
      desc: "Style navigation and pages, handle requests and export CSV",
      methods: "style.css, shell(), handle(), report()",
    },
  ];
  for (const c of columns) {
    addText(slide, `team-${c.number}-number`, c.number,
      { left: c.x, top: c.y, width: 56, height: 36 },
      { fontSize: "18pt", bold: true, color: C.teal });
    addText(slide, `team-${c.number}-title`, c.title,
      { left: c.x + 68, top: c.y, width: 444, height: 38 },
      { fontSize: "21pt", bold: true, color: C.navy });
    addText(slide, `team-${c.number}-description`, c.desc,
      { left: c.x + 68, top: c.y + 50, width: 448, height: 68 },
      { fontSize: "16pt", color: C.ink });
    addText(slide, `team-${c.number}-methods`, c.methods,
      { left: c.x + 68, top: c.y + 128, width: 448, height: 58 },
      { fontSize: "13pt", color: C.muted });
  }
  addRule(slide, 640, 180, 2, C.line, 405);
}

// Closing slide
{
  const slide = presentation.slides.add({ background: { fill: C.navy } });
  addRect(slide, "closing-accent", { left: 92, top: 208, width: 84, height: 6 }, C.teal);
  addText(slide, "closing-title", "Thank you",
    { left: 92, top: 242, width: 1000, height: 106 },
    { fontSize: "56pt", bold: true, color: C.white });
  addText(slide, "closing-repo-label", "GitHub repository",
    { left: 96, top: 390, width: 800, height: 42 },
    { fontSize: "22pt", bold: true, color: "#90C7C3" });
  const repo = addText(slide, "closing-repo-url", "github.com/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker",
    { left: 96, top: 446, width: 1100, height: 55 },
    { fontSize: "22pt", color: C.white });
  repo.text.get("github.com/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker").link = {
    uri: "https://github.com/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker", isExternal: true
  };
  repo.text.get("github.com/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker").color = "#9FE4C5";
  addNotes(slide, "Thank the audience and invite questions. The repository link is shown on screen.",
    "https://github.com/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker");
}

await fs.mkdir(draftDir, { recursive: true });
await fs.mkdir(outputDir, { recursive: true });
if (!(await fs.stat(coverImage)).isFile()) throw new Error(`Cover art not found: ${coverImage}`);

const pptx = await PresentationFile.exportPptx(presentation);
await pptx.save(candidatePath);

for (let i = 0; i < presentation.slides.items.length; i++) {
  const slide = presentation.slides.getItem(i);
  const png = await presentation.export({ slide, format: "png", scale: 1 });
  await fs.writeFile(path.join(draftDir, `slide-${String(i + 1).padStart(2, "0")}.png`), new Uint8Array(await png.arrayBuffer()));
}
const montage = await presentation.export({ format: "png", montage: { columns: 2, slideWidth: 560, gap: 20, padding: 20, background: "#E8ECEB" } });
await fs.writeFile(path.join(draftDir, "montage.png"), new Uint8Array(await montage.arrayBuffer()));

const result = await finalizePresentation({
  requestedContentSlideCount: 10,
  workspaceDir,
  candidatePath,
  finalPath,
  pythonExecutable: "C:/Program Files/WindowsApps/OpenAI.CodexPrimaryRuntime.v26-1215-218-0_26.1215.218.0_x64__3k8sg7r9htsxt/dependencies/python/python.exe",
  integrityValidatorPath: path.join(skillDir, "container_tools", "inspect_presentation_package_integrity.py"),
  layoutValidatorPath: path.join(skillDir, "container_tools", "inspect_presentation_layout_geometry.py"),
  layoutArgs: ["--expected-slide-size-emu", "12192000,6858000", "--validate-bullet-geometry", "--cover-role", "cover"],
  requiredNativeTableOwnerSlides: [],
  requiredNativeChartOwnerSlides: [],
  fontPolicy: { basis: "default" },
  verifyArtifactToolImport: true,
  receiptPath: path.join(draftDir, "validation.json"),
});

console.log(JSON.stringify({ finalPath, receiptPath: result.receiptPath, slideCount: presentation.slides.items.length, font, previewDir: draftDir }));
