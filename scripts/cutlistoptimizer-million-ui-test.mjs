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
  const cookie = page.getByRole("button", { name: /Got it!/i });
  if (await cookie.count()) await cookie.first().click().catch(() => {});

  async function setGridValue(gridSelector, column, field, value) {
    const grid = page.locator(gridSelector);
    const rows = grid.locator(".ui-grid-row");
    if (await rows.count() < 1) throw new Error("No visible data row in " + gridSelector);
    const cells = rows.first().locator(".ui-grid-cell");
    const cellIndex = column + 1; // visible columns are Length, Width, Qty after the row selector
    if (await cells.count() <= cellIndex) {
      throw new Error("Expected editable " + field + " cell at index " + cellIndex + " in " + gridSelector);
    }
    const cell = cells.nth(cellIndex);
    await cell.dblclick();
    await page.waitForTimeout(350);
    let editor = page.locator(".ui-grid input:visible").last();
    if (await page.locator(".ui-grid input:visible").count() === 0) {
      await cell.click();
      await page.keyboard.press("Enter").catch(() => {});
      await page.waitForTimeout(350);
      editor = page.locator(".ui-grid input:visible").last();
    }
    if (await page.locator(".ui-grid input:visible").count() === 0) {
      let rowMenuText = "";
      const gridMenu = grid.locator(".ui-grid-icon-menu");
      if (await gridMenu.count()) {
        await gridMenu.first().click().catch(() => {});
        await page.waitForTimeout(400);
        rowMenuText = (await page.locator("body").innerText()).slice(0, 5000);
        await page.screenshot({ path: path.join(outputDir, "stock-grid-menu.png"), fullPage: true });
      }
      const firstRow = rows.first();
      await firstRow.hover().catch(() => {});
      await page.waitForTimeout(250);
      const rowMenu = firstRow.locator('button[aria-label="Row actions"]');
      const rowMenuCount = await rowMenu.count();
      if (rowMenuCount) {
        await rowMenu.first().click().catch(() => {});
        await page.waitForTimeout(400);
        rowMenuText += "\\nROW MENU: " + (await page.locator("body").innerText()).slice(0, 3000);
        await page.screenshot({ path: path.join(outputDir, "stock-row-context-menu.png"), fullPage: true });
      }
      const diagnostics = await page.locator("input:visible").evaluateAll(inputs => inputs.map(input => ({
        value: input.value, type: input.type, name: input.name, outerHTML: input.outerHTML.slice(0, 220)
      })));
      throw new Error("No editable input for " + field + " in " + gridSelector +
        "; visible inputs: " + JSON.stringify(diagnostics) + "; row menu text: " + rowMenuText);
    }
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

  const stockGridDiagnostics = await page.locator(".ui-grid").nth(1).evaluate(grid => ({
    headerCells: [...grid.querySelectorAll(".ui-grid-header-cell")].map(cell => ({
      text: cell.innerText,
      html: cell.outerHTML.slice(0, 1800),
      buttons: [...cell.querySelectorAll("button")].map(button => ({
        title: button.title,
        ariaLabel: button.getAttribute("aria-label"),
        className: button.className,
        html: button.outerHTML.slice(0, 800)
      }))
    })),
    rows: [...grid.querySelectorAll(".ui-grid-row")].slice(0, 3).map(row => ({
      text: row.innerText,
      buttons: [...row.querySelectorAll("button")].map(button => ({
        title: button.title, ariaLabel: button.getAttribute("aria-label"),
        className: button.className, visible: !!(button.offsetWidth || button.offsetHeight)
      }))
    }))
  }));
  fs.writeFileSync(path.join(outputDir, "stock-grid-diagnostics.json"), JSON.stringify(stockGridDiagnostics, null, 2));

  const inputResult = {
    responseStatus: response?.status() ?? null,
    stockGridDiagnostics,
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
  inputResult.panels.push(await setGridValue(".grid1", 0, "Length", 100));
  inputResult.panels.push(await setGridValue(".grid1", 1, "Width", 100));
  inputResult.panels.push(await setGridValue(".grid1", 2, "Qty", 1000000));
  inputResult.panelsSnapshot = await page.locator(".grid1").innerText();
  await page.screenshot({ path: path.join(outputDir, "panels-entered.png"), fullPage: true });
  inputResult.stock.push(await setGridValue(".grid2", 0, "Length", 1000));
  inputResult.stock.push(await setGridValue(".grid2", 1, "Width", 1000));
  inputResult.stock.push(await setGridValue(".grid2", 2, "Qty", 1));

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
