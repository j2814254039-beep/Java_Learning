package org.dromara.concurrenthashmap;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * 手写简化版 JDK 1.8 ConcurrentHashMap（核心机制：CAS + synchronized 锁单个桶头节点 + volatile 无锁读）
 *
 * 本阶段聚焦并发核心（暂用固定较大容量，先不写复杂的协同扩容）：
 * 1. 禁止 null key 与 null value
 * 2. Node.value 与 Node.next 用 volatile 修饰，支持无锁 get()
 * 3. 空桶插入使用 AtomicReferenceArray.compareAndSet()（硬件 CAS + 自旋重试）
 * 4. 冲突桶使用 synchronized(head) 只锁当前单个桶的头节点
 * 5. 使用 AtomicInteger 保证 size 计数线程安全
 */
public class MyConcurrentHashMap<K, V> {

    /**
     * 链表节点：注意 value 和 next 加上了 volatile！
     * 目的：保证内存可见性与禁止指令重排，让 get() 读线程全程无锁也能读到最新数据
     */
    static class Node<K, V> {
        final int hash;
        final K key;
        volatile V value;
        volatile Node<K, V> next;

        Node(int hash, K key, V value, Node<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    static final int DEFAULT_CAPACITY = 1024; // 必须是 2 的幂

    // AtomicReferenceArray 底层自带 volatile 读与 CAS 操作，完美替代 JDK 内部的 Unsafe
    private final AtomicReferenceArray<Node<K, V>> table;
    private final AtomicInteger size;

    public MyConcurrentHashMap() {
        this.table = new AtomicReferenceArray<>(DEFAULT_CAPACITY);
        this.size = new AtomicInteger(0);
    }

    static int hash(Object key) {
        int h = key.hashCode();
        // JDK 1.8 ConcurrentHashMap 还会 & 0x7fffffff 保证 hash 非负（负数保留给红黑树/扩容节点）
        return (h ^ (h >>> 16)) & 0x7fffffff;
    }

    static int indexFor(int hash, int length) {
        return hash & (length - 1);
    }

    /**
     * TODO 1: 实现并发安全的 put(K key, V value)
     * 要求：
     * 1. 若 key == null 或 value == null，直接抛出 NullPointerException
     * 2. 计算 h 和 idx
     * 3. 开启自旋循环 while (true)：
     *    - 读取当前桶头节点 Node<K, V> head = table.get(idx);
     *    - 情况 A（空桶 head == null）：
     *      用 table.compareAndSet(idx, null, new Node<>(h, key, value, null)) 尝试无锁插入：
     *      - 如果 CAS 返回 true：size.incrementAndGet()，返回 null
     *      - 如果 CAS 返回 false（被别的线程抢先插了）：什么都不做，继续下一次 while(true) 自旋！
     *    - 情况 B（非空桶 head != null）：
     *      用 synchronized (head) 锁住这个桶的头节点：
     *      - 双重检查 if (table.get(idx) != head) continue;（防止等锁期间头节点变了）
     *      - 遍历链表：同 key 则更新并返回 oldValue；到尾节点则尾插新节点、size.incrementAndGet()、返回 null
     */
    public V put(K key, V value) {
        if(key==null||value==null){
            throw new NullPointerException("key 或 value 为空");
        }
        int h = hash(key);
        int idx = indexFor(h,table.length());
        while(true){
            Node<K,V>Head=table.get(idx);
            if(Head==null){
                if(table.compareAndSet(idx,null,new Node<>(h,key,value,null))){
                    size.incrementAndGet();
                    return null;
                }
            }else{
                synchronized (Head){
                    Node<K,V>head=Head;
                    //防止同步代码块之前head被修改
                    if(table.get(idx)!=head){
                        continue;
                    }
                    while(head!=null){
                        //相同key,修改value
                        if(h==head.hash&&Objects.equals(key,head.key)){
                            V oldValue=head.value;
                            head.value=value;
                            return oldValue;
                        }
                        if(head.next==null){
                            head.next=new Node<>(h,key,value,null);
                            size.incrementAndGet();
                            return null;
                        }
                        head=head.next;
                    }
                }
            }
        }
    }

    /**
     * TODO 2: 实现全程无锁的 get(K key)
     * 要求：
     * 1. 若 key == null，直接抛出 NullPointerException
     * 2. 计算 h 和 idx
     * 3. 通过 table.get(idx) 拿到头节点（volatile 读），遍历链表匹配返回 value，找不到返回 null
     */
    public V get(K key) {
        if(key == null){
            throw new NullPointerException("key不能为空");
        }
        int h=hash(key);
        int idx = indexFor(h,table.length());
        Node<K,V> head = table.get(idx);
        if(head==null){
            return null;
        }
        while(head!=null){
            if(h==head.hash&&Objects.equals(key,head.key)){
                return head.value;
            }
            head=head.next;
        }
        return null;
    }

    public int size() {
        return size.get();
    }
}
