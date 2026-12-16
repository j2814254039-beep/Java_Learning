package org.dromara.concurrenthashmap;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;

/**
 * MyConcurrentHashMap 多线程并发压测
 */
public class MyConcurrentHashMapTest {

    public static void main(String[] args) throws InterruptedException {
        testNullRejected();
        testHashCollision();
        testHighConcurrencyPutAndGet();
        testHighConcurrencyOverwriteSameKeys();
        System.out.println("🎉 ALL CONCURRENCY TESTS PASSED!");
    }

    private static void testNullRejected() {
        MyConcurrentHashMap<String, Integer> map = new MyConcurrentHashMap<>();
        assertThrowsNpe(() -> map.put(null, 1), "put(null, v) 应抛 NPE");
        assertThrowsNpe(() -> map.put("k", null), "put(k, null) 应抛 NPE");
        assertThrowsNpe(() -> map.get(null), "get(null) 应抛 NPE");
        System.out.println("[PASS] 1. 禁止 null key 与 null value");
    }

    private static void testHashCollision() {
        MyConcurrentHashMap<String, Integer> map = new MyConcurrentHashMap<>();
        map.put("Aa", 1);
        map.put("BB", 2);
        assertEquals(1, map.get("Aa"), "碰撞读取 Aa");
        assertEquals(2, map.get("BB"), "碰撞读取 BB");
        assertEquals(2, map.size(), "碰撞后 size 为 2");
        System.out.println("[PASS] 2. 极端哈希碰撞（Aa vs BB）");
    }

    private static void testHighConcurrencyPutAndGet() throws InterruptedException {
        MyConcurrentHashMap<String, Integer> map = new MyConcurrentHashMap<>();
        int threadCount = 10;
        int perThread = 1000;
        int expectedTotal = threadCount * perThread;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int tid = t;
            new Thread(() -> {
                try {
                    for (int i = 0; i < perThread; i++) {
                        map.put("t" + tid + "-k" + i, tid * 10000 + i);
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        latch.await();

        assertEquals(expectedTotal, map.size(), "10 线程并发写入后 size 必须精确为 " + expectedTotal);
        for (int t = 0; t < threadCount; t++) {
            for (int i = 0; i < perThread; i++) {
                assertEquals(t * 10000 + i, map.get("t" + t + "-k" + i), "校验 t" + t + "-k" + i);
            }
        }
        System.out.println("[PASS] 3. 10 线程 × 1000 条高并发写入（精确 10000 条，零丢失！）");
    }

    private static void testHighConcurrencyOverwriteSameKeys() throws InterruptedException {
        MyConcurrentHashMap<String, Integer> map = new MyConcurrentHashMap<>();
        int threadCount = 10;
        int keyCount = 50; // 10 个线程疯狂争抢更新相同的 50 个 key
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int tid = t;
            new Thread(() -> {
                try {
                    for (int round = 0; round < 200; round++) {
                        for (int k = 0; k < keyCount; k++) {
                            map.put("hot-" + k, tid * 1000 + round);
                        }
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        latch.await();

        assertEquals(keyCount, map.size(), "并发疯狂覆盖同一批 key 后，size 必须精确为 " + keyCount);
        for (int k = 0; k < keyCount; k++) {
            if (map.get("hot-" + k) == null) {
                throw new AssertionError("hot-" + k + " 不应为 null");
            }
        }
        System.out.println("[PASS] 4. 10 线程疯狂竞争覆盖同 50 个热点 key（size 精确为 50，无重复节点！）");
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " | expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertThrowsNpe(Runnable action, String msg) {
        try {
            action.run();
            throw new AssertionError(msg + " | 未抛出 NullPointerException");
        } catch (NullPointerException expected) {
            // ok
        }
    }
}
