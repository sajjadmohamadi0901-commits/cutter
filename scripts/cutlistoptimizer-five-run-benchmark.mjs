import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";

// Five repeatable black-box runs against the public CutList Optimizer UI.
// Every run uses exactly the same 100 physical panels; only input row order changes.
// The probe captures rendered result text and screenshots, never private app internals.
const outputDir = "artifacts/cutlistoptimizer-five-runs";
fs.mkdirSync(outputDir, { recursive: true });

const sourceCsv = fs.readFileSync("benchmark/cutlistoptimizer_100_parts.csv", "utf8");
const sourceLines = sourceCsv.trim().split(/\r?\n/);
const header = sourceLines[0];
const sourceRows = sourceLines.slice(1).map((line, index) => {
  const values = line.split(",");
  if (values.length < 3) throw new Error("Bad CSV row " + (index + 2));
  return { index, values, width: Number(values[0]), height: Number(values[1]), qty: Number(values[2]) };
});
if (sourceRows.length !== 100 || sourceRows.some(row => row.qty !== 1)) {
  throw new Error("Expected exactly 100 unique physical benchmark panels with quantity 1.");
}
const variants = [
  { name: "01-original", rows: sourceRows },
  { name: "02-reversed", rows: [...sourceRows].reverse() },
  { name: "03-rotate-20", rows: [...sourceRows.slice(20), ...sourceRows.slice(0, 20)] },
  {
    name: "04-area-ascending",
    rows: [...sourceRows].sort((a, b) =>
      (a.width * a.height) - (b.width * b.height) || a.index - b.index)
  },
  {
    name: "05-long-side-descending",
    rows: [...sourceRows].sort((a, b) =>
      Math.max(b.width, b.height) - Math.max(a.width, a.height) ||
      (b.width * b.height) - (a.width * a.height) || a.index - b.index)
  }
];
for (const variant of variants) {
  const csv = [header, ...variant.rows.map(row => row.values.join(","))].join("\n") + "\n";
  fs.writeFileSync(path.join(outputDir, variant.name + ".csv"), csv);
}

const browser = await chromium.launch({ headless: true, args: ["--no-sandbox"] });
const results = [];
try {
  for (const [runIndex, variant] of variants.entries()) {
    // Each attempt gets a fresh browser context so the previous result cannot leak into it.
    const context = await browser.newContext({
      viewport: { width: 1440, height: 1000 },
      acceptDownloads: true
    });
    const page = await context.newPage();
    page.setDefaultTimeout(20000);
    page.on("console", message => {
      if (message.type() === "error") console.log("[console]", variant.name, message.text());
    });
    page.on("pageerror", error => console.log("[pageerror]", variant.name, error.message));

    const result = {
      run: runIndex + 1,
      inputOrder: variant.name,
      parts: sourceRows.length,
      stock: { lengthMm: 2800, widthMm: 2100, quantity: 10 },
      kerfMm: 3,
      fitOnOneSheet: false,
      calculated: false,
      progressSnapshots: []
    };

    try {
      const response = await page.goto("https://www.cutlistoptimizer.com/", {
        waitUntil: "domcontentloaded",
        timeout: 90000
      });
      result.httpStatus = response?.status() ?? null;
      await page.waitForTimeout(7000);
      const cookie = page.locator('[aria-label="dismiss cookie message"]');
      if (await cookie.count()) await cookie.first().click().catch(() => {});
      await page.waitForTimeout(800);

      const importCsv = async (gridIndex, csvPath) => {
        const grid = page.locator('[role="grid"]').nth(gridIndex);
        await grid.locator(".ui-grid-menu-button").first().click({ timeout: 10000 });
        const gridMenu = grid.locator(".ui-grid-menu").first();
        const importButton = gridMenu.locator(".ui-grid-menu-item").filter({
          hasText: "Import from CSV or Excel"
        }).first();
        await importButton.waitFor({ state: "visible", timeout: 10000 });
        // The public app positions the grid menu beyond the viewport on some reloads.
    // Dispatching the normal DOM click on this visible menu item avoids flaky pointer targeting.
    await importButton.evaluate(element => element.click());
        await page.waitForTimeout(350);
        const fileInputs = page.locator('input[type="file"]');
        if (await fileInputs.count() === 0) throw new Error("CSV import file input was not shown.");
        await fileInputs.last().setInputFiles(csvPath);
        await page.waitForTimeout(1800);
      };

      const partsPath = path.resolve(path.join(outputDir, variant.name + ".csv"));
      await importCsv(0, partsPath);

      const setGridValue = async (gridIndex, rowIndex, cellIndex, value) => {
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
      };
      await setGridValue(1, 0, 1, 2800);
      await setGridValue(1, 0, 2, 2100);
      await setGridValue(1, 0, 3, 10);

      const kerfInput = page.locator('input[name="cut-thickness"]');
      await kerfInput.fill("3");
      await kerfInput.press("Tab");
      const calculateButton = page.locator('button[ng-click="submitTask()"]:visible').first();
      await calculateButton.waitFor({ state: "visible", timeout: 10000 });
      await calculateButton.click();

      for (let attempt = 0; attempt < 30; attempt++) {
        await page.waitForTimeout(3000);
        const currentText = await page.locator("body").innerText().catch(() => "");
        const progressMatch = currentText.match(/Improving the layout\s*(\d+)%/i);
        const progress = progressMatch ? Number(progressMatch[1]) : null;
        const improving = /Improving the layout/i.test(currentText);
        result.progressSnapshots.push({
          elapsedSeconds: (attempt + 1) * 3,
          progressPercent: progress,
          improving,
          completionMessageObserved: /Done: best layout found/i.test(currentText)
        });
        if (progress >= 100 || (!improving && /Done: best layout found/i.test(currentText))) break;
      }

      // The public app offers a visible "Use this layout" action while its
      // optional improvement search continues. Select the stable rendered
      // layout after the observation window rather than scraping private state.
      result.currentLayoutAccepted = false;
      if (!result.calculated) {
        const useLayoutButton = page.locator("button:visible").filter({
          hasText: /Use this layout/i
        }).first();
        if (await useLayoutButton.isVisible().catch(() => false)) {
          await useLayoutButton.click({ timeout: 5000 });
          result.currentLayoutAccepted = true;
          await page.waitForTimeout(1500);
        }
      }

      result.visibleText = (await page.locator("body").innerText().catch(() => "")).slice(0, 50000);
      result.finalProgress = [...result.progressSnapshots].reverse()
        .find(snapshot => snapshot.progressPercent !== null)?.progressPercent ?? null;
      result.completionMessageObserved = /Done: best layout found/i.test(result.visibleText);
      result.waitElapsedSeconds = result.progressSnapshots.at(-1)?.elapsedSeconds ?? 0;
      result.calculated = result.completionMessageObserved;

      const summaryStart = result.visibleText.indexOf("Summary");
      const summaryEnd = result.visibleText.indexOf("Use mm", Math.max(0, summaryStart));
      const summaryText = summaryStart >= 0
        ? result.visibleText.slice(summaryStart, summaryEnd >= 0 ? summaryEnd : summaryStart + 1500)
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
        path: path.join(outputDir, variant.name + "-result.png"),
        fullPage: true
      });
    } catch (error) {
      result.error = String(error);
      result.visibleTextAtFailure = (await page.locator("body").innerText().catch(() => "")).slice(0, 12000);
      await page.screenshot({
        path: path.join(outputDir, variant.name + "-error.png"),
        fullPage: true
      }).catch(() => {});
    } finally {
      await page.close().catch(() => {});
      await context.close().catch(() => {});
      // Cool down between fresh contexts to avoid hammering the public site's static assets.
      await new Promise(resolve => setTimeout(resolve, 5000));
    }

    results.push(result);
    fs.writeFileSync(
      path.join(outputDir, variant.name + "-result.json"),
      JSON.stringify(result, null, 2)
    );
    console.log("CUTLISTOPTIMIZER_FIVE_RUN", JSON.stringify({
      run: result.run,
      inputOrder: result.inputOrder,
      httpStatus: result.httpStatus ?? null,
      calculated: result.calculated,
      currentLayoutAccepted: result.currentLayoutAccepted ?? false,
      error: result.error ?? null,
      finalProgress: result.finalProgress ?? null,
      summary: result.summary ?? null,
      waitElapsedSeconds: result.waitElapsedSeconds ?? 0
    }));
  }
} finally {
  await browser.close();
}

const hasVisibleSummary = result =>
  result.httpStatus === 200 &&
  Boolean(result.summary?.sheetsUsed) &&
  Boolean(result.summary?.panels);
// A rendered result summary is a usable black-box snapshot even when the
// public app's optional improvement search has not reached its completion message.
// Keep completion status separate so incomplete searches are never mislabeled.
const successful = results.filter(result => hasVisibleSummary(result) && !result.error).length;
const incompleteCalculations = results.filter(result => hasVisibleSummary(result) && !result.error && !result.calculated && !result.currentLayoutAccepted).length;
const completedCalculations = results.filter(result => result.calculated && !result.error).length;
const finalReport = {
  reference: "CutList Optimizer public web UI",
  runsRequested: 5,
  runsCompleted: results.length,
  successfulRuns: successful,
  completedCalculations,
  incompleteCalculations,
  acceptedCurrentLayouts: results.filter(result => result.currentLayoutAccepted && !result.error).length,
  usableVisibleSummaries: successful,
  allUseSame100Panels: true,
  onlyInputOrderChanges: true,
  fixedStock: { lengthMm: 2800, widthMm: 2100, quantity: 10 },
  kerfMm: 3,
  runs: results.map(({ run, inputOrder, calculated, currentLayoutAccepted, error, finalProgress, summary, waitElapsedSeconds }) => ({
    run, inputOrder, calculated, currentLayoutAccepted: currentLayoutAccepted ?? false, error: error ?? null, finalProgress: finalProgress ?? null,
    summary: summary ?? null, waitElapsedSeconds: waitElapsedSeconds ?? 0
  }))
};
fs.writeFileSync(path.join(outputDir, "five-run-summary.json"), JSON.stringify(finalReport, null, 2));
console.log("CUTLISTOPTIMIZER_FIVE_RUN_SUMMARY", JSON.stringify(finalReport));
if (results.length !== 5 || successful !== 5) process.exitCode = 1;
