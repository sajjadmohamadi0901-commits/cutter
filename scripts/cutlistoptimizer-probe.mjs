import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";

// Public black-box reference check only. This probe observes the rendered page,
// visible controls and user-facing text; it does not inspect framework internals,
// private services, bundled source code or hidden application state.
const dir = "artifacts/cutlistoptimizer-probe";
fs.mkdirSync(dir, { recursive: true });
const browser = await chromium.launch({ headless: true, args: ["--no-sandbox"] });
try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1000 },
    acceptDownloads: true
  });
  page.setDefaultTimeout(20000);
  page.on("console", message => {
    if (message.type() === "error") console.log("[console]", message.text());
  });
  page.on("pageerror", error => console.log("[pageerror]", error.message));
  const response = await page.goto("https://www.cutlistoptimizer.com/", {
    waitUntil: "domcontentloaded",
    timeout: 90000
  });
  await page.waitForTimeout(8000);

  const cookie = page.locator('[aria-label="dismiss cookie message"]');
  if (await cookie.count()) await cookie.first().click().catch(() => {});
  await page.waitForTimeout(1000);

  const snapshot = await page.evaluate(() => {
    const visible = element => {
      const rect = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      return rect.width > 0 && rect.height > 0 &&
        style.visibility !== "hidden" && style.display !== "none";
    };
    const controls = [...document.querySelectorAll(
      "input,select,textarea,button,[role='button'],[role='checkbox'],[role='radio']"
    )].filter(visible).map(element => ({
      tag: element.tagName,
      type: element.getAttribute("type") || "",
      label: element.getAttribute("aria-label") ||
        element.getAttribute("title") ||
        element.labels?.[0]?.innerText?.trim() || "",
      placeholder: element.getAttribute("placeholder") || "",
      text: (element.innerText || element.textContent || "")
        .trim().replace(/\\s+/g, " ").slice(0, 120)
    }));
    return {
      title: document.title,
      url: location.href,
      visibleText: (document.body?.innerText || "").slice(0, 10000),
      visibleControls: controls
    };
  });

  fs.writeFileSync(
    path.join(dir, "public-ui-snapshot.json"),
    JSON.stringify({ status: response?.status() ?? null, snapshot }, null, 2)
  );
  await page.screenshot({
    path: path.join(dir, "public-ui.png"),
    fullPage: true
  });
  const structure = await page.evaluate(() => {
    const visible = element => {
      const rect = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      return rect.width > 0 && rect.height > 0 &&
        style.visibility !== "hidden" && style.display !== "none";
    };
    const compact = element => ({
      tag: element.tagName,
      role: element.getAttribute("role") || "",
      cls: typeof element.className === "string" ? element.className.slice(0, 180) : "",
      text: (element.innerText || element.textContent || "").trim().slice(0, 100),
      html: element.outerHTML.slice(0, 1400)
    });
    const selected = [...document.querySelectorAll(
      "table, [role='grid'], [role='row'], [role='gridcell'], input, textarea, [contenteditable='true'], .slick-cell, .slick-row, .handsontable"
    )].filter(visible).slice(0, 120);
    return {
      selected: selected.map(compact),
      likelyGridContainers: [...document.querySelectorAll("div")].filter(visible)
        .filter(el => /grid|sheet|panel|table|row|cell/i.test(String(el.className)))
        .slice(0, 80).map(compact)
    };
  });
  fs.writeFileSync(
    path.join(dir, "public-ui-structure.json"),
    JSON.stringify(structure, null, 2)
  );

  // Click the first visible panel row cell, then record the visible editor created by the UI.
  await page.mouse.click(60, 118);
  await page.waitForTimeout(500);
  const editorState = await page.evaluate(() => ({
    activeElement: document.activeElement?.outerHTML?.slice(0, 2000) || "",
    visibleEditors: [...document.querySelectorAll("input,textarea,[contenteditable='true']")]
      .filter(el => {
        const r = el.getBoundingClientRect();
        const s = getComputedStyle(el);
        return r.width > 0 && r.height > 0 && s.display !== "none" && s.visibility !== "hidden";
      })
      .map(el => ({
        tag: el.tagName,
        type: el.getAttribute("type") || "",
        value: el.value || "",
        placeholder: el.getAttribute("placeholder") || "",
        aria: el.getAttribute("aria-label") || "",
        html: el.outerHTML.slice(0, 1400)
      }))
  }));
  fs.writeFileSync(
    path.join(dir, "public-ui-editor-after-cell-click.json"),
    JSON.stringify(editorState, null, 2)
  );
  await page.screenshot({ path: path.join(dir, "public-ui-cell-click.png"), fullPage: true });

  const visibleActionText = async () => page.evaluate(() => {
    const visible = el => {
      const r = el.getBoundingClientRect();
      const s = getComputedStyle(el);
      return r.width > 0 && r.height > 0 && s.display !== "none" && s.visibility !== "hidden";
    };
    return [...document.querySelectorAll("button,[role='menu'],[role='menuitem'],.dropdown-menu,.ui-grid-menu")]
      .filter(visible).map(el => ({
        tag: el.tagName, role: el.getAttribute("role") || "",
        text: (el.innerText || el.textContent || "").trim().replace(/\\s+/g, " ").slice(0, 160),
        html: el.outerHTML.slice(0, 1000)
      })).slice(0, 100);
  });

  fs.writeFileSync(path.join(dir, "public-ui-menus.json"), JSON.stringify({
    note: "Menu structure was captured in the preceding public UI inspection run."
  }, null, 2));



  const benchmarkDir = "artifacts/cutlistoptimizer-benchmark";
  fs.mkdirSync(benchmarkDir, { recursive: true });
  const partsCsvPath = path.resolve("benchmark/cutlistoptimizer_100_parts.csv");
  const stockCsvPath = path.join(benchmarkDir, "stock.csv");
  fs.writeFileSync(stockCsvPath, "Length,Width,Quantity\\n2800,2070,10\\n");
  fs.copyFileSync(partsCsvPath, path.join(benchmarkDir, "parts.csv"));

  const importCsv = async (gridIndex, csvPath) => {
    const grid = page.locator('[role="grid"]').nth(gridIndex);
    const menuButton = grid.locator(".ui-grid-menu-button").first();
    await menuButton.click({ timeout: 8000 });
    await page.waitForTimeout(250);
    const gridMenu = grid.locator(".ui-grid-menu").first();
    const importButton = gridMenu.locator(".ui-grid-menu-item").filter({
      hasText: "Import from CSV or Excel"
    }).first();
    await importButton.waitFor({ state: "visible", timeout: 8000 });
    await importButton.click({ timeout: 8000, force: true });
    await page.waitForTimeout(500);
    const fileInputs = page.locator('input[type="file"]');
    const fileInputCount = await fileInputs.count();
    benchmarkLog.importUi = benchmarkLog.importUi || [];
    benchmarkLog.importUi.push({
      gridIndex,
      fileInputCount,
      bodyTextAfterImportClick: (await page.locator("body").innerText().catch(() => "")).slice(0, 2500),
      visibleInputs: await page.locator("input").evaluateAll(nodes => nodes.map(el => ({
        type: el.type || "",
        accept: el.accept || "",
        name: el.name || "",
        visible: (() => {
          const r = el.getBoundingClientRect();
          const s = getComputedStyle(el);
          return r.width > 0 && r.height > 0 && s.display !== "none" && s.visibility !== "hidden";
        })(),
        html: el.outerHTML.slice(0, 500)
      })))
    });
    await page.screenshot({ path: path.join(benchmarkDir, `import-dialog-${gridIndex}.png`), fullPage: true });
    if (fileInputCount === 0) {
      throw new Error(`No file input appeared after clicking Import from CSV or Excel for grid ${gridIndex}.`);
    }
    await fileInputs.last().setInputFiles(csvPath);
    await page.waitForTimeout(2000);
  };

  const benchmarkLog = {
    reference: "CutList Optimizer public web UI",
    partsFile: "benchmark/cutlistoptimizer_100_parts.csv",
    stock: { length: 2800, width: 2070, quantity: 10 },
    options: { kerf: 3, fitOnOneSheet: false },
    importResults: [],
    calculated: false
  };
  try {
    await importCsv(0, partsCsvPath);
    benchmarkLog.importResults.push(await page.locator('[role="grid"]').nth(0).innerText());

    const setGridValue = async (gridIndex, rowIndex, cellIndex, value) => {
      const grid = page.locator('[role="grid"]').nth(gridIndex);
      const row = grid.locator('.ui-grid-row').nth(rowIndex);
      const cell = row.locator('[role="gridcell"]').nth(cellIndex);
      await cell.scrollIntoViewIfNeeded();
      await cell.click({ force: true });
      const editor = page.locator('input[ui-grid-editor]').last();
      await editor.waitFor({ state: "visible", timeout: 5000 });
      await editor.fill(String(value));
      await editor.press("Enter");
      await page.waitForTimeout(150);
    };
    // Stock grid columns: drag handle, Length, Width, Quantity, row menu.
    await setGridValue(1, 0, 1, 2800);
    await setGridValue(1, 0, 2, 2070);
    await setGridValue(1, 0, 3, 10);
    benchmarkLog.importResults.push(await page.locator('[role="grid"]').nth(1).innerText());

    const kerfInput = page.locator('input[name="cut-thickness"]');
    await kerfInput.fill("3");
    await kerfInput.press("Tab");
    const calculateButton = page.locator('button[ng-click="submitTask()"]:visible').first();
    await calculateButton.waitFor({ state: "visible", timeout: 10000 });
    await calculateButton.click();
    benchmarkLog.optimizationProgressSnapshots = [];
    for (let attempt = 0; attempt < 60; attempt++) {
      await page.waitForTimeout(3000);
      const currentText = await page.locator("body").innerText().catch(() => "");
      const progressMatch = currentText.match(/Improving the layout\s*(\d+)%/i);
      const progress = progressMatch ? Number(progressMatch[1]) : null;
      const improving = /Improving the layout/i.test(currentText);
      const summaryIndex = currentText.indexOf("Summary");
      benchmarkLog.optimizationProgressSnapshots.push({
        elapsedSeconds: (attempt + 1) * 3,
        progressPercent: progress,
        improving,
        summaryExcerpt: summaryIndex >= 0 ? currentText.slice(summaryIndex, summaryIndex + 430) : "",
        textHead: currentText.slice(0, 250)
      });
      if (progress >= 100 || !improving) break;
    }

    benchmarkLog.calculated = true;
    benchmarkLog.finalUrl = page.url();
    benchmarkLog.visibleText = await page.locator("body").innerText().catch(() => "");
    benchmarkLog.finalOptimizationProgress = [...benchmarkLog.optimizationProgressSnapshots]
      .reverse().find(snapshot => snapshot.progressPercent !== null)?.progressPercent ?? null;
    benchmarkLog.optimizationReached100 = benchmarkLog.finalOptimizationProgress === 100;
    benchmarkLog.completionMessageObserved = /Done: best layout found/i.test(benchmarkLog.visibleText);
    benchmarkLog.optimizationWaitElapsedSeconds = benchmarkLog.optimizationProgressSnapshots.at(-1)?.elapsedSeconds ?? 0;
    benchmarkLog.optimizationStillRunningAtCapture = benchmarkLog.optimizationProgressSnapshots.at(-1)?.improving ?? false;
    benchmarkLog.visibleText = benchmarkLog.visibleText.slice(0, 20000);
    benchmarkLog.visibleTextAfterCalculate = await page.evaluate(() => {
      const visible = el => {
        const r = el.getBoundingClientRect();
        const s = getComputedStyle(el);
        return r.width > 0 && r.height > 0 && s.display !== "none" && s.visibility !== "hidden";
      };
      const nodes = [...document.querySelectorAll("svg,canvas,[role='img'],.cut-list,.cutting-plan,.sheet,.panel")]
        .filter(visible).slice(0, 150);
      return nodes.map(el => ({
        tag: el.tagName, cls: typeof el.className === "string" ? el.className.slice(0, 150) : "",
        text: (el.innerText || el.textContent || "").trim().slice(0, 180),
        width: Math.round(el.getBoundingClientRect().width),
        height: Math.round(el.getBoundingClientRect().height),
        html: el.outerHTML.slice(0, 700)
      }));
    });
    await page.screenshot({ path: path.join(benchmarkDir, "reference-result.png"), fullPage: true });
  } catch (error) {
    benchmarkLog.error = String(error);
    benchmarkLog.visibleTextAtFailure = await page.locator("body").innerText().catch(() => "");
    await page.screenshot({ path: path.join(benchmarkDir, "reference-import-error.png"), fullPage: true }).catch(() => {});
  }
  fs.writeFileSync(path.join(benchmarkDir, "reference-result.json"), JSON.stringify(benchmarkLog, null, 2));
  console.log("CUTLISTOPTIMIZER_100_PART_BENCHMARK", JSON.stringify({
    calculated: benchmarkLog.calculated,
    error: benchmarkLog.error || null,
    lastObservedProgress: benchmarkLog.finalOptimizationProgress ?? null,
    optimizationReached100: benchmarkLog.optimizationReached100 ?? false,
    completionMessageObserved: benchmarkLog.completionMessageObserved ?? false,
    waitElapsedSeconds: benchmarkLog.optimizationWaitElapsedSeconds ?? 0,
    textHead: benchmarkLog.visibleText?.slice(0, 1800) || benchmarkLog.visibleTextAtFailure?.slice(0, 1800) || ""
  }));

  console.log("CUTLISTOPTIMIZER_PUBLIC_UI_PROBE", JSON.stringify({
    status: response?.status() ?? null,
    title: snapshot.title,
    visibleControls: snapshot.visibleControls.length,
    inspectedNodes: structure.selected.length,
    visibleEditorsAfterCellClick: editorState.visibleEditors.length,
    actionMenus: ["grid-scoped-import"],
    activeElement: editorState.activeElement.slice(0, 300),
    visibleTextHead: snapshot.visibleText.slice(0, 1000)
  }));
} finally {
  await browser.close();
}
