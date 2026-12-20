import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";

const outputDir = "artifacts/cutlistoptimizer-million";
fs.mkdirSync(outputDir, { recursive: true });
const browser = await chromium.launch({ headless: true, args: ["--no-sandbox"] });

try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1000 },
    acceptDownloads: true
  });
  page.setDefaultTimeout(12000);
  const errors = [];
  const calculationResponses = [];
  page.on("pageerror", error => errors.push(error.message));
  page.on("console", message => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("response", response => {
    if (/calculate|optimi[sz]|cutting|tiling/i.test(response.url())) {
      calculationResponses.push({ status: response.status(), url: response.url().split("?")[0] });
    }
  });

  const response = await page.goto("https://www.cutlistoptimizer.com/", {
    waitUntil: "domcontentloaded",
    timeout: 90000
  });
  await page.waitForTimeout(10000);
  const cookie = page.locator('[aria-label="dismiss cookie message"]');
  if (await cookie.count()) await cookie.first().click().catch(() => {});

  async function setGridValue(gridSelector, field, value) {
    const grid = page.locator(gridSelector);
    const headers = await grid.locator(".ui-grid-header-cell-primary-focus").allTextContents();
    const column = headers.findIndex(text => text.trim().toLowerCase() === field.toLowerCase());
    if (column < 0) throw new Error("Visible column not found: " + field + " in " + gridSelector);

    const rows = grid.locator(".ui-grid-row");
    if (await rows.count() < 1) throw new Error("No visible data row in " + gridSelector);
    const cells = rows.first().locator(".ui-grid-cell");
    const cellIndex = column + 1; // ui-grid's first cell is the row drag/selector cell
    const cell = cells.nth(cellIndex);
    await cell.dblclick();
    const editor = grid.locator("input:visible").last();
    await editor.waitFor({ state: "visible", timeout: 5000 });
    await editor.fill(String(value));
    await editor.press("Enter");
    await page.waitForTimeout(250);
    return {
      field,
      value,
      renderedCell: (await cell.innerText()).trim(),
      editorCount: await grid.locator("input:visible").count()
    };
  }

  const inputResult = {
    responseStatus: response?.status() ?? null,
    panels: [],
    stock: [],
    quantityAccepted: false,
    calculateButtonEnabled: false,
    calculationAttempted: false,
    calculationCompleted: false,
    resultText: "",
    errors,
    calculationResponses
  };

  await page.screenshot({ path: path.join(outputDir, "before-entry.png"), fullPage: true });
  inputResult.panels.push(await setGridValue(".grid1", "Length", 100));
  inputResult.panels.push(await setGridValue(".grid1", "Width", 100));
  inputResult.panels.push(await setGridValue(".grid1", "Qty", 1000000));
  inputResult.stock.push(await setGridValue(".grid2", "Length", 1000));
  inputResult.stock.push(await setGridValue(".grid2", "Width", 1000));
  inputResult.stock.push(await setGridValue(".grid2", "Qty", 1));

  const gridSnapshot = await page.evaluate(() => ({
    panels: document.querySelector(".grid1")?.innerText ?? "",
    stock: document.querySelector(".grid2")?.innerText ?? "",
    visibleEditors: [...document.querySelectorAll(".ui-grid input")]
      .filter(input => input.getBoundingClientRect().width > 0)
      .map(input => ({ value: input.value, type: input.type, valid: input.checkValidity(), validationMessage: input.validationMessage }))
  }));
  inputResult.gridSnapshot = gridSnapshot;
  inputResult.quantityAccepted = /1[,_ ]?000[,_ ]?000|1000000/.test(gridSnapshot.panels);
  await page.screenshot({ path: path.join(outputDir, "one-million-entered.png"), fullPage: true });

  const calculate = page.getByRole("button", { name: /Calculate/i }).first();
  inputResult.calculateButtonEnabled = await calculate.isEnabled().catch(() => false);
  if (inputResult.quantityAccepted && inputResult.calculateButtonEnabled) {
    inputResult.calculationAttempted = true;
    await calculate.click();
    await page.waitForTimeout(30000);
    inputResult.resultText = (await page.locator("body").innerText()).slice(0, 10000);
    inputResult.calculationCompleted = !/Calculating|Optimizing|Please wait/i.test(inputResult.resultText);
    inputResult.calculationResponses = calculationResponses;
    inputResult.errors = errors;
    await page.screenshot({ path: path.join(outputDir, "calculation-result.png"), fullPage: true });
  } else {
    inputResult.resultText = (await page.locator("body").innerText()).slice(0, 6000);
  }

  fs.writeFileSync(path.join(outputDir, "million-quantity-result.json"), JSON.stringify(inputResult, null, 2));
  console.log("CUTLISTOPTIMIZER_MILLION_UI_TEST", JSON.stringify({
    responseStatus: inputResult.responseStatus,
    panels: inputResult.panels,
    stock: inputResult.stock,
    quantityAccepted: inputResult.quantityAccepted,
    calculateButtonEnabled: inputResult.calculateButtonEnabled,
    calculationAttempted: inputResult.calculationAttempted,
    calculationCompleted: inputResult.calculationCompleted,
    resultText: inputResult.resultText.slice(0, 1600),
    errors: inputResult.errors.slice(0, 10),
    calculationResponses: inputResult.calculationResponses.slice(-10)
  }));
} finally {
  await browser.close();
}
