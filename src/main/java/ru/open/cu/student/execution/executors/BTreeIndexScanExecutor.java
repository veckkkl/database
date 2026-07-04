package ru.open.cu.student.execution.executors;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.btree.BPlusTreeIndex;

import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

/**
 * исполнитель для сканирования B+-индекса
 *
 * поддерживает как range-поиск, так и простой поиск по конкретному значению
 */
public class BTreeIndexScanExecutor implements Executor {

    private final BPlusTreeIndex index;
    private final Comparable<?> rangeFrom;
    private final Comparable<?> rangeTo;
    private final boolean isEquality;
    private final boolean rangeInclusive;
    private final TableDefinition table;
    private final Function<TID, List<Object>> rowFetcher;

    private Iterator<TID> tidIterator;
    private boolean isOpen;

    /**
     * конструктор для простого поиска по равенству (= value)
     */
    public BTreeIndexScanExecutor(BPlusTreeIndex index,
                                  Comparable<?> value,
                                  TableDefinition table,
                                  List<List<Object>> buffer) {
        this.index = index;
        this.rangeFrom = value;
        this.rangeTo = value;
        this.isEquality = true;
        this.rangeInclusive = true;
        this.table = table;
        this.rowFetcher = tid -> {
            int rowIndex = tid.slotId();
            if (rowIndex < 0 || rowIndex >= buffer.size()) {
                return null;
            }
            return buffer.get(rowIndex);
        };
    }

    public BTreeIndexScanExecutor(BPlusTreeIndex index,
                                  Comparable<?> value,
                                  Function<TID, List<Object>> rowFetcher) {
        this.index = index;
        this.rangeFrom = value;
        this.rangeTo = value;
        this.isEquality = true;
        this.rangeInclusive = true;
        this.table = null;
        this.rowFetcher = rowFetcher;
    }

    /**
     * конструктор для range‑поиска [from, to]
     * from или to могут быть null (открытый диапазон)
     */
    public BTreeIndexScanExecutor(BPlusTreeIndex index,
                                  Comparable<?> from,
                                  Comparable<?> to,
                                  TableDefinition table,
                                  List<List<Object>> buffer) {
        this.index = index;
        this.rangeFrom = from;
        this.rangeTo = to;
        this.isEquality = false;
        this.rangeInclusive = true;
        this.table = table;
        this.rowFetcher = tid -> {
            int rowIndex = tid.slotId();
            if (rowIndex < 0 || rowIndex >= buffer.size()) {
                return null;
            }
            return buffer.get(rowIndex);
        };
    }

    public BTreeIndexScanExecutor(BPlusTreeIndex index,
                                  Comparable<?> from,
                                  Comparable<?> to,
                                  Function<TID, List<Object>> rowFetcher) {
        this.index = index;
        this.rangeFrom = from;
        this.rangeTo = to;
        this.isEquality = false;
        this.rangeInclusive = true;
        this.table = null;
        this.rowFetcher = rowFetcher;
    }

    public BTreeIndexScanExecutor(BPlusTreeIndex index,
                                  Comparable<?> from,
                                  Comparable<?> to,
                                  boolean inclusive,
                                  Function<TID, List<Object>> rowFetcher) {
        this.index = index;
        this.rangeFrom = from;
        this.rangeTo = to;
        this.isEquality = false;
        this.rangeInclusive = inclusive;
        this.table = null;
        this.rowFetcher = rowFetcher;
    }

    @Override
    public void open() {
        if (isOpen) {
            return;
        }
        List<TID> tids;
        if (isEquality) {
            tids = index.search(rangeFrom);
        } else {
            tids = index.rangeSearch(rangeFrom, rangeTo, rangeInclusive);
        }
        this.tidIterator = tids.iterator();
        ru.open.cu.student.execution.ExecutionStats.addIndexScanTids(tids.size());
        this.isOpen = true;
    }

    @Override
    public Object next() {
        if (!isOpen || tidIterator == null) {
            return null;
        }
        while (tidIterator.hasNext()) {
            TID tid = tidIterator.next();
            if (rowFetcher == null) {
                return null;
            }
            Object row = rowFetcher.apply(tid);
            if (row != null) {
                ru.open.cu.student.execution.ExecutionStats.addIndexScanRows(1);
                return row;
            }
        }
        return null;
    }

    @Override
    public void close() {
        isOpen = false;
        tidIterator = null;
    }
}
