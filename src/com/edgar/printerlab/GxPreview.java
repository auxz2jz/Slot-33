package com.edgar.printerlab;
import java.util.Arrays;
/** Bounded embedded thumbnail extraction; file untouched. */
final class GxPreview{
 static final int MAX_SCAN=2*1024*1024;
 static int le(byte[] b,int i){return (b[i]&255)|((b[i+1]&255)<<8)|((b[i+2]&255)<<16)|((b[i+3]&255)<<24);}
 static int be(byte[] b,int i){return Integer.reverseBytes(le(b,i));}
 static byte[] extract(byte[] b){
  if(b==null)return null;int end=Math.min(b.length,MAX_SCAN);
  for(int i=0;i+32<=end;i++){
   if(b[i]=='B'&&b[i+1]=='M'){
    int len=le(b,i+2),offset=le(b,i+10),dib=le(b,i+14),w=le(b,i+18),h=le(b,i+22);
    if(len>=54&&len<=end-i&&offset>=54&&offset<len&&dib>=40&&w>0&&w<=4096&&h!=0&&h>=-4096&&h<=4096)return Arrays.copyOfRange(b,i,i+len);
   }
   if((b[i]&255)==137&&b[i+1]=='P'&&b[i+2]=='N'&&b[i+3]=='G'&&b[i+4]==13&&b[i+5]==10&&b[i+6]==26&&b[i+7]==10){
    int p=i+8;boolean header=false;
    while(p+12<=end){int len=be(b,p);if(len<0||len>end-p-12)break;int tag=be(b,p+4);if(!header){if(tag!=0x49484452||len!=13||p+24>end||be(b,p+8)<=0||be(b,p+8)>4096||be(b,p+12)<=0||be(b,p+12)>4096)break;header=true;}
     p+=len+12;if(tag==0x49454e44&&len==0)return Arrays.copyOfRange(b,i,p);
    }
   }
  }
  return null;
 }
}
