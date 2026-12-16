package org.dromara.concurrenthashmap;

import org.dromara.hashmap.MyHashMap;

import java.util.concurrent.CountDownLatch;

/**
 * 实验 1：10 个线程并发往 MyHashMap 各写 1000 条数据（预期 10000 条）
 * 亲眼观察非线程安全 Map 在并发下的翻车现场
 */
public class ConcurrencyBugDemo {

    public static void main(String[] args) throws InterruptedException {
        MyHashMap<String, Integer> map = new MyHashMap<>();
        int threadCount = 10;
        int perThread = 1000;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int tid = t;
            new Thread(() -> {
                try {
                    for (int i = 0; i < perThread; i++) {
                        map.put("t" + tid + "-k" + i, i);
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        latch.await();

        int actualFound = 0;
        for (int t = 0; t < threadCount; t++) {
            for (int i = 0; i < perThread; i++) {
                if (map.get("t" + t + "-k" + i) != null) {
                    actualFound++;
                }
            }
        }

        System.out.println("预期写入总数: " + (threadCount * perThread));
        System.out.println("map.size()  : " + map.size());
        System.out.println("实际能读出的: " + actualFound);
    }
}
