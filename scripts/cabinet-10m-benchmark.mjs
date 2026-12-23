import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";

// Public black-box comparison only: use the visible CutList Optimizer web UI.
// No private application files, endpoints or internal state are accessed.
const outputDir = "artifacts/cabinet-10m-comparison";
fs.mkdirSync(outputDir, { recursive: true });

const jobs = [
  { key: "base-10m", file: "benchmark/cabinet_10m_base.csv", expectedPanels: 70 },
  { key: "upper-10m", file: "benchmark/cabinet_10m_upper.csv", expectedPanels: 70 },
  { key: "wardrobe-10m", file: "benchmark/cabinet_10m_wardrobe.csv", expectedPanels: 90 }
];
const stock = { lengthMm: 2800, widthMm: 2100, quantity: 20, material: "MDF", thicknessMm: 18 };
const kerfMm = 3; // Same kerf as the matching MDFCut unit-test benchmark.

function readRows(file) {
  const lines = fs.readFileSync(file, "utf8").trim().split(/\r?\n/);
  const header = lines[0];
  const rows = lines.slice(1).map((line, index) => {
    const values = line.split(",");
    if (values.length < 3) throw new Error("Invalid CSV line " + (index + 2) + " in " + file);
    return {
      index,
      values,
      length: Number(values[0]),
      width: Number(values[1]),
      quantity: Number(values[2])
    };
  });
  const physicalPanels = rows.reduce((sum, row) => sum + row.quantity, 0);
  return { header, rows, physicalPanels };
}

async function importPartsCsv(page, csvPath) {
  const grid = page.locator('[role="grid"]').nth(0);
  await grid.locator(".ui-grid-menu-button").first().click({ timeout: 10000 });
  const menu = grid.locator(".ui-grid-menu").first();
  const importButton = menu.locator(".ui-grid-menu-item").filter({
    hasText: "Import from CSV or Excel"
  }).first();
  await importButton.waitFor({ state: "visible", timeout: 10000 });
  await importButton.evaluate(element => element.click());
  await page.waitForTimeout(350);
  const fileInputs = page.locator('input[type="file"]');
  if (await fileInputs.count() === 0) throw new Error("CSV import file input was not shown.");
  await fileInputs.last().setInputFiles(csvPath);
  await page.waitForTimeout(1600);
}

async function setGridValue(page, gridIndex, rowIndex, cellIndex, value) {
  const grid = page.locator('[role="grid"]').nth(gridIndex);
  const row = grid.locator(".ui-grid-row").nth(rowIndex);
  const cell = row.locator('[role="gridcell"]').nth(cellIndex);
  await cell.scrollIntoViewIfNeeded();
  await cell.click({ force: true });
  const editor = page.locator("input[ui-grid-editor]").last();
  await editor.waitFor({ state: "visible", timeout: 6000 });
  await editor.fill(String(value));
  await editor.press("Enter");
  await page.waitForTimeout(120);
}

async function runOne(browser, job, ordering) {
  const input = readRows(job.file);
  if (input.physicalPanels !== job.expectedPanels) {
    throw new Error(job.key + " expected " + job.expectedPanels + " panels but CSV contains " + input.physicalPanels);
  }
  const rows = ordering === "reversed" ? [...input.rows].reverse() : input.rows;
  const csv = [input.header, ...rows.map(row => row.values.join(","))].join("\n") + "\n";
  const csvPath = path.join(outputDir, job.key + "-" + ordering + ".csv");
  fs.writeFileSync(csvPath, csv);

  const context = await browser.newContext({
    viewport: { width: 1440, height: 1000 },
    acceptDownloads: true
  });
  const page = await context.newPage();
  page.setDefaultTimeout(20000);
  const result = {
    job: job.key,
    ordering,
    physicalPanels: input.physicalPanels,
    stock,
    kerfMm,
    completed: false,
    progressSnapshots: []
  };
  page.on("console", message => {
    if (message.type() === "error") console.log("[console]", job.key, ordering, message.text());
  });
  page.on("pageerror", error => console.log("[pageerror]", job.key, ordering, error.message));

  try {
    const response = await page.goto("https://www.cutlistoptimizer.com/", {
      waitUntil: "domcontentloaded",
      timeout: 90000
    });
    result.httpStatus = response?.status() ?? null;
    await page.waitForTimeout(6500);

    const cookie = page.locator('[aria-label="dismiss cookie message"]');
    if (await cookie.count()) await cookie.first().click().catch(() => {});
    await page.waitForTimeout(500);

    await importPartsCsv(page, path.resolve(csvPath));
    // Inventory table columns in the public UI: Length, Width, Quantity.
    await setGridValue(page, 1, 0, 1, stock.lengthMm);
    await setGridValue(page, 1, 0, 2, stock.widthMm);
    await setGridValue(page, 1, 0, 3, stock.quantity);

    const kerfInput = page.locator('input[name="cut-thickness"]');
    await kerfInput.fill(String(kerfMm));
    await kerfInput.press("Tab");

    const calculateButton = page.locator('button[ng-click="submitTask()"]:visible').first();
    await calculateButton.waitFor({ state: "visible", timeout: 10000 });
    await calculateButton.click();

    for (let attempt = 0; attempt < 160; attempt++) {
      await page.waitForTimeout(3000);
      const currentText = await page.locator("body").innerText().catch(() => "");
      const progressMatch = currentText.match(/Improving the layout\s*(\d+)%/i);
      const progress = progressMatch ? Number(progressMatch[1]) : null;
      const done = /Done: best layout found/i.test(currentText);
      const improving = /Improving the layout/i.test(currentText);
      result.progressSnapshots.push({
        elapsedSeconds: (attempt + 1) * 3,
        progressPercent: progress,
        improving,
        completionMessageObserved: done
      });
      if (done || (progress !== null && progress >= 100 && !improving)) break;
    }

    result.visibleText = (await page.locator("body").innerText().catch(() => "")).slice(0, 50000);
    result.completed = /Done: best layout found/i.test(result.visibleText);
    result.waitElapsedSeconds = result.progressSnapshots.at(-1)?.elapsedSeconds ?? 0;
    result.finalProgress = [...result.progressSnapshots].reverse()
      .find(snapshot => snapshot.progressPercent !== null)?.progressPercent ?? null;

    const summaryStart = result.visibleText.indexOf("Summary");
    const summaryEnd = result.visibleText.indexOf("Use mm", Math.max(0, summaryStart));
    const summaryText = summaryStart >= 0
      ? result.visibleText.slice(summaryStart, summaryEnd >= 0 ? summaryEnd : summaryStart + 1800)
      : "";
    const summaryLines = summaryText.split(/\r?\n/).map(line => line.trim()).filter(Boolean);
    const valueAfter = label => {
      const index = summaryLines.indexOf(label);
      return index >= 0 ? (summaryLines[index + 1] ?? "") : "";
    };
    result.summary = {
      sheetsUsed: valueAfter("Sheets used"),
      panelArea: valueAfter("Panel area"),
      offcutArea: valueAfter("Offcut area"),
      cuts: valueAfter("Cuts"),
      cutLength: valueAfter("Cut length"),
      panels: valueAfter("Panels"),
      offcuts: valueAfter("Offcuts")
    };
    result.summaryText = summaryText;
    await page.screenshot({
      path: path.join(outputDir, job.key + "-" + ordering + ".png"),
      fullPage: true
    });
  } catch (error) {
    result.error = String(error);
    result.visibleTextAtFailure = (await page.locator("body").innerText().catch(() => "")).slice(0, 12000);
    await page.screenshot({
      path: path.join(outputDir, job.key + "-" + ordering + "-error.png"),
      fullPage: true
    }).catch(() => {});
  } finally {
    await page.close().catch(() => {});
    await context.close().catch(() => {});
  }

  fs.writeFileSync(
    path.join(outputDir, job.key + "-" + ordering + "-result.json"),
    JSON.stringify(result, null, 2)
  );
  console.log("CUTLISTOPTIMIZER_CABINET_BENCHMARK", JSON.stringify({
    job: result.job,
    ordering: result.ordering,
    httpStatus: result.httpStatus ?? null,
    completed: result.completed,
    error: result.error ?? null,
    finalProgress: result.finalProgress ?? null,
    summary: result.summary ?? null,
    waitElapsedSeconds: result.waitElapsedSeconds ?? 0
  }));
  await new Promise(resolve => setTimeout(resolve, 2500));
  return result;
}

const browser = await chromium.launch({ headless: true, args: ["--no-sandbox"] });
const results = [];
try {
  for (const job of jobs) {
    results.push(await runOne(browser, job, "original"));
    results.push(await runOne(browser, job, "reversed"));
  }
} finally {
  await browser.close();
}
const summary = {
  reference: "CutList Optimizer public web UI",
  jobs: jobs.map(job => ({ job: job.key, physicalPanels: job.expectedPanels })),
  runsRequested: 6,
  runsCompleted: results.length,
  successfulRuns: results.filter(result => result.completed && !result.error).length,
  runsWithVisibleSummary: results.filter(result =>
    !result.error && result.httpStatus === 200 &&
    Boolean(result.summary?.sheetsUsed) && Boolean(result.summary?.panels)
  ).length,
  searchesStillImprovingAtCapture: results.filter(result => !result.completed && !result.error).length,
  stock,
  kerfMm,
  material: "18mm MDF",
  rotationAllowed: true,
  grainMatching: false,
  edgeTrimMm: 0,
  excluded: ["backs", "doors", "drawer fronts", "plinth", "legs", "countertop", "hardware"],
  results: results.map(result => ({
    job: result.job,
    ordering: result.ordering,
    completed: result.completed,
    error: result.error ?? null,
    finalProgress: result.finalProgress ?? null,
    summary: result.summary ?? null,
    waitElapsedSeconds: result.waitElapsedSeconds ?? 0
  }))
};
fs.writeFileSync(path.join(outputDir, "summary.json"), JSON.stringify(summary, null, 2));
console.log("CUTLISTOPTIMIZER_CABINET_BENCHMARK_SUMMARY", JSON.stringify(summary));
const invalidRuns = results.filter(result =>
  result.error ||
  result.httpStatus !== 200 ||
  !result.summary?.sheetsUsed ||
  !result.summary?.panels
);
if (results.length !== summary.runsRequested || invalidRuns.length > 0) {
  console.error("CutList comparison failed: one or more attempts did not produce a usable visible summary.");
  process.exitCode = 1;
} else if (summary.successfulRuns !== summary.runsRequested) {
  console.log("Some reference searches were still improving at the observation limit; their visible layouts and progress are preserved for comparison.");
}
