package ru.open.cu.student.execution.executors;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.hash.HashIndex;

import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

/**
 * Исполнитель, который читает tid из HashIndex и по ним извлекает строки
 *
 * В этой реализации в качестве "таблицы" выступает TableDefinition
 * в сочетании с внешним буфером строк (в реальном движке здесь должен быть доступ к данным по tid)
 */
public class HashIndexScanExecutor implements Executor {

    private final HashIndex index;
    private final Comparable<?> searchKey;
    private final TableDefinition table;
    private final Function<TID, List<Object>> rowFetcher;

    private Iterator<TID> tidIterator;
    private boolean isOpen;

    public HashIndexScanExecutor(HashIndex index,
                                 Comparable<?> searchKey,
                                 TableDefinition table,
                                 List<List<Object>> buffer) {
        this.index = index;
        this.searchKey = searchKey;
        this.table = table;
        this.rowFetcher = tid -> {
            int rowIndex = tid.slotId();
            if (rowIndex < 0 || rowIndex >= buffer.size()) {
                return null;
            }
            return buffer.get(rowIndex);
        };
    }

    public HashIndexScanExecutor(HashIndex index,
                                 Comparable<?> searchKey,
                                 Function<TID, List<Object>> rowFetcher) {
        this.index = index;
        this.searchKey = searchKey;
        this.table = null;
        this.rowFetcher = rowFetcher;
    }

    @Override
    public void open() {
        if (isOpen) {
            return;
        }
        List<TID> tids = index.search(searchKey);
        this.tidIterator = tids.iterator();
        this.isOpen = true;
    }

    @Override
    public Object next() {
        if (!isOpen || tidIterator == null) {
            return null;
        }
        if (!tidIterator.hasNext()) {
            return null;
        }
        TID tid = tidIterator.next();
        if (rowFetcher == null) {
            return null;
        }
        return rowFetcher.apply(tid);
    }

    @Override
    public void close() {
        isOpen = false;
        tidIterator = null;
    }
}

