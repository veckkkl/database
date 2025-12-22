package ru.open.cu.student;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.execution.executors.BTreeIndexScanExecutor;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.btree.BPlusTreeIndexImpl;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * Простейшая демонстрация работы индексов и исполнительных классов.
 *
 * Здесь "таблица" представлена как TableDefinition + List<List<Object>> буфер,
 * согласованный с тем, как SeqScanExecutor работает в этом учебном проекте.
 */
public class IndexDemo {

    public static void main(String[] args) {
        // 1. Создаём индексы
        HashIndex hashIndex = new HashIndexImpl("idx_users_id", "id");
        BPlusTreeIndex btreeIndex = new BPlusTreeIndexImpl("idx_orders_date", "date", 4);

        // Простая in-memory "таблица": TableDefinition + буфер строк.
        TableDefinition table = new TableDefinition(1, "users", "table", "file_users", 0);
        List<List<Object>> buffer = new ArrayList<>();

        // 2. Вставляем данные
        for (int i = 0; i < 1000; i++) {
            TID tidUser = new TID(0, i);
            buffer.add(List.of(i, "user-" + i));
            hashIndex.insert(i, tidUser);

            int key = i * 10;
            TID tidOrder = new TID(1, i);
            // для простоты используем тот же буфер
            if (i < buffer.size()) {
                buffer.set(i, List.of(key, "order-" + key));
            } else {
                buffer.add(List.of(key, "order-" + key));
            }
            btreeIndex.insert(key, tidOrder);
        }

        // 3. Демонстрация поиска
        System.out.println("Hash Index search(42): " + hashIndex.search(42));
        System.out.println("B+-Tree range [100, 500]: " + btreeIndex.rangeSearch(100, 500, true));

        // 4. Демонстрация исполнителей
        Executor hashExec = new HashIndexScanExecutor(hashIndex, 42, table, buffer);
        hashExec.open();
        Object row;
        System.out.println("Rows from HashIndexScanExecutor (key=42):");
        while ((row = hashExec.next()) != null) {
            System.out.println("  " + row);
        }
        hashExec.close();

        Executor btreeExec = new BTreeIndexScanExecutor(btreeIndex, 100, 500, table, buffer);
        btreeExec.open();
        System.out.println("Rows from BTreeIndexScanExecutor [100,250]:");
        while ((row = btreeExec.next()) != null) {
            System.out.println("  " + row);
        }
        btreeExec.close();
    }
}


