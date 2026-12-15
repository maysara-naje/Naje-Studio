var NajeStageDoc=(()=>{var u=Object.defineProperty;var g=Object.getOwnPropertyDescriptor;var h=Object.getOwnPropertyNames;var v=Object.prototype.hasOwnProperty;var x=(t,r)=>{for(var n in r)u(t,n,{get:r[n],enumerable:!0})},b=(t,r,n,e)=>{if(r&&typeof r=="object"||typeof r=="function")for(let i of h(r))!v.call(t,i)&&i!==n&&u(t,i,{get:()=>r[i],enumerable:!(e=g(r,i))||e.enumerable});return t};var w=t=>b(u({},"__esModule",{value:!0}),t);var T={};x(T,{stageDocument:()=>E});var y=`<style id="naje-stage-tokens">
:root {
  color-scheme: light;
  --bg: rgba(255, 255, 255, 0.68);
  --surface: rgba(244, 245, 248, 0.72);
  --surface-2: rgba(232, 235, 242, 0.78);
  --input-bg: rgba(255, 255, 255, 0.86);
  --glass-edge: rgba(255, 255, 255, 0.9);
  --ink: #18181b;
  --muted: #52525b;
  --line: rgba(228, 228, 231, 0.85);
  --accent: #18181b;
  --accent-ink: #ffffff;
  --ok: #059669;
  --ok-soft: rgba(5, 150, 105, 0.11);
  --warn: #d97706;
  --warn-soft: rgba(217, 119, 6, 0.12);
  --danger: #dc2626;
  --danger-soft: rgba(220, 38, 38, 0.11);
  --info: #0284c7;
  --info-soft: rgba(2, 132, 199, 0.11);
  --radius: 14px;
}
html.dark {
  color-scheme: dark;
  --bg: transparent;
  --surface: #212121;
  --surface-2: #2F2F2F;
  --input-bg: #212121;
  --glass-edge: transparent;
  --ink: #FFFFFF;
  --muted: #AFAFAF;
  --line: #3A3A3A;
  --accent: #FFFFFF;
  --accent-ink: #000000;
  --ok: #34d399;
  --ok-soft: rgba(52, 211, 153, 0.14);
  --warn: #fbbf24;
  --warn-soft: rgba(251, 191, 36, 0.14);
  --danger: #f87171;
  --danger-soft: rgba(248, 113, 113, 0.14);
  --info: #38bdf8;
  --info-soft: rgba(56, 189, 248, 0.14);
}
html.dark input::placeholder,
html.dark textarea::placeholder,
html.dark ::placeholder {
  color: #8E8E8E;
}
html.dark .naje-card,
html.dark .naje-kpi,
html.dark .naje-btn,
html.dark .naje-3d-hud {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  box-shadow: none;
}
html.dark .naje-3d-viewport {
  background: var(--surface);
}
*, *::before, *::after { box-sizing: border-box; }
html, body {
  margin: 0;
  padding: 0;
  width: 100%;
  max-width: 100%;
  background: transparent;
  color: var(--ink);
  font-family: "Cairo", system-ui, -apple-system, "Segoe UI", Tahoma, sans-serif;
  line-height: 1.65;
  -webkit-font-smoothing: antialiased;
  -webkit-tap-highlight-color: transparent;
  touch-action: pan-y;
  overflow-x: hidden;
  min-height: 0;
}
img, svg, video { max-width: 100%; height: auto; }
canvas { max-width: 100%; display: block; touch-action: manipulation; }
[data-naje-3d] canvas, .naje-3d-viewport canvas, .naje-canvas-drag {
  touch-action: none;
  user-select: none;
  -webkit-user-select: none;
}
.num, [data-num] { font-variant-numeric: tabular-nums; }
.naje-app { padding: 14px; display: flex; flex-direction: column; gap: 12px; background: transparent; width: 100%; max-width: 100%; }
.naje-app > *, .naje-card > *, .naje-grid > *, .naje-row > * { min-width: 0; }
.naje-row { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.naje-grid { display: grid; gap: 10px; grid-template-columns: repeat(auto-fit, minmax(min(132px, 100%), 1fr)); }
.naje-card {
  background: var(--surface);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border: 1px solid var(--line);
  box-shadow: inset 0 1px 0 var(--glass-edge);
  border-radius: var(--radius);
  padding: 13px;
  max-width: 100%;
}
.naje-kpi {
  background: var(--surface);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border: 1px solid var(--line);
  box-shadow: inset 0 1px 0 var(--glass-edge);
  border-radius: var(--radius);
  padding: 11px 13px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.naje-kpi-val { font-size: 22px; font-weight: 800; line-height: 1.15; font-variant-numeric: tabular-nums; overflow-wrap: anywhere; }
.naje-kpi-lbl { font-size: 12px; color: var(--muted); font-weight: 600; }
.naje-btn {
  display: inline-flex; align-items: center; justify-content: center; gap: 8px;
  min-height: 44px; padding: 10px 15px; border-radius: 12px;
  border: 1px solid var(--line); background: var(--surface); color: var(--ink);
  backdrop-filter: blur(10px); -webkit-backdrop-filter: blur(10px);
  font: inherit; font-size: 13.5px; font-weight: 700; cursor: pointer;
  max-width: 100%; text-align: center;
  transition: opacity 0.15s ease, transform 0.1s ease, border-color 0.15s ease, background-color 0.15s ease;
}
.naje-btn:hover { border-color: var(--muted); background: var(--surface-2); }
.naje-btn:active { transform: scale(0.98); }
.naje-btn-primary { background: var(--accent); color: var(--accent-ink); border-color: var(--accent); }
.naje-btn-primary:hover { opacity: 0.92; background: var(--accent); border-color: var(--accent); }
.naje-input, .naje-select, .naje-textarea {
  width: 100%; min-width: 0; min-height: 42px; padding: 9px 12px; border-radius: 12px;
  border: 1px solid var(--line); background: var(--input-bg); color: var(--ink);
  font: inherit; font-size: 13.5px; outline: none;
}
.naje-input:focus, .naje-select:focus, .naje-textarea:focus { border-color: var(--accent); }
.naje-tag {
  display: inline-flex; align-items: center; gap: 4px; padding: 3px 9px;
  border-radius: 8px; border: 1px solid var(--line); background: var(--surface-2);
  color: var(--ink); font-size: 12px; font-weight: 700; max-width: 100%;
}
.naje-range { width: 100%; min-width: 0; accent-color: var(--accent); min-height: 36px; cursor: pointer; }
.naje-bar-track { width: 100%; height: 10px; border-radius: 999px; background: var(--surface-2); overflow: hidden; }
.naje-bar-fill { height: 100%; border-radius: 999px; transition: width 0.25s ease; background: var(--accent); }
.naje-table { width: 100%; border-collapse: collapse; font-size: 13px; font-variant-numeric: tabular-nums; }
.naje-table th, .naje-table td { padding: 9px 10px; border-bottom: 1px solid var(--line); text-align: start; }
.naje-table th { color: var(--muted); font-weight: 700; font-size: 12px; }
.naje-tabs { display: flex; flex-wrap: wrap; gap: 6px; border-bottom: 1px solid var(--line); padding-bottom: 8px; }
.naje-tab { min-height: 38px; padding: 6px 12px; border-radius: 10px; border: 1px solid transparent; background: transparent; color: var(--muted); font: inherit; font-size: 13px; font-weight: 700; cursor: pointer; }
.naje-tab.is-active { background: var(--accent); color: var(--accent-ink); }
.naje-callout { border: 1px solid var(--line); background: var(--surface); border-radius: 12px; padding: 11px 14px; font-size: 13.5px; }
.naje-3d-viewport, [data-naje-3d] {
  position: relative;
  isolation: isolate;
}
.naje-3d-viewport {
  width: 100%;
  height: clamp(250px, 54vw, 440px);
  border-radius: var(--radius);
  overflow: hidden;
  border: 1px solid var(--line);
  background: radial-gradient(circle at 50% 30%, var(--surface-2), var(--surface));
}
.naje-3d-viewport > canvas, [data-naje-3d] > canvas {
  position: relative;
  z-index: 1;
  width: 100% !important;
  height: 100% !important;
  display: block;
}
.naje-3d-viewport .naje-card, .naje-3d-viewport .naje-btn, .naje-3d-viewport .naje-3d-hud,
[data-naje-3d] .naje-card, [data-naje-3d] .naje-btn, [data-naje-3d] .naje-3d-hud {
  backdrop-filter: none !important;
  -webkit-backdrop-filter: none !important;
}
.naje-3d-hud {
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: 10px;
  z-index: 6;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 10px;
  border-radius: 12px;
  border: 1px solid var(--line);
  background: var(--bg);
}
.naje-img-fallback {
  display: flex; align-items: center; justify-content: center;
  min-height: 110px; padding: 14px; border-radius: var(--radius);
  background: var(--surface); border: 1px dashed var(--line);
  color: var(--muted); font-size: 12.5px; text-align: center;
}
.naje-runtime-note {
  margin: 10px 12px; padding: 10px 13px; border-radius: 12px;
  border: 1px solid var(--warn); background: var(--warn-soft); color: var(--ink);
  font-size: 12.5px; line-height: 1.5;
  display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px;
}
.naje-runtime-fix-btn {
  min-height: 34px; padding: 5px 11px; border-radius: 9px; border: 1px solid var(--line);
  background: var(--accent); color: var(--accent-ink); font: inherit; font-size: 12px; font-weight: 700; cursor: pointer;
}
.naje-scroll-guard {
  width: 100%;
  max-width: 100%;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
}
@media (max-width: 520px) {
  .naje-app { padding: 10px; gap: 10px; }
  .naje-card { padding: 10px; }
  .naje-grid { grid-template-columns: repeat(auto-fit, minmax(min(118px, 100%), 1fr)); gap: 8px; }
  .naje-kpi { padding: 9px 10px; }
  .naje-kpi-val { font-size: 19px; }
  .naje-btn { min-height: 40px; padding: 8px 11px; font-size: 12.5px; }
  .naje-3d-viewport { height: clamp(230px, 68vw, 330px); }
}
</style>`,S=`<style id="naje-stage-glass-root">
html, body { background: transparent !important; color: var(--ink) !important; max-width: 100% !important; }
</style>`;function j(t){let r=JSON.stringify(t.stageId||"default"),n=JSON.stringify(t.initialState||{}),e=t.dark?"dark":"light",i=t.dir==="ltr"?"ltr":"rtl",d=JSON.stringify(t.palette||null),c=JSON.stringify((Array.isArray(t.attachments)?t.attachments:[]).filter(a=>a&&typeof a.dataUrl=="string"&&a.dataUrl.length>0).slice(0,8).map((a,m)=>({index:m,name:String(a.name||`file-${m+1}`),mimeType:String(a.mimeType||"image/png"),dataUrl:a.dataUrl,src:a.dataUrl,...typeof a.textContent=="string"?{textContent:a.textContent}:{},...typeof a.size=="number"?{size:a.size}:{}})));return`<script id="naje-stage-bridge">(function(){
var STAGE_ID=${r};
var stateStore=${n};
var attachmentStore=${c};
var themeListeners=[];
var attachListeners=[];
var curTheme=${JSON.stringify(e)};
var _softGlCache=null;

function applyPalette(p){
  if(!p||typeof p!=='object')return;
  var st=document.documentElement.style;
  if(p.accent)st.setProperty('--accent',String(p.accent));
  if(p.accentInk)st.setProperty('--accent-ink',String(p.accentInk));
  if(p.ink)st.setProperty('--ink',String(p.ink));
  if(p.muted)st.setProperty('--muted',String(p.muted));
  if(p.line)st.setProperty('--line',String(p.line));
  if(p.surface)st.setProperty('--surface',String(p.surface));
  if(p.surface2)st.setProperty('--surface-2',String(p.surface2));
  if(p.bg)st.setProperty('--bg',String(p.bg));
}
function applyTheme(t,d,p){
  curTheme=t==='dark'?'dark':'light';
  var root=document.documentElement;
  if(curTheme==='dark'){root.classList.add('dark');}else{root.classList.remove('dark');}
  if(d==='rtl'||d==='ltr'){if(!root.getAttribute('dir'))root.setAttribute('dir',d);}
  if(p)applyPalette(p);
  for(var i=0;i<themeListeners.length;i++){try{themeListeners[i](curTheme);}catch(e){}}
}
applyTheme(${JSON.stringify(e)},${JSON.stringify(i)},${d});

var lastH=0;
var hTimer=0;
function computeContentHeight(){
  var b=document.body,de=document.documentElement;
  if(!b)return de?de.scrollHeight:0;
  var bh=b.scrollHeight||0;
  var br=b.getBoundingClientRect?Math.ceil(b.getBoundingClientRect().height):0;
  return Math.max(bh,br);
}
function reportHNow(){
  var n=Math.ceil(computeContentHeight());
  if(n>0&&Math.abs(n-lastH)>=3){
    lastH=n;
    try{parent.postMessage({najeStage:1,h:n,stageId:STAGE_ID},'*');}catch(e){}
  }
}
function reportH(){
  if(hTimer)clearTimeout(hTimer);
  hTimer=setTimeout(reportHNow,28);
}

function hydrateAttachments(){
  var imgs=document.querySelectorAll('img[data-attachment],img[data-user-image]');
  for(var i=0;i<imgs.length;i++){
    var im=imgs[i];
    var rawIdx=im.getAttribute('data-attachment');
    if(rawIdx===null)rawIdx=im.getAttribute('data-user-image');
    var idx=parseInt(rawIdx||'0',10)||0;
    var item=attachmentStore[idx]||attachmentStore[0];
    if(item&&item.dataUrl&&im.getAttribute('src')!==item.dataUrl){
      im.setAttribute('crossorigin','anonymous');
      im.src=item.dataUrl;
    }
  }
}

function fitResponsiveElements(){
  var vw=window.innerWidth||document.documentElement.clientWidth||360;
  if(vw<=0)return;
  var canvases=document.querySelectorAll('canvas');
  for(var i=0;i<canvases.length;i++){
    var cv=canvases[i];
    if(cv.closest('[data-naje-3d], .naje-3d-viewport')||cv.getAttribute('data-engine'))continue;
    var attrW=parseInt(cv.getAttribute('width')||'0',10);
    var attrH=parseInt(cv.getAttribute('height')||'0',10);
    if(attrW>0&&attrH>0&&!cv.style.aspectRatio){
      var pw=(cv.parentElement&&cv.parentElement.clientWidth)||vw;
      if(attrW>pw&&!cv.style.height){
        cv.style.aspectRatio=attrW+' / '+attrH;
        cv.style.width='100%';
        cv.style.maxWidth='100%';
        cv.style.height='auto';
      }
    }
  }
  var tables=document.querySelectorAll('table');
  for(var t=0;t<tables.length;t++){
    var tb=tables[t];
    if(tb.scrollWidth>vw-16&&tb.parentElement&&!tb.parentElement.classList.contains('naje-scroll-guard')){
      var wrap=document.createElement('div');
      wrap.className='naje-scroll-guard';
      tb.parentNode.insertBefore(wrap,tb);
      wrap.appendChild(tb);
    }
  }
  if(document.documentElement.scrollWidth>vw+3&&document.body){
    var kids=document.body.children;
    for(var k=0;k<kids.length;k++){
      var el=kids[k];
      if(el.tagName==='SCRIPT'||el.tagName==='STYLE')continue;
      if(el.scrollWidth>vw+3){
        el.style.maxWidth='100%';
        el.style.overflowX='auto';
      }
    }
  }
}

function detectSoftwareGl(){
  if(_softGlCache!==null)return _softGlCache;
  try{
    var c=document.createElement('canvas');
    var gl=c.getContext('webgl2')||c.getContext('webgl');
    if(!gl){_softGlCache=true;return true;}
    var ext=gl.getExtension('WEBGL_debug_renderer_info');
    var param=ext?ext.UNMASKED_RENDERER_WEBGL:gl.RENDERER;
    var gpu=String(gl.getParameter(param)||'');
    try{var lc=gl.getExtension('WEBGL_lose_context');if(lc)lc.loseContext();}catch(e){}
    _softGlCache=/SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
    return _softGlCache;
  }catch(e){
    _softGlCache=true;
    return true;
  }
}

function resolveImageSource(indexOrSrc){
  if(typeof indexOrSrc==='number'||/^\\d+$/.test(String(indexOrSrc||''))){
    var idx=parseInt(String(indexOrSrc),10)||0;
    var a=attachmentStore[idx];
    return a?a.dataUrl:null;
  }
  if(!indexOrSrc&&attachmentStore.length>0)return attachmentStore[0].dataUrl;
  return typeof indexOrSrc==='string'&&indexOrSrc.trim()?indexOrSrc.trim():null;
}

function loadImagePromise(indexOrSrc){
  return new Promise(function(resolve,reject){
    var src=resolveImageSource(indexOrSrc===undefined?0:indexOrSrc);
    if(!src){reject(new Error('No attached image available'));return;}
    var img=new Image();
    if(!/^data:|^blob:/i.test(src))img.crossOrigin='anonymous';
    img.onload=function(){resolve(img);};
    img.onerror=function(){reject(new Error('Failed to load image'));};
    img.src=src;
  });
}

function sampleBorderMedianColor(data,w,h){
  var rs=[],gs=[],bs=[],as=[];
  var stepX=Math.max(1,Math.floor(w/48));
  var stepY=Math.max(1,Math.floor(h/48));
  function pushPx(x,y){
    var i=(y*w+x)*4;
    rs.push(data[i]);gs.push(data[i+1]);bs.push(data[i+2]);as.push(data[i+3]);
  }
  for(var x=0;x<w;x+=stepX){pushPx(x,0);if(h>1)pushPx(x,h-1);}
  for(var y=0;y<h;y+=stepY){pushPx(0,y);if(w>1)pushPx(w-1,y);}
  function med(arr){
    if(!arr.length)return 0;
    var s=arr.slice().sort(function(a,b){return a-b;});
    return s[Math.floor(s.length/2)];
  }
  return [med(rs),med(gs),med(bs),med(as)];
}

function autoDetectContentBounds(ctx,w,h,tolerance){
  var imgData=ctx.getImageData(0,0,w,h).data;
  var bg=sampleBorderMedianColor(imgData,w,h);
  var bgR=bg[0],bgG=bg[1],bgB=bg[2],bgA=bg[3];
  var tol=typeof tolerance==='number'?tolerance:28;
  var tolSq=tol*tol*3;
  function isBg(x,y){
    var i=(y*w+x)*4;
    var a=imgData[i+3];
    if(bgA<20&&a<20)return true;
    if(Math.abs(a-bgA)>tol)return false;
    var dr=imgData[i]-bgR,dg=imgData[i+1]-bgG,db=imgData[i+2]-bgB;
    return (dr*dr+dg*dg+db*db)<=tolSq;
  }
  var minX=w,minY=h,maxX=-1,maxY=-1;
  var step=w*h>2000000?2:1;
  for(var y=0;y<h;y+=step){
    for(var x=0;x<w;x+=step){
      if(!isBg(x,y)){
        if(x<minX)minX=x;
        if(x>maxX)maxX=x;
        if(y<minY)minY=y;
        if(y>maxY)maxY=y;
      }
    }
  }
  if(maxX<minX||maxY<minY)return {x:0,y:0,w:w,h:h};
  return {
    x:Math.max(0,minX),
    y:Math.max(0,minY),
    w:Math.min(w-Math.max(0,minX),maxX-Math.max(0,minX)+step),
    h:Math.min(h-Math.max(0,minY),maxY-Math.max(0,minY)+step)
  };
}

function floodRemoveOuterBg(ctx,w,h,tolerance,feather){
  var id=ctx.getImageData(0,0,w,h);
  var data=id.data;
  var bg=sampleBorderMedianColor(data,w,h);
  if(bg[3]<20)return;
  var tol=typeof tolerance==='number'?tolerance:36;
  var soft=typeof feather==='number'?feather:14;
  var visited=new Uint8Array(w*h);
  var queue=new Int32Array(w*h);
  var head=0,tail=0;
  function colorDist(idx){
    var o=idx*4;
    var dr=data[o]-bg[0],dg=data[o+1]-bg[1],db=data[o+2]-bg[2];
    return Math.sqrt((dr*dr+dg*dg+db*db)/3);
  }
  function pushEdge(x,y){
    var idx=y*w+x;
    if(visited[idx])return;
    if(colorDist(idx)<=tol+soft){
      visited[idx]=1;
      queue[tail++]=idx;
    }
  }
  for(var x=0;x<w;x++){pushEdge(x,0);if(h>1)pushEdge(x,h-1);}
  for(var y=0;y<h;y++){pushEdge(0,y);if(w>1)pushEdge(w-1,y);}
  while(head<tail){
    var cur=queue[head++];
    var d=colorDist(cur);
    if(d<=tol){
      data[cur*4+3]=0;
    }else{
      var t=(d-tol)/Math.max(1,soft);
      data[cur*4+3]=Math.min(data[cur*4+3],Math.round(t*255));
    }
    var cx=cur%w,cy=(cur-cx)/w;
    if(cx>0){var l=cur-1;if(!visited[l]&&colorDist(l)<=tol+soft){visited[l]=1;queue[tail++]=l;}}
    if(cx<w-1){var r=cur+1;if(!visited[r]&&colorDist(r)<=tol+soft){visited[r]=1;queue[tail++]=r;}}
    if(cy>0){var u=cur-w;if(!visited[u]&&colorDist(u)<=tol+soft){visited[u]=1;queue[tail++]=u;}}
    if(cy<h-1){var dn=cur+w;if(!visited[dn]&&colorDist(dn)<=tol+soft){visited[dn]=1;queue[tail++]=dn;}}
  }
  ctx.putImageData(id,0,0);
}

function applyUnsharpMask(ctx,w,h,amount){
  if(!amount||amount<=0||w*h>2600000)return;
  var src=ctx.getImageData(0,0,w,h);
  var dst=ctx.createImageData(w,h);
  var s=src.data,d=dst.data;
  var k=Math.min(1.5,Number(amount)||0.25);
  for(var y=0;y<h;y++){
    for(var x=0;x<w;x++){
      var idx=(y*w+x)*4;
      if(x===0||y===0||x===w-1||y===h-1){
        d[idx]=s[idx];d[idx+1]=s[idx+1];d[idx+2]=s[idx+2];d[idx+3]=s[idx+3];continue;
      }
      for(var c=0;c<3;c++){
        var blur=(s[idx-4+c]+s[idx+4+c]+s[idx-w*4+c]+s[idx+w*4+c])*0.25;
        var val=s[idx+c]+k*(s[idx+c]-blur);
        d[idx+c]=val<0?0:val>255?255:val;
      }
      d[idx+3]=s[idx+3];
    }
  }
  ctx.putImageData(dst,0,0);
}

function cropImagePromise(indexOrSrc,opts){
  opts=opts||{};
  return loadImagePromise(indexOrSrc===undefined?0:indexOrSrc).then(function(img){
    var sw=img.naturalWidth||img.width;
    var sh=img.naturalHeight||img.height;
    var work=document.createElement('canvas');
    work.width=sw;work.height=sh;
    var wctx=work.getContext('2d',{willReadFrequently:true});
    wctx.drawImage(img,0,0,sw,sh);

    if(opts.removeBg){
      var rb=typeof opts.removeBg==='object'?opts.removeBg:{};
      floodRemoveOuterBg(wctx,sw,sh,rb.tolerance,rb.feather);
    }

    var bounds={x:0,y:0,w:sw,h:sh};
    if(opts.autoTrim){
      bounds=autoDetectContentBounds(wctx,sw,sh,opts.tolerance);
    }else if(opts.rect&&typeof opts.rect==='object'){
      var r=opts.rect;
      var norm=(r.w<=1&&r.h<=1&&r.x>=0&&r.y>=0&&r.x<=1&&r.y<=1&&!opts.pixels);
      bounds={
        x:Math.max(0,Math.round(norm?r.x*sw:r.x)),
        y:Math.max(0,Math.round(norm?r.y*sh:r.y)),
        w:Math.max(1,Math.round(norm?r.w*sw:r.w)),
        h:Math.max(1,Math.round(norm?r.h*sh:r.h))
      };
    }

    var pad=Math.max(0,Math.round(opts.padding!==undefined?opts.padding:(opts.centerPad||0)));
    var sx=bounds.x,sy=bounds.y,cw=bounds.w,ch=bounds.h;
    if(pad>0&&!opts.canvasPadding){
      sx=Math.max(0,bounds.x-pad);
      sy=Math.max(0,bounds.y-pad);
      cw=Math.min(sw-sx,bounds.w+pad*2);
      ch=Math.min(sh-sy,bounds.h+pad*2);
    }

    var rot=((Number(opts.rotate)||0)*Math.PI)/180;
    var absCos=Math.abs(Math.cos(rot)),absSin=Math.abs(Math.sin(rot));
    var baseW=Math.max(1,Math.round(cw*absCos+ch*absSin));
    var baseH=Math.max(1,Math.round(cw*absSin+ch*absCos));
    var innerPad=opts.canvasPadding?pad:0;
    var outW=baseW+innerPad*2;
    var outH=baseH+innerPad*2;

    if(opts.aspect){
      var ar=typeof opts.aspect==='number'?opts.aspect:0;
      if(!ar&&typeof opts.aspect==='string'&&opts.aspect.indexOf(':')>0){
        var pts=opts.aspect.split(':');
        var aw=parseFloat(pts[0]),ah=parseFloat(pts[1]);
        if(aw>0&&ah>0)ar=aw/ah;
      }
      if(ar>0){
        if(outW/outH<ar){outW=Math.round(outH*ar);}
        else{outH=Math.round(outW/ar);}
      }
    }

    var maxW=opts.maxWidth||0;
    var scaleRatio=1;
    if(maxW&&outW>maxW){
      scaleRatio=maxW/outW;
      outW=Math.round(outW*scaleRatio);
      outH=Math.round(outH*scaleRatio);
    }

    var out=document.createElement('canvas');
    out.width=Math.max(1,outW);out.height=Math.max(1,outH);
    var octx=out.getContext('2d');
    if(opts.background&&opts.background!=='transparent'){
      octx.fillStyle=String(opts.background);
      octx.fillRect(0,0,out.width,out.height);
    }
    var filters=[];
    if(typeof opts.brightness==='number'&&opts.brightness!==1)filters.push('brightness('+opts.brightness+')');
    if(typeof opts.contrast==='number'&&opts.contrast!==1)filters.push('contrast('+opts.contrast+')');
    if(filters.length&&'filter' in octx)octx.filter=filters.join(' ');

    octx.save();
    octx.translate(out.width/2,out.height/2);
    if(rot)octx.rotate(rot);
    octx.scale(opts.flipX?-1:1,opts.flipY?-1:1);
    var drawW=cw*scaleRatio;
    var drawH=ch*scaleRatio;
    octx.drawImage(work,sx,sy,cw,ch,-drawW/2,-drawH/2,drawW,drawH);
    octx.restore();
    if('filter' in octx)octx.filter='none';

    if(opts.sharpen&&Number(opts.sharpen)>0){
      applyUnsharpMask(octx,out.width,out.height,Number(opts.sharpen));
    }

    var fmt=opts.format||(opts.removeBg?'image/png':'image/png');
    var q=typeof opts.quality==='number'?opts.quality:0.93;
    return {
      dataUrl:out.toDataURL(fmt,q),
      width:out.width,
      height:out.height,
      bounds:{x:sx,y:sy,w:cw,h:ch},
      originalWidth:sw,
      originalHeight:sh,
      canvas:out
    };
  });
}

function removeBackgroundPromise(indexOrSrc,opts){
  opts=opts||{};
  return cropImagePromise(indexOrSrc,{
    removeBg:{tolerance:opts.tolerance,feather:opts.feather},
    autoTrim:Boolean(opts.autoTrim),
    padding:opts.padding||0,
    maxWidth:opts.maxWidth,
    format:'image/png'
  });
}

function decodeAttachmentText(att){
  if(!att)return '';
  if(typeof att.textContent==='string')return att.textContent;
  var d=String(att.dataUrl||'');
  var comma=d.indexOf(',');
  if(comma>=0&&/;base64/i.test(d.slice(0,comma))){
    try{
      var bin=atob(d.slice(comma+1));
      var bytes=new Uint8Array(bin.length);
      for(var i=0;i<bin.length;i++)bytes[i]=bin.charCodeAt(i);
      return new TextDecoder('utf-8').decode(bytes);
    }catch(e){}
  }
  return '';
}

function parseCsvText(raw){
  var txt=String(raw||'').replace(/^\\uFEFF/,'').trim();
  if(!txt)return {headers:[],rows:[]};
  var lines=txt.split(/\\r?\\n/).filter(function(l){return l.trim().length>0;});
  function splitLine(line){
    var out=[],cur='',inQ=false;
    for(var i=0;i<line.length;i++){
      var ch=line[i];
      if(ch==='"'){
        if(inQ&&line[i+1]==='"'){cur+='"';i++;}
        else inQ=!inQ;
      }else if((ch===','||ch===';'||ch==='\\t')&&!inQ){
        out.push(cur.trim());cur='';
      }else cur+=ch;
    }
    out.push(cur.trim());
    return out;
  }
  var parsed=lines.map(splitLine);
  var headers=parsed[0]||[];
  var rows=parsed.slice(1).map(function(cols){
    var obj={};
    for(var c=0;c<headers.length;c++)obj[headers[c]||('col_'+(c+1))]=cols[c]||'';
    return obj;
  });
  return {headers:headers,rows:rows};
}

function analyzeImagePromise(indexOrSrc,opts){
  opts=opts||{};
  return loadImagePromise(indexOrSrc===undefined?0:indexOrSrc).then(function(img){
    var sw=img.naturalWidth||img.width;
    var sh=img.naturalHeight||img.height;
    var work=document.createElement('canvas');
    work.width=sw;work.height=sh;
    var wctx=work.getContext('2d',{willReadFrequently:true});
    wctx.drawImage(img,0,0,sw,sh);
    var imgData=wctx.getImageData(0,0,sw,sh).data;
    var border=sampleBorderMedianColor(imgData,sw,sh);
    var bounds=autoDetectContentBounds(wctx,sw,sh,opts.tolerance);
    return {
      width:sw,
      height:sh,
      borderColor:{r:border[0],g:border[1],b:border[2],a:border[3]},
      contentBounds:bounds,
      normalizedBounds:{
        x:bounds.x/Math.max(1,sw),
        y:bounds.y/Math.max(1,sh),
        w:bounds.w/Math.max(1,sw),
        h:bounds.h/Math.max(1,sh)
      }
    };
  });
}

function attachDragPrimitive(target,handlers){
  var el=typeof target==='string'?document.querySelector(target):target;
  if(!el)return function(){};
  var cb=typeof handlers==='function'?{onMove:handlers}:(handlers||{});
  el.style.touchAction='none';
  var active=false,pointerId=null,startX=0,startY=0,startRect=null;
  function measure(ev){
    var r=startRect||el.getBoundingClientRect();
    var w=Math.max(1,r.width),h=Math.max(1,r.height);
    var x=ev.clientX-r.left,y=ev.clientY-r.top;
    return {
      event:ev,
      target:ev.target,
      x:x,y:y,
      nx:Math.max(0,Math.min(1,x/w)),
      ny:Math.max(0,Math.min(1,y/h)),
      dx:ev.clientX-startX,
      dy:ev.clientY-startY,
      ndx:(ev.clientX-startX)/w,
      ndy:(ev.clientY-startY)/h,
      rect:r
    };
  }
  function onDown(ev){
    if(ev.button!==undefined&&ev.button!==0)return;
    active=true;pointerId=ev.pointerId;
    startX=ev.clientX;startY=ev.clientY;
    startRect=el.getBoundingClientRect();
    try{el.setPointerCapture(pointerId);}catch(e){}
    if(typeof cb.onStart==='function'){
      if(cb.onStart(measure(ev))===false){active=false;return;}
    }
    ev.preventDefault();
  }
  function onMove(ev){
    if(!active||(pointerId!==null&&ev.pointerId!==pointerId))return;
    if(typeof cb.onMove==='function')cb.onMove(measure(ev));
  }
  function onUp(ev){
    if(!active||(pointerId!==null&&ev.pointerId!==pointerId))return;
    active=false;
    try{el.releasePointerCapture(ev.pointerId);}catch(e){}
    if(typeof cb.onEnd==='function')cb.onEnd(measure(ev));
    pointerId=null;startRect=null;
  }
  el.addEventListener('pointerdown',onDown);
  el.addEventListener('pointermove',onMove);
  el.addEventListener('pointerup',onUp);
  el.addEventListener('pointercancel',onUp);
  return function(){
    el.removeEventListener('pointerdown',onDown);
    el.removeEventListener('pointermove',onMove);
    el.removeEventListener('pointerup',onUp);
    el.removeEventListener('pointercancel',onUp);
  };
}

function detectGlSoftwareFromContext(gl){
  try{
    if(!gl)return false;
    var ext=gl.getExtension('WEBGL_debug_renderer_info');
    var param=ext?ext.UNMASKED_RENDERER_WEBGL:gl.RENDERER;
    var gpu=String(gl.getParameter(param)||'');
    return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
  }catch(e){return false;}
}

function create3DStage(target,opts){
  opts=opts||{};
  var T=window.THREE;
  if(!T)throw new Error('3D engine not initialized');
  var el=typeof target==='string'?document.querySelector(target):target;
  if(!el){
    el=document.createElement('div');
    el.className='naje-3d-viewport';
    (document.querySelector('.naje-app')||document.body).appendChild(el);
  }
  el.setAttribute('data-naje-3d','1');
  if(!el.style.position)el.style.position='relative';
  if(!el.style.overflow)el.style.overflow='hidden';
  el.style.touchAction='none';
  if(!el.clientHeight||el.clientHeight<180){
    el.style.height=opts.height?String(opts.height):'clamp(250px, 54vw, 420px)';
  }

  var w=Math.max(200,el.clientWidth||320);
  var h=Math.max(200,el.clientHeight||280);
  var renderer=null;
  try{
    renderer=new T.WebGLRenderer({
      antialias:true,
      alpha:opts.alpha!==false,
      powerPreference:'high-performance',
      preserveDrawingBuffer:true
    });
  }catch(err){
    try{
      renderer=new T.WebGLRenderer({
        antialias:false,
        alpha:opts.alpha!==false,
        powerPreference:'default',
        preserveDrawingBuffer:true
      });
    }catch(err2){
      showStageRuntimeNote('WebGL 3D \u063A\u064A\u0631 \u0645\u062A\u0627\u062D \u0641\u064A \u0647\u0630\u0627 \u0627\u0644\u0645\u062A\u0635\u0641\u062D');
      throw err2;
    }
  }
  var soft=detectGlSoftwareFromContext(renderer.getContext?renderer.getContext():null);
  _softGlCache=soft;
  renderer.outputColorSpace=T.SRGBColorSpace;
  renderer.toneMapping=T.ACESFilmicToneMapping;
  renderer.toneMappingExposure=typeof opts.exposure==='number'?opts.exposure:1.1;
  renderer.setPixelRatio(soft?1:Math.min(window.devicePixelRatio||1,2));
  renderer.setSize(w,h,false);
  renderer.shadowMap.enabled=(opts.shadows!==false)&&!soft;
  if(T.PCFSoftShadowMap)renderer.shadowMap.type=T.PCFSoftShadowMap;
  renderer.domElement.style.position='relative';
  renderer.domElement.style.zIndex='1';
  renderer.domElement.style.width='100%';
  renderer.domElement.style.height='100%';
  renderer.domElement.style.display='block';
  renderer.domElement.style.touchAction='none';
  el.appendChild(renderer.domElement);

  var scene=new T.Scene();
  if(opts.background!==undefined&&opts.background!==null&&opts.background!=='transparent'&&opts.background!=='none'){
    scene.background=new T.Color(opts.background);
  }
  if(opts.environment!==false&&T.RoomEnvironment&&T.PMREMGenerator){
    try{
      var pmrem=new T.PMREMGenerator(renderer);
      scene.environment=pmrem.fromScene(new T.RoomEnvironment(),0.04).texture;
      pmrem.dispose();
    }catch(e){}
  }

  var camera=new T.PerspectiveCamera(opts.fov||45,w/h,opts.near||0.1,opts.far||500);
  var cp=opts.cameraPosition||opts.cameraPos||[4.2,3.1,4.8];
  camera.position.set(cp[0],cp[1],cp[2]);

  var controls=T.OrbitControls?new T.OrbitControls(camera,renderer.domElement):null;
  if(controls){
    controls.enableDamping=!soft;
    controls.dampingFactor=0.06;
    if(opts.autoRotate){
      controls.autoRotate=true;
      controls.autoRotateSpeed=typeof opts.autoRotateSpeed==='number'?opts.autoRotateSpeed:1.2;
    }
    if(opts.target)controls.target.set(opts.target[0],opts.target[1],opts.target[2]);
    controls.update();
  }

  if(opts.autoLights!==false){
    var hemi=new T.HemisphereLight(0xdbeafe,0x334155,0.65);
    scene.add(hemi);
    var key=new T.DirectionalLight(0xfff4e6,1.65);
    key.position.set(5,8,6);
    key.castShadow=(opts.shadows!==false)&&!soft;
    if(key.shadow){
      key.shadow.mapSize.set(1024,1024);
      key.shadow.bias=-0.0005;
      key.shadow.normalBias=0.02;
    }
    scene.add(key);
    var rim=new T.DirectionalLight(0x93c5fd,0.55);
    rim.position.set(-5,4,-4);
    scene.add(rim);
  }

  var frameId=0,disposed=false;
  function afterDraw(cb){
    try{
      var gl=renderer.getContext();
      if(gl&&typeof gl.fenceSync==='function'){
        var sync=gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE,0);
        gl.flush();
        var poll=function(){
          if(disposed){try{gl.deleteSync(sync);}catch(e){}return;}
          var st=sync&&gl.getSyncParameter(sync,gl.SYNC_STATUS);
          if(st===gl.UNSIGNALED){frameId=setTimeout(poll,5);}
          else{try{gl.deleteSync(sync);}catch(e){}frameId=setTimeout(cb,80);}
        };
        frameId=setTimeout(poll,5);
        return;
      }
    }catch(e){}
    frameId=setTimeout(cb,80);
  }

  function resize(){
    if(disposed)return;
    var nw=Math.max(160,el.clientWidth||300);
    var nh=Math.max(160,el.clientHeight||260);
    camera.aspect=nw/nh;
    camera.updateProjectionMatrix();
    renderer.setSize(nw,nh,false);
  }
  var ro=typeof ResizeObserver!=='undefined'?new ResizeObserver(resize):null;
  if(ro)ro.observe(el);

  var renderBusy=false,renderDirty=false;
  function render(){
    if(disposed)return;
    if(renderBusy){renderDirty=true;return;}
    renderBusy=true;
    requestAnimationFrame(function(){
      if(disposed)return;
      renderDirty=false;
      if(controls)controls.update();
      renderer.render(scene,camera);
      var done=function(){renderBusy=false;if(renderDirty)render();};
      if(soft)afterDraw(done);else done();
    });
  }
  if(controls)controls.addEventListener('change',render);

  function loop(stepFn){
    var clock=new T.Clock();
    function tick(){
      if(disposed)return;
      var dt=Math.min(clock.getDelta(),0.1);
      if(typeof stepFn==='function')stepFn(dt,clock.elapsedTime);
      if(controls)controls.update();
      renderer.render(scene,camera);
      if(soft)afterDraw(tick);
      else frameId=requestAnimationFrame(tick);
    }
    tick();
  }

  function dispose(){
    disposed=true;
    try{cancelAnimationFrame(frameId);clearTimeout(frameId);}catch(e){}
    try{if(ro)ro.disconnect();}catch(e){}
    try{if(controls)controls.dispose();}catch(e){}
    try{renderer.dispose();}catch(e){}
  }
  window.addEventListener('pagehide',dispose);
  setTimeout(render,0);
  setTimeout(render,80);

  return {
    THREE:T,
    scene:scene,
    camera:camera,
    renderer:renderer,
    controls:controls,
    container:el,
    isSoftwareGl:soft,
    render:render,
    loop:loop,
    resize:resize,
    capturePng:function(){
      renderer.render(scene,camera);
      return renderer.domElement.toDataURL('image/png');
    },
    dispose:dispose
  };
}

window.naje={
  theme:function(){return curTheme;},
  onTheme:function(fn){if(typeof fn==='function'){themeListeners.push(fn);try{fn(curTheme);}catch(e){}}},
  resize:function(){lastH=0;fitResponsiveElements();reportHNow();},
  attachments:function(){return attachmentStore.map(function(a){return Object.assign({},a);});},
  files:function(){return attachmentStore.map(function(a){return Object.assign({},a,{text:decodeAttachmentText(a)});});},
  file:function(index){var i=typeof index==='number'?index:0;var a=attachmentStore[i];return a?Object.assign({},a,{text:decodeAttachmentText(a)}):null;},
  readText:function(index){var i=typeof index==='number'?index:0;return decodeAttachmentText(attachmentStore[i]);},
  parseCSV:function(idxOrText){var txt=(typeof idxOrText==='number'||idxOrText===undefined)?decodeAttachmentText(attachmentStore[idxOrText||0]):String(idxOrText);return parseCsvText(txt);},
  parseJSON:function(idxOrText){var txt=(typeof idxOrText==='number'||idxOrText===undefined)?decodeAttachmentText(attachmentStore[idxOrText||0]):String(idxOrText);try{return JSON.parse(txt);}catch(e){return null;}},
  hasImage:function(index){var i=typeof index==='number'?index:0;return Boolean(attachmentStore[i]&&attachmentStore[i].dataUrl&&/^image\\/|^data:image\\//i.test((attachmentStore[i].mimeType||'')+' '+attachmentStore[i].dataUrl));},
  image:function(index){var i=typeof index==='number'?index:0;return (attachmentStore[i]&&attachmentStore[i].dataUrl)||null;},
  onAttachments:function(fn){if(typeof fn==='function'){attachListeners.push(fn);try{fn(this.attachments());}catch(e){}}},
  loadImage:loadImagePromise,
  analyzeImage:analyzeImagePromise,
  cropImage:cropImagePromise,
  removeBackground:removeBackgroundPromise,
  onDrag:attachDragPrimitive,
  isSoftwareGl:detectSoftwareGl,
  create3D:create3DStage,
  send:function(text){
    var msg=String(text||'').trim();
    if(!msg)return;
    try{parent.postMessage({najeStage:1,action:'send',text:msg,stageId:STAGE_ID},'*');}catch(e){}
  },
  ask:function(text){this.send(text);},
  toast:function(text){
    var msg=String(text||'').trim();
    if(!msg)return;
    try{parent.postMessage({najeStage:1,action:'toast',text:msg,stageId:STAGE_ID},'*');}catch(e){}
  },
  copy:function(text){
    var s=String(text||'');
    try{parent.postMessage({najeStage:1,action:'copy',text:s,stageId:STAGE_ID},'*');}catch(e){}
  },
  copyImage:function(dataUrl){
    var d=String(dataUrl||'');
    if(!d)return;
    try{parent.postMessage({najeStage:1,action:'copyImage',data:d,stageId:STAGE_ID},'*');}catch(e){}
  },
  previewImage:function(dataUrl){
    var d=String(dataUrl||'');
    if(!d)return;
    try{parent.postMessage({najeStage:1,action:'preview',data:d,stageId:STAGE_ID},'*');}catch(e){}
  },
  attachToChat:function(dataUrlOrObj,filename,promptText){
    var obj=typeof dataUrlOrObj==='object'&&dataUrlOrObj?dataUrlOrObj:{dataUrl:dataUrlOrObj,filename:filename,prompt:promptText};
    var payload=String(obj.dataUrl||obj.data||'');
    if(!payload)return;
    try{
      parent.postMessage({
        najeStage:1,
        action:'attach',
        data:payload,
        filename:String(obj.filename||filename||'naje-result.png'),
        mime:String(obj.mimeType||obj.mime||'image/png'),
        text:obj.prompt?String(obj.prompt):'',
        stageId:STAGE_ID
      },'*');
    }catch(e){}
  },
  download:function(filename,data,mime){
    var fn=String(filename||'naje-export.txt').trim();
    var payload=String(data||'');
    if(!payload)return;
    try{parent.postMessage({najeStage:1,action:'download',filename:fn,data:payload,mime:String(mime||''),stageId:STAGE_ID},'*');}catch(e){}
  },
  save:function(key,val){
    var k=String(key||'');
    if(!k)return;
    stateStore[k]=val;
    try{parent.postMessage({najeStage:1,action:'save',key:k,value:val,stageId:STAGE_ID},'*');}catch(e){}
  },
  load:function(key,fallback){
    var k=String(key||'');
    return Object.prototype.hasOwnProperty.call(stateStore,k)?stateStore[k]:fallback;
  },
  state:function(){return Object.assign({},stateStore);}
};
try{
  Object.defineProperty(window.naje,'three',{get:function(){return window.THREE||null;}});
}catch(e){window.naje.three=window.THREE||null;}

(function hardenThreeRuntime(){
  var T=window.THREE;
  if(!T||T.__najeHardened)return;
  T.__najeHardened=true;
  if(T.OrbitControls&&!window.OrbitControls)window.OrbitControls=T.OrbitControls;
  if(T.RoomEnvironment&&!window.RoomEnvironment)window.RoomEnvironment=T.RoomEnvironment;
  var OrigPersp=T.PerspectiveCamera;
  if(typeof OrigPersp==='function'){
    function SafePerspectiveCamera(fov,aspect,near,far){
      var safeAspect=(typeof aspect==='number'&&isFinite(aspect)&&aspect>0.05&&aspect<20)?aspect:1.3333;
      return new OrigPersp(fov,safeAspect,near,far);
    }
    SafePerspectiveCamera.prototype=OrigPersp.prototype;
    try{Object.assign(SafePerspectiveCamera,OrigPersp);}catch(e){}
    T.PerspectiveCamera=SafePerspectiveCamera;
  }
  var OrigRenderer=T.WebGLRenderer;
  if(typeof OrigRenderer==='function'){
    function SafeWebGLRenderer(params){
      var cfg=Object.assign({},params||{},{preserveDrawingBuffer:true});
      var r=null;
      try{
        r=new OrigRenderer(cfg);
      }catch(e1){
        try{
          r=new OrigRenderer(Object.assign({},cfg,{antialias:false,powerPreference:'default'}));
        }catch(e2){
          showStageRuntimeNote('\u062A\u0639\u0630\u0651\u0631 \u062A\u0634\u063A\u064A\u0644 \u0645\u062D\u0631\u0643 WebGL \u062B\u0644\u0627\u062B\u064A \u0627\u0644\u0623\u0628\u0639\u0627\u062F \u0641\u064A \u0647\u0630\u0627 \u0627\u0644\u0645\u062A\u0635\u0641\u062D');
          throw e2;
        }
      }
      var origSetSize=r.setSize.bind(r);
      r.setSize=function(width,height,updateStyle){
        var p=r.domElement&&r.domElement.parentElement;
        var sw=(typeof width==='number'&&isFinite(width)&&width>=8)?width:((p&&p.clientWidth>=8?p.clientWidth:0)||window.innerWidth||320);
        var sh=(typeof height==='number'&&isFinite(height)&&height>=8)?height:((p&&p.clientHeight>=8?p.clientHeight:0)||280);
        if(p&&p.clientHeight<8&&!p.style.height){p.style.minHeight='260px';}
        var res=origSetSize(sw,sh,updateStyle);
        if(r.domElement&&updateStyle!==false){
          r.domElement.style.display='block';
          r.domElement.style.maxWidth='100%';
          r.domElement.style.touchAction='none';
        }
        return res;
      };
      return r;
    }
    SafeWebGLRenderer.prototype=OrigRenderer.prototype;
    try{Object.assign(SafeWebGLRenderer,OrigRenderer);}catch(e){}
    T.WebGLRenderer=SafeWebGLRenderer;
  }
})();

window.addEventListener('message',function(e){
  var d=e&&e.data;
  if(!d||d.najeHost!==1)return;
  if(d.theme||d.palette)applyTheme(d.theme||curTheme,d.dir,d.palette);
  if(d.state&&typeof d.state==='object')stateStore=Object.assign({},d.state);
  if(Array.isArray(d.attachments)){
    attachmentStore=d.attachments.map(function(a,idx){
      return {
        index:idx,
        name:String(a.name||'file-'+(idx+1)),
        mimeType:String(a.mimeType||'image/png'),
        dataUrl:a.dataUrl,
        src:a.dataUrl,
        textContent:typeof a.textContent==='string'?a.textContent:undefined,
        size:a.size
      };
    });
    hydrateAttachments();
    for(var i=0;i<attachListeners.length;i++){try{attachListeners[i](window.naje.attachments());}catch(err){}}
  }
});

function showStageRuntimeNote(msg){
  if(!msg||!document.body)return;
  var existing=document.getElementById('naje-stage-err');
  if(existing)return;
  var box=document.createElement('div');
  box.id='naje-stage-err';
  box.className='naje-runtime-note';
  var txt=document.createElement('span');
  txt.textContent='\u0645\u0644\u0627\u062D\u0638\u0629 \u062A\u0634\u063A\u064A\u0644: '+String(msg).slice(0,180);
  var fix=document.createElement('button');
  fix.type='button';
  fix.className='naje-runtime-fix-btn';
  fix.textContent='\u0625\u0635\u0644\u0627\u062D \u062A\u0644\u0642\u0627\u0626\u064A \u0645\u0639 \u0646\u0627\u062C\u064A';
  fix.addEventListener('click',function(){
    window.naje.send('\u062D\u062F\u062B \u062E\u0637\u0623 \u0628\u0631\u0645\u062C\u064A \u062F\u0627\u062E\u0644 \u0627\u0644\u0623\u062F\u0627\u0629 \u0627\u0644\u062A\u0641\u0627\u0639\u0644\u064A\u0629: '+String(msg).slice(0,220)+' \u2014 \u0623\u0639\u062F \u0628\u0646\u0627\u0621\u0647\u0627 \u0648\u0625\u0635\u0644\u0627\u062D\u0647\u0627 \u0641\u0648\u0631\u0627\u064B \u0628\u0634\u0643\u0644 \u0645\u062A\u0643\u0627\u0645\u0644.');
  });
  box.appendChild(txt);
  box.appendChild(fix);
  document.body.insertBefore(box,document.body.firstChild);
  reportH();
}
window.addEventListener('error',function(ev){
  if(ev&&ev.message)showStageRuntimeNote(ev.message);
});
window.addEventListener('unhandledrejection',function(ev){
  var reason=ev&&ev.reason;
  var msg=reason&&reason.message?reason.message:String(reason||'');
  if(msg)showStageRuntimeNote(msg);
});

function guardImages(){
  hydrateAttachments();
  var imgs=document.querySelectorAll('img');
  for(var i=0;i<imgs.length;i++){
    (function(im){
      if(im.dataset.najeGuarded)return;
      im.dataset.najeGuarded='1';
      if(!im.getAttribute('referrerpolicy'))im.setAttribute('referrerpolicy','no-referrer');
      im.addEventListener('error',function(){
        var box=document.createElement('div');
        box.className='naje-img-fallback';
        box.textContent=im.getAttribute('alt')||'\u0635\u0648\u0631\u0629 \u062A\u0648\u0636\u064A\u062D\u064A\u0629';
        if(im.parentNode)im.parentNode.replaceChild(box,im);
        reportH();
      });
    })(imgs[i]);
  }
}

try{
  new ResizeObserver(function(){fitResponsiveElements();reportH();}).observe(document.documentElement);
  if(document.body)new ResizeObserver(function(){fitResponsiveElements();reportH();}).observe(document.body);
}catch(e){}
try{
  new MutationObserver(function(){guardImages();fitResponsiveElements();reportH();}).observe(document.documentElement,{childList:true,subtree:true});
}catch(e){}
window.addEventListener('resize',function(){fitResponsiveElements();reportH();});
addEventListener('DOMContentLoaded',function(){guardImages();fitResponsiveElements();reportH();});
addEventListener('load',function(){guardImages();fitResponsiveElements();reportH();setTimeout(reportHNow,140);setTimeout(reportHNow,480);});
setTimeout(function(){guardImages();fitResponsiveElements();reportHNow();},40);
})();<\/script>`}function k(t){return t.replace(/<script\b[^>]*type\s*=\s*["']importmap["'][^>]*>[\s\S]*?<\/script>/gi,"").replace(/<script\b([^>]*)>([\s\S]*?)<\/script>/gi,(r,n,e)=>{let i=/\btype\s*=\s*["']module["']/i.test(n),d=/\bimport\s+[\s\S]*?\bfrom\s+["'][^"']*three[^"']*["']/i.test(e)||/\bimport\s+[\s\S]*?\bfrom\s+["'][^"']*(?:OrbitControls|RoomEnvironment)[^"']*["']/i.test(e);if(!i&&!d)return r;let c=e.replace(/^\s*import\s+\*\s+as\s+([A-Za-z_$][\w$]*)\s+from\s+["'][^"']*three[^"']*["']\s*;?/gm,"const $1 = window.THREE;").replace(/^\s*import\s+([A-Za-z_$][\w$]*)\s+from\s+["'][^"']*three[^"']*["']\s*;?/gm,"const $1 = window.THREE;").replace(/^\s*import\s+\{([^}]+)\}\s+from\s+["'][^"']*(?:three|OrbitControls|RoomEnvironment)[^"']*["']\s*;?/gm,(m,l)=>`const { ${l.split(",").map(p=>p.trim()).filter(Boolean).map(p=>{let o=p.split(/\s+as\s+/i).map(s=>s.trim());return o.length===2?`${o[0]}: ${o[1]}`:o[0]}).join(", ")} } = window.THREE;`).replace(/^\s*import\s+["'][^"']+["']\s*;?/gm,"").replace(/^\s*export\s+default\s+/gm,"").replace(/^\s*export\s+(?=(?:const|let|var|function|class|async)\b)/gm,"");return`<script${n.replace(/\s*\btype\s*=\s*["']module["']/gi,"")}>(function(){function __najeMod(){${c}
}if(document.readyState==='loading'){document.addEventListener('DOMContentLoaded',__najeMod);}else{__najeMod();}})();<\/script>`})}function E(t,r={dark:!1,dir:"rtl"}){let n=String(t||"").trim();if(n.length<16||n.length>16e4)return null;let e=n.replace(/<script\b[^>]*\bsrc\s*=[^>]*>[\s\S]*?<\/script>/gi,"").replace(/<iframe\b[\s\S]*?<\/iframe>/gi,"").replace(/<\/?(?:iframe|object|embed|base|meta|link)\b[^>]*>/gi,"").replace(/javascript\s*:/gi,"");e=k(e);let i=(e.match(/<script\b/gi)||[]).length,d=(e.match(/<\/script>/gi)||[]).length;i>d&&(e+="<\/script>");let c=(e.match(/<style\b/gi)||[]).length,a=(e.match(/<\/style>/gi)||[]).length;c>a&&(e+="</style>"),/<html[\s>]/i.test(e)?(/<body[\s>]/i.test(e)&&!/<\/body>/i.test(e)&&(e+="</body>"),/<\/html>/i.test(e)||(e+="</html>")):e=`<!doctype html><html dir="${r.dir}"><head><meta charset="utf-8"></head><body>${e}</body></html>`;let l=`<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src https: data: blob:; font-src data: https:; media-src data: https: blob:; connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'">`+y,p=(r.threeScript&&r.threeScript.trim()?`<script id="naje-three-runtime">${r.threeScript.replace(/<\/script/gi,"<\\/script")}<\/script>`:"")+j(r);/<head[^>]*>/i.test(e)?e=e.replace(/<head[^>]*>/i,s=>s+l):/<\/head>/i.test(e)?e=e.replace(/<\/head>/i,()=>l+"</head>"):e=e.replace(/<html[^>]*>/i,s=>s+"<head>"+l+"</head>");let o=S+p;return/<\/head>/i.test(e)?e=e.replace(/<\/head>/i,()=>o+"</head>"):/<body[^>]*>/i.test(e)?e=e.replace(/<body[^>]*>/i,s=>s+o):/<\/body>/i.test(e)?e=e.replace(/<\/body>/i,()=>o+"</body>"):e=e.replace(/<\/html>/i,()=>o+"</html>"),e}return w(T);})();
