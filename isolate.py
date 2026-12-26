from pathlib import Path
import hashlib
src=Path('ByteArrays.java').read_text()
assert hashlib.sha256(src.encode()).hexdigest()=='4b0475191e41370a09e7242f62f820dcee2ce10696f2479c2f539cbe585cb6f0'
for n in range(9):
 s=src.replace('copy8Bytes(dest, matchOff, dest, dOff);','LONG.set(dest, dOff, (long) LONG.get(dest, matchOff));')
 for bit,name in enumerate(['readShortLE','copy8Bytes','wildIncrementalCopy']):
  if n & (1<<bit):
   p=s.index('if (!UNALIGNED)',s.index(' '+name+'('))
   s=s[:p]+s[p:].replace('if (!UNALIGNED)','if (true)',1)
 if n==8:
  p=s.index('final int distance = dOff - matchOff;')
  s=s[:p]+'''if (dOff - matchOff >= 8 && matchCopyEnd - dOff <= 8 && UNALIGNED) {
      LONG.set(dest, dOff, (long) LONG.get(dest, matchOff));
      return;
    }
    '''+s[p:]
 d=Path('v'+str(n));d.mkdir(exist_ok=True)
 (d/'ByteArrays.java').write_text(s)
for n in [9,10,11]:
 s=src[:src.index('    // An 8-byte copy')]
 s+='''    if (!UNALIGNED || dOff - matchOff < 8) {
      PortableByteArrays.wildIncrementalCopy(dest, matchOff, dOff, matchCopyEnd);
      return;
    }
    do {
      '''+{9:'LONG.set(dest, dOff, (long) LONG.get(dest, matchOff));',10:'PortableByteArrays.copy8Bytes(dest, matchOff, dest, dOff);',11:'INT.set(dest,dOff,(int)INT.get(dest,matchOff)); INT.set(dest,dOff+4,(int)INT.get(dest,matchOff+4));'}[n]+'''
      dOff += 8;
      matchOff += 8;
    } while (dOff < matchCopyEnd);
  }
}
'''
 d=Path('v'+str(n));d.mkdir(exist_ok=True)
 (d/'ByteArrays.java').write_text(s)
# v10: keep original short-distance algorithm in a separate method
s=src[:src.index('    // An 8-byte copy')]+'''    if (!UNALIGNED) {
      PortableByteArrays.wildIncrementalCopy(dest, matchOff, dOff, matchCopyEnd);
      return;
    }
    if(dOff-matchOff<8){shortDistance(dest,matchOff,dOff,matchCopyEnd);return;}
    do {
      LONG.set(dest,dOff,(long)LONG.get(dest,matchOff));
      dOff+=8;
      matchOff+=8;
    } while(dOff<matchCopyEnd);
  }
  private static void shortDistance(byte[] dest,int matchOff,int dOff,int matchCopyEnd) {
'''+src[src.index('    final int distance = dOff - matchOff;'):]
Path('v10/ByteArrays.java').write_text(s)
