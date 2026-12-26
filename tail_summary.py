from pathlib import Path
import pandas as pd,numpy as np
dest=Path('report')
df=pd.read_csv(dest/'tail-summary.csv');df['scope']=df.name.map(lambda n: 'synthetic' if n=='synthetic' else ('distance' if n.startswith('d') else 'page'));df=df.groupby(['platform','ver','scope'])['median'].apply(lambda x:np.exp(np.log(x).mean())).reset_index(name='gmean')
rows=['## 小距离长匹配的补充验证','','每个 64 KiB 块在重复序列后加 128 个与周期字节集合不相交的随机字节，确保长匹配不在输出末尾。表格为距离 1–7 的几何平均，逐距离结果在 tail-summary.csv。最后一列是同轮 13 组真实 Page 的独立复测。','','| 平台 | stock MiB/s | v4 | v9 | v10 | 真页 v10 相对 stock |','|---|---:|---:|---:|---:|---:|']
for k,g in df.groupby('platform'):
 p=g.pivot(index='ver',columns='scope',values='gmean')
 r=p.distance/p.distance.stock-1
 rows.append(f'| {k} | {p.distance.stock:.1f} | {r.v4:+.1%} | {r.v9:+.1%} | {r.v10:+.1%} | {p.page.v10/p.page.stock-1:+.1%} |')
(dest/'tail.md').write_text('\n'.join(rows)+'\n')
