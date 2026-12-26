"""Summarize paired codec measurements. Run after collect.py and matches.py."""
import pandas as pd, numpy as np
from pathlib import Path
import csv
out=Path('report')
z=pd.read_csv(out/'summary.csv')
e=pd.read_csv(out/'end.csv')
m=pd.read_csv('matches.csv')
real=list(m.dataset[:13])
axis=['platform','group','ver','fac','op']
def gm(q):return np.exp(np.log(q).mean())
def subgroup(x):
 if x in real:return 'page'
 if x.startswith('d'):return 'distance'
 if x.startswith('h'):return 'fixed'
 return 'synthetic'
z['scope']=z.name.map(subgroup)
def summary(d):
 return pd.Series(dict(gmean=gm(d['median']),datasets=len(d),typical_cv=d.cv_pct.median(),max_cv=d.cv_pct.max()))
a=z.groupby(axis+['scope']).apply(summary,include_groups=False).reset_index()
a['delta']=100*(a.gmean/a.groupby(['platform','group','fac','op','scope']).gmean.transform('first')-1)
a.to_csv(out/'overview.csv',index=False)
key=['platform','ver','aligned','codec','op']
if len(e):
 for x in ['points_s','cpu_ns','wall_ns','allocated','gc','gc_ms','file']:e[x]=e[x].astype(float)
 ed=e.groupby(key+['fork'])[['points_s','cpu_ns','wall_ns','allocated','file']].median().groupby(key).median()
 ed=ed.join(e.groupby(key)[['gc','gc_ms']].sum()).reset_index()
 ed['delta']=100*(ed.points_s/ed.groupby(['platform','aligned','codec','op']).points_s.transform('first')-1)
 ed.to_csv(out/'end_overview.csv',index=False)
lines=[]
def say(s=''):lines.append(s+'\n')
def table(head,rows):
 say('| '+' | '.join(head)+' |');say('|'+'|'.join(['---']+['---:']*(len(head)-1))+'|')
 for row in rows:say('| '+' | '.join(map(str,row))+' |')
 say()
def show(x):return f'{x:,.1f}'
def pct(x):return f'{x:+.1f}%'
def vt(d,cols):
 p=d.pivot(index='ver',columns=['fac','op'],values='gmean')
 table(['版本']+[s for i,s in cols],[[v]+[show(row[i]) for i,s in cols] for v,row in p.iterrows()])
def platform(s):
 return s.replace('ubuntu-24.04-arm','Linux ARM64').replace('ubuntu-24.04','Linux x86_64').replace('macos-15','macOS 15 ARM64').replace('-jdk',' JDK ').replace('local17','本地 M1 Pro JDK 17').replace('local21','本地 M1 Pro JDK 21').replace('repeat-','复测 ')
say('## 测试环境')
env=list(csv.reader(open(out/'env.csv')))
table(['平台','任务','系统','CPU','Java'],[[platform(r[0]),r[1],r[2],r[3].replace('Model name: ',''),r[4].split('"')[1]] for r in env])
say('## 四版本逐平台对比')
say('以下微基准均为 MiB/s，数值越大越好。每格对 13 个编码数据集等权取几何平均。A 表示 byte[]，D 表示 DirectByteBuffer，压和解分别代表压缩和解压。解压统一使用 1.11.4 JNI 生成的块。')
for plat,t in a.groupby('platform'):
 say('### '+platform(plat))
 q=t.query('scope=="page"')
 for fac,desc in [('N','JNI'),('S','Java Safe'),('F','Fastest')]:
  say('**'+desc+'**')
  vt(q.query('group=="page" and fac==@fac'),[((fac,op),label) for op,label in zip(['ac','ad','bc','bd','ao','bo'],['A 压','A 解','D 压','D 解','A 自解','D 自解'])])
 if 'hash' in q.group.values:
  say('**真实 Page 的 xxHash**')
  vt(q.query('group=="hash"'),[(('N','h32'),'JNI32'),(('N','h64'),'JNI64'),(('S','h32'),'Java32'),(('S','h64'),'Java64'),(('F','sql'),'SQL64')])
 if 'variant' in q.group.values:
  say('**1.17.0 纯 Java 匹配复制**')
  x=t.query('group=="variant"').pivot(index='ver',columns='scope',values='gmean')
  table(['方案','真实 Page','相对 stock','旧合成输入','距离 1–7','相对 stock'],[[v,show(r.page),pct(100*(r.page/x.loc['stock','page']-1)),show(r.synthetic),show(r.distance),pct(100*(r.distance/x.loc['stock','distance']-1))] for v,r in x.reindex(['stock','v4','v9','v10']).iterrows()])
say('## 编码数据与匹配分布')
say('以下按 1.11.4 JNI 块计数。大小为每页平均字节数，压后占比为压缩后字节数除以原始字节数。末列为距离小于 8 且长度大于 8 的匹配字节占全部匹配字节的比例。完整分桶见 matches.csv，列后缀为区间上界，above 为超过最后一档。')
table(['数据','页均字节','压后占比','匹配数','长度 ≤8','距离 <8','近距长匹配字节'],[[r.dataset,show(r.bytes/64),f'{100*r.ratio:.2f}%',r.matches,*[f'{x:.2f}%' for x in (r.len_le8_pct,r.distance_lt8_pct,r.shortdist_len_gt8_bytes_pct)]] for r in m.itertuples()])
say('## 端到端明细')
say('写读单位均为百万点/秒。CPU 为每次写入或查询的进程 CPU 毫秒，分配是主线程 MiB。GC 为 20 次正式测量累计次数。U 表示未压缩。每个版本都跑了 U 组，表中只列基准版本的 U 组，其余见 end_overview.csv。')
for plat,t in ed.groupby('platform'):
 say('### '+platform(plat))
 rows=[]
 for (aligned,v,codec),g in t.groupby(['aligned','ver','codec']):
  if codec=='UNCOMPRESSED' and v!='1.11.4':continue
  w,r=(g.set_index('op').loc['write'],g.set_index('op').loc['read'])
  rows.append(['对齐' if aligned else '非对齐',v if codec=='LZ4' else 'U',f'{w.points_s/1e6:.2f}',f'{r.points_s/1e6:.2f}',int(w.file),*[f'{w[c]/u:.1f}/{r[c]/u:.1f}' for c,u in [('cpu_ns',1e6),('allocated',1048576)]],f'{w.gc:.0f}/{r.gc:.0f}'])
 table(['布局','版本','写','读','文件 B','CPU 写/读','分配 写/读','GC 写/读'],rows)
(out/'tables.md').write_text(''.join(lines))
extra=[]
def say(s=''):extra.append(s+'\n')
say('## 解压、哈希与复制方案的分项结果')
for plat,t in z.groupby('platform'):
 if set(t.group)!=set(['hash','page','variant']):continue
 say('### '+platform(plat))
 say('**固定块数组解压变化**（各版对 1.11.4）')
 x=t.query('group=="page" and op=="ad"').pivot(index='name',columns=['fac','ver'],values='median')
 table(['数据集','JNI 15','JNI 16','JNI 17','Java 15','Java 16','Java 17'],[[k]+[pct(100*(x.loc[k,(f,v)]/x.loc[k,(f,'1.11.4')]-1)) for f in ['N','S'] for v in ['1.15.0','1.16.0','1.17.0']] for k in real])
 say('**固定输入哈希吞吐**（MiB/s）。SQL 每次调用最快工厂获取 hash64，种子为 0。')
 x=t.query('group=="hash" and scope=="fixed"').pivot(index=['name','ver'],columns=['fac','op'],values='median')
 table(['字节','版本','JNI32','JNI64','Java32','Java64','SQL64'],[[k[1:],v]+[show(x.loc[(k,v),j]) for j in [('N','h32'),('N','h64'),('S','h32'),('S','h64'),('F','sql')]] for k in ['h16','h64','h256','h1024','h4096','h65536'] for v in ['1.11.4','1.15.0','1.16.0','1.17.0']])
 say('**Java 1.17.0 匹配循环**。stock 为 MiB/s，其他列为相对 stock 变化，d1–d7 为周期 1–7 的长重复负载。')
 x=t.query('group=="variant"').pivot(index='name',columns='ver',values='median')
 table(['数据集','stock','v4','v9','v10'],[[k,show(x.loc[k,'stock'])]+[pct(100*(x.loc[k,v]/x.loc[k,'stock']-1)) for v in ['v4','v9','v10']] for k in m.dataset])
(out/'details.md').write_text(''.join(extra))
