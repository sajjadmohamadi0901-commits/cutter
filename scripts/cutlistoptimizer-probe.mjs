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
  const cookie = page.locator('[aria-label="dismiss cookie message"]');
  if (await cookie.count()) await cookie.first().click().catch(() => {});
  await page.waitForTimeout(2500);
  const snapshot = await page.evaluate(async () => {
    const nodes = [...document.querySelectorAll("input,select,textarea,button,[role='button'],[role='menuitem']")];
    const scripts = [...document.scripts].map(s => s.src).filter(Boolean);
    const appElement = document.querySelector("[ng-app]") || document.body;
    const moduleName = appElement.getAttribute("ng-app") || "";
    let angularInfo = { moduleName, injectorFound:false, modules:[], scopes:[], services:{} };
    try {
      const injector = window.angular?.element(appElement).injector() || window.angular?.element(document.body).injector();
      if (injector) {
        angularInfo.injectorFound = true;
        const moduleNames = [];
        const pending = [moduleName];
        while (pending.length) {
          const name = pending.pop();
          if (!name || moduleNames.includes(name)) continue;
          moduleNames.push(name);
          try { pending.push(...(window.angular.module(name).requires || [])); } catch {}
        }
        angularInfo.modules = moduleNames.map(name => {
          try {
            const mod = window.angular.module(name);
            return {name,requires:mod.requires,registrations:(mod._invokeQueue || []).map(q => ({provider:q[0],method:q[1],name:q[2]?.[0]})).slice(0,250)};
          } catch { return {name}; }
        });
        const root = injector.get("$rootScope");
        const queue = [root];
        const seen = new Set();
        while (queue.length && angularInfo.scopes.length < 100) {
          const scope = queue.shift();
          if (!scope || seen.has(scope.$id)) continue;
          seen.add(scope.$id);
          const keys = Object.keys(scope).filter(k => !k.startsWith("$"));
          const summary = {};
          for (const key of keys) {
            const value = scope[key];
            const type = Array.isArray(value) ? "array" : value === null ? "null" : typeof value;
            summary[key] = {type, length:Array.isArray(value)?value.length:undefined, keys:value && typeof value==="object"&&!Array.isArray(value)?Object.keys(value).slice(0,30):undefined, sample:Array.isArray(value)?value.slice(0,2):undefined};
          }
          angularInfo.scopes.push({id:scope.$id,keys:summary});
          if (scope.$childHead) {
            let child = scope.$childHead;
            while (child) { queue.push(child); child = child.$nextSibling; }
          }
        }
        // Record public, client-side framework and service names only. Do not inspect
        // authentication tokens, private account data, hidden endpoints or credentials.
        for (const name of ["CutListCfg","ClientInfo","TilingData","AuthService","TilingService","DrawService","PanelListService","ProjectService","DimensionProcessor","MaterialService","CutListService","ConfigurationProperties"]) {
          try {
            const service = injector.get(name);
            const prototype = Object.getPrototypeOf(service || {});
            angularInfo.services[name] = {
              keys:Object.keys(service||{}).filter(k=>!k.toLowerCase().includes("token")&&!k.toLowerCase().includes("password")),
              methodNames:Object.getOwnPropertyNames(prototype||{}).filter(k=>k!=="constructor").slice(0,120),
              functionNames:Object.entries(service||{}).filter(([k,v])=>typeof v==="function"&&!/token|password|secret|credential/i.test(k)).map(([k])=>k).slice(0,120)
            };
          } catch {}
        }
      }
    } catch (e) { angularInfo.error = String(e); }
    const grids = [...document.querySelectorAll(".ui-grid")].map((grid,index)=> {
      const element = window.angular?.element(grid);
      const scope = element?.scope();
      const isolated = element?.isolateScope?.();
      const api = isolated?.grid || scope?.grid;
      const appScope = api?.appScope;
      const safeFunctionNames = object => Object.entries(object || {})
        .filter(([name,value]) => typeof value === "function" && !/token|password|secret|credential|authheader/i.test(name))
        .map(([name]) => name).slice(0,250);
      return {
        index, id:grid.id, className:grid.className,
        html:grid.querySelector(".ui-grid-canvas")?.innerHTML.slice(0,12000) || grid.innerHTML.slice(0,12000),
        scopeId:scope?.$id,
        scopeKeys:scope?Object.keys(scope).filter(k=>!k.startsWith("$")):[],
        isolateKeys:isolated?Object.keys(isolated).filter(k=>!k.startsWith("$")):[],
        gridKeys:api?Object.keys(api):[],
        appScopeKeys:appScope?Object.keys(appScope).filter(k=>!k.startsWith("$")).slice(0,250):[],
        appFunctions:safeFunctionNames(appScope),
        dataLength:api?.options?.data?.length,
        columnDefs:api?.options?.columnDefs?.map(c=>({
          name:c.name,field:c.field,displayName:c.displayName,
          enableCellEdit:c.enableCellEdit, enableCellEditOnFocus:c.enableCellEditOnFocus,
          cellTemplate:c.cellTemplate?.slice?.(0,500)
        }))
      };
    });
    return {
      title:document.title,url:location.href,angularVersion:window.angular?.version?.full || null,bodyText:(document.body?.innerText||"").slice(0,12000),
      controls:nodes.slice(0,300).map((e,index)=>{const r=e.getBoundingClientRect();return {index,tag:e.tagName,type:e.getAttribute("type"),name:e.getAttribute("name"),id:e.id||"",placeholder:e.getAttribute("placeholder")||"",ariaLabel:e.getAttribute("aria-label")||"",title:e.getAttribute("title")||"",role:e.getAttribute("role")||"",value:"value" in e?e.value:"",text:(e.innerText||e.textContent||"").trim().replace(/\\s+/g," ").slice(0,160),visible:r.width>0&&r.height>0,outerHTML:e.outerHTML.slice(0,500)}}),
      fileInputs:nodes.filter(e=>e.tagName==="INPUT"&&e.getAttribute("type")==="file").length,
      scripts,angular:typeof window.angular,angularInfo,grids,
      materialIconControls:[...document.querySelectorAll(".material-icons")].map(icon=>({
        text:(icon.textContent||"").trim(),
        parent:icon.parentElement?.outerHTML?.slice(0,1400),
        grandparent:icon.parentElement?.parentElement?.outerHTML?.slice(0,2200)
      })).filter(item=>["menu","more_vert","add","add_circle","playlist_add"].includes(item.text)).slice(0,100),
      stockGridController:(() => {
        const button=document.querySelector('.tile-options-header button[aria-label="Enable / Disable all"]');
        if(!button || !window.angular) return null;
        const scope=window.angular.element(button).scope();
        const grid=scope?.grid;
        const appScope=grid?.appScope;
        if(!appScope) return {buttonFound:true,scopeKeys:Object.keys(scope||{}).filter(k=>!k.startsWith("$")).slice(0,80)};
        const keys=Object.keys(appScope).filter(k=>!k.startsWith("$"));
        const summaries={};
        for(const key of keys){
          const value=appScope[key];
          if(Array.isArray(value)) summaries[key]={type:"array",length:value.length};
          else if(value && typeof value==="object") summaries[key]={type:"object",keys:Object.keys(value).filter(k=>!/token|password|secret|credential/i.test(k)).slice(0,50)};
          else summaries[key]={type:typeof value};
        }
        const functions=Object.entries(appScope).filter(([name,value])=>
          typeof value==="function"&&!/token|password|secret|credential|authheader/i.test(name)
        ).map(([name])=>name);
        return {
          appScopeKeys:keys,
          stockRelatedSummaries:Object.fromEntries(Object.entries(summaries).filter(([k])=>/stock|tile|row|panel|menu|grid/i.test(k))),
          publicFunctionNames:functions,
          relevantFunctionNames:functions.filter(name=>/stock|tile|row|panel|menu|grid|add|insert|edit|save|update/i.test(name)).slice(0,250)
        };
      })(),
      menuLikeElements:[...document.querySelectorAll('[aria-label],[title],[data-tip],button,a')].filter(el=>{
        const text=((el.innerText||el.textContent||"")+" "+(el.getAttribute("aria-label")||"")+" "+(el.getAttribute("title")||"")+" "+(el.getAttribute("data-tip")||"")).toLowerCase();
        return /menu|add|import|stock|sheet|row/.test(text);
      }).slice(0,150).map(el=>({
        tag:el.tagName,text:(el.innerText||el.textContent||"").trim().replace(/\\s+/g," ").slice(0,150),
        aria:el.getAttribute("aria-label"),title:el.getAttribute("title"),dataTip:el.getAttribute("data-tip"),
        classes:el.className,html:el.outerHTML.slice(0,1000)
      }))
    };
  });
  const sourceFiles = {};
  // Only retrieve browser scripts already referenced by the public page itself.
  // Exclude authentication, billing and account-management bundles.
  const publicClientBundles = [
    "app.min.js",
    "app-controller.min.js",
    "cut-list-service.min.js",
    "tiling-data.min.js",
    "diagram-service.min.js",
    "dimension-processor.min.js",
    "material-service.min.js",
    "csv-handler.min.js",
    "panel-labels.min.js"
  ];
  for (const key of publicClientBundles) {
    const url = snapshot.scripts.find(x => new URL(x).pathname.endsWith("/"+key));
    if (url) {
      const response = await page.request.get(url);
      if (response.ok()) sourceFiles[key] = await response.text();
    }
  }
  fs.writeFileSync(path.join(dir,"page-probe.json"),JSON.stringify({status:response?.status()??null,snapshot},null,2));
  fs.writeFileSync(path.join(dir,"angular-source-files.json"),JSON.stringify(sourceFiles,null,2));
  await page.screenshot({path:path.join(dir,"cutlistoptimizer-home.png"),fullPage:true});
  console.log("CUTLISTOPTIMIZER_PROBE",JSON.stringify({status:response?.status()??null,title:snapshot.title,controls:snapshot.controls.length,fileInputs:snapshot.fileInputs,angularScopes:snapshot.angularInfo.scopes.length,serviceNames:Object.keys(snapshot.angularInfo.services),gridCount:snapshot.grids.length,gridDetails:snapshot.grids.map(g=>({id:g.id,scopeKeys:g.scopeKeys,dataLength:g.dataLength,columns:g.columnDefs?.map(c=>c.field)})),textHead:snapshot.bodyText.slice(0,1200)}));
} finally { await browser.close(); }
