#!/usr/bin/env python3
"""Mechanical inventory of the NAJE web app (naje-qv) vs the Android port. Re-run any time: python3 tools/inventory.py"""
import re, os, json, glob, collections
WEB='/workspace/naje-qv'; SRC=WEB+'/src'; APP='/workspace/naje-android/app/src/main'
# ---- i18n (ar) ----
AR={}
def flat(prefix, s):
    pass
for f in glob.glob(SRC+'/i18n/overlays/*.ts'):
    s=open(f,encoding='utf8').read(); m=re.search(r'\bar:\s*\{(.*?)\n  \}',s,re.S)
    if m:
        for k,v in re.findall(r'"([\w.\-]+)":\s*"((?:[^"\\]|\\.)*)"',m.group(1)): AR.setdefault(k,v)
def load_nested(f):
    s=open(f,encoding='utf8').read(); stack=[]
    for line in s.split('\n'):
        m=re.match(r"\s*([\w]+):\s*\{\s*$",line)
        if m: stack.append(m.group(1)); continue
        m=re.match(r"""\s*([\w]+):\s*(['"`])(.*)\2,?\s*$""",line)
        if m and stack: AR.setdefault('.'.join(stack+[m.group(1)]),m.group(3)); continue
        if re.match(r"\s*\},?\s*$",line) and stack: stack.pop()
load_nested(SRC+'/i18n/locales/ar.ts')
def tr(txt):
    txt=re.sub(r"\bc?t\(\s*'([\w.\-]+)'[^)]*\)",lambda m: AR.get(m.group(1),m.group(1)),txt)
    return txt
# ---- app corpus ----
APPTXT=''
for f in glob.glob(APP+'/**/*.kt',recursive=True)+glob.glob(APP+'/res/**/*.xml',recursive=True): APPTXT+=open(f,encoding='utf8').read()+'\n'
# web i18n keys the app reads at runtime (WebData.t / w(ctx, "key")) count as their Arabic text
_I18N=json.load(open(APP+'/assets/web/i18n_ar.json',encoding='utf8')) if os.path.exists(APP+'/assets/web/i18n_ar.json') else {}
for k in set(re.findall(r'"([a-z][\w]*\.[\w.\-]+)"',APPTXT)):
    if k in _I18N: APPTXT+=_I18N[k]+'\n'
    else:
        for kk,v in _I18N.items():
            if kk.startswith(k) and len(k)>4 and kk.count('.')==k.count('.')+1 and k.endswith('.'): APPTXT+=v+'\n'
# bundled web data the app actually loads (WebData.load(ctx, "name")) is rendered verbatim
def _strs(o):
    if isinstance(o,str): yield o
    elif isinstance(o,dict):
        for v in o.values(): yield from _strs(v)
    elif isinstance(o,list):
        for v in o: yield from _strs(v)
for nm in set(re.findall(r'WebData\.load\(\w+,\s*"([\w]+)"\)',APPTXT)):
    fp=APP+'/assets/web/'+nm+'.json'
    if os.path.exists(fp): APPTXT+='\n'.join(_strs(json.load(open(fp,encoding='utf8'))))+'\n'
APPN=re.sub(r'[\u064B-\u0652\u0640\s]','',APPTXT)
def in_app_label(label):
    ks=re.findall(r'\b[a-z][A-Za-z]*\.[\w.\-]+',label)
    if ks and any(('"'+k+'"') in APPTXT for k in ks): return True
    label=re.sub(r'\b[a-z][A-Za-z]*\.[\w.\-]+',lambda m:_I18N.get(m.group(0),m.group(0)),label)
    l=re.sub(r'[\u064B-\u0652\u0640\s]','',label)
    return len(l)>=2 and l in APPN
def in_app_ep(ep):
    base=re.sub(r'/:\w+.*','',ep).rstrip('/')
    return base in APPTXT
# a handler whose data key / web-logic call is used verbatim by the app (e.g. patch({ email }) -> put("email"), applyAtsMode -> CvJs "applyAtsMode")
_GENERIC={'value','target','prev','current','length','filter','trim','slice','toString','preventDefault','stopPropagation','close','open','true','false','null','undefined'}
def in_app_action(act):
    keys=re.findall(r'patch\(\{\s*(\w+)\s*:',act)+re.findall(r'\b(apply\w+|merge\w+|empty\w+|polish|exportPdf|resetDraft)\b',act)
    keys=[k for k in keys if len(k)>=4 and k not in _GENERIC]
    return bool(keys) and all(('"'+k+'"') in APPTXT or (k+'(') in APPTXT for k in keys)
# ---- manual port ledger: tools/ported.json {"file:line": "in app"|"n/a", "file:*": ...} ----
LEDGER=json.load(open('/workspace/naje-android/tools/ported.json')) if os.path.exists('/workspace/naje-android/tools/ported.json') else {}
def ledger(rel,line,cur):
    return LEDGER.get(f"{rel}:{line}") or LEDGER.get(f"{rel}:*") or cur
# ---- scan tsx ----
items=[]; lists=[]; calls=[]
HANDLER=re.compile(r'\bon(Click|Change|Submit|Select|Toggle|ValueChange|CheckedChange)=\{')
OVERLAY=re.compile(r'<(\w*(Modal|Dialog|Drawer|Sheet|Popover|Dropdown|Menu|Tooltip)\w*)\b')
def tag_end(s,st):
    d=0;q=None;i=st
    while i<len(s):
        c=s[i]
        if q:
            if c==q and s[i-1]!='\\': q=None
        elif c in '"`' + "'" and d>0: q=c
        elif c=='{': d+=1
        elif c=='}': d-=1
        elif c=='>' and d==0 and s[i-1]!='=': return i
        i+=1
    return min(len(s)-1,st+400)
def label_near(s,pos):
    st=s.rfind('<',0,pos)
    while st>0 and not re.match(r'<[A-Za-z]',s[st:st+2]): st=s.rfind('<',0,st)
    tag=re.match(r'<([\w.]+)',s[st:]); tag=tag.group(1) if tag else '?'
    te=tag_end(s,st); head=s[st:te+1]
    hm=re.search(r'on\w+=\{',head[pos-st-1:] if pos>st else head); act=''
    i0=pos+len(re.match(r'on\w+=\{',s[pos:]).group(0)) if re.match(r'on\w+=\{',s[pos:]) else pos
    d=1;i=i0
    while i<len(s) and d>0:
        if s[i]=='{': d+=1
        elif s[i]=='}': d-=1
        i+=1
    act=re.sub(r'\s+',' ',s[i0:i-1]).strip()[:90]
    lab=''
    for a in ('aria-label','title','placeholder','label','alt'):
        m=re.search(a+r"""=\{?\s*(?:c?t\(\s*['"]([\w.\-]+)['"][^)]*\)|["'`]([^"'`]{1,80})["'`])""",head)
        if m: lab=AR.get(m.group(1),m.group(1)) if m.group(1) else m.group(2); break
    if not lab and not head.rstrip().endswith('/>'):
        end=s.find('</'+tag,te); body=s[te+1:end if 0<end-te<3000 else te+600]
        keys=re.findall(r"c?t\(\s*[\x27\x22]([\w.\-]+)[\x27\x22]",body)
        txt=re.sub(r'<[^>]*>',' ',body); txt=re.sub(r'\{[^{}]*\}',' ',txt); txt=re.sub(r'\s+',' ',txt).strip()
        lab=(' '.join(AR.get(k,k) for k in keys[:2]) + ' ' + txt).strip()[:80]
    return tag,lab,act
def group_of(path):
    r=os.path.relpath(path,SRC); p=r.split('/')
    return r
for f in sorted(glob.glob(SRC+'/**/*.tsx',recursive=True)):
    s=open(f,encoding='utf8').read(); rel=os.path.relpath(f,WEB)
    lines=[0]+[m.end() for m in re.finditer('\n',s)]
    import bisect
    ln=lambda p: bisect.bisect_right(lines,p)
    admin='admin' in rel.lower()
    for m in HANDLER.finditer(s):
        tag,lab,act=label_near(s,m.start())
        kind={'Click':'button' if tag in('button','Button','IconButton') else 'click','Change':'input','Submit':'form'}.get(m.group(1),'control')
        if tag=='select': kind='select'
        if re.search(r'type=["\']checkbox|role=["\']switch|Toggle|Switch',s[s.rfind('<',0,m.start()):m.start()+200]): kind='toggle'
        items.append(dict(file=rel,line=ln(m.start()),kind=kind,tag=tag,label=lab,action=act,status='n/a' if admin else ('in app' if in_app_label(lab) or in_app_action(act) else 'missing')))
    for m in OVERLAY.finditer(s):
        if m.group(1) in ('Menu',): pass
        items.append(dict(file=rel,line=ln(m.start()),kind='overlay',tag=m.group(1),label=m.group(1),status='n/a' if admin else ('in app' if m.group(2) in ('Modal','Dialog','Sheet','Drawer','Dropdown','Menu') and re.search(re.sub(r'(Modal|Dialog|Drawer)$','',m.group(1))[:12] or '@@',APPTXT) else 'missing')))
    for m in re.finditer(r'<option\b[^>]*value=\{?["\']([^"\']+)',s):
        items.append(dict(file=rel,line=ln(m.start()),kind='option',tag='option',label=m.group(1),status='n/a' if admin else ('in app' if m.group(1) in APPTXT else 'missing')))
    for m in re.finditer(r"setActiveTab\(\s*'([\w-]+)'|set\w*Tab\(\s*'([\w-]+)'",s):
        v=m.group(1) or m.group(2); items.append(dict(file=rel,line=ln(m.start()),kind='tab',tag='tab',label=v,status='n/a' if admin else ('in app' if v in APPTXT else 'missing')))
# ---- data lists (ts + tsx) ----
for f in sorted(glob.glob(SRC+'/**/*.ts',recursive=True)+glob.glob(SRC+'/**/*.tsx',recursive=True)):
    if '/i18n/' in f: continue
    s=open(f,encoding='utf8').read(); rel=os.path.relpath(f,WEB)
    for m in re.finditer(r'(?:export\s+)?const\s+([A-Z][A-Z0-9_]{2,})\s*(?::[^=]+)?=\s*(\[|\{)',s):
        name=m.group(1); st=m.end()-1; depth=0; i=st
        while i<len(s):
            c=s[i]
            if c in '[{(': depth+=1
            elif c in ']})':
                depth-=1
                if depth==0: break
            i+=1
        body=s[st+1:i]
        # count top-level entries
        d=0; n=0; tok=False
        for c in body:
            if c in '[{(': 
                if d==0: n+=1
                d+=1
            elif c in ']})': d-=1
        if n==0: n=len([x for x in re.split(r',',body) if x.strip()])
        if n<2: continue
        ids=re.findall(r"\bid:\s*['\"]([\w\-.]+)",body)
        cov=sum(1 for x in ids if x in APPTXT) if ids else (1 if name in APPTXT else 0)
        lists.append(dict(file=rel,line=s.count('\n',0,m.start())+1,name=name,count=n,ids=len(ids),ids_in_app=cov,status='n/a' if 'admin' in rel.lower() else ('in app' if (ids and cov>=0.8*len(ids)) or (not ids and cov) else ('partial' if cov else 'missing'))))
    for m in re.finditer(r"""fetch\(\s*[`'"]([^`'"]*?/api/[^`'"?$]*)""",s):
        ep=re.sub(r'\$\{[^}]+\}',':p',m.group(1)); ep=ep[ep.find('/api/'):]
        calls.append(dict(file=rel,line=s.count('\n',0,m.start())+1,endpoint=ep,status='n/a' if 'admin' in (rel+ep).lower() else ('in app' if in_app_ep(ep) else 'missing')))
# ---- server endpoints ----
srv=[]; s=open(WEB+'/server.ts',encoding='utf8').read()
for m in re.finditer(r"""app\.(get|post|put|patch|delete)\(\s*['"`]([^'"`]+)""",s):
    ep=m.group(2); srv.append(dict(file='server.ts',line=s.count('\n',0,m.start())+1,method=m.group(1).upper(),endpoint=ep,
        status='n/a' if ('admin' in ep or 'webhook' in ep or 'cron' in ep or 'internal' in ep) else ('in app' if in_app_ep(ep) else 'missing')))
for coll in (items,lists,calls):
    for x in coll: x['status']=ledger(x['file'],x['line'],x['status'])
def tot(xs):
    c=collections.Counter(x['status'] for x in xs); act=len(xs)-c['n/a']
    return dict(total=len(xs),in_app=c['in app'],partial=c.get('partial',0),missing=c['missing'],na=c['n/a'],coverage=round(100*(c['in app']+0.5*c.get('partial',0))/act,1) if act else 0)
out=dict(totals=dict(interactive=tot(items),data_lists=tot(lists),client_api_calls=tot(calls),server_endpoints=tot(srv)),
         interactive=items,data_lists=lists,client_api_calls=calls,server_endpoints=srv)
json.dump(out,open('/workspace/naje-android/INVENTORY.json','w'),ensure_ascii=False,indent=1)
# ---- markdown ----
L=['# NAJE web inventory (generated by `tools/inventory.py`)','',
'The inventory is generated mechanically from `naje-qv/src/**/*.tsx|ts` and `server.ts`. An item counts as **in app** when its label text, option value, list id or endpoint path appears in the Android sources. That match is conservative: renamed labels count as missing. Admin items are n/a.','',
'| Category | total | in app | partial | missing | n/a | coverage |','|---|---|---|---|---|---|---|']
for k,v in out['totals'].items(): L.append(f"| {k} | {v['total']} | {v['in_app']} | {v['partial']} | {v['missing']} | {v['na']} | {v['coverage']}% |")
L+=['','## Interactive elements by file','']
byf=collections.defaultdict(list)
for x in items: byf[x['file']].append(x)
order=sorted(byf,key=lambda f:(0 if 'pages/Chat' in f or '/chat/' in f else 1 if '/pages/' in f else 2, f))
for f in order:
    xs=byf[f]; t=tot(xs); L.append(f"### {f}: {t['in_app']}/{t['total']-t['na']} in app"); L.append('| line | kind | element | label | action | status |'); L.append('|---|---|---|---|---|---|')
    for x in xs: L.append(f"| {x['line']} | {x['kind']} | {x['tag']} | {x['label'].replace('|','/')[:60]} | `{x.get('action','').replace('|','/').replace('`','')[:60]}` | {x['status']} |")
    L.append('')
L+=['## Data lists','','| file:line | name | items | ids in app | status |','|---|---|---|---|---|']
for x in lists: L.append(f"| {x['file']}:{x['line']} | {x['name']} | {x['count']} | {x['ids_in_app']}/{x['ids']} | {x['status']} |")
L+=['','## Client API calls','','| file:line | endpoint | status |','|---|---|---|']
for x in calls: L.append(f"| {x['file']}:{x['line']} | `{x['endpoint']}` | {x['status']} |")
L+=['','## Server endpoints (server.ts)','','| line | method | endpoint | status |','|---|---|---|---|']
for x in srv: L.append(f"| {x['line']} | {x['method']} | `{x['endpoint']}` | {x['status']} |")
open('/workspace/naje-android/INVENTORY.md','w').write('\n'.join(L)+'\n')
print(json.dumps(out['totals'],ensure_ascii=False,indent=1))
