package org.dromara.hashmap;

import java.util.Objects;

/**
 * MyHashMap 全面边界测试
 */
public class MyHashMapTest {

    public static void main(String[] args) {
        testBasicPutAndGet();
        testOverwriteAndReturnOldValue();
        testNullKeyAndEmptyStringCollision();
        testHashCollisionAaAndBB();
        testResizeMultipleTimes();
        System.out.println("🎉 ALL TESTS PASSED!");
    }

    private static void testBasicPutAndGet() {
        MyHashMap<String, Integer> map = new MyHashMap<>();
        assertNull(map.put("java", 1), "新插入应返回 null");
        assertNull(map.put("spring", 2), "新插入应返回 null");
        assertEquals(1, map.get("java"), "读取 java");
        assertEquals(2, map.get("spring"), "读取 spring");
        assertNull(map.get("not-exist"), "不存在的 key 应返回 null");
        assertEquals(2, map.size(), "size 应为 2");
        System.out.println("[PASS] 1. 基础 put / get");
    }

    private static void testOverwriteAndReturnOldValue() {
        MyHashMap<String, String> map = new MyHashMap<>();
        assertNull(map.put("k1", "v1"), "首次插入返回 null");
        assertEquals("v1", map.put("k1", "v2"), "覆盖应返回旧值 v1");
        assertEquals("v2", map.get("k1"), "覆盖后应读到新值 v2");
        assertEquals(1, map.size(), "覆盖不应增加 size");
        System.out.println("[PASS] 2. 同 key 覆盖与返回值");
    }

    private static void testNullKeyAndEmptyStringCollision() {
        MyHashMap<String, String> map = new MyHashMap<>();
        // null 和 "" 的 hash 都是 0，都会落在 0 号桶！
        assertNull(map.put(null, "null-val"), "插入 null key");
        assertNull(map.put("", "empty-val"), "插入空串 key");
        assertEquals("null-val", map.get(null), "读取 null key");
        assertEquals("empty-val", map.get(""), "读取空串 key");
        assertEquals("null-val", map.put(null, "null-val-2"), "覆盖 null key 返回旧值");
        assertEquals("null-val-2", map.get(null), "读取覆盖后的 null key");
        assertEquals(2, map.size(), "null 和空串共存，size 应为 2");
        System.out.println("[PASS] 3. null key 与空字符串同桶冲突");
    }

    private static void testHashCollisionAaAndBB() {
        MyHashMap<String, Integer> map = new MyHashMap<>();
        // "Aa" 与 "BB" 的 hashCode 完全相同（均为 2112）
        assertEquals("Aa".hashCode(), "BB".hashCode(), "确认 Aa 与 BB hashCode 相同");
        map.put("Aa", 100);
        map.put("BB", 200);
        assertEquals(100, map.get("Aa"), "碰撞后读取 Aa");
        assertEquals(200, map.get("BB"), "碰撞后读取 BB");
        assertEquals(2, map.size(), "碰撞的两个不同 key 都要存下");
        System.out.println("[PASS] 4. 极端哈希碰撞（Aa vs BB）");
    }

    private static void testResizeMultipleTimes() {
        MyHashMap<String, Integer> map = new MyHashMap<>();
        int count = 200; // 连续触发多次扩容: 16 -> 32 -> 64 -> 128 -> 256 -> 512
        for (int i = 0; i < count; i++) {
            assertNull(map.put("key-" + i, i), "批量插入返回 null");
        }
        assertEquals(count, map.size(), "扩容后 size 必须精确为 " + count);
        for (int i = 0; i < count; i++) {
            assertEquals(i, map.get("key-" + i), "扩容后读取 key-" + i);
        }
        // 扩容后再覆盖验证
        assertEquals(50, map.put("key-50", 9999), "扩容后覆盖 key-50");
        assertEquals(9999, map.get("key-50"), "扩容后读取覆盖值");
        assertEquals(count, map.size(), "覆盖后 size 不变");
        System.out.println("[PASS] 5. 连续多次动态扩容（200 条数据无丢失）");
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " | expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertNull(Object actual, String msg) {
        if (actual != null) {
            throw new AssertionError(msg + " | expected=null, actual=" + actual);
        }
    }
}
