package tz.vaaleo;

import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.nio.charset.StandardCharsets;

@SpringBootApplication
@RestController
public class Gateway {
 public static void main(String[] args){ SpringApplication.run(Gateway.class,args); }
 record Session(String token,String installation){}
 record Match(int kind){}
 record Weather(double temp,long time){}
 record Grant(String ip,Instant expiry){}
 private final Map<String,Grant> grants=new HashMap<>();
 private final Map<String,Integer> usage=new HashMap<>();
 private final Map<String,Weather> cache=new HashMap<>();
 private final Semaphore slots=new Semaphore(3);
 private final Map<String,Integer> installs=new HashMap<>();
 private final Map<String,Long> lastSeen=new HashMap<>();
 private long window;
 private int spent;
 private final Providers providers;
 Gateway(Providers providers){this.providers=providers;}

 @GetMapping("/health") Map<String,String> health(){return Map.of("status","up");}
 static class Denied extends RuntimeException{
  final int status;
  Denied(int status){this.status=status;}
 }
 @ExceptionHandler(Exception.class)
 ResponseEntity<?> failure(Exception e){
  int status=e instanceof Denied d?d.status:502;
  String trace=UUID.randomUUID().toString();
  org.slf4j.LoggerFactory.getLogger(Gateway.class).warn("trace={} status={}",trace,status);
  return ResponseEntity.status(status).body(Map.of("error",status,"trace",trace));
 }
 synchronized void check(String ip){
  long now=Instant.now().getEpochSecond()/3600;
  if(window!=now){usage.clear();installs.clear();lastSeen.values().removeIf(hour->now-hour>=24);spent=0;window=now;}
  if(usage.size()>=3000||usage.merge(ip,1,Integer::sum)>30)throw new Denied(429);
 }
 @PostMapping(value="/session",consumes="text/plain")
 synchronized Session enroll(HttpServletRequest req){
  String ip=req.getRemoteAddr();
  check(ip);
  if(!providers.enabled())throw new Denied(503);
  grants.values().removeIf(g->!g.expiry.isAfter(Instant.now()));
  if(grants.size()>=500)throw new Denied(429);
  String installation=req.getHeader("X-Installation");
  if(installation==null||!lastSeen.containsKey(installation)){
   if(lastSeen.size()>=10000||usage.merge("enroll:"+ip,1,Integer::sum)>3)throw new Denied(429);
   installation=UUID.randomUUID().toString();
  }
  lastSeen.put(installation,window);
  if(installs.merge(installation,1,Integer::sum)>8)throw new Denied(429);
  String token=UUID.randomUUID().toString();
  grants.put("Bearer "+token,new Grant(ip,Instant.now().plusSeconds(90)));
  return new Session(token,installation);
 }
 synchronized void consume(HttpServletRequest req){
  check(req.getRemoteAddr());
  Grant grant=grants.remove(req.getHeader("Authorization"));
  if(grant==null||!grant.ip.equals(req.getRemoteAddr())||!grant.expiry.isAfter(Instant.now()))throw new Denied(401);
  }
 synchronized void reserve(){
  if(spent>=providers.cap)throw new Denied(429);
  spent++;
 }
 static String read(HttpServletRequest req,int max)throws Exception{
  byte[] data=req.getInputStream().readNBytes(max+1);
  if(data.length>max)throw new Denied(413);
  String input=new String(data,StandardCharsets.UTF_8).strip();
  if(input.isEmpty())throw new Denied(400);
  return input;
 }
 @PostMapping(value={"/tag","/intent"},consumes="text/plain")
 Match match(HttpServletRequest req)throws Exception{
  consume(req);
  if(!slots.tryAcquire())throw new Denied(429);
  try{
   boolean photo=req.getServletPath().equals("/tag");
   String data=read(req,photo?1600000:500);
   if(photo)Providers.validate(data);
   reserve();
   return new Match(providers.match(data,photo));
  }finally{slots.release();}
 }
 @PostMapping(value="/weather",consumes="text/plain")
 Weather forecast(HttpServletRequest req)throws Exception{
  check(req.getRemoteAddr());
  String city=read(req,60).toLowerCase(Locale.ROOT);
  synchronized(cache){
   var old=cache.get(city);
   if(old!=null&&System.currentTimeMillis()-old.time<3600000)return old;
  }
  if(!slots.tryAcquire())throw new Denied(429);
  try{
   var result=providers.weather(city);
   synchronized(cache){cache.put(city,result);}
   return result;
  }finally{slots.release();}
 }
}
