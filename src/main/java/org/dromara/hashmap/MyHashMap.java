package org.dromara.hashmap;

import java.util.Objects;

/**
 * 手写简化版 HashMap（数组 + 链表 + 动态扩容）
 * 学习路线：
 * 1. Step 1 & 2：完成 hash() 扰动函数与 indexFor() 寻址
 * 2. Step 3：完成 put() 与 get()
 * 3. Step 4：完成 resize() 动态扩容与迁移
 */
public class MyHashMap<K, V> {

    /**
     * 链表节点
     */
    static class Node<K, V> {
        final int hash;
        final K key;
        V value;
        Node<K, V> next;

        Node(int hash, K key, V value, Node<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    static final int DEFAULT_INITIAL_CAPACITY = 16; // 默认初始容量（2 的幂）
    static final float DEFAULT_LOAD_FACTOR = 0.75f; // 默认负载因子

    private Node<K, V>[] table;
    private int size;
    private int threshold;

    @SuppressWarnings("unchecked")
    public MyHashMap() {
        this.table = (Node<K, V>[]) new Node[DEFAULT_INITIAL_CAPACITY];
        this.threshold = (int) (DEFAULT_INITIAL_CAPACITY * DEFAULT_LOAD_FACTOR);
        this.size = 0;
    }

    /**
     * TODO 1 (Step 2): 实现扰动函数
     * 要求：
     * - key 为 null 时返回 0
     * - key 不为 null 时，计算 key.hashCode() 并与高 16 位做异或扰动
     */
    static int hash(Object key) {
        if(key==null){
            return 0;
        }
        int code=key.hashCode();
        return code ^ (code>>>16);
    }

    /**
     * TODO 2 (Step 2): 计算桶下标
     * 要求：利用位运算将 hash 映射到 [0, length - 1]
     */
    static int indexFor(int hash, int length) {
        return hash & (length-1);
    }

    /**
     * TODO 3 (Step 3): 实现 put
     */
    public V put(K key, V value) {
        int h = hash(key);
        int idx = indexFor(h,table.length);
        //没有桶
        if(table[idx]==null){
            table[idx]=new Node<>(h,key,value,null);
            size++;
            //有桶
        }else{
            Node<K,V>curr=table[idx];
            //存在key
            while(curr!=null){
                //更新
                if(h == curr.hash&& Objects.equals(key,curr.key)){
                    V oldValue = curr.value;
                    curr.value=value;
                    return oldValue;
                }
                if(curr.next==null){
                    //不存在key
                    curr.next= new Node<>(h,key,value,null);
                    size++;
                    break;
                }
                curr=curr.next;
            }
        }
        if(size > threshold){
            resize();
        }
        return null;
    }

    /**
     * TODO 4 (Step 3): 实现 get
     */
    public V get(K key) {
        int h = hash(key);
        int idx = indexFor(h, table.length);
        if(table[idx]==null){
            return null;
        }
        Node<K,V>curr = table[idx];
        while(curr!=null){
            if(h==curr.hash&&Objects.equals(key,curr.key)){
                return curr.value;
            }
            curr=curr.next;
        }
        return null;
    }

    /**
     * TODO 5 (Step 4): 实现 resize 扩容
     */
    @SuppressWarnings("unchecked")
    private void resize() {
        Node<K,V>[]oldTable=this.table;
        int newCap=(oldTable.length<<1);
        this.threshold=(int)(newCap*DEFAULT_LOAD_FACTOR);
        this.table=(Node<K,V>[]) new Node[newCap];
        for(int i=0;i<oldTable.length;i++){
            Node<K,V>curr=oldTable[i];
            while(curr!=null){
                Node<K,V>next = curr.next;
                int newIdx=indexFor(curr.hash,table.length);
                curr.next=this.table[newIdx];
                this.table[newIdx]=curr;
                curr=next;
            }
        }
    }

    public int size() {
        return size;
    }
}
