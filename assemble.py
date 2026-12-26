from pathlib import Path
import pandas as pd
p=Path('report')
def load(f):return Path(f).read_text().strip()
assert len(pd.read_csv(p/'raw.csv'))==140000
assert len(pd.read_csv(p/'end.csv'))==3840
assert len(pd.read_csv(p/'tail-raw.csv'))==8400
for name in ['summary','tail-summary','end_summary']:
 assert (pd.read_csv(p/(name+'.csv'))['count']==4).all()
for name in ['env','tail-env']:
 assert len(set(x.split(',')[-1] for x in load(p/(name+'.csv')).splitlines()))==1
s='\n\n'.join(load(f) for f in ['intro.md','report/tail.md','method.md','report/tables.md','report/details.md'])
s=s.replace('；','。').replace('真页 v10','真实 Page v10').replace('tail-local17','本地 M1 Pro JDK 17').replace('tail-ubuntu-24.04-arm-jdk','Linux ARM64 JDK ').replace('tail-ubuntu-24.04-jdk','Linux x86_64 JDK ')
for line in s.splitlines():
 if line.startswith('|'):assert line.endswith('|') and 'nan' not in line
(p/'REPORT.md').write_text(s+'\n')
