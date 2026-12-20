import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";
const dir = "artifacts/cutlistoptimizer-probe";
fs.mkdirSync(dir, { recursive: true });
const browser = await chromium.launch({ headless: true, args: ["--no-sandbox"] });
try {
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 }, acceptDownloads: true });
  page.setDefaultTimeout(20000);
  page.on("console", m => { if (m.type() === "error") console.log("[console]", m.text()); });
  page.on("pageerror", e => console.log("[pageerror]", e.message));
  const response = await page.goto("https://www.cutlistoptimizer.com/", { waitUntil: "domcontentloaded", timeout: 90000 });
  await page.waitForTimeout(12000);
  const snapshot = await page.evaluate(() => {
    const nodes = [...document.querySelectorAll("input,select,textarea,button,[role='button'],[role='menuitem']")];
    return {
      title: document.title, url: location.href,
      bodyText: (document.body?.innerText || "").slice(0,12000),
      controls: nodes.slice(0,300).map((e,index) => {
        const r=e.getBoundingClientRect();
        return {index,tag:e.tagName,type:e.getAttribute("type"),name:e.getAttribute("name"),id:e.id||"",
          placeholder:e.getAttribute("placeholder")||"",ariaLabel:e.getAttribute("aria-label")||"",
          title:e.getAttribute("title")||"",role:e.getAttribute("role")||"",
          value:"value" in e ? e.value : "",
          text:(e.innerText||e.textContent||"").trim().replace(/\\s+/g," ").slice(0,160),
          visible:r.width>0&&r.height>0,outerHTML:e.outerHTML.slice(0,500)};
      }),
      fileInputs:nodes.filter(e=>e.tagName==="INPUT"&&e.getAttribute("type")==="file").length,
      scripts:[...document.scripts].map(s=>s.src).filter(Boolean).slice(0,60),
      angular:typeof window.angular
    };
  });
  fs.writeFileSync(path.join(dir,"page-probe.json"),JSON.stringify({status:response?.status()??null,snapshot},null,2));
  await page.screenshot({path:path.join(dir,"cutlistoptimizer-home.png"),fullPage:true});
  console.log("CUTLISTOPTIMIZER_PROBE",JSON.stringify({status:response?.status()??null,title:snapshot.title,controls:snapshot.controls.length,fileInputs:snapshot.fileInputs,textHead:snapshot.bodyText.slice(0,1200)}));
} finally { await browser.close(); }
