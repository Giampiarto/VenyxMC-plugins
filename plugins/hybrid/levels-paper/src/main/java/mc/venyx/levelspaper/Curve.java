package mc.venyx.levelspaper;
final class Curve {
 static int level(long xp,int cap,int base,int growth){
   if(cap<1||cap>100||base<1||growth<0)throw new IllegalArgumentException();
   int l=1;while(l<cap&&xp>=base+(l-1L)*growth){xp-=base+(l-1L)*growth;l++;}return l;
 }
 static boolean active(int moves,int turns){return moves>=12&&turns>=3;}
}
