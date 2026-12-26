from collections import defaultdict
from statistics import median
import sys
d=defaultdict(list)
for line in open(sys.argv[1]):
 v,f,t,o,s,r=line.split()
 d[f,t,o,v].append(float(r))
for key,a in sorted(d.items()):
 b=[median(a[i:i+5]) for i in range(0,len(a),5)]
 print(*key,round(median(b),2),b)
