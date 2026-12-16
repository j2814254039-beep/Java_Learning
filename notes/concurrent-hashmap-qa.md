# 多线程 Map（ConcurrentHashMap）笔记与高频问答（博客素材整理）

---

## 1. 为什么 `HashMap` 线程不安全？

在多线程并发执行 `put` 时，主要会出现以下问题：
1. **数据覆盖 / 丢失**：两个线程同时判断同一个桶为空（或同时找到链表尾节点），后写入的线程会直接覆盖先写入的节点。
2. **`size` 计数不准**：`size++` 不是原子操作（读 → 加 1 → 写回），多线程并发下必然少计。
3. **扩容异常**：JDK 1.7 头插法并发扩容会形成**环形链表（死循环）**导致 CPU 100%；JDK 1.8 尾插法解决了成环，但并发扩容仍会丢数据甚至抛异常。

---

## 2. Java 线程安全 Map 的三代演进（面试必考！）

| 演进阶段 | 代表实现 | 锁机制与粒度 | 优点 / 缺点 |
| :--- | :--- | :--- | :--- |
| **第 1 代：全表大锁** | `Hashtable`、`Collections.synchronizedMap` | 方法级 `synchronized`，**整张表 1 把锁** | 实现简单；但读写完全串行，并发性能极差 |
| **第 2 代：分段锁** | **JDK 1.7 `ConcurrentHashMap`** | `Segment[]`（继承 `ReentrantLock`）+ `HashEntry[]`，默认 **16 把锁** | 不同段可并发写，性能提升；但并发度受限于 `Segment` 数量，结构偏重 |
| **第 3 代：桶级细粒度锁 + CAS** | **JDK 1.8 `ConcurrentHashMap`** | **`Node[]` + `CAS`（空桶无锁插入）+ `synchronized`（仅锁冲突桶的头节点）** | 锁粒度细化到单个桶（桶越多并发度越高）；`get()` 靠 `volatile` 实现**全程无锁** |

---

## 3. 问答记录

### Q1：普通 `HashMap`（JDK 1.7 / 头插法扩容）在并发下为什么会形成环形链表（死循环）？

**核心原因：头插法在扩容时会反转链表顺序（`A -> B` 变成 `B -> A`），多线程交错执行导致 `A.next = B` 且 `B.next = A`。**

4 步还原现场（原链表 `A -> B -> null`）：
1. **线程 1** 开始扩容，刚读取 `curr = A`、`next = B`，随即被挂起；
2. **线程 2** 一口气完成扩容，头插法将链表反转为 **`B -> A -> null`**（此时内存中 `B.next = A`）；
3. **线程 1** 恢复执行，用旧局部变量先把 `A` 头插，再把 `B` 头插到 `A` 前面，接着读取 `B.next`——由于线程 2 已经把 `B.next` 改成了 `A`，线程 1 下一轮又会去搬 `A`；
4. 线程 1 把 `A` 再次头插到 `B` 前面，执行 **`A.next = B`**，此时 **`A ⇄ B` 成环**！后续任何 `get()` 遍历该桶都会无限死循环，CPU 100%。

> **JDK 1.8 怎么解决的？** 扩容改用**尾插法**，保持链表原有顺序不反转，彻底消除了成环问题（但并发下依然不安全，仍会出现数据覆盖和丢失）。

### Q2：在 `synchronized (head)` 里，为什么推荐另起一个 `Node<K, V> curr = head` 来遍历？

- **改对象字段 vs 改引用变量指向**：
  - `curr.value = value`、`curr.next = newNode` 修改的是堆内存中节点的字段（受 `synchronized (head)` 保护，本就是要做的操作）；
  - `curr = curr.next` 修改的是局部变量 `curr` 的指向，不会改变 `head`。
- 如果直接修改锁变量 `head = head.next`，虽然 JVM 底层锁的是进入 `synchronized` 时的原始对象引用，但会导致后续代码拿不到真正的头节点，且阅读者会误以为在同步块里更换了锁对象，属于并发代码隐患。

### Q3：多线程操作的是同一个 Map 对象（共享堆内存），不本来就能看到同一个变量吗？为什么还要加 `volatile`？

**核心原因：CPU 高速缓存导致的“可见性”问题 + CPU/编译器优化导致的“指令重排”问题（Java 内存模型 JMM）。**

```text
线程 A (CPU 核 1) ──▶ [工作内存 / L1 缓存: value=2] ──(未及时刷回)──┐
                                                                ▼
                                                      [主内存 / 堆: value=1]
                                                                ▲
线程 B (CPU 核 2) ──▶ [工作内存 / L1 缓存: value=1] ◀─(直接读旧副本)┘
```

- **同一个进程/同一个 Map 只是“逻辑上共享主内存”**，但多核 CPU 为了提速，每个核心都有自己的高速缓存（JMM 抽象为“线程工作内存”）。不加 `volatile` 时，线程 A 改完 `node.value` 可能还留在核 1 的缓存里没刷回主内存，线程 B 无锁 `get()` 读的可能是核 2 缓存里的过期旧值！
- **加了 `volatile` 保证两件事（面试必背）**：
  1. **内存可见性**：写 `volatile` 强制立刻刷回主内存；读 `volatile` 强制让本地缓存失效，直接从主内存读最新值。
  2. **禁止指令重排（内存屏障）**：防止编译器/CPU 把 `new Node` 拆乱顺序，避免无锁 `get()` 线程读到还没初始化完的“半成品节点”。
- **注意边界**：`volatile` **不保证原子性**（`size++` 仍需用 `AtomicInteger` / CAS 或加锁）。

---

## 4. JDK 1.8 `ConcurrentHashMap` 面试收尾 3 大高频考点（口述必备）

1. **为什么 `get()` 可以全程不加锁？**
   - `Node` 的 `val` 和 `next` 字段均用 **`volatile`** 修饰，数组读取使用 `Unsafe.getObjectVolatile`（手写版中对应 `AtomicReferenceArray.get()`），保证了**内存可见性**和**禁止指令重排**，因此读线程无需加锁即可读到最新写入的值。
2. **为什么 JDK 1.8 不直接用单个 `AtomicLong` 统计 `size`？**
   - 高并发下成百上千个线程同时 CAS 修改同一个变量会导致严重的自旋竞争（性能暴跌）。
   - JDK 1.8 借鉴了 `LongAdder` 的分段累加思想：优先 CAS 更新 **`baseCount`**，冲突时分散累加到 **`CounterCell[]` 数组**的不同槽位中；调用 `size()` 时将 `baseCount` 与所有 `CounterCell` 求和（弱一致性近似值）。
3. **JDK 1.8 的多线程协同扩容（`ForwardingNode`）是怎么回事？**
   - 扩容时，已迁移完毕的旧桶会被放入一个特殊的 **`ForwardingNode`（`hash == MOVED == -1`）**，指向新数组 `nextTable`。
   - 其他线程执行 `put()` 时，如果发现目标桶是 `ForwardingNode`，不会干等，而是调用 `helpTransfer()` **主动帮忙一起搬运其他未迁移的桶**，大幅缩短扩容耗时。
   - 这也解释了为什么 `hash()` 里要 `& 0x7fffffff`（保证普通节点的 hash 一定是非负数，把负数留给 `MOVED(-1)`、`TREEBIN(-2)` 等特殊标记节点）。

---

## 5. 实战代码与压测验证

- 翻车实验（复现 JDK 1.7 头插法并发成环死循环）：[ConcurrencyBugDemo.java](../src/main/java/org/dromara/concurrenthashmap/ConcurrencyBugDemo.java)
- 手写并发 Map：[MyConcurrentHashMap.java](../src/main/java/org/dromara/concurrenthashmap/MyConcurrentHashMap.java)
- 高并发压测（10 线程 × 1000 条写入 + 10 线程争抢覆盖 50 热点 key 全绿通过）：[MyConcurrentHashMapTest.java](../src/main/java/org/dromara/concurrenthashmap/MyConcurrentHashMapTest.java)
