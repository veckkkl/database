package ru.open.cu.student.index.btree;

import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.index.TID;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Реализация B+-Tree индекса.
 * <p>
 * Порядок M (branching factor): выбирается в зависимости от размера страницы.
 * Для страницы 8KB и ключей long (8 байт) + указателей (4 байта):
 * M ≈ (8192 - 100) / (8 + 4) ≈ 750
 * На практике: M = 250-400 для баланса между высотой и поиском
 * <p>
 * Инварианты:
 * - Все листья находятся на одном уровне (одинаковая высота)
 * - Все ключи в узле упорядочены
 * - Для internal узла: keys[i-1] <= pointers[i] < keys[i]
 * - Листья связаны двусвязным списком
 */
public class BPlusTreeIndexImpl implements BPlusTreeIndex {
    private final String indexName;
    private final String columnName;
    private final int order;  // M

    private Node root;
    private LeafNode leftmostLeaf;
    private int height;

    public BPlusTreeIndexImpl(String indexName, String columnName,
                              int order) {
        this.indexName = indexName;
        this.columnName = columnName;
        this.order = order;
        this.root = new LeafNode();
        this.leftmostLeaf = (LeafNode) root;
        this.height = 1;
    }

    @Override
    public void insert(Comparable<?> key, TID tid) {
        if (key == null || tid == null) {
            throw new IllegalArgumentException("key и tid должны быть ненулевыми");
        }

        SplitResult split = insertRecursive(root, key, tid, 1);
        if (split != null) {
            // если корень раскололся - создаём новый
            InternalNode newRoot = new InternalNode();
            newRoot.keys.add(split.pivotKey);
            newRoot.children.add(root);
            newRoot.children.add(split.rightNode);
            root = newRoot;
            height++;
        }
    }

    @Override
    public List<TID> search(Comparable<?> key) {
        if (key == null) {
            return List.of();
        }
        LeafNode leaf = findLeaf(key);
        int idx = leaf.findKeyIndex(key);
        if (idx < 0) {
            return List.of();
        }
        return new ArrayList<>(leaf.values.get(idx));
    }

    @Override
    public List<TID> rangeSearch(Comparable<?> from, Comparable<?> to, boolean inclusive) {
        if (root == null || leftmostLeaf.keys.isEmpty()) {
            return List.of();
        }

        List<TID> result = new ArrayList<>();

        Comparable<?> startKey = from;
        if (startKey == null) {
            // начинаем с самого левого листа
            LeafNode leaf = leftmostLeaf;
            int pos = 0;
            while (leaf != null) {
                while (pos < leaf.keys.size()) {
                    @SuppressWarnings("unchecked")
                    Comparable<Object> k = (Comparable<Object>) leaf.keys.get(pos);
                    if (to != null) {
                        @SuppressWarnings("unchecked")
                        Comparable<Object> toKey = (Comparable<Object>) to;
                        int cmpTo = k.compareTo(toKey);
                        if (cmpTo > 0 || (!inclusive && cmpTo == 0)) {
                            return result;
                        }
                    }
                    result.addAll(leaf.values.get(pos));
                    pos++;
                }
                leaf = leaf.next;
                pos = 0;
            }
            return result;
        }

        LeafNode leaf = findLeaf(startKey);
        int pos = leaf.lowerBound(startKey);

        while (leaf != null) {
            while (pos < leaf.keys.size()) {
                @SuppressWarnings("unchecked")
                Comparable<Object> k = (Comparable<Object>) leaf.keys.get(pos);
                if (to != null) {
                    @SuppressWarnings("unchecked")
                    Comparable<Object> toKey = (Comparable<Object>) to;
                    int cmpTo = k.compareTo(toKey);
                    if (cmpTo > 0 || (!inclusive && cmpTo == 0)) {
                        return result;
                    }
                }
                @SuppressWarnings("unchecked")
                Comparable<Object> fromKey = (Comparable<Object>) startKey;
                int cmpFrom = k.compareTo(fromKey);
                if (cmpFrom < 0 || (!inclusive && cmpFrom == 0)) {
                    pos++;
                    continue;
                }
                result.addAll(leaf.values.get(pos));
                pos++;
            }
            leaf = leaf.next;
            pos = 0;
        }

        return result;
    }

    @Override
    public List<TID> searchGreaterThan(Comparable<?> value, boolean inclusive) {
        if (value == null) {
            return scanAll();
        }
        return rangeSearch(value, null, inclusive);
    }

    @Override
    public List<TID> searchLessThan(Comparable<?> value, boolean inclusive) {
        if (root == null || leftmostLeaf.keys.isEmpty()) {
            return List.of();
        }
        List<TID> result = new ArrayList<>();

        LeafNode leaf = leftmostLeaf;
        while (leaf != null) {
            for (int i = 0; i < leaf.keys.size(); i++) {
                @SuppressWarnings("unchecked")
                Comparable<Object> k = (Comparable<Object>) leaf.keys.get(i);
                @SuppressWarnings("unchecked")
                Comparable<Object> v = (Comparable<Object>) value;
                int cmp = k.compareTo(v);
                if (cmp < 0 || (inclusive && cmp == 0)) {
                    result.addAll(leaf.values.get(i));
                } else if (cmp > 0) {
                    return result;
                }
            }
            leaf = leaf.next;
        }
        return result;
    }

    @Override
    public List<TID> scanAll() {
        if (leftmostLeaf == null) {
            return List.of();
        }
        List<TID> result = new ArrayList<>();
        LeafNode leaf = leftmostLeaf;
        while (leaf != null) {
            for (List<TID> list : leaf.values) {
                result.addAll(list);
            }
            leaf = leaf.next;
        }
        return result;
    }


    @Override
    public String getName() {
        return indexName;
    }

    @Override
    public String getColumnName() {
        return columnName;
    }

    @Override
    public IndexType getType() {
        return IndexType.BTREE;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public int getOrder() {
        return order;
    }

    // ===== Внутренние структуры B+-дерева =====

    private abstract static class Node {
        final List<Comparable<?>> keys = new ArrayList<>();

        boolean isOverflow(int order) {
            return keys.size() > 2 * order - 1;
        }
    }

    private static class InternalNode extends Node {
        final List<Node> children = new ArrayList<>();
    }

    private static class LeafNode extends Node {
        final List<List<TID>> values = new ArrayList<>();
        LeafNode prev;
        LeafNode next;

        int findKeyIndex(Comparable<?> key) {
            @SuppressWarnings("unchecked")
            List<Comparable<Object>> list = (List<Comparable<Object>>) (List<?>) keys;
            @SuppressWarnings("unchecked")
            Comparable<Object> k = (Comparable<Object>) key;
            int idx = Collections.binarySearch(list, k);
            return idx >= 0 ? idx : -1;
        }

        int lowerBound(Comparable<?> key) {
            @SuppressWarnings("unchecked")
            List<Comparable<Object>> list = (List<Comparable<Object>>) (List<?>) keys;
            @SuppressWarnings("unchecked")
            Comparable<Object> k = (Comparable<Object>) key;
            int idx = Collections.binarySearch(list, k);
            return idx >= 0 ? idx : -idx - 1;
        }
    }

    private static class SplitResult {
        final Comparable<?> pivotKey;
        final Node rightNode;

        SplitResult(Comparable<?> pivotKey, Node rightNode) {
            this.pivotKey = pivotKey;
            this.rightNode = rightNode;
        }
    }

    private SplitResult insertRecursive(Node node, Comparable<?> key, TID tid, int level) {
        if (node instanceof LeafNode leaf) {
            insertIntoLeaf(leaf, key, tid);
            if (leaf.isOverflow(order)) {
                return splitLeaf(leaf);
            }
            return null;
        }

        InternalNode internal = (InternalNode) node;
        int childIndex = findChildIndex(internal, key);
        Node child = internal.children.get(childIndex);
        SplitResult split = insertRecursive(child, key, tid, level + 1);
        if (split != null) {
            internal.keys.add(childIndex, split.pivotKey);
            internal.children.add(childIndex + 1, split.rightNode);
            if (internal.isOverflow(order)) {
                return splitInternal(internal);
            }
        }
        return null;
    }

    private void insertIntoLeaf(LeafNode leaf, Comparable<?> key, TID tid) {
        @SuppressWarnings("unchecked")
        int idx = Collections.binarySearch(
                (List) leaf.keys,
                key
        );
        if (idx >= 0) {
            leaf.values.get(idx).add(tid);
        } else {
            int insertPos = -idx - 1;
            leaf.keys.add(insertPos, key);
            List<TID> list = new ArrayList<>();
            list.add(tid);
            leaf.values.add(insertPos, list);
        }
    }

    private SplitResult splitLeaf(LeafNode leaf) {
        int mid = leaf.keys.size() / 2;

        LeafNode right = new LeafNode();
        right.keys.addAll(leaf.keys.subList(mid, leaf.keys.size()));
        right.values.addAll(leaf.values.subList(mid, leaf.values.size()));

        // обрезаем левый лист
        leaf.keys.subList(mid, leaf.keys.size()).clear();
        leaf.values.subList(mid, leaf.values.size()).clear();

        // ссылки между листьями
        right.next = leaf.next;
        if (right.next != null) {
            right.next.prev = right;
        }
        leaf.next = right;
        right.prev = leaf;

        if (leftmostLeaf == leaf && leaf.prev == null) {
            leftmostLeaf = leaf;
        }

        Comparable<?> pivot = right.keys.get(0);
        return new SplitResult(pivot, right);
    }

    private SplitResult splitInternal(InternalNode node) {
        int mid = node.keys.size() / 2;
        Comparable<?> pivot = node.keys.get(mid);

        InternalNode right = new InternalNode();
        right.keys.addAll(node.keys.subList(mid + 1, node.keys.size()));
        right.children.addAll(node.children.subList(mid + 1, node.children.size()));

        node.keys.subList(mid, node.keys.size()).clear();
        node.children.subList(mid + 1, node.children.size()).clear();

        return new SplitResult(pivot, right);
    }

    private int findChildIndex(InternalNode node, Comparable<?> key) {
        int idx = 0;
        while (idx < node.keys.size()) {
            @SuppressWarnings("unchecked")
            Comparable<Object> current = (Comparable<Object>) node.keys.get(idx);
            @SuppressWarnings("unchecked")
            Comparable<Object> searchKey = (Comparable<Object>) key;
            if (searchKey.compareTo(current) < 0) {
                break;
            }
            idx++;
        }
        return idx;
    }

    private LeafNode findLeaf(Comparable<?> key) {
        Node node = root;
        while (node instanceof InternalNode internal) {
            int idx = findChildIndex(internal, key);
            node = internal.children.get(idx);
        }
        return (LeafNode) node;
    }
}
