import json, sys, urllib.request, urllib.parse
T=open('/tmp/.pt').read().strip(); PKG='com.qelva.naje'; B=f'https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PKG}'
def call(method,url,body=None):
    r=urllib.request.Request(url,data=json.dumps(body).encode() if body is not None else None,method=method,headers={'Authorization':'Bearer '+T,'Content-Type':'application/json'})
    try:
        with urllib.request.urlopen(r) as f: t=f.read(); return f.status, (json.loads(t) if t else {})
    except urllib.error.HTTPError as e:
        t=e.read()
        try: return e.code, json.loads(t or b'{}')
        except Exception: return e.code, {'raw':t[:200].decode('utf8','replace')}
P=[('naje_lite',4,990000000,'Naje Lite — 50 points','50 points for Naje Studio: all image models, videos up to 10 seconds, Creatively and Naje Prompt.',
    'ناجي لايت — 50 نقطة','50 نقطة في ناجي ستوديو: كل نماذج الصور، وفيديو حتى 10 ثوانٍ، وCreatively وNaje Prompt.'),
 ('naje_core',9,990000000,'Naje Core — 110 points','110 points (100 + 10 bonus): everything in Lite, videos up to 20 seconds at 1080p, Naje Developer, Naje CV and higher priority.',
    'ناجي كور — 110 نقاط','110 نقاط (100 + 10 هدية): كل ما في لايت، وفيديو حتى 20 ثانية بدقة 1080p، وNaje Developer وNaje CV وأولوية أعلى.'),
 ('naje_pro',19,990000000,'Naje Pro — 230 points','230 points (200 + 30 bonus): everything in Core, 4K images and video, videos up to 30 seconds, Naje Agent and Naje Bot.',
    'ناجي برو — 230 نقطة','230 نقطة (200 + 30 هدية): كل ما في كور، وصور وفيديو بدقة 4K، وفيديو حتى 30 ثانية، وNaje Agent وNaje Bot.'),
 ('naje_ultra',49,990000000,'Naje Ultra — 600 points','600 points (500 + 100 bonus): everything in Pro, videos up to 40 seconds at top quality, early access and top priority.',
    'ناجي ألترا — 600 نقطة','600 نقطة (500 + 100 هدية): كل ما في برو، وفيديو حتى 40 ثانية بأعلى جودة، ووصول مبكر وأولوية قصوى.'),
 ('naje_dev',24,990000000,'Naje Dev — 290 points','For developers: 290 points (250 + 40 bonus) for building apps, code and bots in Naje Studio.',
    'ناجي ديف — 290 نقطة','للمطوّرين: 290 نقطة (250 + 40 هدية) لبناء التطبيقات والبرمجة والبوتات في ناجي ستوديو.'),
 ('naje_design',24,990000000,'Naje Design — 290 points','For designers: 290 points (250 + 40 bonus) for brand identities, ads and images with Naje Brand.',
    'ناجي ديزاين — 290 نقطة','للمصمّمين: 290 نقطة (250 + 40 هدية) لتصميم الهويات البصرية والإعلانات والصور مع ناجي براند.')]
only=sys.argv[1:]
failed=False
for pid,u,n,te,de,ta,da in P:
    if only and pid not in only: continue
    usd={'currencyCode':'USD','units':str(u),'nanos':n}
    s,c=call('POST',B+'/pricing:convertRegionPrices',{'price':usd})
    rv=c['regionVersion']['version']
    regs=[{'regionCode':k,'price':v['price'],'availability':'AVAILABLE'} for k,v in c['convertedRegionPrices'].items()]
    o=c.get('convertedOtherRegionsPrice',{})
    po={'purchaseOptionId':'default','buyOption':{'legacyCompatible':True,'multiQuantityEnabled':False},'regionalPricingAndAvailabilityConfigs':regs}
    if o.get('usdPrice') and o.get('eurPrice'): po['newRegionsConfig']={'usdPrice':o['usdPrice'],'eurPrice':o['eurPrice'],'availability':'AVAILABLE'}
    body={'packageName':PKG,'productId':pid,'listings':[{'languageCode':'en-US','title':te,'description':de},{'languageCode':'ar','title':ta,'description':da}],'purchaseOptions':[po]}
    q=urllib.parse.urlencode({'allowMissing':'true','updateMask':'listings,purchaseOptions','regionsVersion.version':rv})
    s,r=call('PATCH',f'{B}/onetimeproducts/{pid}?{q}',body)
    print(pid,'patch',s, json.dumps(r)[:400] if s>=300 else [p.get('state') for p in r.get('purchaseOptions',[])])
    if s>=300:
        failed=True
        continue
    s2,r2=call('POST',f'{B}/onetimeproducts/{pid}/purchaseOptions:batchUpdateStates',{'requests':[{'activatePurchaseOptionRequest':{'packageName':PKG,'productId':pid,'purchaseOptionId':'default'}}]})
    print(pid,'activate',s2, json.dumps(r2)[:300] if s2>=300 else 'ok')
    if s2>=300:
        failed=True
sys.exit(1 if failed else 0)
