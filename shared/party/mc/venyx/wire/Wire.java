package mc.venyx.wire;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.MessageDigest;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Wire {
 public static final String CHANNEL="venyx:party";
 private final byte[] key;
 private final Map<String,Long> used=new LinkedHashMap<>();
 public Wire(String secret){
   if(secret==null||secret.length()<32)throw new IllegalArgumentException("VENYX_PARTY_KEY: minimo 32 caratteri casuali");
   key=secret.getBytes(UTF_8);
 }
 byte[] mac(String body){
   try{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key,"HmacSHA256"));return m.doFinal(body.getBytes(UTF_8));}
   catch(Exception e){throw new IllegalStateException(e);}
 }
 public byte[] sign(String type,UUID player,String value){
   String body=type+"|"+player+"|"+System.currentTimeMillis()+"|"+UUID.randomUUID()+"|"+value;
   return (Base64.getEncoder().encodeToString(mac(body))+"|"+body).getBytes(UTF_8);
 }
 public synchronized String read(byte[] packet,String type,UUID player){
   if(packet.length>8192)return null;
   try{
     String raw=new String(packet,UTF_8);String[] a=raw.split("\\|",6);
     if(a.length!=6||!a[1].equals(type)||!a[2].equals(player.toString()))return null;
     long now=System.currentTimeMillis(),t=Long.parseLong(a[3]);
     if(t<now-15000||t>now+15000||!MessageDigest.isEqual(mac(raw.substring(raw.indexOf('|')+1)),Base64.getDecoder().decode(a[0])))return null;
     used.values().removeIf(x->x<now);
     if(used.size()>=8192||used.putIfAbsent(a[4],t+15000)!=null)return null;
     return a[5];
   }catch(IllegalArgumentException ex){return null;}
 }
}
