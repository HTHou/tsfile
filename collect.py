import csv, json,sys,re
from pathlib import Path
import pandas as pd
import numpy as np
import os; out=Path(os.getenv('OUT','report'));out.mkdir(exist_ok=True)
rows=[];end=[];sizes=[];env=[];impl=[]
for root in sys.argv[1:]:
 for ef in sorted(Path(root).rglob('env')):
  d=ef.parent
  if not list(d.glob('*.sizes')) and not list(d.glob('end*.csv')):continue
  platform=d.name.replace('localend','local')
  lines=ef.read_text().splitlines()
  env.append([platform,'e2e' if list(d.glob('end*.csv')) else 'micro',*[' '.join(l.split()) for l in lines if re.match('Darwin|Linux|Model name:|Apple |openjdk version|java version|[a-f0-9]{64}',l)]])
  for f in sorted(d.glob('*.json')):
   if f.stat().st_size<10: continue
   group,v,r=f.stem.split('-')
   info=f.with_suffix('.impl')
   if not info.exists():continue
   impl.append([platform,group,v,r,*info.read_text().splitlines()])
   sz={}
   for factory,name,a,c,b in csv.reader(f.with_suffix('.sizes').open()):
    sz[name]=int(a)
    if group!='hash': sizes.append([platform,group,v,r,factory,name,int(a),int(c),int(b)])
   for x in json.load(f.open()):
    fac,name,op=x['params']['key'].split(':')
    vals=x['primaryMetric']['rawData'][0]
    assert len(vals)==5
    for i,val in enumerate(vals):
     rows.append([platform,group,v,int(r),i+1,fac,name,op,sz[name],val*sz[name]/1048576])
  for f in sorted(d.glob('end-*.csv')):
   _,v,r=f.stem.split('-')
   for a in csv.reader(f.open()):end.append([platform,v,int(r),*a])
def save(a,cols,name):
 df=pd.DataFrame(a,columns=cols.split());df.to_csv(out/(name+'.csv'),index=False);return df
save(sizes,'platform group ver fork fac name input compressed direct','sizes')
for n,a in [('env',env),('impl',impl)]:
 with (out/(n+'.csv')).open('w') as f:csv.writer(f).writerows(a)
raw=save(rows,'platform group ver fork round fac name op bytes mib','raw')
e=save(end,'platform ver fork round aligned codec file op points_s wall_ns cpu_ns allocated gc gc_ms','end')
def agg(d,keys,val,name):
 f=d.groupby(keys+['fork'])[val].median().reset_index()
 z=f.groupby(keys)[val].agg(['median','min','max','std','count']).reset_index()
 z['cv_pct']=100*z['std']/z['median'];z['sem']=z['std']/z['count']**.5
 z.to_csv(out/(name+'.csv'),index=False);return z
if len(raw):
 z=agg(raw,['platform','group','ver','fac','name','op'],'mib','summary')
 print(raw.groupby(['platform','group']).size())
if len(e):
 e.points_s=e.points_s.astype(float)
 agg(e,['platform','ver','aligned','codec','op'],'points_s','end_summary')
 print(e.groupby('platform').size())
