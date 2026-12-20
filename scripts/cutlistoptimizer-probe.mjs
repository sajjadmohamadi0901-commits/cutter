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
  console.log("CUTLISTOPTIMIZER_PUBLIC_UI_PROBE", JSON.stringify({
    status: response?.status() ?? null,
    title: snapshot.title,
    visibleControls: snapshot.visibleControls.length,
    visibleTextHead: snapshot.visibleText.slice(0, 1000)
  }));
} finally {
  await browser.close();
}
