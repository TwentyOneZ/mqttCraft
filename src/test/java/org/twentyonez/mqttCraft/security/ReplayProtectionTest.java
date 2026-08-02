package org.twentyonez.mqttCraft.security;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class ReplayProtectionTest {
 @Test void acceptsOnceAndExpires(){ReplayProtection r=new ReplayProtection(2);assertTrue(r.accept("k","n",10,5));assertFalse(r.accept("k","n",11,5));assertTrue(r.accept("k","n",15,5));r.clear();assertEquals(0,r.size());}
 @Test void enforcesMaximum(){ReplayProtection r=new ReplayProtection(1);assertTrue(r.accept("k","1",1,10));assertFalse(r.accept("k","2",1,10));}
 @Test void concurrentDuplicateHasOneWinner()throws Exception{ReplayProtection r=new ReplayProtection(100);ExecutorService pool=Executors.newFixedThreadPool(8);AtomicInteger accepted=new AtomicInteger();CountDownLatch start=new CountDownLatch(1);var tasks=new java.util.ArrayList<Future<?>>();for(int i=0;i<50;i++)tasks.add(pool.submit(()->{try{start.await();if(r.accept("k","same",1,10))accepted.incrementAndGet();}catch(InterruptedException e){Thread.currentThread().interrupt();}}));start.countDown();for(Future<?> f:tasks)f.get();pool.shutdown();assertEquals(1,accepted.get());}
}
