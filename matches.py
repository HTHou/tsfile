import struct,csv,collections,bisect
from pathlib import Path
names="counter small sensor temp random float status text regular irregular aligned0 aligned30 aligned90 synthetic d1 d2 d3 d4 d5 d6 d7".split()
cuts=[[4,8,16,32,64,256,1024],[1,2,3,4,5,6,7,15,63,255,1023,4095,16383],[0,1,3,7,15,31,63,255]]
def length(n):
 global p
 if n==15:
  while b[p]==255:n+=255;p+=1
  n+=b[p];p+=1
 return n
f=open('pages.bin','rb')
w=csv.writer(open('matches.csv','w'))
w.writerow(['dataset','bytes','compressed','ratio','matches','match_bytes','len_le8_pct','distance_lt8_pct','shortdist_len_gt8_bytes_pct','shortdist_len_ge32_bytes_pct']+[str(k)+'_'+str(x) for k,c in zip(['length','distance','literal'],cuts) for x in [*c,'above']])
for name in names:
 hist=[[0]*(len(c)+1) for c in cuts]
 size=z=n=mb=short=close=long8=long32=0
 def get():return f.read(struct.unpack('>I',f.read(4))[0])
 for _ in range(64):
  a=get();b=get();f.read(12);p=pos=0;size+=len(a);z+=len(b)
  while p<len(b):
   t=b[p];p+=1;lit=length(t>>4);hist[2][bisect.bisect_left(cuts[2],lit)]+=1
   assert a[pos:pos+lit]==b[p:p+lit]
   pos+=lit;p+=lit
   if p==len(b):break
   d=b[p]+256*b[p+1];p+=2;m=length(t&15)+4
   assert 0<d<=pos and a[pos:pos+m]==a[pos-d:pos-d+m]
   pos+=m;n+=1;mb+=m;short+=m<=8;close+=d<8
   long8+=m*(d<8 and m>8);long32+=m*(d<8 and m>=32)
   hist[0][bisect.bisect_left(cuts[0],m)]+=1;hist[1][bisect.bisect_left(cuts[1],d)]+=1
  assert pos==len(a)
 w.writerow([name,size,z,z/size,n,mb,100*short/max(1,n),100*close/max(1,n),100*long8/max(1,mb),100*long32/max(1,mb)]+sum(hist,[]))
