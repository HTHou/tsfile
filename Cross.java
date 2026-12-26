import java.util.*;
import java.nio.*;
import net.jpountz.lz4.*;
class Cross {
 static volatile long sink;
 public static void main(String[] args) throws Exception {
 for(var f:new LZ4Factory[]{LZ4Factory.fastestInstance()}){
 var c=f.fastCompressor();var d=f.safeDecompressor();
 for(String type:new String[]{"1.11.4"}){
 int n=65536;
 byte[][] a=new byte[64][n], b=new byte[64][c.maxCompressedLength(n)];
 byte[] out=new byte[n];int[] len=new int[64]; Random r=new Random(42);
 for(int i=0;i<64;i++){
 if(type.equals("random"))r.nextBytes(a[i]);
 else {var buf=ByteBuffer.wrap(a[i]);for(int j=0;j<n/16;j++)buf.putLong(1700000000000L+1000L*(4096*i+j)).putLong(1000+r.nextInt(100));}
 len[i]=c.compress(a[i],0,n,b[i],0);
 var p=java.nio.file.Path.of(type+"-"+i);
 if(args.length>1) {if(type.equals(args[0]))java.nio.file.Files.write(p,Arrays.copyOf(b[i],len[i]));}
 else {b[i]=java.nio.file.Files.readAllBytes(p);len[i]=b[i].length;}
 if(d.decompress(b[i],0,len[i],out,0)!=n||!Arrays.equals(out,a[i]))throw new Error();
 }
 if(args.length==1) for(boolean comp:new boolean[]{false}){
 for(int k=-3;k<5;k++){
 long start=System.nanoTime(),end,sum=0;int count=0;
 do{for(int i=0;i<64;i++)sum+=comp?c.compress(a[i],0,n,b[i],0):d.decompress(b[i],0,len[i],out,0);
 count++;end=System.nanoTime();}while(end-start<250000000);
 sink=sum;
 if(k>=0)System.out.printf("%s %s %s %s %d %.1f%n",args[0],f,type,comp?"C":"D",Arrays.stream(len).sum(),4e9*count/(end-start));
 }
 }
 }
 }
 }
}
